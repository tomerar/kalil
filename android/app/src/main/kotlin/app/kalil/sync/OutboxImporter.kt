package app.kalil.sync

import app.kalil.claude.ClaudeActions
import app.kalil.core.model.MessagePriority
import app.kalil.core.model.MessageType
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.ClaudeMessageEntity
import app.kalil.data.repo.DayClock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pulls Claude's messages from `outbox/<date>/<id>.json` (T054, contract › Message file):
 * parses and validates each new file, stores it as a claude_message (state NEW), and deletes
 * imported date folders older than [KEEP_DAYS] days (the one exception to path ownership the
 * contract gives the app). Invalid files are skipped and logged — never crash a sync.
 */
@Singleton
class OutboxImporter
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
    ) : PullStep {
        /** SM-D-16: imports messages and deletes old outbox folders — only on an adopted phone. */
        override val writes: Boolean get() = true

        override suspend fun run(client: GitHubClient): GitHubResult<Unit> = try {
            val dirs = client.listOrEmpty(OUTBOX).filter { it.second }.mapNotNull { date(it.first) }
            val now = clock.stamp()
            val today = LocalDate.parse(now.logicalDay)
            val known = db.claudeMessageDao().all().map { it.remoteId }.toMutableSet()
            // Every folder still there is imported first (a weekend offline must not lose messages,
            // review M6); known ids are skipped, so this costs one listing per folder.
            dirs.sorted().forEach { importDay(client, it, known, now.epochMillis) }
            cleanUp(client, dirs.filter { it < today.minusDays(KEEP_DAYS) })
            GitHubResult.Ok(Unit)
        } catch (e: GitHubException) {
            e.result
        }

        private suspend fun importDay(client: GitHubClient, day: LocalDate, known: MutableSet<String>, now: Long) {
            val names = client.listOrEmpty("$OUTBOX/$day").filter {
                !it.second && it.first.endsWith(".json")
            }.map { it.first }
            for (name in names.filter { it.removeSuffix(".json") !in known }) {
                val text = client.readOrNull("$OUTBOX/$day/$name") ?: continue
                val message = parse(text, now)?.takeIf { it.remoteId !in known }
                if (message == null) {
                    app.kalil.util.KLog.w(TAG, "skipped invalid outbox file $day/$name")
                } else {
                    db.claudeMessageDao().upsert(message)
                    known += message.remoteId
                }
            }
        }

        /** Deletes whole date folders older than [KEEP_DAYS]; a failure is retried on the next pull. */
        private suspend fun cleanUp(client: GitHubClient, stale: List<LocalDate>) {
            val files = stale.flatMap { day ->
                client.listOrEmpty("$OUTBOX/$day").filter {
                    !it.second
                }.map { RepoFile("$OUTBOX/$day/${it.first}", null) }
            }
            if (files.isEmpty()) return
            val r = client.commit(files, "app: clean outbox older than $KEEP_DAYS days")
            if (r !is GitHubResult.Ok) app.kalil.util.KLog.w(TAG, "outbox cleanup failed: $r")
        }

        private suspend fun GitHubClient.listOrEmpty(path: String): List<Pair<String, Boolean>> = when (
            val r = list(
                path,
            )
        ) {
            is GitHubResult.Ok -> r.value
            GitHubResult.NotFound, GitHubResult.NotModified -> emptyList()
            GitHubResult.Unauthorized -> throw GitHubException(GitHubResult.Unauthorized)
            is GitHubResult.Retry -> throw GitHubException(r)
        }

        private suspend fun GitHubClient.readOrNull(path: String): String? = when (val r = read(path)) {
            is GitHubResult.Ok -> String(r.value.first.bytes)
            GitHubResult.NotFound, GitHubResult.NotModified -> null
            GitHubResult.Unauthorized -> throw GitHubException(GitHubResult.Unauthorized)
            is GitHubResult.Retry -> throw GitHubException(r)
        }

        companion object {
            private const val TAG = "KalilOutbox"
            const val OUTBOX = "outbox"
            const val KEEP_DAYS = 14L
            private const val MAX_TITLE = 200
            private const val MAX_BODY = 4000
            private const val MAX_ID = 120
            private val SAFE_ID = Regex("[A-Za-z0-9][A-Za-z0-9._:+-]*")
            private val json = Json { ignoreUnknownKeys = true }

            private fun date(name: String): LocalDate? = try {
                LocalDate.parse(name)
            } catch (_: DateTimeParseException) {
                null
            }

            /** Validates one message file; null = invalid (missing fields, bad enum/time, oversized). */
            @Suppress("CyclomaticComplexMethod", "ComplexCondition") // flat field-by-field validation
            fun parse(text: String, importedAt: Long): ClaudeMessageEntity? = try {
                val o = json.parseToJsonElement(text).jsonObject
                // The id becomes a repo path (replies/<id>.json): a safe charset only (review M8).
                val id = o.str("id")?.takeIf { it.length <= MAX_ID && SAFE_ID.matches(it) && ".." !in it }
                val type = o.str("type")?.let { t -> MessageType.entries.firstOrNull { it.name == t } }
                val title = o.str("title")?.takeIf { it.isNotBlank() && it.length <= MAX_TITLE }
                val body = o.str("bodyMd")?.takeIf { it.length <= MAX_BODY }
                val deliverAt = o.str("deliverAt")?.let(::instant)
                if (id == null || type == null || title == null || body == null || deliverAt == null) {
                    null
                } else {
                    val expiresAt = o.str("expiresAt")?.let { instant(it) ?: return null }
                    ClaudeMessageEntity(
                        id = DayClock.newId(),
                        createdAt = importedAt,
                        updatedAt = importedAt,
                        remoteId = id,
                        type = type,
                        priority = o.str("priority")?.let { p -> MessagePriority.entries.firstOrNull { it.name == p } }
                            ?: MessagePriority.NORMAL,
                        title = title,
                        bodyMd = body,
                        cardJson = o.obj("card")?.toString(),
                        deliverAt = deliverAt,
                        expiresAt = expiresAt?.takeIf { it > deliverAt },
                        dedupeKey = o.str("dedupeKey")?.takeIf { it.isNotBlank() } ?: id,
                        // basedOn (A3) travels with the proposal it qualifies.
                        proposedChangeJson = (o.obj("proposedChange") as? JsonObject)?.let { change ->
                            val basedOn = o.obj("basedOn")
                            if (basedOn == null) change else JsonObject(change + (ClaudeActions.BASED_ON to basedOn))
                        }?.toString(),
                        actionsJson = (o["actions"] as? JsonArray)?.toString() ?: "[]",
                        quickRepliesJson = (o["quickReplies"] as? JsonArray)?.toString() ?: "[]",
                    )
                }
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }

            private fun instant(s: String): Long? = try {
                OffsetDateTime.parse(s).toInstant().toEpochMilli()
            } catch (_: DateTimeParseException) {
                null
            }

            private fun JsonObject.str(key: String): String? =
                (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

            private fun JsonObject.obj(key: String): JsonElement? = (this[key] as? JsonObject)?.takeIf {
                it != JsonNull
            }
        }
    }
