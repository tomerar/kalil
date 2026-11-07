package app.kalil.backup

import java.io.File
import java.time.OffsetDateTime

/** What a backup file in the folder is, as far as this app version can tell. */
sealed interface Inspection {
    data class Valid(val exportedAt: String) : Inspection

    /** Written by a newer Kalil: never overwrite it, ask the owner to update the app. */
    data object NewerFormat : Inspection

    data object Invalid : Inspection
}

/** The folder holds a backup made by a newer app version; writing would destroy it. */
class NewerFormatInFolderException : IllegalStateException("Backup folder contains a newer Kalil backup")

/**
 * Layer L2 writer (contracts/backup-format.md › File naming, Write procedure):
 * kalil-latest.json (atomic: tmp → re-read + verify → replace), daily/kalil-<day>.json
 * (last 14 kept), optional photos/ mirror. Never overwrites a newer-format backup.
 */
class FolderBackupWriter(
    private val folder: BackupFolder,
    private val inspect: (ByteArray) -> Inspection,
) {
    /** Writes one backup. Throws on any failure; never leaves the folder without a valid latest/tmp. */
    fun write(json: String, logicalDay: String, photos: List<PhotoFile> = emptyList()) {
        folder.read(LATEST)?.let { if (inspect(it) == Inspection.NewerFormat) throw NewerFormatInFolderException() }
        val bytes = json.toByteArray(Charsets.UTF_8)
        folder.write(TMP, bytes)
        val reread = folder.read(TMP) ?: error("Backup temp file vanished")
        check(reread.contentEquals(bytes) && inspect(reread) is Inspection.Valid) { "Backup verification failed" }
        // SAF has no atomic replace: delete then rename. Restore also accepts the tmp file,
        // so a crash between the two steps still leaves a valid backup.
        if (folder.exists(LATEST)) check(folder.delete(LATEST)) { "Cannot replace $LATEST" }
        check(folder.rename(TMP, LATEST)) { "Cannot rename backup into place" }

        folder.write("$DAILY_DIR/kalil-$logicalDay.json", bytes)
        prune()
        photos.forEach { photo ->
            val target = "$PHOTOS_DIR/${photo.relativePath}"
            if (!folder.exists(target)) {
                // tmp → rename, so an interrupted copy is never mistaken for a complete photo.
                val tmp = "$target.tmp"
                folder.delete(tmp)
                folder.write(tmp, photo.file.readBytes())
                folder.rename(tmp, target.substringAfterLast('/'))
            }
        }
    }

    /**
     * Before the first write into a folder this install did not create, keep whatever backup is
     * already there as kalil-previous-<stamp>.json (never pruned) — no folder backup is ever lost.
     */
    fun preserveExisting(stamp: String): Boolean {
        val source =
            listOf(LATEST, TMP).firstOrNull { path -> folder.read(path)?.let { inspect(it) } is Inspection.Valid }
                ?: return false
        folder.write("kalil-previous-$stamp.json", folder.read(source)!!)
        return true
    }

    /** Keeps the newest [KEEP_DAILY] daily files (names sort by date). */
    private fun prune() {
        folder.list(DAILY_DIR)
            .filter { DAILY_NAME.matches(it) }
            .sortedDescending()
            .drop(KEEP_DAILY)
            .forEach { folder.delete("$DAILY_DIR/$it") }
    }

    /** Result of looking for a backup to restore. */
    sealed interface Scan {
        data class Found(val path: String, val json: String, val corruptLatest: Boolean) : Scan

        data object NewerFormat : Scan

        data object None : Scan
    }

    /**
     * Newest valid backup: the newer of latest/tmp, else daily files newest first.
     * A newer-format file anywhere means "update the app" (never treat it as absent).
     */
    fun scan(): Scan {
        val dailies = folder.list(DAILY_DIR).filter {
            DAILY_NAME.matches(it)
        }.sortedDescending().map { "$DAILY_DIR/$it" }
        val inspected = (listOf(LATEST, TMP) + dailies).mapNotNull { path ->
            folder.read(path)?.let { bytes -> Triple(path, bytes, inspect(bytes)) }
        }
        if (inspected.any { it.third == Inspection.NewerFormat }) return Scan.NewerFormat
        val latestCorrupt = inspected.any { it.first == LATEST && it.third == Inspection.Invalid }
        val top = inspected.filter { it.first == LATEST || it.first == TMP }.filter { it.third is Inspection.Valid }
            .maxByOrNull { instantOf((it.third as Inspection.Valid).exportedAt) }
        val pick = top ?: inspected.firstOrNull { it.first.startsWith(DAILY_DIR) && it.third is Inspection.Valid }
        return pick?.let { Scan.Found(it.first, String(it.second, Charsets.UTF_8), latestCorrupt) } ?: Scan.None
    }

    private fun instantOf(iso: String): Long = runCatching {
        OffsetDateTime.parse(iso).toInstant().toEpochMilli()
    }.getOrDefault(0L)

    data class PhotoFile(val relativePath: String, val file: File)

    companion object {
        const val LATEST = "kalil-latest.json"
        const val TMP = "kalil-latest.json.tmp"
        const val DAILY_DIR = "daily"
        const val PHOTOS_DIR = "photos"
        const val KEEP_DAILY = 14
        private val DAILY_NAME = Regex("""kalil-\d{4}-\d{2}-\d{2}\.json""")

        /** Standard inspection with a serializer: parse = valid; NEWER_FORMAT kept distinct. */
        fun inspector(serializer: BackupSerializer): (ByteArray) -> Inspection = { bytes ->
            try {
                Inspection.Valid(serializer.parse(String(bytes, Charsets.UTF_8)).meta.exportedAt)
            } catch (e: BackupException) {
                if (e.reason == BackupException.Reason.NEWER_FORMAT) Inspection.NewerFormat else Inspection.Invalid
            }
        }
    }
}
