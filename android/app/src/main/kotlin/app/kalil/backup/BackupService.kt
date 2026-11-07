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
import javax.inject.Inject
import javax.inject.Singleton

sealed interface BackupOutcome {
    data class Written(val at: Long) : BackupOutcome

    /** No backup folder chosen yet — nothing to do (Today shows the "fix" banner). */
    data object NoFolder : BackupOutcome

    data class Failed(val message: String) : BackupOutcome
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

        suspend fun serializer(): BackupSerializer =
            BackupSerializer(db, clock.withZone(dayClock.zone()), BuildConfig.VERSION_NAME, settings.deviceId())

        /** Full backup JSON (also used by manual Export, T033). */
        suspend fun exportJson(): String = serializer().export()

        suspend fun backUpToFolder(): BackupOutcome = lock.withLock {
            val current = settings.current()
            val uri = current.backupFolderUri ?: return@withLock BackupOutcome.NoFolder
            try {
                val serializer = serializer()
                val json = serializer.export()
                withContext(Dispatchers.IO) {
                    val folder = folderFactory.open(uri)
                    val photos = if (current.includePhotosInFolderBackup) photoFiles() else emptyList()
                    FolderBackupWriter(folder) { verifies(serializer, it) }.write(json, dayClock.today(), photos)
                }
                val now = clock.millis()
                settings.recordBackupSuccess(BackupLayer.FOLDER, now)
                BackupOutcome.Written(now)
            } catch (e: IOException) {
                fail(e)
            } catch (e: IllegalStateException) {
                fail(e)
            } catch (e: SecurityException) {
                // Folder permission revoked or folder deleted (spec edge case) → banner, app keeps working.
                fail(e)
            }
        }

        private suspend fun fail(e: Exception): BackupOutcome {
            val message = e.message ?: e.javaClass.simpleName
            settings.recordBackupError(message)
            return BackupOutcome.Failed(message)
        }

        private fun verifies(serializer: BackupSerializer, bytes: ByteArray): Boolean =
            runCatching { serializer.parse(String(bytes, Charsets.UTF_8)) }.isSuccess

        private fun photoFiles(): List<FolderBackupWriter.PhotoFile> {
            val root = File(context.filesDir, PHOTOS_DIR)
            if (!root.exists()) return emptyList()
            return root.walkTopDown().filter { it.isFile }
                .map { FolderBackupWriter.PhotoFile(it.relativeTo(root).path.replace(File.separatorChar, '/'), it) }
                .toList()
        }

        companion object {
            const val PHOTOS_DIR = "photos"

            fun safFactory(context: Context) = BackupFolderFactory { SafBackupFolder(context, Uri.parse(it)) }
        }
    }
