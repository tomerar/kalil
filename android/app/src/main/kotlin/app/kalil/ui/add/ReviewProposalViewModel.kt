package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.food.HiddenFat
import app.kalil.core.food.NutritionItem
import app.kalil.core.food.NutritionValidator
import app.kalil.core.food.PortionMath
import app.kalil.core.food.roundKcal
import app.kalil.core.model.AiStatus
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.ConfirmOutcome
import app.kalil.data.repo.EntryWithItems
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.food.UndoEvents
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * An item on the review screen; [lowConfidence] highlights it for a closer look; [amount] is how Claude counted
 * it ("4 pieces"), shown under the name (003 T351).
 */
data class ReviewItem(
    val item: NutritionItem,
    val lowConfidence: Boolean,
    val matchedLibraryId: String?,
    val amount: ItemAmount? = null,
    /** T420b (G12, G13): a Claude drink item's code and volume — it also goes to the drinks diary. */
    val drink: String? = null,
    val ml: Double? = null,
    /** 006 A-14 / FR-B08: Claude's English name — learn() keeps it as an alias of the food. */
    val nameEn: String? = null,
    /** 007 A-18: swapped for a bank food (promoted on Confirm); [matchedLibraryId] = swapped for his row. */
    val bankId: String? = null,
    /**
     * 007 A-18 (review R3): the whole item as Claude gave it before a swap (values, amount, English name, confidence
     * flag, match) — the editor's Undo puts it back as it was; null = not swapped.
     */
    val orig: ReviewItem? = null,
) {
    val swapped: Boolean get() = orig != null

    /** Shape + text badge (US-D4 #3); a mismatch flagged as low stays low. */
    val confidence: app.kalil.core.food.Confidence
        get() = if (lowConfidence) {
            app.kalil.core.food.Confidence.LOW
        } else {
            app.kalil.core.food.Confidence.of(
                item.confidence,
            )
        }
}

/** Claude's count of an item: [qty] of [unit] (`piece`, `g`, `ml`, `cup`, `tbsp`, `slice`, `serving`). */
data class ItemAmount(val qty: Double, val unit: String?)

/** SM-F-14: why Confirm wrote nothing — the meal changed (the latest is shown) or was deleted meanwhile. */
enum class ReviewNotice { CHANGED, GONE }

/**
 * C-11: LOADING = the entry isn't read yet (no "waiting for analysis" flash on old entries). 008 FR-E22 (D-75):
 * NEEDS_DETAILS = a photo waiting for details — PENDING (snap now) and FAILED (≤ 1.2) alike; never a spinner.
 */
enum class ReviewPhase { LOADING, NEEDS_DETAILS, PROPOSED }

data class ReviewUiState(
    val phase: ReviewPhase = ReviewPhase.LOADING,
    val photoPath: String? = null,
    val description: String? = null,
    val items: List<ReviewItem> = emptyList(),
    val hiddenFat: HiddenFat = HiddenFat.NONE,
    val slot: MealSlot = MealSlot.OTHER,
    val done: Boolean = false,
    val saving: Boolean = false,
    val notice: ReviewNotice? = null,
    /** 008 FR-E36: a photo waiting for details offers his rough sizes for its meal. */
    val sizes: List<app.kalil.core.day.SizeChip> = emptyList(),
) {
    /** RX3: rounded as the tray and Food show it (306.6 reads 307 everywhere). */
    val totalKcal: Int
        get() = (items.sumOf { it.item.kcal } + (PortionMath.hiddenFat(hiddenFat)?.kcal ?: 0.0)).roundKcal()
}

/**
 * Review screen (T044, ux-flows §3) — since D-52 only for proposals saved by Kalil ≤ 1.2 (photo analysis is gone).
 * Nothing is saved as CONFIRMED until Confirm (Constitution II).
 */
@HiltViewModel
class ReviewProposalViewModel
    @Inject
    constructor(
        handle: SavedStateHandle,
        private val food: FoodRepository,
        private val undo: UndoEvents,
        /** 008 FR-E36: the rough sizes (null in hand-built tests = none). */
        private val closeDay: app.kalil.day.CloseDaySource? = null,
    ) : ViewModel() {
        private val entryId: String = checkNotNull(handle["entryId"])
        private val _state = MutableStateFlow(ReviewUiState())
        val state: StateFlow<ReviewUiState> = _state.asStateFlow()
        private var initialized = false

        /** The version the screen shows; Confirm writes only over this one (SM-F-14). */
        private var shownVersion: Long? = null

        init {
            viewModelScope.launch {
                food.observe(entryId).collect { e ->
                    if (e == null || initialized) return@collect
                    if (e.entry.aiStatus == AiStatus.CONFIRMED) {
                        // BUG-021 (F28 I1): the screen came back after a process death, its Confirm already saved:
                        // it is done — a second Confirm would rewrite the items and learn every one twice.
                        initialized = true
                        _state.update { it.copy(done = true) }
                        return@collect
                    }
                    show(e)
                    // Edits start once the proposal is there; later DB updates must not wipe them.
                    initialized = true
                }
            }
        }

        private fun show(e: EntryWithItems, notice: ReviewNotice? = null) {
            shownVersion = e.version()
            val phase = when (e.entry.aiStatus) {
                AiStatus.PROPOSED -> ReviewPhase.PROPOSED
                AiStatus.CONFIRMED, AiStatus.NONE -> ReviewPhase.PROPOSED
                AiStatus.PENDING, AiStatus.FAILED -> ReviewPhase.NEEDS_DETAILS
            }
            _state.update {
                it.copy(
                    phase = phase,
                    photoPath = e.entry.photoPath,
                    description = e.entry.note,
                    slot = e.entry.mealSlot,
                    items = e.items.map { i ->
                        ReviewItem(
                            NutritionItem(i.name, i.grams, i.kcal, i.proteinG, i.carbsG, i.fatG, i.aiConfidence),
                            lowConfidence = (i.aiConfidence ?: 1.0) < NutritionValidator.LOW_CONFIDENCE_BELOW,
                            matchedLibraryId = i.libraryFoodId,
                        )
                    },
                    notice = notice,
                    saving = false,
                )
            }
            if (phase == ReviewPhase.NEEDS_DETAILS) {
                val source = closeDay ?: return
                viewModelScope.launch {
                    val sizes = source.read(e.entry.logicalDay).pending.firstOrNull { it.entryId == entryId }?.sizes
                    _state.update { it.copy(sizes = sizes.orEmpty()) }
                }
            }
        }

        /** 008 FR-E33: a size turns this photo into the estimate (the photo and its time kept); Undo on Today. */
        fun size(chip: app.kalil.core.day.SizeChip, name: String) = viewModelScope.launch {
            if (_state.value.done) return@launch
            food.estimatePending(entryId, chip.kcal.toDouble(), name)?.let { undo.emit(it) }
            _state.update { it.copy(done = true) }
        }

        fun changeGrams(index: Int, grams: Double) = _state.update { it.withGrams(index, grams) }

        /** Replaces an item with the owner's edit; changing only grams scales kcal and macros. */
        fun update(index: Int, edited: NutritionItem) = _state.update { it.withEdit(index, edited) }

        fun add(item: NutritionItem) = _state.update { it.withAdded(item) }

        fun remove(index: Int) = _state.update { it.without(index) }

        fun hiddenFat(amount: HiddenFat) = _state.update { it.copy(hiddenFat = amount) }

        fun slot(slot: MealSlot) = _state.update { it.copy(slot = slot) }

        /** 008 FR-E22: delete a photo waiting for details (soft delete with Undo; the file stays, D-40). */
        fun delete() = viewModelScope.launch {
            if (_state.value.done) return@launch
            food.softDeleteMany(listOf(entryId))?.let { undo.emit(it) }
            _state.update { it.copy(done = true) }
        }

        fun confirm(oilName: String) = viewModelScope.launch {
            val s = _state.value
            if (s.saving || s.done) return@launch // double tap
            val items = s.toNewItems(oilName)
            if (items.isEmpty()) return@launch
            _state.update { it.copy(saving = true) }
            // Owner tapped Confirm: final items replace the proposal, all remembered (FR-005) — one transaction,
            // NonCancellable (SM-F-09); its Undo puts the proposal back.
            val version = shownVersion ?: return@launch _state.update { it.copy(saving = false) }
            try {
                save(version, s, items)
            } catch (e: app.kalil.data.journal.DayClosedException) {
                // F1-06 (D-94): the day is closed — this screen's own ask; once reopened, the same Confirm finishes
                // the review. „ביטול“ leaves the review as it is.
                food.changes.dayLockAsks.instead(e) { save(version, s, items) }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }

        private suspend fun save(version: Long, s: ReviewUiState, items: List<app.kalil.data.repo.NewItem>) {
            when (val r = food.confirmProposal(entryId, version, s.slot, items)) {
                is ConfirmOutcome.Confirmed -> {
                    undo.emit(r.undo)
                    _state.update { it.copy(done = true, notice = null) }
                }
                // Never over a newer meal: show the latest, he checks it and confirms again.
                is ConfirmOutcome.Changed -> show(r.latest, ReviewNotice.CHANGED)
                ConfirmOutcome.Gone -> _state.update { it.copy(saving = false, notice = ReviewNotice.GONE) }
            }
        }
    }

// Shared by the photo review and the Claude meal review (003 T351): the owner's edits, never a guess.

internal fun ReviewUiState.withGrams(index: Int, grams: Double) = copy(
    // A new weight means Claude's count ("4 pieces") no longer holds.
    items = items.mapIndexed { i, r ->
        if (i == index) {
            val old = r.item.grams
            // T420b: a drink's volume follows its new weight (same ratio); no weight before = the volume stays.
            val ml = r.ml?.let { ml -> old?.takeIf { it > 0 }?.let { ml * grams / it } ?: ml }
            r.copy(item = PortionMath.scale(r.item, grams), amount = null, ml = ml)
        } else {
            r
        }
    },
)

internal fun ReviewUiState.withEdit(index: Int, edited: NutritionItem) = copy(
    items = items.mapIndexed { i, r ->
        if (i != index) return@mapIndexed r
        val old = r.item
        val gramsOnly = edited.grams != old.grams && edited.kcal == old.kcal && edited.grams != null
        val item = if (gramsOnly) PortionMath.scale(old, edited.grams!!).copy(name = edited.name) else edited
        r.copy(item = item, lowConfidence = false, amount = r.amount.takeIf { item == old })
    },
)

/**
 * 007 T529 (FR-M27, A-18): item [index] becomes his food ([libraryId]) or a bank food ([bankId]) with [item]'s values
 * (for the current amount); Claude's values are kept for the editor's Undo. Nothing is written before Confirm.
 */
internal fun ReviewUiState.withSwap(index: Int, item: NutritionItem, libraryId: String?, bankId: String?) = copy(
    items = items.mapIndexed { i, r ->
        if (i != index) {
            r
        } else {
            r.copy(
                item = item.copy(confidence = r.item.confidence),
                lowConfidence = false,
                matchedLibraryId = libraryId,
                bankId = bankId,
                orig = r.orig ?: r,
                amount = null,
                nameEn = null,
            )
        }
    },
)

/** A-18 (review R3): the editor's Undo — the item exactly as it was before the swap. */
internal fun ReviewUiState.withUnswap(index: Int) = copy(
    items = items.mapIndexed { i, r -> r.orig?.takeIf { i == index } ?: r },
)

internal fun ReviewUiState.withAdded(item: NutritionItem) =
    copy(items = items + ReviewItem(item, lowConfidence = false, matchedLibraryId = null))

internal fun ReviewUiState.without(index: Int) = copy(items = items.filterIndexed { i, _ -> i != index })

/** The items to save on Confirm: the reviewed ones (origin AI) plus the hidden-fat answer. */
internal fun ReviewUiState.toNewItems(oilName: String): List<NewItem> = items.map { r ->
    val i = r.item
    NewItem(
        i.name,
        i.grams,
        i.kcal,
        i.proteinG,
        i.carbsG,
        i.fatG,
        ItemOrigin.AI,
        i.confidence,
        r.matchedLibraryId ?: r.bankId?.let { app.kalil.food.BankFoods.promotedId(it) },
        // T420b: Claude's count ("4 piece") is saved with the grams, and a drink keeps its code and volume.
        qty = r.amount?.qty,
        unit = r.amount?.unit,
        drink = r.drink?.takeIf { r.ml != null },
        ml = r.ml?.takeIf { r.drink != null },
        nameEn = r.nameEn, // A-14: learn() keeps it as an alias
        // 007 A-18: a swapped item is his food (or a promoted bank food): never learned, one use counted
        picked = r.swapped,
    )
} + listOfNotNull(
    PortionMath.hiddenFat(hiddenFat, oilName)?.let {
        NewItem(it.name, it.grams, it.kcal, 0.0, 0.0, it.fatG, ItemOrigin.MANUAL)
    },
)
