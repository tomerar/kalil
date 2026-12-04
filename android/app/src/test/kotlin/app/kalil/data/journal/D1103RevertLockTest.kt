package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.core.journal.JournalTables
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.EstimateRequest
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WriteClock
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 011 drift D11-03 (owner 2026-12-04, D-94): an undo, a redo („הוסף שוב“) or a restore from „נמחקו לאחרונה“ that
 * would put food into a day that stays closed asks „היום סגור. לפתוח ולהוסיף?“ like any food entering a closed day;
 * the undo of the close itself always passes. After „פתח והוסף“ the revert runs once.
 */
@RunWith(AndroidJUnit4::class)
class D1103RevertLockTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val asks = DayLockAsks()
    private val changes = ChangeWriter(t.db, t.dayClock, stamps, asks)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock, stamps, changes)

    @After fun close() = t.close()

    private val today = "2026-11-07"
    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    private suspend fun logRice() =
        food.log(LogRequest(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH, day = today)).entryId

    private suspend fun live() = t.db.foodEntryDao().all().filter { it.logicalDay == today && it.deletedAt == null }

    private suspend fun lastGroup() = t.db.changeJournalDao().all().last().groupId

    private suspend fun revertCount() = t.db.changeJournalDao().all().filter {
        it.revertsGroupId != null
    }.map { it.groupId }.toSet().size

    private fun blocked(block: suspend () -> Unit): DayClosedException =
        assertThrows(DayClosedException::class.java) { kotlinx.coroutines.runBlocking { block() } }

    @Test
    fun `undo of a delete made before the day was closed asks, writes nothing, and runs once after open-and-add`() =
        runTest {
            val id = logRice()
            food.softDelete(id)
            val delete = lastGroup()
            days.setState(today, DayStateKind.COMPLETE)
            val reverts = revertCount()
            assertThat(blocked { changes.revert(delete) }.day).isEqualTo(today)
            assertThat(live()).isEmpty()
            assertThat(revertCount()).isEqualTo(reverts) // nothing journaled
            val ask = asks.take()!!
            assertThat(ask.day).isEqualTo(today)
            days.reopen(ask.day)
            ask.then()
            assertThat(live().map { it.id }).containsExactly(id)
            assertThat(revertCount()).isEqualTo(reverts + 1) // the revert ran exactly once
            assertThat(asks.ask.value).isNull()
        }

    @Test
    fun `undo of the close passes, also a close that logged estimated food in the same group`() = runTest {
        logRice()
        days.setState(today, DayStateKind.COMPLETE)
        assertThat(changes.revert(lastGroup())).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(days.get(today)?.state).isNull()
        // The close-day flow: estimates and the close in one group.
        changes.change {
            food.logEstimate(EstimateRequest(name = "Dinner", kcal = 500.0, slot = MealSlot.DINNER, day = today))
            days.setState(today, DayStateKind.COMPLETE)
        }
        val close = lastGroup()
        assertThat(live()).hasSize(2)
        assertThat(changes.revert(close)).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(live()).hasSize(1) // the estimate is gone, the day is open
        assertThat(days.get(today)?.state).isNull()
        assertThat(asks.ask.value).isNull()
        // Its redo („סגור שוב“) closes the day again with its estimate: open when it began, never asked.
        assertThat(changes.revert(lastGroup())).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(days.get(today)!!.state).isEqualTo(DayStateKind.COMPLETE)
        assertThat(live()).hasSize(2)
    }

    @Test
    fun `a redo of an add on a day closed since asks`() = runTest {
        logRice()
        val add = lastGroup()
        assertThat(changes.revert(add)).isInstanceOf(RevertResult.Reverted::class.java) // undo while open
        val undo = lastGroup()
        days.setState(today, DayStateKind.COMPLETE)
        blocked { changes.revert(undo) } // „הוסף שוב“
        assertThat(live()).isEmpty()
        val ask = asks.take()!!
        days.reopen(ask.day)
        ask.then()
        assertThat(live()).hasSize(1)
    }

    @Test
    fun `undo of an add on a day closed since asks too - the day stays closed`() = runTest {
        logRice()
        val add = lastGroup()
        days.setState(today, DayStateKind.PARTIAL)
        blocked { changes.revert(add) }
        assertThat(live()).hasSize(1)
        assertThat(asks.ask.value?.day).isEqualTo(today)
    }

    @Test
    fun `a restore from Recently deleted into a closed day asks`() = runTest {
        val id = logRice()
        food.softDelete(id)
        days.setState(today, DayStateKind.FASTED)
        blocked { food.revertWrites(JournalTables.FOOD_ENTRY, listOf(id), soleRow = true) }
        assertThat(live()).isEmpty()
        val ask = asks.take()!!
        days.reopen(ask.day)
        ask.then()
        assertThat(live().map { it.id }).containsExactly(id)
    }
}
