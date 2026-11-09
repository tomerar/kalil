package app.kalil.backup

import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import app.kalil.data.KalilDatabase

/**
 * R3-02: "this restore job committed", kept INSIDE the database and written in the same transaction as the Replace or
 * Merge — so it is there exactly when the restored rows are, whatever is written afterwards.
 *
 * No Room schema change is allowed (DB v3 is frozen), and Kalil has no key/value table of its own, so the marker is one
 * extra row of Room's own key/value table `room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)`, which every
 * Room database has. Room only ever reads and replaces its identity row (id 42); another id never disturbs the identity
 * check or a migration. The row has no `updatedAt`, so it never moves the write high-water mark (B1), and it is never
 * exported: the backup and the GitHub push read entities only.
 */
internal object RestoreMarker {
    /** Kalil's restore marker row (an id Room never uses; Room's identity row is 42). */
    private const val ROW = 4201
    private const val PREFIX = "kalil-restore:"

    /** Call inside the restore's transaction: [jobId] committed exactly when this row does. */
    fun write(db: KalilDatabase, jobId: String) {
        db.openHelper.writableDatabase.execSQL(
            "INSERT OR REPLACE INTO room_master_table (id, identity_hash) VALUES (?, ?)",
            arrayOf<Any>(ROW, PREFIX + jobId),
        )
    }

    /** The job id of the last committed restore, or null. */
    suspend fun read(db: KalilDatabase): String? = db.withTransaction {
        db.query(SimpleSQLiteQuery("SELECT identity_hash FROM room_master_table WHERE id = ?", arrayOf<Any>(ROW))).use {
            if (it.moveToFirst() && !it.isNull(0)) it.getString(0).removePrefix(PREFIX) else null
        }
    }

    /** After the job finished: the marker is not needed any more (only [jobId]'s, never a newer job's). */
    suspend fun clear(db: KalilDatabase, jobId: String) = db.withTransaction {
        db.openHelper.writableDatabase.execSQL(
            "DELETE FROM room_master_table WHERE id = ? AND identity_hash = ?",
            arrayOf<Any>(ROW, PREFIX + jobId),
        )
    }
}
