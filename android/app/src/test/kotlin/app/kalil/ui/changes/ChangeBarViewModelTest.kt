package app.kalil.ui.changes

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.CopyPlan
import app.kalil.core.journal.Area
import app.kalil.core.journal.BarAction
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 011 T605 (FR-H42, H46, ux §6.3, A-3, A-12, A-17): the change bar's state machine over a real in-memory journal — it
 * shows after each kind in each area, Undo → the effect verb → the change again, "changed since" blocks, ✕ hides,
 * a background change never replaces it, medication groups hide with the module, no timeout, and a new view model
 * over the same database (process death) shows the same bar.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ChangeBarViewModelTest {
    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val journal = ChangeJournalRepository(t.db, changes)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)
    private val water = WaterRepository(t.db.waterEntryDao(), t.dayClock, stamps, changes)
    private val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock, stamps, changes)
    private val movement = MovementRepository(t.db, t.dayClock, stamps, changes)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock, stamps, changes)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    /** QA-23: every view model this test builds, stopped before the database closes (TestDbCloseTest). */
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    @After fun close() {
        app.kalil.ui.today.stopViewModels(made) // BUG-156: before Main is reset
        Dispatchers.resetMain()
        t.close()
    }

    /** A scripted tap sequence: no double-tap window (R11's own tests keep it). */
    private fun vm(tapWindowMs: Long = 0) =
        ChangeBarViewModel(journal, t.dayClock).also { made += it }.also { it.tapWindowMs = tapWindowMs }

    /** The bar once [check] holds (Room's flows emit off the test thread); fails after 5 s with the last state. */
    private fun ChangeBarViewModel.until(check: (BarUi?) -> Boolean): BarUi? {
        val end = System.currentTimeMillis() + WAIT_MS
        while (!check(state.value) && System.currentTimeMillis() < end) Thread.sleep(POLL_MS)
        com.google.common.truth.Truth.assertWithMessage("${state.value}").that(check(state.value)).isTrue()
        return state.value
    }

    private fun ChangeBarViewModel.shown(
        check: (BarUi) -> Boolean = {
            true
        },
    ): BarUi = until { it != null && check(it) }!!

    private fun today() = runBlocking { t.dayClock.today() }

    private fun log(name: String = "Yogurt", kcal: Double = 150.0) = runBlocking {
        food.log(
            LogRequest(
                FoodSource.MANUAL,
                listOf(NewItem(name, 100.0, kcal, 5.0, 5.0, 5.0, ItemOrigin.MANUAL)),
                MealSlot.SNACK,
            ),
        ).entryId
    }

    @Test
    fun `F61_I2 T605 the bar shows after each kind in each area`() {
        val vm = vm()
        assertThat(vm.state.value).isNull()
        val id = log()
        vm.shown { it.group.area == Area.FOOD && it.group.kind == Kind.ADD }
        runBlocking { food.move(listOf(id), CopyPlan.Target(java.time.LocalDate.parse(today()), MealSlot.DINNER)) }
        vm.shown { it.group.kind == Kind.MOVE }
        val other = log("Toast")
        runBlocking { food.softDeleteMany(listOf(other)) }
        vm.shown { it.group.kind == Kind.DELETE }
        runBlocking { water.add(250) }
        vm.shown { it.group.area == Area.WATER }
        runBlocking { weights.logToday(84.2) }
        vm.shown { it.group.area == Area.WEIGHT }
        runBlocking { movement.logWorkout(WorkoutType.WALK, 30, null, null) }
        vm.shown { it.group.area == Area.MOVEMENT }
        runBlocking { days.setComplete(today(), true) }
        assertThat(vm.shown { it.group.area == Area.DAY }.summary).isNotNull()
    }

    @Test
    fun `T605 Undo, then the effect verb, then Undo again - each is the bar's own action`() {
        val vm = vm()
        val id = log()
        runBlocking { food.softDeleteMany(listOf(id)) }
        val deleted = vm.shown { it.group.kind == Kind.DELETE }
        assertThat(deleted.action).isEqualTo(BarAction.Undo)
        vm.act()
        val undone = vm.shown { it.group.revertsGroupId == deleted.group.groupId }
        assertThat(runBlocking { food.get(id) }!!.entry.deletedAt).isNull() // back
        assertThat(undone.action).isEqualTo(BarAction.Redo(Kind.DELETE)) // „מחק שוב“
        vm.act()
        val again = vm.shown { it.group.revertsGroupId == undone.group.groupId }
        assertThat(runBlocking { food.get(id) }!!.entry.deletedAt).isNotNull() // deleted again
        assertThat(again.action).isEqualTo(BarAction.Undo) // the delete is in effect again: „בטל“
        assertThat(again.count).isEqualTo(2) // the add and the delete; undos never raise it
    }

    @Test
    fun `F61_B2 R11 a double tap on the bar undoes once - never an undo then a redo, never a false changed-since`() {
        val vm = vm(tapWindowMs = 500)
        runBlocking { water.add(250) }
        val add = vm.shown()
        vm.act()
        vm.act() // the same tap twice: while the revert runs
        val undone = vm.shown { it.group.revertsGroupId == add.group.groupId }
        vm.act() // …and right after the bar changed to the effect verb
        Thread.sleep(WAIT_MS / 10)
        val reverts = runBlocking { t.db.changeJournalDao().all() }.filter { it.kind == Kind.REVERT }
        assertThat(reverts.map { it.groupId }.distinct()).containsExactly(undone.group.groupId)
        assertThat(vm.state.value!!.changedSince).isNull()
        Thread.sleep(600) // a person's next tap: the redo
        vm.act()
        vm.shown { it.group.revertsGroupId == undone.group.groupId }
    }

    @Test
    fun `F61_B1 T605 a row edited after the change - the bar says so and writes nothing`() {
        val vm = vm()
        val w = runBlocking { water.add(250) }
        val add = vm.shown()
        runBlocking { withContext(ChangeSource(Source.WIDGET)) { water.softDelete(w) } } // a change since, elsewhere
        val before = runBlocking { t.db.changeJournalDao().count() }
        assertThat(before).isEqualTo(2)
        assertThat(vm.shown().group.groupId).isEqualTo(add.group.groupId) // a widget change never replaces it (A-12)
        vm.act()
        assertThat(vm.shown { it.changedSince != null }.changedSince).isNotEmpty()
        assertThat(runBlocking { t.db.changeJournalDao().count() }).isEqualTo(before)
    }

    @Test
    fun `T605 close hides it for good, a new change shows again`() {
        val vm = vm()
        log()
        vm.shown()
        vm.dismiss()
        vm.until { it == null }
        vm().until { it == null } // the dismissal is stored, not remembered
        log("Toast")
        vm.shown()
    }

    @Test
    fun `F61_I1 T605 no timeout - a minute later, and after process death, the same bar`() {
        val vm = vm()
        log()
        val shown = vm.shown()
        t.advance(60_000)
        Thread.sleep(WAIT_MS / 5)
        assertThat(vm.state.value).isEqualTo(shown)
        assertThat(vm().shown()).isEqualTo(shown) // a new view model over the same database (A-17)
    }

    @Test
    fun `T605 a new logical day hides it`() {
        val vm = vm()
        log()
        vm.shown()
        t.advance(24 * 3_600_000L)
        vm.refreshDay()
        vm.until { it == null }
    }

    @Test
    fun `F64_E1 T605 D-80 a medication change hides while the module is off`() {
        val vm = vm()
        log()
        vm.shown()
        runBlocking {
            changes.change(app.kalil.data.journal.ChangeHint(area = Area.MED)) {
                t.db.medTaskDao().upsert(
                    app.kalil.data.entity.MedTaskEntity(
                        id = "t1",
                        kind = app.kalil.core.med.MedTaskKind.BLOOD_TEST,
                        title = "Lab",
                        dueDay = today(),
                        createdAt = 1,
                        updatedAt = 1,
                    ),
                )
            }
        }
        vm.until { it == null } // module off: no medication group, and no older one resurfaces
    }
}

private const val WAIT_MS = 5_000L
private const val POLL_MS = 20L
