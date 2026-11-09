package app.kalil.data.repo

import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import app.kalil.data.KalilDatabase
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/** The newest `updatedAt` already stored, across every table (read once per process, B1). */
fun interface HighWaterMark {
    suspend fun read(): Long
}

/**
 * B1 (004 Goldfish builder review): the one stamper for every repository `updatedAt`.
 *
 * A stamp is `max(now, hwm + 1, row.updatedAt + 1)`: strictly newer than anything written before in this process,
 * than anything already in the database, and than the row it replaces. So a write is never "older" than the data it
 * changes, even when the phone's clock jumps back (the push cursor `updatedAt > lastPushed` and last-write-wins merge
 * stay correct). The high-water mark is read from the database at the first stamp and kept in memory; [reload] reads
 * it again after a restore or adopt (T436). No schema column, no counter file: the stamp lives in the written row.
 *
 * Lock-free (B5: no Mutex may be taken inside a Room transaction).
 */
@Singleton
class WriteClock(
    private val clock: DayClock,
    private val source: HighWaterMark,
) {
    @Inject
    constructor(clock: DayClock, db: KalilDatabase) : this(clock, databaseHighWater(db))

    private val hwm = AtomicLong(Long.MIN_VALUE)

    @Volatile private var loaded = false

    /** [forDatabase]: the high-water mark is read at every stamp (an instance built by hand may live long). */
    @Volatile private var alwaysRead = false

    /** A stamp newer than now, every earlier stamp, and each of [previous] (the rows this write replaces). */
    suspend fun stamp(vararg previous: Long): Long = stampAfter(previous.maxOrNull() ?: Long.MIN_VALUE)

    /** As [stamp], for a batch: one stamp newer than every row in [previous]. */
    suspend fun stampAll(previous: Iterable<Long>): Long = stampAfter(previous.maxOrNull() ?: Long.MIN_VALUE)

    /** The newest stamp handed out (or found in the database); Long.MIN_VALUE before the first write. */
    val highWaterMark: Long get() = hwm.get()

    /** Reads the database's high-water mark again (after a restore/adopt replaced the data, T436). */
    suspend fun reload() {
        hwm.set(source.read())
        loaded = true
    }

    private suspend fun stampAfter(previous: Long): Long {
        if (!loaded || alwaysRead) {
            val stored = source.read()
            hwm.accumulateAndGet(stored, ::maxOf)
            loaded = true
        }
        val now = clock.nowMillis()
        return hwm.updateAndGet { maxOf(now, it.plusOne(), previous.plusOne()) }
    }

    private fun Long.plusOne(): Long = if (this == Long.MIN_VALUE) this else this + 1

    companion object {
        /**
         * A stamper without the database high-water mark (a repository built by hand, e.g. in a test, with no
         * database at hand); still `max(now, last + 1, row.updatedAt + 1)`. The app always injects the anchored one.
         */
        fun unanchored(clock: DayClock) = WriteClock(clock) { Long.MIN_VALUE }

        /**
         * The default of a repository that can be built by hand around [db] (F28 G2, BUG-023): it reads the
         * database's high-water mark at every stamp, so it is never behind the writes of the app's own WriteClock or of
         * another instance. Hilt always injects the one singleton instead.
         */
        fun forDatabase(clock: DayClock, db: KalilDatabase) =
            WriteClock(clock, databaseHighWater(db)).apply { alwaysRead = true }

        /** Every table with an `updatedAt` column (found from the schema, so a new table is never missed). */
        fun databaseHighWater(db: KalilDatabase) = HighWaterMark { db.withTransaction { maxUpdatedAt(db) } }

        // Inside a running transaction this reuses its connection (no deadlock); otherwise it opens one off main.
        private fun maxUpdatedAt(db: KalilDatabase): Long {
            val tables = mutableListOf<String>()
            db.query(
                SimpleSQLiteQuery(
                    "SELECT name FROM sqlite_master WHERE type = 'table' AND sql LIKE '%`updatedAt`%'",
                ),
            ).use { c -> while (c.moveToNext()) tables += c.getString(0) }
            if (tables.isEmpty()) return Long.MIN_VALUE
            val sql = tables.joinToString(" UNION ALL ") { "SELECT MAX(updatedAt) AS m FROM `$it`" }
            return db.query(SimpleSQLiteQuery("SELECT MAX(m) FROM ($sql)")).use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else Long.MIN_VALUE
            }
        }
    }
}
