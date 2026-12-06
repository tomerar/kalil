package app.kalil.data.corrupt

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.File

/**
 * 012 FR-W70 (A-25): the framework's corruption handler deletes the database file. Kalil's replaces it: the file and
 * its side files are moved to `files/corrupt/<stamp>/` first ([CorruptionState.moveAside] → [CorruptMover]), and the
 * marker is set, so the app shows the recovery screen instead of an empty Today. The open then continues on a fresh
 * file (as before), which nothing writes to until a restore or a confirmed start over (A-2).
 */
class SafeOpenHelperFactory(
    private val filesDir: File,
    private val delegate: SupportSQLiteOpenHelper.Factory = FrameworkSQLiteOpenHelperFactory(),
) : SupportSQLiteOpenHelper.Factory {
    override fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper =
        delegate.create(
            SupportSQLiteOpenHelper.Configuration(
                configuration.context,
                configuration.name,
                SafeCallback(configuration.callback, filesDir),
                configuration.useNoBackupDirectory,
                configuration.allowDataLossOnRecovery,
            ),
        )
}

/** Room's callback, except [onCorruption]: move aside, never delete. */
internal class SafeCallback(
    private val room: SupportSQLiteOpenHelper.Callback,
    private val filesDir: File,
) : SupportSQLiteOpenHelper.Callback(room.version) {
    override fun onConfigure(db: SupportSQLiteDatabase) = room.onConfigure(db)

    override fun onCreate(db: SupportSQLiteDatabase) = room.onCreate(db)

    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
        room.onUpgrade(db, oldVersion, newVersion)

    override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
        room.onDowngrade(db, oldVersion, newVersion)

    override fun onOpen(db: SupportSQLiteDatabase) = room.onOpen(db)

    override fun onCorruption(db: SupportSQLiteDatabase) {
        val path = db.path
        if (path == null || path == ":memory:") {
            CorruptionState.flag(filesDir) // an in-memory database has no file to keep
            return
        }
        // As the framework does before its delete: a database found damaged mid-session is closed first, so the next
        // access opens a fresh file instead of writing on into the moved one.
        if (db.isOpen) runCatching { db.close() }
        val result = CorruptionState.moveAside(filesDir, File(path))
        // Names and sizes only — never a row (D-93).
        app.kalil.util.KLog.w(TAG, "database damaged: ${result.javaClass.simpleName}")
    }

    private companion object {
        const val TAG = "KalilCorrupt"
    }
}
