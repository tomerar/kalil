package app.kalil.sync

import app.kalil.backup.DataMutex
import app.kalil.backup.DataMutexTimeout
import app.kalil.core.model.CoachNoteSource
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.CoachNoteEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.Stamp
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

    /** GitHub already has data this install never restored: the owner picks Restore or Replace (review H1). */
    data object NeedsChoice : SyncOutcome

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
        private val adoption: app.kalil.data.local.DeviceLocalStore,
        /** G7: the one lock for backup, restore and push (the same singleton BackupService holds). */
        private val dataMutex: DataMutex = DataMutex(),
    ) {
        /** One sync at a time: concurrent pushes could write older files over newer ones (review M7). */
        private val lock = Mutex()

        private suspend fun client(): GitHubClient? {
            val repo = settings.current().dataRepo ?: return null
            val token = secrets.get(SecretKey.GITHUB_TOKEN) ?: return null
            return clients.create(token, repo)
        }

        suspend fun push(): SyncOutcome = lock.withLock {
            val repo = settings.current().dataRepo ?: return SyncOutcome.NotConfigured
            val client = client() ?: return SyncOutcome.NotConfigured
            if (!adoption.isAdopted(repo)) {
                when (val r = client.list(SNAPSHOT_DIR)) {
                    GitHubResult.NotFound -> adoption.adopt(repo) // nothing there yet: this phone starts it
                    is GitHubResult.Ok -> {
                        // GitHub already holds data this install never restored: never overwrite it silently.
                        settings.recordSyncError(ERROR_REMOTE_EXISTS)
                        return SyncOutcome.NeedsChoice
                    }
                    else -> return fail(r)
                }
            }
            val now = clock.stamp()
            // G7 (SM-D-09): cursor + export read together, one read transaction, under DataMutex; the upload
            // runs after it is released.
            val (since, exported) = try {
                dataMutex.withLock("push") { adoption.pushCursor().let { it to exporter.export(it) } }
            } catch (_: DataMutexTimeout) {
                return SyncOutcome.Retry // B20: WorkManager tries again
            }
            val files = try {
                withoutClaudeEdits(client, exported)
            } catch (e: GitHubException) {
                return fail(e.result) // try the whole push again later; the cursor doesn't move
            }
            if (files.isEmpty()) return SyncOutcome.Done
            upload(client, files, now)?.let { return it }
            val snapshot = files.any { it.path == DataRepoExporter.SNAPSHOT }
            // G7: re-lock, then compare-and-set — a restore that reset the cursor meanwhile wins (SM-D-07).
            try {
                dataMutex.withLock("push-cursor") { adoption.advancePushCursor(since, now.epochMillis, snapshot) }
            } catch (_: DataMutexTimeout) {
                return SyncOutcome.Retry // the files land again next time: commits are idempotent
            }
            settings.recordPush(now.epochMillis)
            return SyncOutcome.Done
        }

        /** A weekly summary is written once; after that Claude may edit it — never overwritten (review M1). */
        private suspend fun withoutClaudeEdits(client: GitHubClient, files: List<RepoFile>): List<RepoFile> =
            files.filter { f ->
                if (!f.path.startsWith(DataRepoExporter.WEEKLY_PREFIX)) return@filter true
                when (val r = client.read(f.path)) {
                    GitHubResult.NotFound -> true
                    is GitHubResult.Ok, GitHubResult.NotModified -> false
                    GitHubResult.Unauthorized -> throw GitHubException(GitHubResult.Unauthorized)
                    is GitHubResult.Retry -> throw GitHubException(r)
                }
            }

        /** Big first pushes (all days + photos) go in several commits; null = all landed, else the failure. */
        private suspend fun upload(client: GitHubClient, files: List<RepoFile>, now: Stamp): SyncOutcome? {
            val time = DataRepoExporter.hhmm(
                app.kalil.core.logicalday.LogicalDay.minuteOfDay(now.epochMillis, now.tzOffsetMin),
            )
            for (batch in batches(files)) {
                val r = client.commit(batch, "app: ${now.logicalDay} $time — ${batch.size} files")
                if (r !is GitHubResult.Ok) return fail(r)
            }
            return null
        }

        /** Owner chose "Use this phone's data" after [SyncOutcome.NeedsChoice]. */
        suspend fun adoptAndReplace() {
            settings.current().dataRepo?.let { adoption.adopt(it) }
            // SM-D-07: GitHub gets this phone's whole data again (deleted meals leave GitHub too).
            adoption.clearPushCursors()
        }

        suspend fun pull(): SyncOutcome = lock.withLock {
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
            GitHubResult.NotFound -> {
                // Wrong repo name, or the token can't see it (review L2) — the owner fixes Settings.
                settings.recordSyncError(ERROR_REPO_NOT_FOUND)
                SyncOutcome.Unauthorized
            }
            else -> {
                app.kalil.util.KLog.w(TAG, "sync failed: $r")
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
            const val ERROR_REPO_NOT_FOUND = "repo_not_found"
            const val ERROR_REMOTE_EXISTS = "remote_exists"
            private const val SNAPSHOT_DIR = "snapshot"
            private const val MAX_BATCH_BYTES = 10L * 1024 * 1024
            private const val MAX_BATCH_FILES = 200

            /** Splits a push into commits of ≤ 10 MB / 200 files (WorkManager's 10-min limit, review L3). */
            fun batches(files: List<RepoFile>): List<List<RepoFile>> {
                val out = mutableListOf<MutableList<RepoFile>>()
                var bytes = 0L
                for (f in files) {
                    val size = f.bytes?.size?.toLong() ?: 0L
                    if (out.isEmpty() || out.last().size >= MAX_BATCH_FILES || bytes + size > MAX_BATCH_BYTES) {
                        out += mutableListOf<RepoFile>()
                        bytes = 0
                    }
                    out.last() += f
                    bytes += size
                }
                return out
            }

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
