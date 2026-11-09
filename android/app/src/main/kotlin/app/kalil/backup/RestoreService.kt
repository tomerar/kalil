package app.kalil.backup

import androidx.room.withTransaction
import app.kalil.core.food.AiStatusTransitions
import app.kalil.data.KalilDatabase
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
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
        /** SM-D-10: only to see whether the GitHub key is really missing after a restore. */
        private val secrets: SecretStore? = null,
        /** B1: restored rows carry older stamps; the clock's high-water mark is re-read after every restore. */
        private val writeClock: app.kalil.data.repo.WriteClock? = null,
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
        suspend fun restore(
            parsed: ParsedBackup,
            mode: RestoreMode,
            fromFolderUri: String? = null,
            /** GitHub restore (T051): this repo is saved and adopted as part of the same restore (SM-D-11). */
            adoptRepo: String? = null,
        ): RestoreReport {
            val job = PendingRestore(mode, fromFolderUri, adoptRepo)
            // G7 / SM-D-11: work from our own copy, so a restore cut short resumes at the next start.
            savePending(parsed.raw.ifEmpty { null }, job)
            return run(parsed, job, keepSafety = true)
        }

        /** App start: a restore that was cut short (process death, B20 lock timeout) finishes from its copy. */
        suspend fun resumePending(): RestoreReport? {
            val job = readPending() ?: return null
            val parsed = runCatching { parseFile(job.second) }.getOrElse {
                clearPending() // unreadable copy: nothing can be resumed
                return null
            }
            // The safety copy was taken before the first attempt; the DB may already hold the restored data.
            return run(parsed, job.first, keepSafety = false)
        }

        private suspend fun run(parsed: ParsedBackup, job: PendingRestore, keepSafety: Boolean): RestoreReport {
            val folder = job.fromFolderUri ?: settings.current().backupFolderUri
            // SAF reads before the lock (G7): the folder file this restore adopts.
            val folderChecksum = folder?.let { backup.folderChecksum(it) }
            var safetyJson: String? = null
            val report = try {
                backup.dataMutex.withLock("restore") {
                    if (keepSafety && job.mode == RestoreMode.REPLACE && hasLocalData()) {
                        safetyJson = backup.exportJson().also { keepSafetySnapshot(it) }
                    }
                    val r = backup.serializer().restore(parsed, job.mode)
                    afterRestoreLocked(parsed, job, folder, folderChecksum)
                    r
                }
            } catch (e: DataMutexTimeout) {
                throw e // B20: the copy stays in restore-pending; the next start resumes it
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                // Cut short (screen closed, process dying): the copy stays and the next start resumes it. Any other
                // failure rolled the transaction back: nothing to resume.
                if (kotlin.coroutines.coroutineContext.isActive) clearPending()
                throw e
            }
            try {
                // After the lock: SAF and UI work.
                safetyJson?.let { json -> copySafetyToFolder(json) }
                job.fromFolderUri?.let { restorePhotos(it) }
                applyLanguage()
            } finally {
                clearPending()
                // The data is restored: the app re-arms every alarm from it, even if a later step failed (QA C2-1).
                restoredEvents.tryEmit(Unit)
            }
            return report
        }

        /** Every settings step of a restore, idempotent, while DataMutex is held (no network or SAF I/O). */
        private suspend fun afterRestoreLocked(
            parsed: ParsedBackup,
            job: PendingRestore,
            folder: String?,
            folderChecksum: String?,
        ) {
            parsed.data.settings?.let { settings.applyPortable(it) }
            parsed.data.appearance?.let { settings.applyAppearance(it) }
            // G3: after any restore the folder's own file is adopted (adoptedFromChecksum), so the next backup
            // may write; restoring from that very folder also makes it this install's folder.
            if (folder != null) backup.local.adoptFolder(job.fromFolderUri, folderChecksum)
            job.fromFolderUri?.let { settings.setBackupFolder(it) }
            job.adoptRepo?.let { repo ->
                settings.setDataRepo(repo)
                backup.local.adopt(repo) // this phone now holds GitHub's data → it may push
            }
            if (db.profileDao().get() != null) settings.setOnboardingDone(true)
            // SM-D-07 (G8): after every restore everything is pushed again; nothing old stays on GitHub.
            backup.local.clearPushCursors()
            // SM-D-08: the restored data is the new baseline — a smaller Replace never pauses backups.
            backup.local.setLastBackupCounts(backup.liveCounts())
            // B1: the write clock re-reads its high-water mark first, so every later stamp is newer than the restore.
            writeClock?.reload()
            // SM-F-15 (L11): a ≤ 1.2 backup's PENDING meals become "enter manually" now, not at the next start.
            sweepAiStatus()
            // SM-D-10: secrets never travel (research D8) — Today asks only for a key that is really missing.
            val repo = settings.current().dataRepo
            settings.setKeysPrompt(repo != null && secrets?.get(SecretKey.GITHUB_TOKEN) == null)
        }

        /** AiStatusTransitions.sweep over the restored entries, in one transaction (restore may write entries, B4). */
        private suspend fun sweepAiStatus() {
            db.withTransaction {
                db.foodEntryDao().pending().forEach { e ->
                    val swept = AiStatusTransitions.sweep(e.aiStatus)
                    if (swept != e.aiStatus) {
                        val at = writeClock?.stamp(e.updatedAt) ?: maxOf(clock.millis(), e.updatedAt + 1)
                        db.foodEntryDao().upsert(e.copy(aiStatus = swept, updatedAt = at))
                    }
                }
            }
        }

        /** F02 R1: the restored language applies at once. */
        private suspend fun applyLanguage() {
            val profile = db.profileDao().get() ?: return
            val lang = if (profile.language == app.kalil.core.model.Language.HE) {
                app.kalil.i18n.AppLanguage.HEBREW
            } else {
                app.kalil.i18n.AppLanguage.ENGLISH
            }
            withContext(Dispatchers.Main.immediate) { app.kalil.i18n.AppLanguage.apply(lang) }
        }

        /** What a restore needs to resume: the mode and where it came from; the backup text is beside it. */
        private data class PendingRestore(val mode: RestoreMode, val fromFolderUri: String?, val adoptRepo: String?)

        private fun pendingDir() = File(backup.photosRoot().parentFile, PENDING_DIR)

        private suspend fun savePending(raw: String?, job: PendingRestore) = withContext(Dispatchers.IO) {
            if (raw == null) return@withContext // built in code (tests): nothing to resume from
            val dir = pendingDir().apply { mkdirs() }
            File(dir, "$PENDING_JSON.tmp").apply { writeText(raw) }.renameTo(File(dir, PENDING_JSON))
            val props = java.util.Properties().apply {
                setProperty("mode", job.mode.name)
                job.fromFolderUri?.let { setProperty("folder", it) }
                job.adoptRepo?.let { setProperty("repo", it) }
            }
            val tmp = File(dir, "$PENDING_JOB.tmp")
            tmp.outputStream().use { props.store(it, null) }
            tmp.renameTo(File(dir, PENDING_JOB))
        }

        private suspend fun readPending(): Pair<PendingRestore, String>? = withContext(Dispatchers.IO) {
            val dir = pendingDir()
            val jobFile = File(dir, PENDING_JOB).takeIf { it.isFile } ?: return@withContext null
            val raw = File(dir, PENDING_JSON).takeIf { it.isFile }?.readText() ?: return@withContext null
            val p = java.util.Properties().apply { jobFile.inputStream().use { load(it) } }
            val mode = RestoreMode.entries.firstOrNull { it.name == p.getProperty("mode") } ?: return@withContext null
            PendingRestore(mode, p.getProperty("folder"), p.getProperty("repo")) to raw
        }

        private suspend fun clearPending() = withContext(Dispatchers.IO) {
            File(pendingDir(), PENDING_JOB).delete()
            File(pendingDir(), PENDING_JSON).delete()
        }

        /** Also in the backup folder: an uninstall deletes the app's own files (U-S-17). SAF: never under the lock. */
        private suspend fun copySafetyToFolder(json: String) = withContext(Dispatchers.IO) {
            val name = lastSafetyName ?: return@withContext
            settings.current().backupFolderUri?.let { uri ->
                runCatching { folderFactory.open(uri).write("$SAFETY_DIR/$name", json.toByteArray()) }
            }
        }

        @Volatile private var lastSafetyName: String? = null

        /**
         * files/restore-safety/kalil-before-restore-<stamp>[-n].json. Never removed automatically (review: trying
         * copies one by one must not lose the oldest) — the owner deletes them in Settings › Backups.
         */
        private suspend fun keepSafetySnapshot(json: String) = withContext(Dispatchers.IO) {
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
            File(file.path + ".tmp").apply { writeText(json) }.renameTo(file)
            lastSafetyName = file.name // copied into the backup folder once the lock is released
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

            /** files/restore-pending/: the source of a restore in progress (G7, SM-D-11). */
            const val PENDING_DIR = "restore-pending"
            private const val PENDING_JSON = "backup.json"
            private const val PENDING_JOB = "job.properties"
            private val SAFETY_NAME = Regex("kalil-before-restore-[0-9]{8}-[0-9]{6}(-[0-9]{1,4})?\\.json")
            private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
        }
    }

/** A safety copy of the data, written just before a Replace restore. */
data class SafetyCopy(val name: String, val createdAt: Long, val bytes: Long)
