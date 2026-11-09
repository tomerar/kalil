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
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { it.version }
        }.getOrNull()
    }

    fun isNewerThanApp(context: Context): Boolean = (versionOnDisk(context) ?: 0) > KalilDatabase.VERSION

    /** Export = a copy of the database file to Download/Kalil (as crash reports), so nothing is lost. */
    fun export(context: Context): Boolean = runCatching {
        val file: File = context.getDatabasePath(KalilDatabase.NAME)
        val name = "kalil-db-v${versionOnDisk(context)}-${System.currentTimeMillis()}.db"
        app.kalil.diagnostics.CrashLog.writeToDownloads(context, name, file.readBytes())
    }.isSuccess
}
