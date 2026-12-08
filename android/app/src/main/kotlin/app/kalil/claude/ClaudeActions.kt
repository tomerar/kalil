package app.kalil.claude

import app.kalil.core.claude.CorrectionStaleness
import app.kalil.core.food.NutritionItem
import app.kalil.core.food.NutritionValidator
import app.kalil.core.food.ValidationResult
import app.kalil.core.messages.MessageLifecycle
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MessageFeedback
import app.kalil.core.model.MessageOutcome
import app.kalil.core.model.MessageState
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.ClaudeMessageEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.food.LibraryRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Every writer of claude_message rows (owner reactions, the notifier) reads a row and writes it back:
 * two at once (reply + 👍, a reply while the notifier records an outcome) would overwrite each other.
 * One app-wide lock, one writer at a time.
 */
@Singleton
class ClaudeMessageLock
    @Inject
    constructor() {
        val mutex = Mutex()
    }

/** A Claude `proposedChange` (contract › Message file). Applied only after the owner's tap. */
sealed interface ProposedChange {
    val item: NutritionItem

    data class AddItem(val entryId: String, override val item: NutritionItem) : ProposedChange

    data class UpdateItem(val entryId: String, val itemId: String, override val item: NutritionItem) : ProposedChange

    data class UpdateLibraryFood(override val item: NutritionItem) : ProposedChange

    /** The meal this change touches (null for library changes). */
    val entryIdOrNull: String?
        get() = when (this) {
            is AddItem -> entryId
            is UpdateItem -> entryId
            is UpdateLibraryFood -> null
        }

    fun withItem(edited: NutritionItem): ProposedChange = when (this) {
        is AddItem -> copy(item = edited)
        is UpdateItem -> copy(item = edited)
        is UpdateLibraryFood -> copy(item = edited)
    }
}

/**
 * CLOSED = already accepted/dismissed, expired or superseded — nothing changes.
 * STALE: the meal changed after Claude looked — never applied silently (QA F07 M1).
 */
enum class AcceptResult { APPLIED, INVALID, ENTRY_GONE, NO_PROPOSAL, CLOSED, STALE }

/** A message the owner can still act on (not handled, not expired/superseded). */
fun ClaudeMessageEntity.isOpen(now: Long) =
    deletedAt == null &&
        (state == MessageState.NEW || state == MessageState.NOTIFIED || state == MessageState.READ) &&
        (expiresAt == null || expiresAt > now)

/**
 * The owner's reactions to Claude messages, shared by notification actions (T055) and the
 * Claude Feed (T056). Every reaction stamps actedAt + outcome (FR-086) so it is exported in
 * `replies/` and Claude can adapt. Proposals pass the same NutritionValidator as AI analysis.
 */
@Singleton
class ClaudeActions
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val food: FoodRepository,
        private val library: LibraryRepository,
        private val clock: Clock,
        private val writes: ClaudeMessageLock = ClaudeMessageLock(),
    ) {
        private val dao get() = db.claudeMessageDao()

        private val lock get() = writes.mutex

        suspend fun accept(messageId: String, edited: NutritionItem? = null): AcceptResult = lock.withLock {
            acceptLocked(messageId, edited)
        }

        private suspend fun acceptLocked(messageId: String, edited: NutritionItem?): AcceptResult {
            val m = dao.byId(messageId) ?: return AcceptResult.NO_PROPOSAL
            val proposal = parseProposal(m.proposedChangeJson)?.let { if (edited != null) it.withItem(edited) else it }
                ?: return AcceptResult.NO_PROPOSAL
            val valid = (NutritionValidator.validate(listOf(proposal.item), notFood = false) as? ValidationResult.Items)
                ?.takeIf { it.dropped.isEmpty() } ?: return AcceptResult.INVALID
            val item = valid.items.single().item
            val newItem =
                NewItem(item.name, item.grams, item.kcal, item.proteinG, item.carbsG, item.fatG, ItemOrigin.AI)
            // Re-checked inside the transaction: a second tap (feed + notification, double tap) or a
            // message that was dismissed/expired/superseded meanwhile never applies twice.
            return food.transaction {
                val current = dao.byId(messageId)
                if (current == null || !current.isOpen(clock.millis())) return@transaction AcceptResult.CLOSED
                // The owner (or another correction) changed this meal after the message arrived: Claude's
                // numbers may count something twice. Only an owner-edited Accept is taken as his choice.
                val entryId = proposal.entryIdOrNull
                val basedOn = basedOnUpdatedAt(current.proposedChangeJson, entryId)
                if (edited == null && entryId != null && changedSince(entryId, current.createdAt, basedOn)) {
                    return@transaction AcceptResult.STALE
                }
                val r = applyChange(proposal, newItem)
                if (r == AcceptResult.APPLIED) {
                    library.learn(newItem) // accepted corrections update the food library (US8 #2)
                    // SM-D-19 (G24): an edited accept is ACCEPTED + acceptedEdited in proposedChangeJson.
                    val json = if (edited == null) current.proposedChangeJson else edited(current)
                    val stamp = food.writeClock.stamp(current.updatedAt) // B1 (BUG-023): always pushed
                    dao.accept(current.id, from(MessageState.ACCEPTED), json, clock.millis(), stamp)
                }
                // The meal is gone: nothing left to accept — the message closes (T254, A11); a single-column
                // write, so a row that is gone stays gone (G24), stamped by the WriteClock (NEW-06).
                if (r == AcceptResult.ENTRY_GONE) dao.expire(current.id, food.writeClock.stamp(current.updatedAt))
                r
            }
        }

        /**
         * 014 T681 (FR-V42, ux-flows §13): an open correction whose meal changed after Claude looked — the same rule as
         * Accept ([changedSince]). Returns when Claude's data was from (`basedOn`, else the message's arrival), or null.
         */
        suspend fun staleSince(m: ClaudeMessageEntity): Long? {
            val entryId = parseProposal(m.proposedChangeJson)?.entryIdOrNull ?: return null
            val basedOn = basedOnUpdatedAt(m.proposedChangeJson, entryId)
            return if (changedSince(entryId, m.createdAt, basedOn)) basedOn ?: m.createdAt else null
        }

        /** Staleness rule lives in :core (T257, A3): exact with `basedOn`, time window without it. */
        private suspend fun changedSince(entryId: String, importedAt: Long, basedOn: Long?): Boolean {
            val e = food.get(entryId)?.takeIf { it.entry.deletedAt == null } ?: return false
            val lastChange = (listOf(e.entry.updatedAt) + e.items.map { it.updatedAt }).max()
            val meal = CorrectionStaleness.Meal(e.entry.createdAt, e.entry.updatedAt, lastChange)
            return CorrectionStaleness.isStale(meal, basedOn, importedAt)
        }

        private suspend fun applyChange(proposal: ProposedChange, newItem: NewItem): AcceptResult {
            when (proposal) {
                is ProposedChange.AddItem -> {
                    val e =
                        food.get(proposal.entryId)?.takeIf { it.entry.deletedAt == null }
                            ?: return AcceptResult.ENTRY_GONE
                    food.save(e.entry, e.items + newItem.toEntity(e.entry.id, clock.millis()))
                }
                is ProposedChange.UpdateItem -> {
                    val e =
                        food.get(proposal.entryId)?.takeIf { it.entry.deletedAt == null }
                            ?: return AcceptResult.ENTRY_GONE
                    val old = e.items.firstOrNull { it.id == proposal.itemId } ?: return AcceptResult.ENTRY_GONE
                    val updated = old.copy(
                        name = newItem.name,
                        grams = newItem.grams,
                        kcal = newItem.kcal,
                        proteinG = newItem.proteinG,
                        carbsG = newItem.carbsG,
                        fatG = newItem.fatG,
                    )
                    food.save(e.entry, e.items.map { if (it.id == old.id) updated else it })
                }
                is ProposedChange.UpdateLibraryFood -> Unit
            }
            return AcceptResult.APPLIED
        }

        /** Explicit "Dismiss" — a reaction, but tells Claude the suggestion didn't land. */
        suspend fun dismiss(messageId: String) = lock.withLock { dismissLocked(messageId) }

        private suspend fun dismissLocked(messageId: String) {
            // NEW-07 / SM-D-19: only an open message is dismissed — accepted and expired ones stay as they are.
            dao.byId(messageId)?.let { react(it, MessageState.DISMISSED, MessageOutcome.IGNORED) }
        }

        /**
         * Shown in the open feed: never notified later (review M4). Not an "acted" outcome by itself —
         * a notified message that is only seen still counts as ignored after 3 h.
         */
        suspend fun seen(ids: Collection<String>) = lock.withLock { seenLocked(ids) }

        private suspend fun seenLocked(ids: Collection<String>) {
            ids.mapNotNull { dao.byId(it) }.filter { it.state == MessageState.NEW || it.state == MessageState.NOTIFIED }
                .forEach {
                    // B1 (BUG-023): a read is always pushed; SM-D-13: one column, so nothing written meanwhile is lost.
                    dao.markRead(it.id, food.writeClock.stamp(it.updatedAt))
                }
        }

        suspend fun reply(messageId: String, text: String) = lock.withLock { replyLocked(messageId, text) }

        private suspend fun replyLocked(messageId: String, text: String) {
            val m = dao.byId(messageId) ?: return
            dao.reply(m.id, text.trim().take(MAX_REPLY), clock.millis(), food.writeClock.stamp(m.updatedAt))
        }

        suspend fun feedback(messageId: String, feedback: MessageFeedback) = lock.withLock {
            feedbackLocked(messageId, feedback)
        }

        private suspend fun feedbackLocked(messageId: String, feedback: MessageFeedback) {
            val m = dao.byId(messageId) ?: return
            dao.feedback(m.id, feedback.name, clock.millis(), food.writeClock.stamp(m.updatedAt))
        }

        /** Opened from the notification or read in the feed. */
        suspend fun opened(messageId: String) = lock.withLock { openedLocked(messageId) }

        private suspend fun openedLocked(messageId: String) {
            val m = dao.byId(messageId) ?: return
            if (m.state == MessageState.NEW || m.state == MessageState.NOTIFIED) {
                react(m, MessageState.READ, MessageOutcome.ACTED)
            }
        }

        /**
         * SM-D-13 / SM-D-19 (G7, G24): a single-column UPDATE from the states [MessageLifecycle.canMove] allows —
         * never a whole-row write of a row read earlier, never out of a closed state, never bringing back a row that is
         * gone.
         */
        private suspend fun react(m: ClaudeMessageEntity, state: MessageState, outcome: MessageOutcome) {
            val at = food.writeClock.stamp(m.updatedAt) // B1 (BUG-023): a reply/read is always pushed
            dao.react(m.id, from(state), state.name, outcome.name, clock.millis(), at)
        }

        /** The stored states a message may move to [to] from (writing the same state again is left out). */
        private fun from(to: MessageState): List<String> =
            MessageState.entries.filter { it != to && MessageLifecycle.canMove(it, to) }.map { it.name }

        /** proposedChangeJson + `acceptedEdited: true` (MessageLifecycle.ACCEPTED_EDITED). */
        private fun edited(m: ClaudeMessageEntity): String? {
            val o = runCatching { m.proposedChangeJson?.let { json.parseToJsonElement(it).jsonObject } }.getOrNull()
                ?: return m.proposedChangeJson
            return JsonObject(o + (MessageLifecycle.ACCEPTED_EDITED to JsonPrimitive(true))).toString()
        }

        companion object {
            private const val MAX_REPLY = 500

            /** Key under which the importer keeps the message's `basedOn` inside proposedChangeJson. */
            const val BASED_ON = "basedOn"
            private val json = Json { ignoreUnknownKeys = true }

            /** `basedOn.entryUpdatedAt` when it names the same meal as the proposal (A3). */
            fun basedOnUpdatedAt(text: String?, entryId: String?): Long? = try {
                val o = text?.let { json.parseToJsonElement(it).jsonObject }?.get(BASED_ON) as? JsonObject
                o?.takeIf { it.str("entryId") == entryId }?.num("entryUpdatedAt")?.toLong()
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }

            fun parseProposal(text: String?): ProposedChange? = try {
                text?.let { json.parseToJsonElement(it).jsonObject }?.let(::proposal)
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }

            private fun proposal(o: JsonObject): ProposedChange? {
                val item = (o["item"] as? JsonObject)?.let(::item) ?: return null
                val entryId = o.str("entryId")
                val itemId = o.str("itemId")
                return when (o.str("op")) {
                    "ADD_ITEM" -> entryId?.let { ProposedChange.AddItem(it, item) }
                    "UPDATE_ITEM" -> if (entryId != null &&
                        itemId != null
                    ) {
                        ProposedChange.UpdateItem(entryId, itemId, item)
                    } else {
                        null
                    }
                    "UPDATE_LIBRARY_FOOD" -> ProposedChange.UpdateLibraryFood(item)
                    else -> null
                }
            }

            private fun item(o: JsonObject): NutritionItem? {
                val name = o.str("name") ?: return null
                val kcal = o.num("kcal") ?: return null
                return NutritionItem(
                    name = name,
                    grams = o.num("grams"),
                    kcal = kcal,
                    proteinG = o.num("proteinG") ?: 0.0,
                    carbsG = o.num("carbsG") ?: 0.0,
                    fatG = o.num("fatG") ?: 0.0,
                    confidence = null,
                )
            }

            private fun JsonObject.str(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

            private fun JsonObject.num(key: String) = (this[key] as? JsonPrimitive)?.takeIf {
                !it.isString
            }?.doubleOrNull
        }
    }
