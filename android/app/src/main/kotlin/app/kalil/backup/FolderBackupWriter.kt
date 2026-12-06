package app.kalil.backup

import java.io.File
import java.time.OffsetDateTime

/** What a backup file in the folder is, as far as this app version can tell. */
sealed interface Inspection {
    data class Valid(val meta: BackupMeta) : Inspection {
        val exportedAt: String get() = meta.exportedAt
    }

    /** Written by a newer Kalil: never overwrite it, ask the owner to update the app. */
    data object NewerFormat : Inspection

    data object Invalid : Inspection
}

/** The folder holds a backup made by a newer app version; writing would destroy it. */
class NewerFormatInFolderException : IllegalStateException("Backup folder contains a newer Kalil backup")

/**
 * Layer L2 writer (contracts/backup-format.md › File naming, Write procedure): this app's own
 * `<base>-latest.json` (atomic: tmp → re-read + verify → replace), `daily/<base>-<day>.json` (last 14 kept),
 * optional photos/ mirror. Each app id writes only its own files (G2, D-56); restore reads every app's files
 * and the ≤ 1.3 names. Never overwrites a newer-format backup.
 */
class FolderBackupWriter(
    private val folder: BackupFolder,
    private val inspect: (ByteArray) -> Inspection,
    /** File name stem: `kalil-<appId>` (G2), `kalil-<appId>-<installId8>` (Keep separate) or `kalil` (≤ 1.3). */
    private val base: String = LEGACY_BASE,
) {
    val latest = "$base-latest.json"
    val tmp = "$latest.tmp"
    private val dailyName = Regex(Regex.escape(base) + """-\d{4}-\d{2}-\d{2}\.json""")

    /** NEW-12: `kalil-previous-<appId>[-<installId8>]-`; the ≤ 1.3 writer keeps the legacy `kalil-previous-`. */
    private val previousStem =
        if (base == LEGACY_BASE) PREVIOUS_PREFIX else PREVIOUS_PREFIX + base.removePrefix("$LEGACY_BASE-") + "-"
    private val previousName = Regex(Regex.escape(previousStem) + PREVIOUS_STAMP)

    /** Writes one backup. Throws on any failure; never leaves the folder without a valid latest/tmp. */
    fun write(json: String, logicalDay: String, photos: List<PhotoFile> = emptyList()) {
        folder.read(latest)?.let { if (inspect(it) == Inspection.NewerFormat) throw NewerFormatInFolderException() }
        recoverTmp()
        val bytes = json.toByteArray(Charsets.UTF_8)
        folder.write(tmp, bytes)
        val reread = folder.read(tmp) ?: error("Backup temp file vanished")
        check(reread.contentEquals(bytes) && inspect(reread) is Inspection.Valid) { "Backup verification failed" }
        // SAF has no atomic replace: delete then rename. Restore also accepts the tmp file,
        // so a crash between the two steps still leaves a valid backup.
        if (folder.exists(latest)) check(folder.delete(latest)) { "Cannot replace $latest" }
        check(folder.rename(tmp, latest)) { "Cannot rename backup into place" }

        folder.write("$DAILY_DIR/$base-$logicalDay.json", bytes)
        prune()
        photos.forEach { photo ->
            val target = photoPath(photo)
            if (!folder.exists(target)) {
                // tmp → rename, so an interrupted copy is never mistaken for a complete photo.
                val tmp = "$target.tmp"
                folder.delete(tmp)
                folder.write(tmp, photo.file.readBytes())
                // SM-D-03: a failed rename fails the backup, so the phone's photo is never deleted for it.
                check(folder.rename(tmp, target.substringAfterLast('/'))) { "Cannot rename photo into place" }
            }
        }
    }

    /** R07 + SM-D-03: the folder really holds this photo (a phone photo may only be deleted then). */
    fun hasPhoto(photo: PhotoFile): Boolean = folder.exists(photoPath(photo))

    private fun photoPath(photo: PhotoFile) = "$PHOTOS_DIR/${photo.relativePath}"

    /**
     * SM-D-14: a run killed between "delete latest" and "rename tmp" left the only good copy in tmp. Put it in
     * place first, so this run's tmp can never overwrite it.
     */
    private fun recoverTmp() {
        if (folder.exists(latest)) return
        if (folder.read(tmp)?.let(inspect) is Inspection.Valid) {
            check(folder.rename(tmp, latest)) {
                "Cannot recover $tmp"
            }
        }
    }

    /**
     * This writer's own file F for the G3 decision: NewerFormat if latest or tmp is newer, else the first valid
     * of them, else null. An unreadable F counts as absent: it holds nothing a restore could read.
     */
    fun own(): Inspection? {
        val inspections = listOf(latest, tmp).mapNotNull { path -> folder.read(path)?.let(inspect) }
        return if (Inspection.NewerFormat in inspections) {
            Inspection.NewerFormat
        } else {
            inspections.firstOrNull { it is Inspection.Valid }
        }
    }

    /**
     * Before the first write into a folder this install did not create, keep whatever backup is
     * already there as `kalil-previous-<appId>-<stamp>.json` (NEW-12: the app id is in the name; the newest
     * [KEEP_PREVIOUS] of this app are kept) — no folder backup is lost. R3-01: a second copy in the same second
     * takes the next free name (`<stamp>-2`, `-3`, …), never the first copy's. 012 FR-W73 (A-28): the file is read
     * once — the bytes inspected are the bytes kept (no second read that could see another file, or none).
     */
    fun preserveExisting(stamp: String): Boolean {
        val bytes = listOf(latest, tmp).firstNotNullOfOrNull { path ->
            folder.read(path)?.takeIf { inspect(it) is Inspection.Valid }
        } ?: return false
        val name = generateSequence(1) { it + 1 }
            .map { n -> previousStem + stamp + (if (n == 1) "" else "-$n") + ".json" }
            .first { !folder.exists(it) }
        folder.write(name, bytes)
        prunePrevious()
        return true
    }

    /** Keeps the newest [KEEP_DAILY] daily files of this app (names sort by date). */
    private fun prune() {
        folder.list(DAILY_DIR)
            .filter { dailyName.matches(it) }
            .sortedDescending()
            .drop(KEEP_DAILY)
            .forEach { folder.delete("$DAILY_DIR/$it") }
    }

    /**
     * backup-format v2: the newest [KEEP_PREVIOUS] previous copies of THIS app are kept (D-56, NEW-12); another app's
     * copies are never touched. Legacy `kalil-previous-<stamp>.json` names are pruned only among themselves.
     */
    private fun prunePrevious() {
        val names = folder.list("")
        listOf(previousName, LEGACY_PREVIOUS_NAME).forEach { group ->
            names.filter { group.matches(it) }.sortedWith(PREVIOUS_ORDER.reversed()).drop(KEEP_PREVIOUS)
                .forEach { folder.delete(it) }
        }
    }

    /** A restorable file in the folder, with what its envelope says (DR-08: appId, version, exportedAt). */
    data class Candidate(val path: String, val meta: BackupMeta)

    /** Result of looking for a backup to restore. */
    sealed interface Scan {
        /** [others] = every other app's (and this app's other) restorable latest file, newest first. */
        data class Found(
            val path: String,
            val json: String,
            val corruptLatest: Boolean,
            val others: List<Candidate> = emptyList(),
        ) : Scan

        data object NewerFormat : Scan

        data object None : Scan
    }

    /**
     * Every app's latest files (G2, legacy names included); the newest exportedAt is suggested (DR-08), or [pick]
     * when the owner chose another. Without any valid latest file: the newest valid daily file. A newer-format
     * file of this app (or a ≤ 1.3 one) means "update the app" — never treated as absent.
     */
    fun scan(pick: String? = null): Scan {
        val inspected = folder.list("").filter { LATEST_NAME.matches(it) }.sorted().mapNotNull { path ->
            folder.read(path)?.let { bytes -> Triple(path, bytes, inspect(bytes)) }
        }
        val mine = setOf(latest, tmp, LATEST, TMP)
        if (inspected.any { it.first in mine && it.third == Inspection.NewerFormat }) return Scan.NewerFormat
        val latestCorrupt = inspected.any { (path, _, result) ->
            path in mine && !path.endsWith(".tmp") && result == Inspection.Invalid
        }
        val valid = inspected.filter { it.third is Inspection.Valid }
            .sortedByDescending { instantOf((it.third as Inspection.Valid).exportedAt) }
            .distinctBy { it.first.removeSuffix(".tmp") } // latest and its tmp: the newer one
        val chosen = valid.firstOrNull { it.first == pick } ?: valid.firstOrNull() ?: newestDaily(pick)
            ?: return Scan.None
        val others = valid.filter { it.first != chosen.first }
            .map { Candidate(it.first, (it.third as Inspection.Valid).meta) }
        return Scan.Found(chosen.first, String(chosen.second, Charsets.UTF_8), latestCorrupt, others)
    }

    /**
     * T462 (DR-08): the path of every backup file in the folder, read-only — each app's latest (and its tmp), the
     * daily files (newest day first), the `kalil-previous-*` copies and the `restore-safety/` copies, in that order
     * (the restore list keeps the first of two files with the same content).
     */
    fun backups(): List<String> {
        val top = folder.list("")
        val latest = top.filter { LATEST_NAME.matches(it) }.sortedWith(compareBy({ it.endsWith(".tmp") }, { it }))
        val daily = folder.list(DAILY_DIR).filter { DAILY_ANY.matches(it) }
            .sortedByDescending { it.takeLast(DATE_AND_EXT) }.map { "$DAILY_DIR/$it" }
        val previous = top.filter { it.startsWith(PREVIOUS_PREFIX) && it.endsWith(".json") }.sortedDescending()
        val safety = folder.list(SAFETY_DIR).filter { it.startsWith(SAFETY_PREFIX) && it.endsWith(".json") }
            .sortedDescending().map { "$SAFETY_DIR/$it" }
        return latest + daily + previous + safety
    }

    /** T462: one file of [backups] (null = gone or unreadable). */
    fun bytes(path: String): ByteArray? = folder.read(path)

    /** Daily files of every app, newest day first (the date ends every name). */
    private fun newestDaily(pick: String?): Triple<String, ByteArray, Inspection>? =
        folder.list(DAILY_DIR).filter { DAILY_ANY.matches(it) }
            .sortedByDescending { it.takeLast(DATE_AND_EXT) }
            .map { "$DAILY_DIR/$it" }
            .let { paths -> if (pick in paths) listOf(pick!!) else paths }
            .firstNotNullOfOrNull { path ->
                folder.read(path)?.let { bytes -> Triple(path, bytes, inspect(bytes)) }
                    ?.takeIf { it.third is Inspection.Valid }
            }

    private fun instantOf(iso: String): Long = runCatching {
        OffsetDateTime.parse(iso).toInstant().toEpochMilli()
    }.getOrDefault(0L)

    data class PhotoFile(val relativePath: String, val file: File)

    companion object {
        /** ≤ 1.3 names: kalil-latest.json, daily/kalil-<day>.json — still read, never written by 1.4. */
        const val LEGACY_BASE = "kalil"
        const val LATEST = "kalil-latest.json"
        const val TMP = "kalil-latest.json.tmp"
        const val DAILY_DIR = "daily"
        const val PHOTOS_DIR = "photos"
        const val KEEP_DAILY = 14
        const val KEEP_PREVIOUS = 10
        const val PREVIOUS_PREFIX = "kalil-previous-"

        /** `<folder>/restore-safety/kalil-before-restore-<stamp>.json` (RestoreService copies them there). */
        const val SAFETY_DIR = "restore-safety"
        private const val SAFETY_PREFIX = "kalil-before-restore-"
        private const val DATE_AND_EXT = "yyyy-MM-dd.json".length
        private val LATEST_NAME = Regex("""kalil(-.+)?-latest\.json(\.tmp)?""")
        private val DAILY_ANY = Regex("""kalil(-.+)?-\d{4}-\d{2}-\d{2}\.json""")

        /** ≤ 1.3 previous copies (no app id in the name): pruned only among themselves (NEW-12). */
        private val LEGACY_PREVIOUS_NAME = Regex("kalil-previous-$PREVIOUS_STAMP")

        /** `<yyyyMMdd-HHmmss>[-n].json`: R3-01 adds `-n` to a second copy made in the same second. */
        private const val PREVIOUS_STAMP = """\d{8}-\d{6}(-\d+)?\.json"""
        private val PREVIOUS_SUFFIX = Regex("""-(\d{8}-\d{6})(?:-(\d+))?\.json$""")

        /** Oldest first: by stamp, then by the R3-01 suffix (no suffix = 1). */
        private val PREVIOUS_ORDER: Comparator<String> = compareBy<String>(
            { PREVIOUS_SUFFIX.find(it)?.groupValues?.get(1) },
            { PREVIOUS_SUFFIX.find(it)?.groupValues?.get(2)?.ifEmpty { null }?.toIntOrNull() ?: 1 },
        )

        /** This app's own file stem (G2): kalil-<appId>. */
        fun baseFor(appId: String): String = "$LEGACY_BASE-$appId"

        /** Standard inspection with a serializer: parse = valid; NEWER_FORMAT kept distinct. */
        fun inspector(serializer: BackupSerializer): (ByteArray) -> Inspection = { bytes ->
            try {
                Inspection.Valid(serializer.parse(String(bytes, Charsets.UTF_8)).meta)
            } catch (e: BackupException) {
                if (e.reason == BackupException.Reason.NEWER_FORMAT) Inspection.NewerFormat else Inspection.Invalid
            }
        }
    }
}
