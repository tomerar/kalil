package app.kalil.data.corrupt

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.io.File

/**
 * 012 A-2, A-3: "the database was found damaged" — the marker `files/corrupt/PENDING` (written by [CorruptMover] after
 * the verified copy) plus an in-memory flag set the moment the damage is seen (also when the move itself failed).
 * While it is set: [app.kalil.KalilApplication] starts nothing that touches the database, MainActivity shows the
 * recovery screen (also mid-session), and backup writes, sync, the repo export and every import refuse ([blocked]).
 * Cleared only by a successful restore or a confirmed „התחל מחדש“ (A-2 f) — the copies themselves stay (A-1).
 */
@Suppress("TooManyFunctions") // one small function per question the app, the screen and the guards ask
object CorruptionState {
    const val DIR = "corrupt"

    /** `files/` of the app's process, set at start (the guards in services that have no Context read it). */
    @Volatile private var root: File? = null

    /** The `files/` paths flagged in this process; every change bumps the flow MainActivity observes. */
    private val flagged = MutableStateFlow<Set<String>>(emptySet())
    private val changes = MutableStateFlow(0L)

    private val lock = Any()

    fun attach(filesDir: File) {
        root = filesDir
    }

    fun dir(filesDir: File): File = File(filesDir, DIR)

    fun marker(filesDir: File): File = File(dir(filesDir), CorruptMover.MARKER)

    fun marked(filesDir: File): Boolean = filesDir.path in flagged.value || marker(filesDir).isFile

    /** The writers' hard guard (A-2 d): true while the attached app's data is marked damaged. */
    fun blocked(): Boolean = root?.let(::marked) ?: false

    fun observe(filesDir: File): Flow<Boolean> = changes.map { marked(filesDir) }.distinctUntilChanged()

    /** The time the damage was first seen (A-2 e); null = unknown (only the in-memory flag). */
    fun corruptedAt(filesDir: File): Long? = marker(filesDir).takeIf { it.isFile }?.let(CorruptMover::markerAt)

    /** The newest kept copy's folder (`corrupt/<stamp>/` holding `kalil.db`), or null. */
    fun newestCopy(filesDir: File): File? = dir(filesDir).listFiles().orEmpty()
        .filter { it.isDirectory && File(it, DB_NAME).isFile }
        .maxWithOrNull(compareBy({ it.name.take(STAMP_LENGTH) }, { suffix(it.name) }))

    /**
     * Moves [db] aside ([CorruptMover]) and flags the damage, whatever the move's result. One move at a time: the
     * start check and Room's corruption callback may both see the same file; the second finds nothing to move.
     * Blocking file I/O — never on the main thread (R71).
     */
    fun moveAside(filesDir: File, db: File, now: () -> Long = System::currentTimeMillis): CorruptMover.Result =
        synchronized(lock) {
            flag(filesDir)
            CorruptMover(dir(filesDir), now).moveAside(db).also { changes.update { it + 1 } }
        }

    /** The damage was seen (the in-memory half of the marker). */
    fun flag(filesDir: File) {
        flagged.update { it + filesDir.path }
        changes.update { it + 1 }
    }

    /** A-2 (f): after a successful restore or a confirmed start over. Only the marker goes; every copy stays. */
    fun clear(filesDir: File) {
        synchronized(lock) {
            marker(filesDir).delete()
            flagged.update { it - filesDir.path }
            changes.update { it + 1 }
        }
    }

    /** Tests only: forget the attached root and the in-memory flags. */
    internal fun resetForTest() {
        root = null
        flagged.value = emptySet()
        changes.update { it + 1 }
    }

    private const val DB_NAME = app.kalil.data.KalilDatabase.NAME
    private const val STAMP_LENGTH = 15 // yyyyMMdd-HHmmss; a second copy in the same second ends in -2, -3, …

    private fun suffix(name: String): Int = name.drop(STAMP_LENGTH).removePrefix("-").toIntOrNull() ?: 1
}
