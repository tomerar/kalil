package app.kalil.ai

import app.kalil.core.food.DroppedItem
import app.kalil.core.food.ValidatedItem
import app.kalil.core.model.MealSlot

/** One of the owner's foods sent as a few-shot hint (contracts/ai-food-analysis.md › Request). */
data class LibraryHint(
    val id: String,
    val name: String,
    val servingGrams: Double?,
    val kcal: Double,
    val p: Double,
    val c: Double,
    val f: Double,
)

data class FoodRequest(
    val photoJpeg: ByteArray? = null,
    val text: String? = null,
    /** "en-US" or "he-IL" — answers in the app language (FR-070, P0-06). */
    val locale: String,
    val mealSlot: MealSlot,
    val localTime: String,
    val hints: List<LibraryHint> = emptyList(),
    /** Whole-call budget (G10): photos 45 s by default, text 30 s; the settings test passes 25 s (G6). */
    val timeoutMs: Long? = null,
    /** T341 (settings test only): on a timeout, try one faster model inside the same budget. */
    val fasterOnTimeout: Boolean = false,
) {
    init {
        require(photoJpeg != null || !text.isNullOrBlank()) { "photo or text required" }
    }
}

/** A validated AI item plus the extra contract fields. */
data class ProposedItem(val validated: ValidatedItem, val nameEn: String?, val matchedLibraryId: String?) {
    val item get() = validated.item
    val flags get() = validated.flags
}

/** Result of analysing food. Nothing here is saved until the owner confirms (Constitution II). */
sealed interface FoodAnalysis {
    data class Proposal(
        val items: List<ProposedItem>,
        val dropped: List<DroppedItem>,
        val hiddenFatLikely: Boolean,
        val notes: String,
    ) : FoodAnalysis

    data object NoFood : FoodAnalysis

    /** Output did not match the schema — rejected, never guessed at. */
    data class Invalid(val reason: String) : FoodAnalysis
}

/**
 * What exactly went wrong (003 G1/G9): the kind, the model, Google's HTTP code and `status`, a short redacted
 * message, and how long it took. Never the key, never the image.
 */
data class AiFailure(
    val kind: app.kalil.core.ai.AiFailureKind,
    val model: String,
    val httpCode: Int? = null,
    val status: String? = null,
    val message: String = "",
    val ms: Long = 0,
) {
    /** "QUOTA_TODAY · HTTP 429 · RESOURCE_EXHAUSTED" — the "פרטים" line (G9). */
    fun details(): String = listOfNotNull(kind.name, httpCode?.let { "HTTP $it" }, status).joinToString(" · ")
}

sealed interface AiResult<out T> {
    data class Ok<T>(val value: T) : AiResult<T>

    /** Try later (timeout, no network, quota today, rate limit, 5xx): the entry stays PENDING (FR-006, G8). */
    data class Retryable(val reason: String, val failure: AiFailure? = null) : AiResult<Nothing>

    /** Won't succeed without the owner (no/invalid key, AI off, not in the free tier, model gone). */
    data class Fatal(val reason: FatalReason, val failure: AiFailure? = null) : AiResult<Nothing>
}

enum class FatalReason { NO_KEY, BAD_KEY, AI_OFF, BAD_REQUEST, NOT_IN_FREE_TIER, MODEL_NOT_FOUND }

/** The single AI entry point (Constitution "AiProvider"); swap vendors without touching features. */
interface AiProvider {
    suspend fun analyzeFood(request: FoodRequest): AiResult<FoodAnalysis>

    /**
     * Plain-text coach answer (T089, FR-062): [system] rules + [context] (deterministic data) +
     * the conversation so far. Text only — the coach can't change any data.
     */
    suspend fun chat(system: String, context: String, history: List<ChatTurn>): AiResult<String> =
        AiResult.Fatal(FatalReason.BAD_REQUEST)

    /** Models the key can use for this app (003 G7: the Advanced picker). */
    suspend fun listModels(): AiResult<List<String>> = AiResult.Fatal(FatalReason.BAD_REQUEST)
}

/** One message in the coach chat; the last one is the owner's new question. */
data class ChatTurn(val fromOwner: Boolean, val text: String)
