package app.kalil.data

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.DefaultSchedule
import app.kalil.core.model.AiStatus
import app.kalil.core.model.CheckInReason
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.repo.EntryWithItems
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.food.UndoEvents
import app.kalil.habits.HabitsRepository
import app.kalil.ui.add.ReviewNotice
import app.kalil.ui.add.ReviewPhase
import app.kalil.ui.add.ReviewProposalViewModel
import app.kalil.ui.today.CheckInQueue
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Collections

/** T441: form correctness — Review version check, off-schedule recompute, check-in queue, one-query day (B14). */
@RunWith(AndroidJUnit4::class)
class FoodFormCorrectnessTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val food = FoodRepository(t.db, t.dayClock)
    private val habits = HabitsRepository(t.db, t.dayClock)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(10_000) { block() } }

    private suspend fun windows() {
        val now = t.clock.millis()
        t.db.mealWindowDao().upsertAll(
            DefaultSchedule.mealWindows.map {
                MealWindowEntity(it.slot.name, now, now, null, it.slot.name, it.slot, it.startMin, it.endMin)
            },
        )
    }

    private fun review(id: String) =
        ReviewProposalViewModel(SavedStateHandle(mapOf("entryId" to id)), food, UndoEvents())

    @Test
    fun `SM-F-14 Review Confirm checks the version - a meal changed meanwhile is reloaded, nothing written`() =
        runTest {
            val id = food.log(FoodSource.PHOTO, listOf(rice), aiStatus = AiStatus.PROPOSED)
            val vm = review(id)
            real { vm.state.first { it.phase == ReviewPhase.PROPOSED && it.items.isNotEmpty() } }
            val e = food.get(id)!!
            food.save(e.entry, e.items.map { it.copy(kcal = 999.0) }) // a correction lands meanwhile
            vm.confirm("Oil")
            val st = real { vm.state.first { it.notice != null } }
            assertThat(st.notice).isEqualTo(ReviewNotice.CHANGED)
            assertThat(st.saving).isFalse()
            assertThat(st.done).isFalse()
            assertThat(st.items.single().item.kcal).isEqualTo(999.0) // the latest is shown
            assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.PROPOSED) // nothing confirmed
            vm.confirm("Oil") // he checked it: now it goes through
            real { vm.state.first { it.done } }
            assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        }

    @Test
    fun `SM-F-14 Review Confirm of a meal deleted meanwhile is not stuck in saving - fixed in ca132a7`() = runTest {
        val id = food.log(FoodSource.PHOTO, listOf(rice), aiStatus = AiStatus.PROPOSED)
        val vm = review(id)
        real { vm.state.first { it.phase == ReviewPhase.PROPOSED && it.items.isNotEmpty() } }
        food.softDelete(id)
        vm.confirm("Oil")
        val st = real { vm.state.first { it.notice != null } }
        assertThat(st.notice).isEqualTo(ReviewNotice.GONE)
        assertThat(st.saving).isFalse()
        assertThat(food.get(id)!!.entry.deletedAt).isNotNull()
    }

    @Test
    fun `SM-F-13 a new time or slot recomputes off-schedule`() = runTest {
        windows()
        t.advance(3 * 3_600_000L) // 16:00, between lunch and dinner
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        assertThat(food.get(id)!!.entry.offSchedule).isTrue()
        val e = food.get(id)!!
        val lunchTime = e.entry.loggedAt - 3 * 3_600_000L // he actually ate at 13:00
        food.saveIfUnchanged(id, e.version()) {
            it.entry.copy(loggedAt = lunchTime, mealSlot = MealSlot.LUNCH) to
                it.items
        }
        assertThat(food.get(id)!!.entry.offSchedule).isFalse()
    }

    @Test
    fun `SM-F-13 check-ins queue - two off-schedule meals are both asked, an undone one is skipped`() = runTest {
        windows()
        t.advance(3 * 3_600_000L) // 16:00
        val a = food.log(FoodSource.MANUAL, listOf(rice))
        val b = food.log(FoodSource.MANUAL, listOf(rice.copy(name = "Bread")))
        val c = food.log(FoodSource.MANUAL, listOf(rice.copy(name = "Cake")))
        val queue = CheckInQueue(habits::needsCheckIn)
        queue.offer(a)
        queue.offer(b) // was: overwrote a
        queue.offer(c)
        assertThat(queue.head.value).isEqualTo(a)
        food.softDelete(b) // Undo of b while a is asked
        assertThat(queue.answer()).isEqualTo(a)
        habits.checkIn(a, CheckInReason.HUNGRY)
        assertThat(queue.head.value).isEqualTo(c) // b was undone → skipped
        food.softDelete(c) // undone while shown: the answer is not written
        assertThat(queue.answer()).isNull()
        assertThat(t.db.checkInDao().all().map { it.entryId }).containsExactly(a)
        assertThat(queue.head.value).isNull()
    }

    @Test
    fun `SM-F-19 Today never sees a meal without its items - one query (B14)`() = runTest {
        val day = t.dayClock.today()
        val seen = Collections.synchronizedList(mutableListOf<List<EntryWithItems>>())
        val job = launch(Dispatchers.Default) { food.observeDay(day).collect { seen += it } }
        real {
            repeat(20) { food.log(FoodSource.MANUAL, listOf(rice, rice.copy(name = "Egg"))) }
            food.observeDay(day).first { it.size == 20 }
            kotlinx.coroutines.delay(500)
        }
        job.cancel()
        assertThat(seen.flatten().filter { it.items.isEmpty() }).isEmpty()
    }

    @Test
    fun `B14 a deleted item is hidden`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice, rice.copy(name = "Egg")))
        val e = food.get(id)!!
        food.save(e.entry, e.items.filter { it.name == "Rice" }) // the egg becomes a tombstone
        val day = food.observeDay(e.entry.logicalDay).take(1).toList().single()
        assertThat(day.single().items.map { it.name }).containsExactly("Rice")
        assertThat(food.observe(id).first()!!.items.map { it.name }).containsExactly("Rice")
    }
}
