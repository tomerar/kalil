package app.kalil.backup

import app.kalil.data.KalilDatabase
import app.kalil.data.settings.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/** What a folder scan found (shown before restoring, so the owner knows what comes back). */
sealed interface ScanResult {
    data class Found(
        val backup: ParsedBackup,
        val sourcePath: String,
        /** kalil-latest.json was damaged and an older valid snapshot was picked instead. */
        val usedFallback: Boolean,
        /** DR-08 (G2): every other app's backup in the same folder (appId, version, exportedAt), newest first. */
        val others: List<FolderBackupWriter.Candidate> = emptyList(),
    ) : ScanResult {
        val meals: Int get() = backup.data.foodEntries.count { it.deletedAt == null }
        val weighIns: Int get() = backup.data.weightEntries.count { it.deletedAt == null }
        val days: Int get() = backup.data.foodEntries.filter {
            it.deletedAt == null
        }.map { it.logicalDay }.distinct().size
    }

    /** Backup made by a newer app: ask the owner to update Kalil; never write to this folder. */
    data object NewerFormat : ScanResult

    data object NotFound : ScanResult

    data object Unreadable : ScanResult

    /** GitHub refused the token (restore from kalil-data, T051). */
    data object Unauthorized : ScanResult
}

/** Restore from the L2 folder (T032, Settings) and from a single file (T033 Import). */
@Singleton
class RestoreService
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val backup: BackupService,
        private val settings: SettingsStore,
        private val folderFactory: BackupFolderFactory,
        private val clock: Clock,
    ) {
        /** True when the DB already holds the owner's data (e.g. Auto Backup restored it) → ask Replace/Merge. */
        suspend fun hasLocalData(): Boolean =
            db.profileDao().get() != null ||
                db.foodEntryDao().all().isNotEmpty() ||
                db.weightEntryDao().all().isNotEmpty()

        /** Every app's files in the folder; the newest is suggested, or [pick] (a path from `others`). */
        suspend fun scanFolder(uri: String, pick: String? = null): ScanResult = withContext(Dispatchers.IO) {
            try {
                val serializer = backup.serializer()
                when (val scan = backup.writer(uri, serializer).scan(pick)) {
                    FolderBackupWriter.Scan.NewerFormat -> ScanResult.NewerFormat
                    FolderBackupWriter.Scan.None -> ScanResult.NotFound
                    is FolderBackupWriter.Scan.Found -> ScanResult.Found(
                        serializer.parse(scan.json),
                        scan.path,
                        usedFallback = scan.corruptLatest,
                        others = scan.others,
                    )
                }
            } catch (_: IOException) {
                ScanResult.Unreadable
            } catch (_: SecurityException) {
                ScanResult.Unreadable
            }
        }

        /** Parses a single backup file (manual Import). Throws [BackupException] with a reason. */
        suspend fun parseFile(text: String): ParsedBackup = backup.serializer().parse(text)

        /**
         * Restores in one transaction. Before a Replace over existing data, a safety snapshot of the
         * current data is kept (review US2 #8). Restoring from a folder also brings photos back and
         * marks that folder as this install's backup folder. Throws on database errors (callers show
         * a friendly message; nothing is changed because the transaction rolls back).
         */
        suspend fun restore(parsed: ParsedBackup, mode: RestoreMode, fromFolderUri: String? = null): RestoreReport {
            if (mode == RestoreMode.REPLACE && hasLocalData()) keepSafetySnapshot()
            val report = backup.serializer().restore(parsed, mode)
            try {
                parsed.data.settings?.let { settings.applyPortable(it) }
                parsed.data.appearance?.let { settings.applyAppearance(it) }
                // G3: after any restore the folder's own file is adopted (adoptedFromChecksum), so the next backup
                // may write; restoring from that very folder also makes it this install's folder.
                val folder = fromFolderUri ?: settings.current().backupFolderUri
                if (folder != null) {
                    backup.local.adoptFolder(fromFolderUri, backup.folderChecksum(folder))
                }
                if (fromFolderUri != null) {
                    settings.setBackupFolder(fromFolderUri)
                    restorePhotos(fromFolderUri)
                }
                val profile = db.profileDao().get()
                if (profile != null) {
                    settings.setOnboardingDone(true)
                    // F02 R1: the restored language applies at once.
                    val lang = if (profile.language == app.kalil.core.model.Language.HE) {
                        app.kalil.i18n.AppLanguage.HEBREW
                    } else {
                        app.kalil.i18n.AppLanguage.ENGLISH
                    }
                    withContext(Dispatchers.Main.immediate) { app.kalil.i18n.AppLanguage.apply(lang) }
                }
                // Secrets are never in backups (research D8): Today asks the owner to add the keys again.
                settings.setKeysPrompt(true)
            } finally {
                // The data is restored: the app re-arms every alarm from it, even if a later step failed (QA C2-1).
                restoredEvents.tryEmit(Unit)
            }
            return report
        }

        /**
         * files/restore-safety/kalil-before-restore-<stamp>[-n].json. Never removed automatically (review: trying
         * copies one by one must not lose the oldest) — the owner deletes them in Settings › Backups.
         */
        private suspend fun keepSafetySnapshot() = withContext(Dispatchers.IO) {
            val dir = safetyDir().apply { mkdirs() }
            val stamp = STAMP.format(clock.instant().atZone(java.time.ZoneOffset.UTC))
            val file = generateSequence(0) { it + 1 }
                .map { n ->
                    File(
                        dir,
                        if (n ==
                            0
                        ) {
                            "kalil-before-restore-$stamp.json"
                        } else {
                            "kalil-before-restore-$stamp-$n.json"
                        },
                    )
                }
                .first { !it.exists() }
            val json = backup.exportJson()
            File(file.path + ".tmp").apply { writeText(json) }.renameTo(file)
            // Also in the backup folder: an uninstall deletes the app's own files (U-S-17).
            settings.current().backupFolderUri?.let { uri ->
                runCatching { folderFactory.open(uri).write("$SAFETY_DIR/${file.name}", json.toByteArray()) }
            }
        }

        private fun safetyDir() = File(backup.photosRoot().parentFile, SAFETY_DIR)

        /** T256 (A9): the safety copies kept before each Replace restore, newest first. */
        suspend fun safetyCopies(): List<SafetyCopy> = withContext(Dispatchers.IO) {
            safetyDir().listFiles().orEmpty().filter { SAFETY_NAME.matches(it.name) }
                .sortedWith(compareByDescending<File> { it.lastModified() }.thenByDescending { it.name })
                .map { SafetyCopy(it.name, it.lastModified(), it.length()) }
        }

        /** Parses one safety copy for the usual Merge / Replace dialog; null = not one of ours or unreadable. */
        suspend fun parseSafetyCopy(name: String): ParsedBackup? = withContext(Dispatchers.IO) {
            if (!SAFETY_NAME.matches(name)) return@withContext null
            val file = File(safetyDir(), name).takeIf { it.isFile } ?: return@withContext null
            runCatching { parseFile(file.readText()) }.getOrNull()
        }

        /** Deletes one safety copy (the owner confirmed in the dialog). */
        suspend fun deleteSafetyCopy(name: String): Boolean = withContext(Dispatchers.IO) {
            SAFETY_NAME.matches(name) && File(safetyDir(), name).delete()
        }

        /** Copies photos/yyyy/MM/<id>.jpg from the folder back into the app (missing ones only). */
        private suspend fun restorePhotos(uri: String) = withContext(Dispatchers.IO) {
            runCatching {
                val folder = folderFactory.open(uri)
                val root = backup.photosRoot()
                val base = FolderBackupWriter.PHOTOS_DIR
                for (year in folder.list(base)) {
                    for (month in folder.list("$base/$year")) {
                        folder.list("$base/$year/$month")
                            .filter { it.endsWith(".jpg") && !File(root, "$year/$month/$it").exists() }
                            .forEach { name ->
                                folder.read("$base/$year/$month/$name")?.let { bytes ->
                                    val target = File(root, "$year/$month/$name")
                                    target.parentFile?.mkdirs()
                                    File(target.path + ".tmp").apply { writeBytes(bytes) }.renameTo(target)
                                }
                            }
                    }
                }
            }
        }

        companion object {
            /** Fired after every restore; KalilApplication re-arms reminders, fasting, movement and Claude alarms. */
            val restoredEvents = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)
            const val SAFETY_DIR = "restore-safety"
            private val SAFETY_NAME = Regex("kalil-before-restore-[0-9]{8}-[0-9]{6}(-[0-9]{1,4})?\\.json")
            private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
        }
    }

/** A safety copy of the data, written just before a Replace restore. */
data class SafetyCopy(val name: String, val createdAt: Long, val bytes: Long)
