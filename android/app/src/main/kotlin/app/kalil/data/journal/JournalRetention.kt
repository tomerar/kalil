package app.kalil.data.journal

import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * 011 T607 (FR-H45, data-model §6, A-18): the journal keeps 30 days — the Recently-deleted window (DR-04). Groups
 * whose `at` is older go; the tombstones themselves stay forever (D-40). Idempotent; runs on [io].
 */
class JournalRetention(
    private val db: KalilDatabase,
    private val clock: DayClock,
    private val io: CoroutineDispatcher,
) {
    @Inject
    constructor(db: KalilDatabase, clock: DayClock) : this(db, clock, Dispatchers.IO)

    /** Deletes the rows of groups older than [KEEP_MS]; returns how many rows went. */
    suspend fun prune(): Int = withContext(io) { db.changeJournalDao().prune(clock.nowMillis() - KEEP_MS) }

    companion object {
        const val KEEP_DAYS = 30
        const val KEEP_MS = KEEP_DAYS * 24 * 3_600_000L
    }
}
