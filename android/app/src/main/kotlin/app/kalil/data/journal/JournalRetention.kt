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

    /**
     * Deletes the rows of groups older than [KEEP_MS]; returns how many rows went. F1-38 (H5-5): a clock more than
     * [WAIT_MS] past the newest change (set far ahead, or a long break) prunes nothing — the whole journal would go on
     * the clock's word alone; the next change gives the window its reference again. Nothing is lost by waiting.
     */
    suspend fun prune(): Int = withContext(io) {
        val dao = db.changeJournalDao()
        val now = clock.nowMillis()
        val newest = dao.newestAt() ?: return@withContext 0
        if (now - newest > WAIT_MS) 0 else dao.prune(now - KEEP_MS)
    }

    companion object {
        const val KEEP_DAYS = 30
        const val KEEP_MS = KEEP_DAYS * 24 * 3_600_000L

        /** F1-38: twice the window — further than that past the newest change, the clock is not trusted to prune. */
        const val WAIT_MS = 2 * KEEP_MS
    }
}
