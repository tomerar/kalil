package app.kalil.ui.changes

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.brand.SaveMomentEffects
import app.kalil.core.brand.SaveMoments
import app.kalil.core.food.CopyPlan
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.model.WorkoutType
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.ChangeSource
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.repo.WriteClock
import app.kalil.movement.MovementRepository
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Collections

/**
 * 014 T671 (FR-V40, A-5, A-12; qa-flows F80 G2): the save moments read from the journal over a real in-memory database
 * — one per new change by the write-kind table, none for what was there when the frame started (a restored bar after
 * process death plays nothing), none from outside the app; reading them writes nothing.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class T671SaveMomentFlowTest {
    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val journal = ChangeJournalRepository(t.db, changes)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)
    private val water = WaterRepository(t.db.waterEntryDao(), t.dayClock, stamps, changes)
    private val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock, stamps, changes)
    private val movement = MovementRepository(t.db, t.dayClock, stamps, changes)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock, stamps, changes)
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        scope.cancel()
        app.kalil.ui.today.stopViewModels(made) // BUG-156: before Main is reset
        Dispatchers.resetMain()
        t.close()
    }

    private fun vm() = ChangeBarViewModel(journal, t.dayClock).also { made += it }

    /** Collects [vm]'s moments; returns once the baseline (the journal as it is now) has been read. */
    private fun collect(vm: ChangeBarViewModel, into: MutableList<SaveMomentEffects>): Job {
        val job = scope.launch { vm.moments.collect { into += it } }
        Thread.sleep(SETTLE_MS) // the first emission of the journal is the baseline
        return job
    }

    private fun until(what: String, check: () -> Boolean) {
        val end = System.currentTimeMillis() + WAIT_MS
        while (!check() && System.currentTimeMillis() < end) Thread.sleep(POLL_MS)
        assertWithMessage(what).that(check()).isTrue()
    }

    private fun today() = runBlocking { t.dayClock.today() }

    private fun log(name: String = "Yogurt") = runBlocking {
        food.log(
            LogRequest(
                FoodSource.MANUAL,
                listOf(NewItem(name, 100.0, 150.0, 5.0, 5.0, 5.0, ItemOrigin.MANUAL)),
                MealSlot.SNACK,
            ),
        ).entryId
    }

    @Test
    fun `F80_G2 FR-V40 one moment per write kind - logging and close day, none for edits, undo, outside the app`() {
        log("Before") // there when the frame starts: the baseline
        val got = Collections.synchronizedList(mutableListOf<SaveMomentEffects>())
        collect(vm(), got)
        assertThat(got).isEmpty()

        val id = log() // food
        until("food → LOGGED") { got.size == 1 }
        runBlocking { food.move(listOf(id), CopyPlan.Target(java.time.LocalDate.parse(today()), MealSlot.DINNER)) }
        runBlocking { food.softDeleteMany(listOf(id)) }
        val delete = runBlocking { t.db.changeJournalDao().all() }.last { it.kind == Kind.DELETE }.groupId
        runBlocking { changes.revert(delete) } // undo
        runBlocking { withContext(ChangeSource(Source.WIDGET)) { water.add(330) } } // the widget: not his app save
        runBlocking { water.add(250) }
        until("water → LOGGED") { got.size == 2 }
        runBlocking { weights.logToday(84.2) }
        until("weigh-in → LOGGED") { got.size == 3 }
        runBlocking { movement.logWorkout(WorkoutType.WALK, 30, null, null) }
        until("workout → LOGGED") { got.size == 4 }
        runBlocking { days.setComplete(today(), true) }
        until("close day → CLOSED") { got.size == 5 }
        Thread.sleep(SETTLE_MS)
        assertThat(got).containsExactly(
            SaveMoments.LOGGED,
            SaveMoments.LOGGED,
            SaveMoments.LOGGED,
            SaveMoments.LOGGED,
            SaveMoments.CLOSED,
        ).inOrder()
    }

    @Test
    fun `F80_G2 a bar restored after process death plays no moment - the journal at start is the baseline`() {
        log()
        runBlocking { water.add(250) }
        runBlocking { days.setComplete(today(), true) }
        val got = Collections.synchronizedList(mutableListOf<SaveMomentEffects>())
        collect(vm(), got)
        Thread.sleep(SETTLE_MS)
        assertThat(got).isEmpty()
    }

    @Test
    fun `F80_G2 the save moment writes nothing - reading it leaves every table as it was`() {
        log()

        fun rows() = runBlocking {
            listOf(
                t.db.changeJournalDao().all().size,
                t.db.foodEntryDao().all().size,
                t.db.waterEntryDao().all().size,
            )
        }
        val before = rows()
        val got = Collections.synchronizedList(mutableListOf<SaveMomentEffects>())
        collect(vm(), got)
        collect(vm(), got) // a second reader (a rotation's new collector) too
        Thread.sleep(SETTLE_MS)
        assertThat(rows()).isEqualTo(before)
        assertThat(got).isEmpty()
    }

    private companion object {
        const val WAIT_MS = 5_000L
        const val POLL_MS = 20L
        const val SETTLE_MS = 400L
    }
}
