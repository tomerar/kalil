package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.JournalTables
import app.kalil.data.TestDb
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WriteClock
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F1-38 (H5-5, H1-11): the journal on the wall clock. A clock set far ahead must not let the daily prune wipe the
 * whole journal (data is sacred: the 30-day window is measured against his changes, and a jump is not 30 days); a
 * clock set back must not put a new change behind older ones (the bar, „שינויים“ and a notification's Undo read the
 * newest group by `at`).
 */
@RunWith(AndroidJUnit4::class)
class F138JournalClockTest {
    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val water = WaterRepository(t.db.waterEntryDao(), t.dayClock, stamps, changes)
    private val retention = JournalRetention(t.db, t.dayClock, Dispatchers.Unconfined)

    @After fun close() = t.close()

    @Test
    fun `F1-38 a clock jumped a year ahead does not wipe the journal`() = runBlocking {
        water.add(250)
        t.advance(DAY_MS)
        water.add(300)
        val before = t.db.changeJournalDao().all()

        t.advance(400 * DAY_MS)

        assertThat(retention.prune()).isEqualTo(0)
        assertThat(t.db.changeJournalDao().all()).isEqualTo(before)
    }

    @Test
    fun `F1-38 a change made after the clock went back is still the newest`() = runBlocking {
        val id = water.add(250)
        t.advance(-2 * HOUR_MS)
        water.softDelete(id)
        val delete = t.db.changeJournalDao().all().last { it.rowId == id && it.beforeJson != null }.groupId

        assertThat(t.db.changeJournalDao().groups().first().first().groupId).isEqualTo(delete)
        assertThat(t.db.changeJournalDao().latestGroupOf(JournalTables.WATER_ENTRY, id)).isEqualTo(delete)
    }

    @Test
    fun `BUG-097 R7 after a clock set a year ahead and back, a new change takes the time now`() = runBlocking {
        water.add(250)
        t.advance(400 * DAY_MS) // set far ahead once
        water.add(300)
        t.advance(-400 * DAY_MS) // and back
        val id = water.add(350)
        val at = t.db.changeJournalDao().all().filter { it.rowId == id }.map { it.at }.distinct().single()
        assertThat(at).isEqualTo(t.clock.millis()) // never the far-future change's time
    }

    @Test
    fun `BUG-097 R7 a clock set back a little still puts a new change after the newest`() = runBlocking {
        val first = water.add(250)
        val newest = t.db.changeJournalDao().all().single { it.rowId == first }.at
        t.advance(-2 * HOUR_MS)
        val id = water.add(300)
        assertThat(t.db.changeJournalDao().all().single { it.rowId == id }.at).isGreaterThan(newest)
    }

    @Test
    fun `BUG-100 RR2 after a clock set far ahead and back, a notification's Undo finds the last written group`() =
        runBlocking {
            val dao = t.db.changeJournalDao()
            val id = water.add(250)
            t.advance(400 * DAY_MS) // set far ahead once: this delete is dated a year ahead
            water.softDelete(id)
            t.advance(-400 * DAY_MS) // and back: the restore takes the time now (BUG-097), earlier than the delete
            val before = dao.all().map { it.groupId }.toSet()
            water.restore(id)
            val restore = dao.all().map { it.groupId }.single { it !in before }

            assertThat(dao.latestGroupOf(JournalTables.WATER_ENTRY, id)).isEqualTo(restore)
        }

    private companion object {
        const val HOUR_MS = 3_600_000L
        const val DAY_MS = 24 * HOUR_MS
    }
}
