package app.kalil.ui.changes

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.ChangeGroups
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.journal.RevertResult
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WriteClock
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F1-16 (H1-7, ux §13.7): after undo → redo (→ undo) the changes sheet offers one action per chain — the newest link's
 * — and it works. An older link's verb compared a tombstone stamp the later links had rewritten: „נערך אחרי זה“.
 */
@RunWith(AndroidJUnit4::class)
class F116SheetChainActionTest {
    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)
    private val journal = ChangeJournalRepository(t.db, changes)

    @After fun close() = t.close()

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    private suspend fun step(group: String): String {
        t.advance(60_000)
        return (changes.revert(group) as RevertResult.Reverted).groupId
    }

    /** Acts on every row of the chain the sheet offers an action on, oldest first: each one must work. */
    private suspend fun everyOfferedActionWorks(other: String? = null): Int {
        val rows = ChangeGroups.sheet(journal.groups().first().map { it.meta }, t.dayClock.today())
            .filter { it.action != null && it.group.groupId != other }
        rows.sortedBy { it.group.at }.forEach {
            t.advance(60_000)
            assertThat(changes.revert(it.group.groupId)).isInstanceOf(RevertResult.Reverted::class.java)
        }
        return rows.size
    }

    @Test
    fun `F1-16 add, undo, redo, undo - every action the sheet offers works`() = runTest {
        val add = (food.log(LogRequest(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH)) as LogOutcome.Logged)
            .undo.groupId!!
        step(step(step(add)))
        assertThat(everyOfferedActionWorks()).isEqualTo(1)
    }

    @Test
    fun `F1-16 delete, undo, redo - every action the sheet offers works`() = runTest {
        val logged = (food.log(LogRequest(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH)) as LogOutcome.Logged)
            .undo
        val e = logged.entryId
        t.advance(60_000)
        assertThat(food.softDelete(e)).isTrue()
        val delete = t.db.changeJournalDao().all().maxBy { it.at }.groupId
        step(step(delete))
        // the log's own „הסר“ is refused rightly (deleted since, FR-H41): only the delete's chain is checked
        assertThat(everyOfferedActionWorks(other = logged.groupId)).isEqualTo(1)
    }
}
