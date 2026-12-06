package app.kalil.backup

import android.content.Context
import android.net.Uri
import app.kalil.BuildConfig
import app.kalil.core.backup.DataIntegrity
import app.kalil.core.backup.FolderOverwrite
import app.kalil.data.KalilDatabase
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.AppSettings
import app.kalil.data.settings.BackupLayer
import app.kalil.data.settings.SettingsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/** Why a folder backup failed — shown to the owner as a translated message, never raw text. */
enum class BackupErrorCode {
    FOLDER_UNAVAILABLE,
    NEWER_FORMAT_IN_FOLDER,
    VERIFY_FAILED,
    INTEGRITY_PAUSED,

    /** G3: the folder holds this app's backup from another install — one blocking choice, no retries. */
    FOLDER_HAS_DATA,

    /** B20: [DataMutex] was busy for 30 s (a restore or push) — WorkManager tries again. */
    BUSY,
}

sealed interface BackupOutcome {
    data class Written(val at: Long) : BackupOutcome

    /** No backup folder chosen yet — nothing to do (Today shows the "fix" banner). */
    data object NoFolder : BackupOutcome

    data class Failed(val code: BackupErrorCode) : BackupOutcome
}

/** Opens a folder for a persisted tree URI; replaced in tests. */
fun interface BackupFolderFactory {
    fun open(uri: String): BackupFolder
}

/** Layer L2: exports the DB and writes it to the owner's folder. Used by the worker and "Back up now". */
@Singleton
class BackupService
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val db: KalilDatabase,
        private val clock: Clock,
        private val dayClock: DayClock,
        private val settings: SettingsStore,
        /** Install-specific state (G4): adopted folder, counts, installId — never in Auto Backup. */
        val local: DeviceLocalStore,
        /** G7: the one lock for backup, restore and push (Hilt gives every service the same one). */
        val dataMutex: DataMutex = DataMutex(),
        private val folderFactory: BackupFolderFactory,
    ) {
        private val lock = Mutex()

        suspend fun serializer(): BackupSerializer = BackupSerializer(
            db,
            clock.withZone(dayClock.zone()),
            BuildConfig.VERSION_NAME,
            local.deviceId(),
            portableSettings = { settings.portable() },
            appearance = { settings.appearance() },
            appId = BuildConfig.APPLICATION_ID,
            installId = local.installId(),
        )

        /** Full backup JSON (also used by manual Export, T033). */
        suspend fun exportJson(): String = BackupIo.cpu { serializer().export() } // 010 FR-L54

        /** Live rows of the tables that hold the owner's history (R05). */
        suspend fun liveCounts(): Map<String, Int> = countsOf(serializer().snapshot())

        /** R05 counts of one snapshot, so the counts and the file always describe the same data (G7). */
        private fun countsOf(data: BackupData): Map<String, Int> = mapOf(
            "food_entry" to data.foodEntries.count { it.deletedAt == null },
            "weight_entry" to data.weightEntries.count { it.deletedAt == null },
            "water_entry" to data.waterEntries.count { it.deletedAt == null },
            "library_food" to data.libraryFoods.count { it.deletedAt == null },
            "workout_log" to data.workoutLogs.count { it.deletedAt == null },
        )

        /**
         * [ownerConfirmed] = "Back up now" in Settings: the owner sees the warning and chooses. Automatic
         * backups pause when the data suddenly shrank (R05) so a broken DB never replaces the good copy.
         */
        suspend fun backUpToFolder(ownerConfirmed: Boolean = false): BackupOutcome = BackupIo.cpu {
            // 010 FR-L54
            backUpLocked(ownerConfirmed)
        }

        private suspend fun backUpLocked(ownerConfirmed: Boolean): BackupOutcome = lock.withLock {
            // 012 A-2 (d): a damaged database never writes a backup — not even "Back up now" (nothing is recorded:
            // the recovery screen is what he sees). The folder's backups are the way back. T634 D12-11: the outcome
            // reuses INTEGRITY_PAUSED (no new enum value in 1.9.2); it is never shown while the recovery screen is up
            // and BackupWorker maps it to success — a later path that surfaces it must name the damage instead.
            if (app.kalil.data.corrupt.CorruptionState.blocked()) {
                return@withLock BackupOutcome.Failed(BackupErrorCode.INTEGRITY_PAUSED)
            }
            // NEW-03: a restore between the snapshot and the commit wins — the backup is made again from the restored
            // data (a few times at most; a restore is rare and owner-driven).
            repeat(MAX_RESTORE_RETRIES) {
                val current = settings.current()
                val uri = current.backupFolderUri ?: return@withLock BackupOutcome.NoFolder
                backUpOnce(current, uri, ownerConfirmed)?.let { return@withLock it }
            }
            failed(BackupErrorCode.BUSY)
        }

        private suspend fun failed(code: BackupErrorCode): BackupOutcome.Failed {
            settings.recordBackupError(code.name)
            return BackupOutcome.Failed(code)
        }

        /** One attempt; null = a restore ran meanwhile, so nothing was committed and it must run again (NEW-03). */
        private suspend fun backUpOnce(current: AppSettings, uri: String, ownerConfirmed: Boolean): BackupOutcome? {
            val serializer = serializer()
            // G7 (SM-D-09): one read transaction under DataMutex; the folder is written after it is released.
            val snapshot = try {
                dataMutex.withLock("backup") {
                    Snapshot(serializer.snapshot(), local.lastBackupCounts(), local.restoreEpoch())
                }
            } catch (_: DataMutexTimeout) {
                return failed(BackupErrorCode.BUSY)
            }
            val counts = countsOf(snapshot.data)
            if (!ownerConfirmed && DataIntegrity.suspicious(snapshot.lastCounts, counts)) {
                return failed(BackupErrorCode.INTEGRITY_PAUSED)
            }
            writeOrError(uri, serializer, snapshot.data, current.includePhotosInFolderBackup)?.let { return failed(it) }
            return commit(current, uri, snapshot.epoch, counts)
        }

        /** The folder write; null = written, else why not. */
        private suspend fun writeOrError(
            uri: String,
            serializer: BackupSerializer,
            data: BackupData,
            includePhotos: Boolean,
        ): BackupErrorCode? = try {
            val json = serializer.export(data)
            withContext(Dispatchers.IO) { writeFolder(uri, json, serializer, includePhotos) }
        } catch (_: NewerFormatInFolderException) {
            BackupErrorCode.NEWER_FORMAT_IN_FOLDER
        } catch (_: IOException) {
            BackupErrorCode.FOLDER_UNAVAILABLE
        } catch (_: SecurityException) {
            // Folder permission revoked or folder deleted (spec edge case) → banner, app keeps working.
            BackupErrorCode.FOLDER_UNAVAILABLE
        } catch (_: IllegalStateException) {
            BackupErrorCode.VERIFY_FAILED
        }

        /** NEW-03: re-lock and compare-and-set — only a snapshot no restore has replaced is committed (null = redo). */
        private suspend fun commit(
            current: AppSettings,
            uri: String,
            epoch: Long,
            counts: Map<String, Int>,
        ): BackupOutcome? {
            val now = clock.millis()
            val committed = try {
                dataMutex.withLock("backup-commit") {
                    if (local.restoreEpoch() != epoch) return@withLock false
                    // R2-07: the keep-a-copy flag is cleared here, under the lock, only when no restore ran since this
                    // snapshot — a newer restore's flag (set under the same lock) is never cleared by a stale write.
                    if (local.mustPreserve(uri)) local.preserveDone()
                    if (local.adoptedFolder() != uri) local.setAdoptedFolder(uri)
                    local.setLastBackupCounts(counts)
                    true
                }
            } catch (_: DataMutexTimeout) {
                return failed(BackupErrorCode.BUSY)
            }
            if (!committed) return null
            settings.recordBackupSuccess(BackupLayer.FOLDER, now)
            // R07: old photos leave the phone only after this backup mirrored them into the folder.
            if (current.includePhotosInFolderBackup) removeOldPhotos(uri, current.photoKeepDays, now)
            return BackupOutcome.Written(now)
        }

        /** What one backup read under DataMutex: the data, the R05 baseline and the restore count (NEW-03). */
        private class Snapshot(val data: BackupData, val lastCounts: Map<String, Int>, val epoch: Long)

        /** G3 decision first (SM-D-01): a file this install may not overwrite is left alone. Null = written. */
        private suspend fun writeFolder(
            uri: String,
            json: String,
            serializer: BackupSerializer,
            includePhotos: Boolean,
        ): BackupErrorCode? {
            val writer = writer(uri, serializer)
            val existing = existing(uri, writer, serializer)
            val decision =
                FolderOverwrite.decide(existing, local.installId(), local.adoptedFromChecksum(), local.realUpgrade())
            when (decision) {
                FolderOverwrite.Decision.UPDATE_KALIL -> return BackupErrorCode.NEWER_FORMAT_IN_FOLDER
                FolderOverwrite.Decision.ASK -> return BackupErrorCode.FOLDER_HAS_DATA
                // The normal 1.3 → 1.4 path: the file this phone wrote before the update becomes ours, once.
                FolderOverwrite.Decision.ADOPT_AND_WRITE -> local.adoptFolder(uri, existing?.checksum)
                FolderOverwrite.Decision.WRITE -> Unit
            }
            // First write into this folder: keep any backup already there (review US2 #2); after a restore from another
            // file, keep this app's own file too (NEW-02). Once per (folder, checksum of F): never copied twice.
            if (local.adoptedFolder() != uri || local.mustPreserve(uri)) preserveOnce(uri, writer, existing)
            writer.write(json, dayClock.today(), if (includePhotos) photoFiles() else emptyList())
            return null // the flag is cleared by commit(), under the lock (R2-07)
        }

        /** NEW-12: F is copied to kalil-previous once; the copy is remembered by (folder, checksum(F)). */
        private suspend fun preserveOnce(uri: String, writer: FolderBackupWriter, existing: FolderOverwrite.Existing?) {
            val key = existing?.checksum?.let { "$uri|$it" }
            if (key != null && local.preservedCopy() == key) return
            if (writer.preserveExisting(stamp()) && key != null) local.setPreservedCopy(key)
        }

        /**
         * G3 "Replace with this phone": the folder's file is copied to kalil-previous-<stamp> first, then this
         * phone's data is written over it.
         */
        suspend fun replaceFolderWithThisPhone(): BackupOutcome {
            val uri = settings.current().backupFolderUri ?: return BackupOutcome.NoFolder
            val kept = try {
                withContext(Dispatchers.IO) {
                    val serializer = serializer()
                    val writer = writer(uri, serializer)
                    val existing = existing(uri, writer, serializer)
                    if (existing?.newerFormat != true) {
                        preserveOnce(uri, writer, existing)
                        local.adoptFolder(uri, existing?.checksum)
                    }
                    true
                }
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            }
            if (!kept) {
                settings.recordBackupError(BackupErrorCode.FOLDER_UNAVAILABLE.name)
                return BackupOutcome.Failed(BackupErrorCode.FOLDER_UNAVAILABLE)
            }
            return backUpToFolder(ownerConfirmed = true)
        }

        /** G3 "Keep separate": this install writes its own installId-suffixed files in this folder. */
        suspend fun keepSeparate(): BackupOutcome {
            val uri = settings.current().backupFolderUri ?: return BackupOutcome.NoFolder
            local.keepSeparate(uri)
            return backUpToFolder(ownerConfirmed = true)
        }

        /** Checksum of this app's own file in [uri] (null when none): a restore from that folder adopts it (G3). */
        suspend fun folderChecksum(uri: String): String? = withContext(Dispatchers.IO) {
            runCatching {
                val serializer = serializer()
                existing(uri, writer(uri, serializer), serializer)?.checksum
            }.getOrNull()
        }

        /**
         * F for the G3 table: this app's own file (G2); before it exists, a ≤ 1.3 kalil-latest.json written by
         * this app id (or by an older app that didn't say) — the file a 1.3 → 1.4 upgrade adopts.
         */
        private suspend fun existing(
            uri: String,
            writer: FolderBackupWriter,
            serializer: BackupSerializer,
        ): FolderOverwrite.Existing? {
            val own = writer.own() ?: if (local.separateIn(uri)) {
                null
            } else {
                FolderBackupWriter(folderFactory.open(uri), FolderBackupWriter.inspector(serializer)).own()
                    ?.takeIf { it !is Inspection.Valid || it.meta.appId in setOf("", BuildConfig.APPLICATION_ID) }
            }
            return when (own) {
                null, Inspection.Invalid -> null
                Inspection.NewerFormat -> FolderOverwrite.Existing(
                    newerFormat = true,
                    installId = null,
                    checksum = null,
                )
                is Inspection.Valid -> FolderOverwrite.Existing(
                    false,
                    own.meta.installId,
                    own.meta.checksum.ifEmpty {
                        null
                    },
                )
            }
        }

        /** This install's writer for [uri] (own names; Keep separate → installId-suffixed). */
        suspend fun writer(uri: String, serializer: BackupSerializer) = FolderBackupWriter(
            folderFactory.open(uri),
            FolderBackupWriter.inspector(serializer),
            base = if (local.separateIn(uri)) "$BASE-${local.installId().take(SEPARATE_ID)}" else BASE,
        )

        /** R2-09: UTC — a local stamp repeats in the DST fall-back hour; a second copy would overwrite the first. */
        private fun stamp(): String = STAMP.format(clock.instant().atZone(java.time.ZoneOffset.UTC))

        /** Bytes of meal photos on this phone (Settings storage meter, R07). */
        fun photoBytes(): Long = photoFiles().sumOf { it.file.length() }

        /**
         * SM-D-03: a phone photo is deleted only when its copy exists in the folder; any doubt keeps it. 008 FR-E23:
         * never the photo of a live entry still waiting for details (PENDING/FAILED/PROPOSED) — it is the meal's only
         * record until he finishes it.
         */
        private suspend fun removeOldPhotos(uri: String, keepDays: Int?, now: Long) {
            if (keepDays == null) return
            val waiting = db.foodEntryDao().waitingPhotos().map { it.removePrefix("$PHOTOS_DIR/") }.toSet()
            val expired = photoFiles().filter {
                it.relativePath !in waiting &&
                    app.kalil.core.backup.PhotoRetention.expired(it.file.lastModified(), now, keepDays)
            }
            if (expired.isEmpty()) return
            withContext(Dispatchers.IO) {
                runCatching {
                    val writer = writer(uri, serializer())
                    expired.filter { writer.hasPhoto(it) }.forEach { it.file.delete() }
                }
            }
        }

        /** App start (R05): an integrity problem shows on Today at once, not at the next backup. */
        suspend fun checkIntegrity() {
            val s = settings.current()
            if (s.backupFolderUri != null && DataIntegrity.suspicious(local.lastBackupCounts(), liveCounts())) {
                settings.recordBackupError(BackupErrorCode.INTEGRITY_PAUSED.name)
            }
        }

        /** Photos of the app (files/photos/yyyy/MM/<id>.jpg) with their folder-relative paths. */
        fun photoFiles(): List<FolderBackupWriter.PhotoFile> {
            val root = photosRoot()
            if (!root.exists()) return emptyList()
            return root.walkTopDown().filter { it.isFile }
                .map { FolderBackupWriter.PhotoFile(it.relativeTo(root).path.replace(File.separatorChar, '/'), it) }
                .toList()
        }

        fun photosRoot(): File = File(context.filesDir, PHOTOS_DIR)

        companion object {
            const val PHOTOS_DIR = "photos"

            /** G2: this app's own file names, kalil-<appId>-latest.json (alpha and beta share a folder safely). */
            private val BASE = FolderBackupWriter.baseFor(BuildConfig.APPLICATION_ID)
            private const val SEPARATE_ID = 8

            /** NEW-03: backups made again after restores ran during their folder write, before giving up (BUSY). */
            private const val MAX_RESTORE_RETRIES = 3
            private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

            fun safFactory(context: Context) = BackupFolderFactory { SafBackupFolder(context, Uri.parse(it)) }
        }
    }
