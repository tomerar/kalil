package app.kalil.sync

import android.util.Log
import app.kalil.core.model.CoachNoteSource
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.CoachNoteEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import javax.inject.Inject
import javax.inject.Singleton

/** Creates a client for the owner's data repo; replaced by a fake server in tests. */
fun interface GitHubClientFactory {
    fun create(token: String, repo: String): GitHubClient
}

class DefaultGitHubClientFactory
    @Inject
    constructor(private val http: OkHttpClient) : GitHubClientFactory {
        override fun create(token: String, repo: String) = GitHubClient(http, token, repo)
    }

sealed interface SyncOutcome {
    data object Done : SyncOutcome

    /** No repo or token in Settings › Claude sync — nothing to do, not an error. */
    data object NotConfigured : SyncOutcome

    /** Token wrong/expired or repo not reachable with it: the owner fixes Settings. */
    data object Unauthorized : SyncOutcome

    /** Offline / rate limit / server error: WorkManager retries. */
    data object Retry : SyncOutcome
}

/** Steps run after each pull's own work (the outbox importer, T054). */
fun interface PullStep {
    suspend fun run(client: GitHubClient): GitHubResult<Unit>
}

/**
 * Push = app-owned files changed since the last push, as one commit (T049 exporter, T048 client).
 * Pull = Claude's run time (`review/last-run.json`) and coach notes (`memory/coach-notes.md`),
 * then the [PullStep]s. Never touches Claude-owned paths on push (contract › Ownership rules).
 */
@Singleton
class SyncService
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val exporter: DataRepoExporter,
        private val settings: SettingsStore,
        private val secrets: SecretStore,
        private val clock: DayClock,
        private val clients: GitHubClientFactory,
        private val pullSteps: Set<@JvmSuppressWildcards PullStep>,
    ) {
        private suspend fun client(): GitHubClient? {
            val repo = settings.current().dataRepo ?: return null
            val token = secrets.get(SecretKey.GITHUB_TOKEN) ?: return null
            return clients.create(token, repo)
        }

        suspend fun push(): SyncOutcome {
            val client = client() ?: return SyncOutcome.NotConfigured
            val now = clock.stamp()
            val files = exporter.export(settings.current().lastPushAt)
            if (files.isEmpty()) return SyncOutcome.Done
            val time = DataRepoExporter.hhmm(
                app.kalil.core.logicalday.LogicalDay.minuteOfDay(now.epochMillis, now.tzOffsetMin),
            )
            return when (val r = client.commit(files, "app: ${now.logicalDay} $time — ${files.size} files")) {
                is GitHubResult.Ok -> {
                    settings.recordPush(now.epochMillis, snapshot = files.any { it.path == DataRepoExporter.SNAPSHOT })
                    SyncOutcome.Done
                }
                else -> fail(r)
            }
        }

        suspend fun pull(): SyncOutcome {
            val client = client() ?: return SyncOutcome.NotConfigured
            val now = clock.stamp().epochMillis
            return try {
                val runAt = client.optional(LAST_RUN)?.let { runTime(String(it.bytes)) }
                client.optional(COACH_NOTES)?.let { saveCoachNotes(it, now) }
                for (step in pullSteps) {
                    val r = step.run(client)
                    if (r !is GitHubResult.Ok) return fail(r)
                }
                settings.recordPull(now, runAt)
                SyncOutcome.Done
            } catch (e: GitHubException) {
                fail(e.result)
            }
        }

        /** A file that may not exist yet (Claude hasn't run). Errors abort the pull. */
        private suspend fun GitHubClient.optional(path: String): RemoteFile? = when (val r = read(path)) {
            is GitHubResult.Ok -> r.value.first
            GitHubResult.NotFound, GitHubResult.NotModified -> null
            GitHubResult.Unauthorized -> throw GitHubException(GitHubResult.Unauthorized)
            is GitHubResult.Retry -> throw GitHubException(r)
        }

        private suspend fun saveCoachNotes(file: RemoteFile, now: Long) {
            val latest = db.coachNoteDao().all().filter {
                it.source == CoachNoteSource.CLAUDE_REPO &&
                    it.deletedAt == null
            }
                .maxByOrNull { it.fetchedAt }
            if (latest?.repoSha == file.sha) return
            val note = latest?.copy(content = String(file.bytes), fetchedAt = now, repoSha = file.sha, updatedAt = now)
                ?: CoachNoteEntity(
                    id = DayClock.newId(),
                    createdAt = now,
                    updatedAt = now,
                    source = CoachNoteSource.CLAUDE_REPO,
                    content = String(file.bytes),
                    fetchedAt = now,
                    repoSha = file.sha,
                )
            db.coachNoteDao().upsert(note)
        }

        private suspend fun fail(r: GitHubResult<*>): SyncOutcome = when (r) {
            GitHubResult.Unauthorized -> {
                settings.recordSyncError(ERROR_UNAUTHORIZED)
                SyncOutcome.Unauthorized
            }
            else -> {
                Log.w(TAG, "sync failed: $r")
                settings.recordSyncError(ERROR_OFFLINE)
                SyncOutcome.Retry
            }
        }

        companion object {
            private const val TAG = "KalilSync"
            const val LAST_RUN = "review/last-run.json"
            const val COACH_NOTES = "memory/coach-notes.md"
            const val ERROR_UNAUTHORIZED = "unauthorized"
            const val ERROR_OFFLINE = "offline"
            private val json = Json { ignoreUnknownKeys = true }

            /** `review/last-run.json` → `time` (ISO-8601 with offset, ops/claude-review-prompt.md). */
            fun runTime(text: String): Long? = try {
                val o = json.parseToJsonElement(text).jsonObject
                val t = (o["time"] ?: o["runAt"])?.jsonPrimitive?.content ?: return null
                OffsetDateTime.parse(t).toInstant().toEpochMilli()
            } catch (_: DateTimeParseException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }
