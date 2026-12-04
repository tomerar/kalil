package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.core.food.CopyPlan
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.repo.WriteClock
import app.kalil.movement.MovementRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * 011 T612a (D-94, owner 2026-12-04): a closed day — complete, partial or fasted — locks food, enforced once in the
 * write path ([ChangeWriter]). Nothing is written and nothing is lost: the write waits as an ask; „פתח מחדש“ is its
 * own revertible change; water, weight and movement stay open; Undo of the close and of the reopen still work, and an
 * Undo of food on a day that stays closed asks (D11-03).
 */
@RunWith(AndroidJUnit4::class)
class T612aDayLockTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val asks = DayLockAsks()
    private val changes = ChangeWriter(t.db, t.dayClock, stamps, asks)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)
    private val water = WaterRepository(t.db.waterEntryDao(), t.dayClock, stamps, changes)
    private val weight = WeightRepository(t.db.weightEntryDao(), t.dayClock, stamps, changes)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock, stamps, changes)
    private val movement = MovementRepository(t.db, t.dayClock, stamps, changes)

    @After fun close() = t.close()

    private val today = "2026-11-07"
    private val yesterday = "2026-11-06"
    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    private suspend fun logRice(day: String = today) =
        food.log(LogRequest(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH, day = day))

    private suspend fun live(day: String = today) = t.db.foodEntryDao().all().filter {
        it.logicalDay == day && it.deletedAt == null
    }

    private suspend fun groups() = t.db.changeJournalDao().all().map { it.groupId }.toSet()

    private fun blocked(block: suspend () -> Unit): DayClosedException =
        assertThrows(DayClosedException::class.java) { kotlinx.coroutines.runBlocking { block() } }

    @Test
    fun `every closed state locks a new log - nothing written, nothing journaled, the write waits as an ask`() =
        runTest {
            for (state in DayStateKind.entries) {
                days.setState(today, state)
                val before = groups()
                assertThat(blocked { logRice() }.day).isEqualTo(today)
                assertThat(live()).isEmpty()
                assertThat(groups()).isEqualTo(before)
                assertThat(asks.ask.value?.day).isEqualTo(today)
                asks.cancel()
            }
        }

    @Test
    fun `R13 two writes meet a closed day - both wait, each is asked and saved in turn, none is lost`() = runTest {
        days.setState(today, DayStateKind.COMPLETE)
        blocked { logRice() }
        blocked { food.log(LogRequest(FoodSource.MANUAL, listOf(rice.copy(name = "Toast")), slot = MealSlot.SNACK)) }
        val first = asks.take()!!
        days.reopen(first.day)
        first.then()
        assertThat(live().map { it.mealSlot }).containsExactly(MealSlot.LUNCH)
        val second = asks.take()!! // the second ask is still there
        second.then() // the day is open now
        assertThat(live().map { it.mealSlot }).containsExactly(MealSlot.LUNCH, MealSlot.SNACK)
        assertThat(asks.ask.value).isNull()
    }

    @Test
    fun `R13 a screen's own ask takes the writer's place - one ask per write`() = runTest {
        days.setState(today, DayStateKind.COMPLETE)
        val e = blocked { logRice() }
        var screen = 0
        asks.instead(e) { screen++ }
        val only = asks.take()!!
        assertThat(asks.ask.value).isNull()
        only.then()
        assertThat(screen).isEqualTo(1)
        assertThat(live()).isEmpty() // the screen's ask, not the writer's, ran
    }

    @Test
    fun `R13 an in-app ask leaves with the screen that posted it - a write's ask stays`() = runTest {
        days.setState(today, DayStateKind.COMPLETE)
        blocked { logRice() }
        asks.post(DayLockAsks.Ask(today, inApp = true) { })
        asks.dropInApp() // the activity went away (rotation): its navigation can't run any more
        assertThat(asks.take()!!.inApp).isFalse()
        assertThat(asks.ask.value).isNull()
    }

    @Test
    fun `a 1_6 complete mark locks too`() = runTest {
        days.setComplete(today, true)
        blocked { logRice() }
        assertThat(live()).isEmpty()
    }

    @Test
    fun `an open day, a skipped slot and a reopened day take food`() = runTest {
        days.skip(today, setOf(MealSlot.BREAKFAST))
        assertThat(logRice()).isInstanceOf(LogOutcome.Logged::class.java)
        days.setState(today, DayStateKind.COMPLETE)
        days.reopen(today)
        assertThat(logRice()).isInstanceOf(LogOutcome.Logged::class.java)
        assertThat(live()).hasSize(2)
    }

    @Test
    fun `edit, delete, move and copy touching a closed day are refused`() = runTest {
        val id = logRice().entryId
        val other = logRice(yesterday).entryId
        days.setState(today, DayStateKind.PARTIAL)
        val entry = food.get(id)!!
        blocked {
            food.saveIfUnchanged(id, entry.version()) { cur -> cur.entry to cur.items.map { it.copy(kcal = 9.0) } }
        }
        blocked { food.softDelete(id) }
        blocked { food.softDeleteMany(listOf(id)) }
        // Out of the closed day, and into it from an open one.
        blocked { food.move(listOf(id), CopyPlan.Target(LocalDate.parse(yesterday), MealSlot.DINNER)) }
        blocked { food.move(listOf(other), CopyPlan.Target(LocalDate.parse(today), MealSlot.DINNER)) }
        blocked { food.copy(listOf(other), CopyPlan.Target(LocalDate.parse(today), MealSlot.DINNER)) }
        assertThat(live().map { it.id }).containsExactly(id)
        assertThat(food.get(id)!!.items.single().kcal).isEqualTo(260.0)
        assertThat(live(yesterday).map { it.id }).containsExactly(other)
        // Copying out of a closed day into an open one is fine: the closed day doesn't change.
        assertThat(food.copy(listOf(id), CopyPlan.Target(LocalDate.parse(yesterday), MealSlot.DINNER))).isNotNull()
    }

    @Test
    fun `water, weight and movement stay open on a closed day`() = runTest {
        days.setState(today, DayStateKind.COMPLETE)
        water.add(250)
        weight.logToday(84.2)
        movement.logWorkout(app.kalil.core.model.WorkoutType.WALK, 20, null, null)
        assertThat(t.db.waterEntryDao().liveSince(0)).hasSize(1)
        assertThat(asks.ask.value).isNull()
    }

    @Test
    fun `answering the ask reopens the day as its own change, then writes the same item once`() = runTest {
        days.setState(today, DayStateKind.COMPLETE)
        blocked { logRice() }
        val ask = asks.take()!!
        days.reopen(ask.day)
        ask.then()
        assertThat(live()).hasSize(1)
        assertThat(days.get(today)!!.state).isNull()
        // Close again → locked again.
        days.setState(today, DayStateKind.COMPLETE)
        blocked { logRice() }
        assertThat(live()).hasSize(1)
    }

    @Test
    fun `undo of the close and undo of the reopen both work, and an undo of food on a closed day asks`() =
        runTest {
            val logged = (logRice() as LogOutcome.Logged).undo
            days.setState(today, DayStateKind.COMPLETE)
            val close = t.db.changeJournalDao().all().last().groupId
            // D11-03 (owner 2026-12-04): the food's Undo would change a day that stays closed — it asks.
            blocked { food.undo(logged) }
            assertThat(live()).hasSize(1)
            asks.cancel()
            assertThat(changes.revert(close)).isInstanceOf(RevertResult.Reverted::class.java)
            assertThat(days.get(today)?.state).isNull()
            assertThat(food.undo(logged)).isTrue() // open again: the Undo goes through
            assertThat(live()).isEmpty()
            assertThat(logRice()).isInstanceOf(LogOutcome.Logged::class.java)
            days.setState(today, DayStateKind.COMPLETE)
            days.reopen(today)
            val reopen = t.db.changeJournalDao().all().last().groupId
            assertThat(changes.revert(reopen)).isInstanceOf(RevertResult.Reverted::class.java)
            assertThat(days.get(today)!!.state).isEqualTo(DayStateKind.COMPLETE)
            blocked { logRice() }
        }

    @Test
    fun `the close-day flow logs its estimates and closes in one change - the day was open when it began`() = runTest {
        changes.change {
            food.logEstimate(
                app.kalil.data.repo.EstimateRequest(name = "Lunch", kcal = 500.0, slot = MealSlot.LUNCH, day = today),
            )
            days.setState(today, DayStateKind.COMPLETE)
        }
        assertThat(live()).hasSize(1)
        assertThat(days.get(today)!!.state).isEqualTo(DayStateKind.COMPLETE)
    }

    @Test
    fun `owner 2026-12-04 - a drink with calories locks like food, asks, and opening adds it once`() = runTest {
        days.setState(today, DayStateKind.COMPLETE)
        runCatching { food.logDrink(app.kalil.data.repo.DrinkRequest(drink = "juice", ml = 200, name = "Juice")) }
        assertThat(live()).isEmpty()
        assertThat(t.db.waterEntryDao().liveSince(0)).isEmpty()
        val ask = asks.take()!!
        assertThat(ask.day).isEqualTo(today)
        days.reopen(today)
        ask.then()
        assertThat(live()).hasSize(1)
        assertThat(t.db.waterEntryDao().liveSince(0)).hasSize(1)
    }
}
