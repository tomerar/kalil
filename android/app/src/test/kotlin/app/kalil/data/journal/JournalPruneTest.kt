package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Area
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Role
import app.kalil.core.journal.Source
import app.kalil.data.TestDb
import app.kalil.data.entity.ChangeJournalEntity
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

/**
 * 011 T607 (FR-H45, data-model §6, A-18): the journal keeps 30 days — the daily worker prunes groups older than that
 * by `at`, keeps younger ones, is idempotent, and runs off the main thread.
 */
@RunWith(AndroidJUnit4::class)
class JournalPruneTest {
    private val t = TestDb()

    @After fun close() = t.close()

    private val dispatched = AtomicInteger()

    /** Counts the hops: the prune must leave the caller's thread (the worker may be called from anywhere). */
    private val io = object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatched.incrementAndGet()
            Dispatchers.IO.dispatch(context, block)
        }
    }

    private fun retention() = JournalRetention(t.db, t.dayClock, io)

    private fun group(id: String, daysAgo: Int, rows: Int = 2) = (1..rows).map { n ->
        ChangeJournalEntity(
            id = "$id-$n",
            groupId = id,
            at = t.dayClock.nowMillis() - daysAgo * DAY_MS,
            madeDay = "2026-10-01",
            logicalDay = "2026-10-01",
            area = Area.FOOD,
            kind = Kind.ADD,
            source = Source.APP,
            tableName = "food_entry",
            rowId = "row-$id-$n",
            role = Role.ROW,
            beforeJson = null,
            afterJson = "{}",
            afterUpdatedAt = 1L,
            summaryJson = "{}",
        )
    }

    @Test
    fun `F62_E2 T607 31-day-old groups go, 29-day-old ones stay, and a second run changes nothing`() = runBlocking {
        val dao = t.db.changeJournalDao()
        dao.insertAll(group("old", daysAgo = 31) + group("young", daysAgo = 29) + group("today", daysAgo = 0))

        val removed = retention().prune()

        assertThat(removed).isEqualTo(2)
        assertThat(dao.all().map { it.groupId }.toSet()).containsExactly("young", "today")
        assertThat(retention().prune()).isEqualTo(0)
        assertThat(dao.count()).isEqualTo(4)
    }

    @Test
    fun `F62_E3 T607 the cut-off follows the clock - a day later the 29-day group is 30 days and a bit, and goes`() =
        runBlocking {
            val dao = t.db.changeJournalDao()
            dao.insertAll(group("young", daysAgo = 29, rows = 1))
            t.advance(DAY_MS + 1)
            assertThat(retention().prune()).isEqualTo(1)
            assertThat(dao.count()).isEqualTo(0)
        }

    @Test
    fun `T607 the prune runs off the caller's thread`() = runBlocking {
        retention().prune()
        assertThat(dispatched.get()).isAtLeast(1)
    }

    @Test
    fun `T607 the daily worker prunes the journal`() {
        val worker = File("src/main/kotlin/app/kalil/health/DailyChecksWorker.kt").readText()
        assertThat(worker).contains("retention.prune()")
    }

    private companion object {
        const val DAY_MS = 24 * 3_600_000L
    }
}
