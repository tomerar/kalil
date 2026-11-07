package app.kalil.backup

import app.kalil.data.KalilDatabase
import app.kalil.data.settings.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** What a folder scan found (shown before restoring, so the owner knows what comes back). */
sealed interface ScanResult {
    data class Found(
        val backup: ParsedBackup,
        val sourcePath: String,
        /** kalil-latest.json was damaged and an older valid snapshot was picked instead. */
        val usedFallback: Boolean,
    ) : ScanResult {
        val meals: Int get() = backup.data.foodEntries.count { it.deletedAt == null }
        val weighIns: Int get() = backup.data.weightEntries.count { it.deletedAt == null }
        val days: Int get() = backup.data.foodEntries.filter {
            it.deletedAt == null
        }.map { it.logicalDay }.distinct().size
    }

    data object NotFound : ScanResult

    data class Error(val message: String) : ScanResult
}

/** Restore from the L2 folder (T032) and from a single file (T033 Import). */
@Singleton
class RestoreService
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val backup: BackupService,
        private val settings: SettingsStore,
        private val folderFactory: BackupFolderFactory,
    ) {
        /** True when the DB already holds the owner's data (e.g. Auto Backup restored it) → ask Replace/Merge. */
        suspend fun hasLocalData(): Boolean =
            db.profileDao().get() != null ||
                db.foodEntryDao().all().isNotEmpty() ||
                db.weightEntryDao().all().isNotEmpty()

        suspend fun scanFolder(uri: String): ScanResult = withContext(Dispatchers.IO) {
            try {
                val serializer = backup.serializer()
                val writer = FolderBackupWriter(folderFactory.open(uri)) { bytes ->
                    runCatching { serializer.parse(String(bytes, Charsets.UTF_8)) }.isSuccess
                }
                val found = writer.findNewestValid() ?: return@withContext ScanResult.NotFound
                ScanResult.Found(serializer.parse(found.json), found.path, usedFallback = found.corruptLatest)
            } catch (e: IOException) {
                ScanResult.Error(e.message ?: "folder not readable")
            } catch (e: SecurityException) {
                ScanResult.Error(e.message ?: "no permission for folder")
            }
        }

        /** Parses a single backup file (manual Import). Throws [BackupException] with a reason. */
        suspend fun parseFile(text: String): ParsedBackup = backup.serializer().parse(text)

        /** Restores in one transaction; afterwards onboarding is complete if a profile came back. */
        suspend fun restore(parsed: ParsedBackup, mode: RestoreMode): RestoreReport {
            val report = backup.serializer().restore(parsed, mode)
            if (db.profileDao().get() != null) settings.setOnboardingDone(true)
            // Secrets are never in backups (research D8): the owner re-enters keys in Settings.
            return report
        }
    }
