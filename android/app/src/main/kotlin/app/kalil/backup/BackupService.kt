package app.kalil.backup

import android.content.Context
import android.net.Uri
import app.kalil.BuildConfig
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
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
enum class BackupErrorCode { FOLDER_UNAVAILABLE, NEWER_FORMAT_IN_FOLDER, VERIFY_FAILED, INTEGRITY_PAUSED }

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
        private val folderFactory: BackupFolderFactory,
    ) {
        private val lock = Mutex()

        suspend fun serializer(): BackupSerializer = BackupSerializer(
            db,
            clock.withZone(dayClock.zone()),
            BuildConfig.VERSION_NAME,
            settings.deviceId(),
            portableSettings = { settings.portable() },
            appearance = { settings.appearance() },
            appId = BuildConfig.APPLICATION_ID,
        )

        /** Full backup JSON (also used by manual Export, T033). */
        suspend fun exportJson(): String = serializer().export()

        /** Live rows of the tables that hold the owner's history (R05). */
        suspend fun liveCounts(): Map<String, Int> = mapOf(
            "food_entry" to db.foodEntryDao().all().count { it.deletedAt == null },
            "weight_entry" to db.weightEntryDao().all().count { it.deletedAt == null },
            "water_entry" to db.waterEntryDao().all().count { it.deletedAt == null },
            "library_food" to db.libraryFoodDao().all().count { it.deletedAt == null },
            "workout_log" to db.workoutLogDao().all().count { it.deletedAt == null },
        )

        /**
         * [ownerConfirmed] = "Back up now" in Settings: the owner sees the warning and chooses. Automatic
         * backups pause when the data suddenly shrank (R05) so a broken DB never replaces the good copy.
         */
        suspend fun backUpToFolder(ownerConfirmed: Boolean = false): BackupOutcome = lock.withLock {
            val current = settings.current()
            val uri = current.backupFolderUri ?: return@withLock BackupOutcome.NoFolder
            val counts = liveCounts()
            if (!ownerConfirmed && app.kalil.core.backup.DataIntegrity.suspicious(current.lastBackupCounts, counts)) {
                settings.recordBackupError(BackupErrorCode.INTEGRITY_PAUSED.name)
                return@withLock BackupOutcome.Failed(BackupErrorCode.INTEGRITY_PAUSED)
            }
            val code = try {
                val serializer = serializer()
                val json = serializer.export()
                withContext(Dispatchers.IO) {
                    val writer = FolderBackupWriter(folderFactory.open(uri), FolderBackupWriter.inspector(serializer))
                    if (current.adoptedFolderUri != uri) {
                        // First write into this folder: keep any backup already there (review US2 #2).
                        writer.preserveExisting(STAMP.format(clock.instant().atZone(dayClock.zone())))
                    }
                    val photos = if (current.includePhotosInFolderBackup) photoFiles() else emptyList()
                    writer.write(json, dayClock.today(), photos)
                }
                null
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
            if (code != null) {
                settings.recordBackupError(code.name)
                return@withLock BackupOutcome.Failed(code)
            }
            if (current.adoptedFolderUri != uri) settings.setAdoptedFolder(uri)
            val now = clock.millis()
            settings.recordBackupSuccess(BackupLayer.FOLDER, now)
            settings.setLastBackupCounts(counts)
            // R07: old photos leave the phone only after this backup mirrored them into the folder.
            if (current.includePhotosInFolderBackup) removeOldPhotos(current.photoKeepDays, now)
            BackupOutcome.Written(now)
        }

        /** Bytes of meal photos on this phone (Settings storage meter, R07). */
        fun photoBytes(): Long = photoFiles().sumOf { it.file.length() }

        private fun removeOldPhotos(keepDays: Int?, now: Long) {
            if (keepDays == null) return
            photoFiles().filter { app.kalil.core.backup.PhotoRetention.expired(it.file.lastModified(), now, keepDays) }
                .forEach { it.file.delete() }
        }

        /** App start (R05): an integrity problem shows on Today at once, not at the next backup. */
        suspend fun checkIntegrity() {
            val s = settings.current()
            if (s.backupFolderUri != null &&
                app.kalil.core.backup.DataIntegrity.suspicious(s.lastBackupCounts, liveCounts())
            ) {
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
            private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

            fun safFactory(context: Context) = BackupFolderFactory { SafBackupFolder(context, Uri.parse(it)) }
        }
    }
