package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.data.TestDb
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.WriteClock
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F1-33 (H1-6): undoing the close of a day that had no `day_status` row puts the row back to "no state" — and
 * `markedComplete` stays an INTEGER 0, never the TEXT 'false' (the field-wise default is a JSON boolean; SQL
 * `markedComplete = 0` would not match it).
 */
@RunWith(AndroidJUnit4::class)
class F133DayStatusRevertTypeTest {
    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock, stamps, changes)

    @After fun close() = t.close()

    @Test
    fun `F1-33 undo of a created day_status keeps markedComplete an integer 0`() = runTest {
        days.setState("2026-11-07", DayStateKind.COMPLETE)
        val group = t.db.changeJournalDao().all().last().groupId

        assertThat(changes.revert(group)).isInstanceOf(RevertResult.Reverted::class.java)

        val sql = t.db.openHelper.writableDatabase
        sql.query("SELECT typeof(markedComplete), markedComplete FROM day_status WHERE logicalDay = '2026-11-07'")
            .use { c ->
                assertThat(c.moveToFirst()).isTrue()
                assertThat(c.getString(0)).isEqualTo("integer")
                assertThat(c.getLong(1)).isEqualTo(0L)
            }
        assertThat(days.get("2026-11-07")!!.state).isNull()
    }
}
