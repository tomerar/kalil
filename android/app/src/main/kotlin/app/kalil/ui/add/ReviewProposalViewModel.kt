package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.food.HiddenFat
import app.kalil.core.food.NutritionItem
import app.kalil.core.food.NutritionValidator
import app.kalil.core.food.PortionMath
import app.kalil.core.model.AiStatus
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.food.AnalysisService
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** An item on the review screen; [lowConfidence] highlights it for a closer look. */
data class ReviewItem(val item: NutritionItem, val lowConfidence: Boolean, val matchedLibraryId: String?) {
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

enum class ReviewPhase { WAITING, PROPOSED, FAILED }

data class ReviewUiState(
    val phase: ReviewPhase = ReviewPhase.WAITING,
    val photoPath: String? = null,
    val description: String? = null,
    val items: List<ReviewItem> = emptyList(),
    val hiddenFat: HiddenFat = HiddenFat.NONE,
    val slot: MealSlot = MealSlot.OTHER,
    val done: Boolean = false,
    val saving: Boolean = false,
) {
    val totalKcal: Int get() = (items.sumOf { it.item.kcal } + (PortionMath.hiddenFat(hiddenFat)?.kcal ?: 0.0)).toInt()
}

/** Review screen (T044, ux-flows §3). Nothing is saved as CONFIRMED until Confirm (Constitution II). */
@HiltViewModel
class ReviewProposalViewModel
    @Inject
    constructor(
        handle: SavedStateHandle,
        private val food: FoodRepository,
        private val analysis: AnalysisService,
        private val undo: UndoEvents,
    ) : ViewModel() {
        private val entryId: String = checkNotNull(handle["entryId"])
        private val _state = MutableStateFlow(ReviewUiState())
        val state: StateFlow<ReviewUiState> = _state.asStateFlow()
        private var initialized = false

        init {
            viewModelScope.launch {
                food.observe(entryId).collect { e ->
                    if (e == null || initialized) return@collect
                    val phase = when (e.entry.aiStatus) {
                        AiStatus.PROPOSED -> ReviewPhase.PROPOSED
                        AiStatus.FAILED -> ReviewPhase.FAILED
                        AiStatus.CONFIRMED, AiStatus.NONE -> ReviewPhase.PROPOSED
                        AiStatus.PENDING -> ReviewPhase.WAITING
                    }
                    _state.update {
                        it.copy(
                            phase = phase,
                            photoPath = e.entry.photoPath,
                            description = e.entry.note,
                            slot = e.entry.mealSlot,
                            items = e.items.map { i ->
                                ReviewItem(
                                    NutritionItem(
                                        i.name,
                                        i.grams,
                                        i.kcal,
                                        i.proteinG,
                                        i.carbsG,
                                        i.fatG,
                                        i.aiConfidence,
                                    ),
                                    lowConfidence = (i.aiConfidence ?: 1.0) < NutritionValidator.LOW_CONFIDENCE_BELOW,
                                    matchedLibraryId = i.libraryFoodId,
                                )
                            },
                        )
                    }
                    // Edits start once the proposal is there; later DB updates must not wipe them.
                    if (phase != ReviewPhase.WAITING) initialized = true
                }
            }
        }

        fun changeGrams(index: Int, grams: Double) = _state.update { s ->
            s.copy(
                items = s.items.mapIndexed { i, r ->
                    if (i ==
                        index
                    ) {
                        r.copy(item = PortionMath.scale(r.item, grams))
                    } else {
                        r
                    }
                },
            )
        }

        /** Replaces an item with the owner's edit; changing only grams scales kcal and macros. */
        fun update(index: Int, edited: NutritionItem) = _state.update { s ->
            s.copy(
                items = s.items.mapIndexed { i, r ->
                    if (i != index) return@mapIndexed r
                    val old = r.item
                    val gramsOnly = edited.grams != old.grams && edited.kcal == old.kcal && edited.grams != null
                    val item = if (gramsOnly) {
                        PortionMath.scale(
                            old,
                            edited.grams!!,
                        ).copy(name = edited.name)
                    } else {
                        edited
                    }
                    r.copy(item = item, lowConfidence = false)
                },
            )
        }

        fun add(item: NutritionItem) = _state.update { s ->
            s.copy(items = s.items + ReviewItem(item, lowConfidence = false, matchedLibraryId = null))
        }

        fun remove(index: Int) = _state.update { s -> s.copy(items = s.items.filterIndexed { i, _ -> i != index }) }

        fun hiddenFat(amount: HiddenFat) = _state.update { it.copy(hiddenFat = amount) }

        fun slot(slot: MealSlot) = _state.update { it.copy(slot = slot) }

        fun confirm(oilName: String) = viewModelScope.launch {
            val s = _state.value
            if (s.saving || s.done) return@launch // double tap
            _state.update { it.copy(saving = true) }
            val items = s.items.map { r ->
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
                    r.matchedLibraryId,
                )
            } + listOfNotNull(
                PortionMath.hiddenFat(s.hiddenFat, oilName)?.let {
                    NewItem(it.name, it.grams, it.kcal, 0.0, 0.0, it.fatG, ItemOrigin.MANUAL)
                },
            )
            if (items.isEmpty()) return@launch
            analysis.confirm(entryId, items, s.slot)
            undo.emit(UndoEvent.Logged(entryId))
            _state.update { it.copy(done = true) }
        }
    }
