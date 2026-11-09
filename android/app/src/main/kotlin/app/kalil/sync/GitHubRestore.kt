package app.kalil.sync

import app.kalil.backup.BackupException
import app.kalil.backup.BackupService
import app.kalil.backup.ParsedBackup
import app.kalil.backup.RestoreMode
import app.kalil.backup.RestoreService
import app.kalil.backup.ScanResult
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Restore from kalil-data's `snapshot/latest.json` (T051, onboarding). Like the folder restore,
 * the repo + token are saved for sync only AFTER a successful restore — so "Back → Start fresh"
 * can never make an empty install push over the owner's data.
 */
@Singleton
class GitHubRestore
    @Inject
    constructor(
        private val clients: GitHubClientFactory,
        private val restore: RestoreService,
        private val backup: BackupService,
        private val settings: SettingsStore,
        private val secrets: SecretStore,
        private val adoption: app.kalil.data.local.DeviceLocalStore,
    ) {
        suspend fun scan(repo: String, token: String): ScanResult {
            val client = clients.create(token.trim(), normalizeRepo(repo))
            return when (val r = client.readRaw(DataRepoExporter.SNAPSHOT)) {
                is GitHubResult.Ok -> try {
                    ScanResult.Found(
                        restore.parseFile(String(r.value)),
                        "github:${normalizeRepo(repo)}",
                        usedFallback = false,
                    )
                } catch (e: BackupException) {
                    if (e.reason ==
                        BackupException.Reason.NEWER_FORMAT
                    ) {
                        ScanResult.NewerFormat
                    } else {
                        ScanResult.Unreadable
                    }
                }
                GitHubResult.NotFound, GitHubResult.NotModified -> ScanResult.NotFound
                GitHubResult.Unauthorized -> ScanResult.Unauthorized
                is GitHubResult.Retry -> ScanResult.Unreadable
            }
        }

        suspend fun restore(parsed: ParsedBackup, mode: RestoreMode, repo: String, token: String) {
            restore.restore(parsed, mode)
            settings.setDataRepo(normalizeRepo(repo))
            adoption.adopt(normalizeRepo(repo)) // this phone now holds GitHub's data → it may push
            secrets.set(SecretKey.GITHUB_TOKEN, token.trim())
            restorePhotos(parsed, clients.create(token.trim(), normalizeRepo(repo)))
        }

        /** Best effort: photos missing locally come back from `photos/` (only if they were shared). */
        private suspend fun restorePhotos(parsed: ParsedBackup, client: GitHubClient) = withContext(Dispatchers.IO) {
            val filesDir = backup.photosRoot().parentFile ?: return@withContext
            parsed.data.foodEntries.filter { it.deletedAt == null && it.photoPath != null }.forEach { e ->
                val target = File(filesDir, e.photoPath!!)
                if (target.exists()) return@forEach
                val day = e.logicalDay
                val remote = "photos/${day.substring(0, YEAR)}/${day.substring(YEAR + 1, MONTH)}/${e.id}.jpg"
                val r = client.readRaw(remote)
                if (r is GitHubResult.Ok) {
                    target.parentFile?.mkdirs()
                    File(target.path + ".tmp").apply { writeBytes(r.value) }.renameTo(target)
                }
            }
        }

        companion object {
            private const val YEAR = 4
            private const val MONTH = 7

            fun normalizeRepo(repo: String) = repo.trim().removePrefix(
                "https://github.com/",
            ).removeSuffix(".git").trimEnd('/')
        }
    }
