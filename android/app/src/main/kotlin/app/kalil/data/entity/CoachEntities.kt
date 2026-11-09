package app.kalil.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.kalil.core.model.CoachNoteSource
import app.kalil.core.model.MessageFeedback
import app.kalil.core.model.MessageOutcome
import app.kalil.core.model.MessagePriority
import app.kalil.core.model.MessageState
import app.kalil.core.model.MessageType
import app.kalil.core.model.Versioned
import kotlinx.serialization.Serializable

/** Claude outbox message (contracts/data-repo-layout.md › Message file) + local state/outcome (FR-086). */
@Serializable
@Entity(tableName = "claude_message", indices = [Index("remoteId", unique = true), Index("dedupeKey")])
data class ClaudeMessageEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val remoteId: String,
    val type: MessageType,
    val priority: MessagePriority = MessagePriority.NORMAL,
    val title: String,
    val bodyMd: String,
    val cardJson: String? = null,
    val deliverAt: Long,
    val expiresAt: Long? = null,
    val dedupeKey: String,
    val proposedChangeJson: String? = null,
    /** JSON arrays from the message file. */
    val actionsJson: String = "[]",
    val quickRepliesJson: String = "[]",
    val state: MessageState = MessageState.NEW,
    val feedback: MessageFeedback? = null,
    val replyText: String? = null,
    val notifiedAt: Long? = null,
    val actedAt: Long? = null,
    val outcome: MessageOutcome? = null,
) : Versioned

@Serializable
@Entity(tableName = "weekly_summary", indices = [Index("weekStart")])
data class WeeklySummaryEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val weekStart: String,
    val statsJson: String,
    val narrative: String? = null,
    val generatedAt: Long,
    /** v3 (SM-T-17): when its notification was posted — post first, then mark (idempotent). */
    val noticePostedAt: Long? = null,
) : Versioned

@Serializable
@Entity(tableName = "coach_note")
data class CoachNoteEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val source: CoachNoteSource,
    val content: String,
    val fetchedAt: Long,
    val repoSha: String? = null,
) : Versioned
