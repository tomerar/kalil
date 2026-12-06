package app.kalil.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File

/**
 * G6 (downgrade safety): Room can't open a database written by a newer Kalil (it would throw on every start). Before
 * anything touches the database, read its `user_version`; when it is newer than this app's schema the app shows "this
 * data needs a newer Kalil" with Export, and starts nothing else. Never a crash loop, never a destructive open.
 */
object DatabaseVersionGuard {
    /** The schema version on disk, or null when there is no database yet (fresh install). */
    fun versionOnDisk(context: Context): Int? {
        val file = context.getDatabasePath(KalilDatabase.NAME)
        if (!file.exists()) return null
        return runCatching {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY, KEEP_FILE).use { it.version }
        }.getOrNull()
    }

    fun isNewerThanApp(context: Context): Boolean = (versionOnDisk(context) ?: 0) > KalilDatabase.VERSION

    /** What one read-only open of the file found at start (T634 PT-15): its version, or that it is damaged. */
    data class Probe(val version: Int?, val damaged: Boolean) {
        val newerThanApp: Boolean get() = (version ?: 0) > KalilDatabase.VERSION
    }

    /**
     * G6 + 012 A-2 (G12-02, optional part) in ONE read-only open (T634 PT-15, R-6: the Application's start opened the
     * file twice on the main thread): the version on disk, and whether SQLite says it is not a database or is corrupt.
     * A damaged file: the app starts nothing and moves it aside off the main thread before Room ever opens it. A file
     * damaged deeper inside is found later, by Room's corruption callback. Locked, no permission, …: not a sign of
     * damage — Room's own open decides.
     */
    @Suppress("TooGenericExceptionCaught")
    fun probe(context: Context): Probe {
        val file = context.getDatabasePath(KalilDatabase.NAME)
        if (!file.exists()) return Probe(version = null, damaged = false)
        return try {
            val version =
                SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY, KEEP_FILE).use { it.version }
            Probe(version, damaged = false)
        } catch (_: android.database.sqlite.SQLiteDatabaseCorruptException) {
            Probe(version = null, damaged = true)
        } catch (_: android.database.sqlite.SQLiteException) {
            Probe(version = null, damaged = false)
        } catch (_: RuntimeException) {
            Probe(version = null, damaged = false) // as versionOnDisk's runCatching: never a crash at start
        }
    }

    /** [probe]'s damaged half (the recovery tests ask only this). */
    fun isDamaged(context: Context): Boolean = probe(context).damaged

    /**
     * Export = a copy of the database, so nothing is lost. 010 T593 (FR-L51, K-34): the WAL is checkpointed first (the
     * last writes may be only in `-wal`; the checkpoint never changes the schema or `user_version`), and the copy is
     * written to app-private `files/crash/` — shared through the FileProvider, never to public storage. Null = failed.
     * T596 L1: the checkpoint open keeps the database in WAL mode (without the flag Android switches it to a rollback
     * journal) and skips the `android_metadata` locale write; with no `-wal` there is nothing to checkpoint and the
     * file is not opened for writing at all. Blocking I/O — call it off the main thread.
     */
    fun exportCopy(context: Context): File? = runCatching {
        val file: File = context.getDatabasePath(KalilDatabase.NAME)
        if (File(file.path + "-wal").length() > 0) {
            val flags = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING or
                SQLiteDatabase.NO_LOCALIZED_COLLATORS
            SQLiteDatabase.openDatabase(file.path, null, flags, KEEP_FILE).use { db ->
                db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
            }
        }
        val dir = File(context.filesDir, "crash").apply { mkdirs() }
        dir.listFiles().orEmpty().filter { it.name.startsWith(COPY_PREFIX) }.forEach { it.delete() } // one copy
        val copy = File(dir, "$COPY_PREFIX${versionOnDisk(context)}-${System.currentTimeMillis()}.db")
        file.copyTo(copy)
        copy
    }.getOrNull()

    private const val COPY_PREFIX = "kalil-db-v"

    /**
     * 010 A-25: Android's default handler deletes a database it finds corrupt. These opens only read the version or
     * checkpoint — a corrupt file must stay exactly where it is (the error surfaces as a failed open instead).
     */
    private val KEEP_FILE = android.database.DatabaseErrorHandler { }
}
