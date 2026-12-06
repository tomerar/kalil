package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.RowKey
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WriteClock
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F1-05 (H1-2) on the real journal: after an item was added to a meal, undoing the meal add is refused („נערך אחרי
 * זה“ opens the meal) — never the meal and its first item gone with the new item live under it. Once the item add is
 * undone (the bar, newest first), the meal add undoes too.
 */
@RunWith(AndroidJUnit4::class)
class F105UndoAfterItemAddedTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)

    @After fun close() = t.close()

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    @Test
    fun `F1-05 undo of a meal add after an item was added is refused, then allowed once the item add is undone`() =
        runTest {
            val request = LogRequest(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH)
            val logged = (food.log(request) as LogOutcome.Logged).undo
            val e = food.get(logged.entryId)!!
            val salad = e.items.single().copy(id = "i2", name = "Salad", kcal = 80.0)
            assertThat(food.saveIfUnchanged(e.entry.id, e.version()) { cur -> cur.entry to cur.items + salad }).isTrue()
            val add = t.db.changeJournalDao().all().last().groupId

            val r = changes.revert(logged.groupId!!)
            // „נערך אחרי זה“ opens the meal first.
            assertThat((r as RevertResult.Changed).rows.first()).isEqualTo(RowKey(JournalTables.FOOD_ENTRY, e.entry.id))
            val now = food.get(e.entry.id)!!
            assertThat(now.entry.deletedAt).isNull()
            assertThat(now.items.map { it.id }).containsExactly(e.items.single().id, "i2")

            assertThat(changes.revert(add)).isInstanceOf(RevertResult.Reverted::class.java) // the newest first
            assertThat(changes.revert(logged.groupId!!)).isInstanceOf(RevertResult.Reverted::class.java)
            assertThat(food.get(e.entry.id)!!.entry.deletedAt).isNotNull()
        }
}
