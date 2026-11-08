package app.kalil.claude

import app.kalil.core.food.NutritionItem
import app.kalil.core.food.NutritionValidator
import app.kalil.core.food.ValidationResult
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MessageFeedback
import app.kalil.core.model.MessageOutcome
import app.kalil.core.model.MessageState
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.ClaudeMessageEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.food.LibraryRepository
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** A Claude `proposedChange` (contract › Message file). Applied only after the owner's tap. */
sealed interface ProposedChange {
    val item: NutritionItem

    data class AddItem(val entryId: String, override val item: NutritionItem) : ProposedChange

    data class UpdateItem(val entryId: String, val itemId: String, override val item: NutritionItem) : ProposedChange

    data class UpdateLibraryFood(override val item: NutritionItem) : ProposedChange

    fun withItem(edited: NutritionItem): ProposedChange = when (this) {
        is AddItem -> copy(item = edited)
        is UpdateItem -> copy(item = edited)
        is UpdateLibraryFood -> copy(item = edited)
    }
}

enum class AcceptResult { APPLIED, INVALID, ENTRY_GONE, NO_PROPOSAL }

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
    ) {
        private val dao get() = db.claudeMessageDao()

        suspend fun accept(messageId: String, edited: NutritionItem? = null): AcceptResult {
            val m = dao.byId(messageId) ?: return AcceptResult.NO_PROPOSAL
            val proposal = parseProposal(m.proposedChangeJson)?.let { if (edited != null) it.withItem(edited) else it }
                ?: return AcceptResult.NO_PROPOSAL
            val valid = (NutritionValidator.validate(listOf(proposal.item), notFood = false) as? ValidationResult.Items)
                ?.takeIf { it.dropped.isEmpty() } ?: return AcceptResult.INVALID
            val item = valid.items.single().item
            val newItem =
                NewItem(item.name, item.grams, item.kcal, item.proteinG, item.carbsG, item.fatG, ItemOrigin.AI)
            val result = food.transaction {
                when (proposal) {
                    is ProposedChange.AddItem -> {
                        val e =
                            food.get(proposal.entryId)?.takeIf { it.entry.deletedAt == null }
                                ?: return@transaction AcceptResult.ENTRY_GONE
                        food.save(e.entry, e.items + newItem.toEntity(e.entry.id, clock.millis()))
                    }
                    is ProposedChange.UpdateItem -> {
                        val e =
                            food.get(proposal.entryId)?.takeIf { it.entry.deletedAt == null }
                                ?: return@transaction AcceptResult.ENTRY_GONE
                        val old =
                            e.items.firstOrNull { it.id == proposal.itemId }
                                ?: return@transaction AcceptResult.ENTRY_GONE
                        val updated = old.copy(
                            name = item.name,
                            grams = item.grams,
                            kcal = item.kcal,
                            proteinG = item.proteinG,
                            carbsG = item.carbsG,
                            fatG = item.fatG,
                        )
                        food.save(e.entry, e.items.map { if (it.id == old.id) updated else it })
                    }
                    is ProposedChange.UpdateLibraryFood -> Unit
                }
                library.learn(newItem) // accepted corrections update the food library (US8 #2)
                AcceptResult.APPLIED
            }
            if (result == AcceptResult.APPLIED) react(m, MessageState.ACCEPTED, MessageOutcome.ACTED)
            return result
        }

        /** Explicit "Dismiss" — a reaction, but tells Claude the suggestion didn't land. */
        suspend fun dismiss(messageId: String) {
            dao.byId(messageId)?.let { react(it, MessageState.DISMISSED, MessageOutcome.IGNORED) }
        }

        suspend fun reply(messageId: String, text: String) {
            val m = dao.byId(messageId) ?: return
            react(m.copy(replyText = text.trim().take(MAX_REPLY)), m.state.atLeastRead(), MessageOutcome.ACTED)
        }

        suspend fun feedback(messageId: String, feedback: MessageFeedback) {
            val m = dao.byId(messageId) ?: return
            react(m.copy(feedback = feedback), m.state.atLeastRead(), MessageOutcome.ACTED)
        }

        /** Opened from the notification or read in the feed. */
        suspend fun opened(messageId: String) {
            val m = dao.byId(messageId) ?: return
            if (m.state == MessageState.NEW || m.state == MessageState.NOTIFIED) {
                react(m, MessageState.READ, MessageOutcome.ACTED)
            }
        }

        private suspend fun react(m: ClaudeMessageEntity, state: MessageState, outcome: MessageOutcome) {
            val now = clock.millis()
            dao.upsert(m.copy(state = state, outcome = outcome, actedAt = m.actedAt ?: now, updatedAt = now))
        }

        private fun MessageState.atLeastRead() =
            if (this == MessageState.NEW || this == MessageState.NOTIFIED) MessageState.READ else this

        companion object {
            private const val MAX_REPLY = 500
            private val json = Json { ignoreUnknownKeys = true }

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
