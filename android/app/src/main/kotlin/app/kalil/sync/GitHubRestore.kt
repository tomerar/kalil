package app.kalil.sync

import app.kalil.backup.BackupException
import app.kalil.backup.BackupService
import app.kalil.backup.ParsedBackup
import app.kalil.backup.RestoreMode
import app.kalil.backup.RestoreService
import app.kalil.backup.ScanResult
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.food.PhotoStore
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
        private val secrets: SecretStore,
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
            // SM-D-10: the key he just typed is saved first, so the restore never asks for it again. It alone
            // can't push: nothing is pushed before the repo is adopted, inside the restore (SM-D-11).
            secrets.set(SecretKey.GITHUB_TOKEN, token.trim())
            restore.restore(parsed, mode, adoptRepo = normalizeRepo(repo))
            backup.local.markGitHubRestored() // 009 A-13: the next folder connect looks for module data
            restorePhotos(parsed, clients.create(token.trim(), normalizeRepo(repo)))
        }

        /** Best effort: photos missing locally come back from `photos/` (only if they were shared). */
        private suspend fun restorePhotos(parsed: ParsedBackup, client: GitHubClient) = withContext(Dispatchers.IO) {
            val filesDir = backup.photosRoot().parentFile ?: return@withContext
            parsed.data.foodEntries.filter {
                it.deletedAt == null &&
                    PhotoStore.isSafePath(
                        it.photoPath,
                    )
            }.forEach { e ->
                // F1-01: only a photo inside files/photos, only for a well-formed day — the restore already committed,
                // so a bad row is skipped, never a crash.
                val target = PhotoStore.resolve(filesDir, e.photoPath) ?: return@forEach
                if (target.exists()) return@forEach
                val month = DAY.matchEntire(e.logicalDay) ?: return@forEach
                val remote = "photos/${month.groupValues[1]}/${month.groupValues[2]}/${e.id}.jpg"
                val r = client.readRaw(remote)
                if (r is GitHubResult.Ok) {
                    target.parentFile?.mkdirs()
                    File(target.path + ".tmp").apply { writeBytes(r.value) }.renameTo(target)
                }
            }
        }

        companion object {
            private val DAY = Regex("^(\\d{4})-(\\d{2})-\\d{2}$")

            fun normalizeRepo(repo: String) = repo.trim().removePrefix(
                "https://github.com/",
            ).removeSuffix(".git").trimEnd('/')
        }
    }
