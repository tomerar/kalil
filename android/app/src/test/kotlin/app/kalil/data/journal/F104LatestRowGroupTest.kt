package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Role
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
 * F1-04 (H1-1): "the group that wrote a row" (a notification's Undo, „נמחקו לאחרונה“'s restore) is the newest group
 * in which that row itself changed (role ROW) — never a later group that only TOUCHed it, such as adding an item to
 * the meal (its stamp moved). Reverting that one removed the other item and said "restored" with the meal still gone.
 */
@RunWith(AndroidJUnit4::class)
class F104LatestRowGroupTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)

    @After fun close() = t.close()

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    @Test
    fun `F1-04 the row's group is the one where it changed - a later item added to the meal is not reverted`() =
        runTest {
            val request = LogRequest(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH)
            val logged = (food.log(request) as LogOutcome.Logged).undo
            val e = food.get(logged.entryId)!!
            val salad = e.items.single().copy(id = "i2", name = "Salad", kcal = 80.0)
            assertThat(food.saveIfUnchanged(e.entry.id, e.version()) { cur -> cur.entry to cur.items + salad }).isTrue()
            val add = t.db.changeJournalDao().all().last().groupId
            val touch = t.db.changeJournalDao().group(add).single { it.tableName == JournalTables.FOOD_ENTRY }
            assertThat(touch.role).isEqualTo(Role.TOUCH) // the meal itself only had its stamp moved

            assertThat(t.db.changeJournalDao().latestGroupOf(JournalTables.FOOD_ENTRY, e.entry.id))
                .isEqualTo(logged.groupId)
            changes.revertWrites(JournalTables.FOOD_ENTRY, listOf(e.entry.id), soleRow = true)
            val reverts = t.db.changeJournalDao().all().filter { it.kind == Kind.REVERT }.map { it.revertsGroupId }
            assertThat(reverts).doesNotContain(add)
            assertThat(t.db.foodItemDao().allForEntry(e.entry.id).single { it.id == "i2" }.deletedAt).isNull()
        }
}
