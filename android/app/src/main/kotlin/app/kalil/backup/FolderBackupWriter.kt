package app.kalil.backup

import java.io.File

/**
 * Layer L2 writer (contracts/backup-format.md › File naming, Write procedure):
 * kalil-latest.json (atomic: tmp → re-read + verify → replace), daily/kalil-<day>.json
 * (last 14 kept), optional photos/ mirror.
 */
class FolderBackupWriter(
    private val folder: BackupFolder,
    private val verify: (ByteArray) -> Boolean,
) {
    /** Writes one backup. Throws on any failure; never leaves the folder without a valid latest/tmp. */
    fun write(json: String, logicalDay: String, photos: List<PhotoFile> = emptyList()) {
        val bytes = json.toByteArray(Charsets.UTF_8)
        folder.write(TMP, bytes)
        val reread = folder.read(TMP) ?: error("Backup temp file vanished")
        check(reread.contentEquals(bytes) && verify(reread)) { "Backup verification failed" }
        // SAF has no atomic replace: delete then rename. Restore also accepts the tmp file,
        // so a crash between the two steps still leaves a valid backup.
        if (folder.exists(LATEST)) check(folder.delete(LATEST)) { "Cannot replace $LATEST" }
        check(folder.rename(TMP, LATEST)) { "Cannot rename backup into place" }

        folder.write("$DAILY_DIR/kalil-$logicalDay.json", bytes)
        prune()
        photos.forEach { photo ->
            val target = "$PHOTOS_DIR/${photo.relativePath}"
            if (!folder.exists(target)) folder.write(target, photo.file.readBytes())
        }
    }

    /** Keeps the newest [KEEP_DAILY] daily files (names sort by date). */
    private fun prune() {
        folder.list(DAILY_DIR)
            .filter { DAILY_NAME.matches(it) }
            .sortedDescending()
            .drop(KEEP_DAILY)
            .forEach { folder.delete("$DAILY_DIR/$it") }
    }

    /**
     * Newest valid backup for restore: latest → tmp → daily files newest first.
     * Returns null when none verifies; [corruptLatest] tells the UI to offer the fallback.
     */
    fun findNewestValid(): FoundBackup? {
        val candidates = listOf(LATEST, TMP) +
            folder.list(DAILY_DIR).filter { DAILY_NAME.matches(it) }.sortedDescending().map { "$DAILY_DIR/$it" }
        var latestCorrupt = false
        for (path in candidates) {
            val bytes = folder.read(path) ?: continue
            if (verify(bytes)) return FoundBackup(path, String(bytes, Charsets.UTF_8), corruptLatest = latestCorrupt)
            if (path == LATEST) latestCorrupt = true
        }
        return null
    }

    data class PhotoFile(val relativePath: String, val file: File)

    data class FoundBackup(val path: String, val json: String, val corruptLatest: Boolean)

    companion object {
        const val LATEST = "kalil-latest.json"
        const val TMP = "kalil-latest.json.tmp"
        const val DAILY_DIR = "daily"
        const val PHOTOS_DIR = "photos"
        const val KEEP_DAILY = 14
        private val DAILY_NAME = Regex("""kalil-\d{4}-\d{2}-\d{2}\.json""")
    }
}
