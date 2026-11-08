package app.kalil.coach

import android.content.Context
import app.kalil.sync.GitHubClient
import app.kalil.sync.GitHubResult
import app.kalil.sync.PullStep
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Claude's `memory/food-knowledge.md` (owner-specific foods, portions, oil habits) cached on the
 * phone for the coach's context (plan.md §4). A copy of a repo file: not backed up, re-pulled.
 */
@Singleton
class FoodKnowledge
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : PullStep {
        private val file get() = File(context.noBackupFilesDir, FILE)

        fun read(): String? = runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull()

        override suspend fun run(client: GitHubClient): GitHubResult<Unit> = when (val r = client.read(PATH)) {
            is GitHubResult.Ok -> {
                val tmp = File(context.noBackupFilesDir, "$FILE.tmp")
                tmp.writeText(String(r.value.first.bytes).take(MAX_CHARS)) // cut on characters, not bytes
                tmp.renameTo(file)
                GitHubResult.Ok(Unit)
            }
            GitHubResult.NotFound -> {
                file.delete() // Claude removed it: stop feeding old text to the coach (review L3)
                GitHubResult.Ok(Unit)
            }
            GitHubResult.NotModified -> GitHubResult.Ok(Unit)
            GitHubResult.Unauthorized -> GitHubResult.Unauthorized
            is GitHubResult.Retry -> r
        }

        companion object {
            const val PATH = "memory/food-knowledge.md"
            private const val FILE = "food-knowledge.md"
            private const val MAX_CHARS = 32 * 1024
        }
    }
