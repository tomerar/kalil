package app.kalil.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Singleton

/** [DataMutex] wasn't free within its timeout (B20): backup/push → retry later; restore → resumes from its copy. */
class DataMutexTimeout(owner: String) : IllegalStateException("DataMutex busy: $owner")

/**
 * One lock for the whole-data operations: backup export, restore, push snapshot (D-54, G7; SM-D-09).
 * - Only reads/writes of the database (and the device-local store) happen while holding it: never network or
 *   SAF I/O. Read the snapshot → release → upload/write the folder → re-lock for the cursor.
 * - Taken OUTSIDE any Room transaction, never inside one (B5). Not re-entrant: helpers called while it is held
 *   never take it again.
 * - Lock order: DataMutex → (Room transaction) → AlarmCoordinator mutex (after commit only).
 */
@Singleton
class DataMutex(
    /** How long a caller waits for the lock (B20); tests pass a short one. */
    private val timeoutMs: Long,
) {
    @Inject
    constructor() : this(TIMEOUT_MS)

    private val mutex = Mutex()

    val isLocked: Boolean get() = mutex.isLocked

    suspend fun <T> withLock(owner: String, block: suspend () -> T): T = withLock(owner, timeoutMs, block)

    suspend fun <T> withLock(owner: String, timeoutMs: Long, block: suspend () -> T): T {
        var locked = false
        try {
            // Real time (Default dispatcher), whatever the caller's dispatcher: a lock wait is never "virtual".
            withContext(Dispatchers.Default) {
                withTimeout(timeoutMs) {
                    mutex.lock()
                    locked = true
                }
            }
        } catch (e: TimeoutCancellationException) {
            if (!locked) {
                app.kalil.util.KLog.w(TAG, "DataMutex timeout after $timeoutMs ms: $owner", e)
                throw DataMutexTimeout(owner)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (locked) mutex.unlock() // got it just as the caller was cancelled: never leak the lock
            throw e
        }
        return try {
            block()
        } finally {
            mutex.unlock()
        }
    }

    companion object {
        private const val TAG = "KalilData"

        /** G7: a logged failure after 30 s instead of waiting forever. */
        const val TIMEOUT_MS = 30_000L
    }
}
