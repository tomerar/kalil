package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Kind
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.WriteClock
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F1-34 (H1-8): an undo that would write nothing (skip lunch, then „unskip“ it by hand, then undo the skip — the set
 * arithmetic of A-2 leaves the day as it is) is not „Reverted“: no phantom group, no stamp, the change is reported as
 * changed since (FR-H41: the rows no longer match `after`).
 */
@RunWith(AndroidJUnit4::class)
class F134NoOpUndoTest {
    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock, stamps, changes)

    @After fun close() = t.close()

    @Test
    fun `F1-34 an undo that writes nothing is refused, journals nothing and stamps nothing`() = runTest {
        days.skip("2026-11-07", setOf(MealSlot.LUNCH))
        val skip = t.db.changeJournalDao().all().last().groupId
        days.unskip("2026-11-07", setOf(MealSlot.LUNCH))
        val journal = t.db.changeJournalDao().all()
        val stamp = days.get("2026-11-07")!!.updatedAt

        val result = changes.revert(skip)

        assertThat(result).isInstanceOf(RevertResult.Changed::class.java)
        assertThat(t.db.changeJournalDao().all()).isEqualTo(journal)
        assertThat(t.db.changeJournalDao().all().none { it.kind == Kind.REVERT }).isTrue()
        assertThat(days.get("2026-11-07")!!.updatedAt).isEqualTo(stamp)
        assertThat(days.get("2026-11-07")!!.skippedSlots).isEmpty()
    }
}
