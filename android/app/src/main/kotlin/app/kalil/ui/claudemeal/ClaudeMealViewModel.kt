package app.kalil.ui.claudemeal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.claude.ClaudeMealInbox
import app.kalil.core.claude.ClaudeMealParse
import app.kalil.core.claude.ClaudeMealParser
import app.kalil.core.claude.ClaudeMealTime
import app.kalil.core.food.HiddenFat
import app.kalil.core.food.NutritionItem
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.settings.SettingsStore
import app.kalil.food.UndoEvents
import app.kalil.ui.add.ItemAmount
import app.kalil.ui.add.ReviewItem
import app.kalil.ui.add.ReviewPhase
import app.kalil.ui.add.ReviewUiState
import app.kalil.ui.add.toNewItems
import app.kalil.ui.add.withAdded
import app.kalil.ui.add.withEdit
import app.kalil.ui.add.withGrams
import app.kalil.ui.add.without
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Why a shared/pasted answer can't be reviewed — each one is said plainly, with a way forward (P3). */
enum class ClaudeMealProblem {
    /** Nothing came in (empty share or an empty clipboard). */
    NOTHING,

    /** Text without a `kalil` block — e.g. Claude asked a question first. */
    NO_BLOCK,

    /** A link to the chat was shared instead of the answer. */
    LINK_ONLY,

    /** The block is cut off / not JSON. */
    CUT_OFF,

    /** No item could be used. */
    NO_ITEMS,

    /** Made by a newer skill version — Kalil must be updated. */
    NEWER_VERSION,

    /** This exact meal was already logged (T352) — "add again" is offered. */
    ALREADY_ADDED,
}

data class ClaudeMealUiState(
    val loading: Boolean = true,
    val problem: ClaudeMealProblem? = null,
    val review: ReviewUiState = ReviewUiState(phase = ReviewPhase.PROPOSED),
    /** "13:10" when Claude said when he ate; null = now. */
    val eatenAtMinute: Int? = null,
    /** That time was yesterday (he shares after midnight) — said in words, with "it was now" (review M3). */
    val eatenYesterday: Boolean = false,
    /** Items Claude listed with numbers that don't make sense — left out, said on the screen. */
    val droppedCount: Int = 0,
    /** Their names, so he can add them himself (re-audit C-09). */
    val droppedNames: List<String> = emptyList(),
    /** DR-23: Claude already counted oil/sauce it assumed — say so; no extra fat is pre-selected. */
    val fatIncluded: Boolean = false,
    /** T408 (L9): the earlier day it goes to (yyyy-MM-dd), chosen on Today before going to Claude; null = now. */
    val day: String? = null,
)

/** One reviewed item as the owner left it (SM-F-10: kept in the saved state across a trip to the Claude app). */
@kotlinx.serialization.Serializable
internal data class SavedItem(
    val name: String,
    val grams: Double?,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val confidence: Double?,
    val lowConfidence: Boolean,
    val matchedLibraryId: String?,
    val qty: Double?,
    val unit: String?,
) {
    fun toReview() = ReviewItem(
        NutritionItem(name, grams, kcal, proteinG, carbsG, fatG, confidence),
        lowConfidence,
        matchedLibraryId,
        qty?.let { ItemAmount(it, unit) },
    )

    companion object {
        fun of(r: ReviewItem) = r.item.let {
            SavedItem(
                it.name,
                it.grams,
                it.kcal,
                it.proteinG,
                it.carbsG,
                it.fatG,
                it.confidence,
                r.lowConfidence,
                r.matchedLibraryId,
                r.amount?.qty,
                r.amount?.unit,
            )
        }
    }
}

/** The whole review form (SM-F-10): items, slot, hidden fat, when he ate, and "add again". */
@kotlinx.serialization.Serializable
internal data class SavedMealForm(
    val items: List<SavedItem>,
    val slot: MealSlot,
    val hiddenFat: HiddenFat,
    val eatenAt: Long,
    val eatenAtMinute: Int?,
    val eatenYesterday: Boolean,
    val duplicateOk: Boolean,
)

/**
 * 003 T351 "ארוחה מ-Claude" (contracts/claude-meal-share.md): the answer from Share / clipboard / paste →
 * the editable review (slot and time prefilled, totals by the app, low-confidence items marked) → Confirm.
 * Nothing is written before Confirm (Constitution II); the fingerprint stops a second import (T352).
 */
@HiltViewModel
class ClaudeMealViewModel
    @Inject
    constructor(
        private val handle: SavedStateHandle,
        private val inbox: ClaudeMealInbox,
        private val food: FoodRepository,
        private val settings: SettingsStore,
        private val clock: DayClock,
        private val undo: UndoEvents,
    ) : ViewModel() {
        private val _state = MutableStateFlow(ClaudeMealUiState())
        val state: StateFlow<ClaudeMealUiState> = _state.asStateFlow()
        private var meal: ClaudeMealParse.Meal? = null
        private var eatenAt: Long = clock.nowMillis()

        /** The meal's id, made once and kept in the saved state: Confirm logs it once (SM-F-05, SM-F-09). */
        private val entryId: String = handle.get<String>(ENTRY_ID) ?: DayClock.newId().also { handle[ENTRY_ID] = it }

        /** T408: the earlier day (kept with the screen, like the answer); null = now. */
        private val day: String? = handle.get<String>(DAY)
            ?: inbox.takeDayHint(clock.nowMillis())?.also { handle[DAY] = it }

        init {
            _state.update { it.copy(day = day) }
            // Saved with the screen: the answer survives process death; the inbox hands it over only once.
            // Review M6: only the end is kept (the last block wins, and a whole shared chat could exceed a Bundle).
            val text = handle.get<String>(TEXT) ?: inbox.take()?.takeLast(MAX_SAVED_CHARS)?.also { handle[TEXT] = it }
            viewModelScope.launch { load(text.orEmpty()) }
        }

        private suspend fun load(text: String) {
            val problem = when (val r = ClaudeMealParser.parse(text)) {
                is ClaudeMealParse.Meal -> {
                    meal = r
                    show(r)
                    restoreForm()
                    if (!duplicateOk && imported(r.fingerprint)) ClaudeMealProblem.ALREADY_ADDED else null
                }
                ClaudeMealParse.NoBlock -> when {
                    text.isBlank() -> ClaudeMealProblem.NOTHING
                    LINK.matches(text.trim()) -> ClaudeMealProblem.LINK_ONLY
                    else -> ClaudeMealProblem.NO_BLOCK
                }
                ClaudeMealParse.NewerVersion -> ClaudeMealProblem.NEWER_VERSION
                is ClaudeMealParse.Invalid -> when (r.problem) {
                    ClaudeMealParse.Problem.NOT_JSON -> ClaudeMealProblem.CUT_OFF
                    ClaudeMealParse.Problem.NO_ITEMS -> ClaudeMealProblem.NO_ITEMS
                }
            }
            _state.update { it.copy(loading = false, problem = problem) }
        }

        private suspend fun show(m: ClaudeMealParse.Meal) {
            val now = clock.nowMillis()
            eatenAt = ClaudeMealTime.eatenAt(m.minuteOfDay, now, clock.zone())
            val yesterday = clock.stamp(eatenAt).logicalDay != clock.stamp(now).logicalDay
            // Claude's slot → the meal he picked before going to Claude (C-06) → the meal window → snack.
            val hinted = inbox.takeMealHint(now)?.let { h -> MealSlot.entries.firstOrNull { it.name == h } }
            val slot = m.slot ?: hinted ?: food.slotAt(eatenAt).takeUnless { it == MealSlot.OTHER } ?: MealSlot.SNACK
            _state.update {
                it.copy(
                    eatenAtMinute = m.minuteOfDay,
                    eatenYesterday = yesterday,
                    fatIncluded = m.hiddenFatLikely,
                    droppedCount = m.dropped.size,
                    droppedNames = m.dropped.map { it.item.name }.filter { it.isNotBlank() },
                    review = ReviewUiState(
                        phase = ReviewPhase.PROPOSED,
                        description = m.notes.ifBlank { null },
                        slot = slot,
                        items = m.items.map { i ->
                            ReviewItem(
                                i.item,
                                i.lowConfidence,
                                matchedLibraryId = null,
                                i.qty?.let {
                                    ItemAmount(it, i.unit)
                                },
                            )
                        },
                    ),
                )
            }
        }

        private var duplicateOk = false

        /** G9: a live entry from this block in the last 24 h, or a 1.3 import still in the legacy set. */
        private suspend fun imported(fingerprint: String): Boolean =
            food.importedEntry(fingerprint) != null || fingerprint in settings.legacyClaudeImported(clock.nowMillis())

        /** SM-F-10: the edits he made before a trip to Claude (or a process kill) come back. */
        private fun restoreForm() {
            val saved = handle.get<String>(FORM)?.let {
                runCatching { json.decodeFromString<SavedMealForm>(it) }.getOrNull()
            } ?: return
            eatenAt = saved.eatenAt
            duplicateOk = saved.duplicateOk
            _state.update {
                it.copy(
                    eatenAtMinute = saved.eatenAtMinute,
                    eatenYesterday = saved.eatenYesterday,
                    review = it.review.copy(
                        items = saved.items.map(SavedItem::toReview),
                        slot = saved.slot,
                        hiddenFat = saved.hiddenFat,
                    ),
                )
            }
        }

        private fun saveForm() {
            val st = _state.value
            handle[FORM] = json.encodeToString(
                SavedMealForm(
                    st.review.items.map(SavedItem::of),
                    st.review.slot,
                    st.review.hiddenFat,
                    eatenAt,
                    st.eatenAtMinute,
                    st.eatenYesterday,
                    duplicateOk,
                ),
            )
        }

        /** "Add again" on ALREADY_ADDED — he really ate it twice. */
        fun addAnyway() {
            duplicateOk = true
            _state.update { it.copy(problem = null) }
            saveForm()
        }

        /** Review M3: Claude's time was wrong (or meant yesterday by mistake) — he ate it now. */
        fun eatenNow() {
            eatenAt = clock.nowMillis()
            _state.update { it.copy(eatenAtMinute = null, eatenYesterday = false) }
            saveForm()
        }

        fun changeGrams(index: Int, grams: Double) = edit { it.withGrams(index, grams) }

        fun update(index: Int, item: NutritionItem) = edit { it.withEdit(index, item) }

        fun add(item: NutritionItem) = edit { it.withAdded(item) }

        fun remove(index: Int) = edit { it.without(index) }

        fun hiddenFat(amount: HiddenFat) = edit { it.copy(hiddenFat = amount) }

        fun slot(slot: MealSlot) = edit { it.copy(slot = slot) }

        private fun edit(change: (ReviewUiState) -> ReviewUiState) {
            _state.update { it.copy(review = change(it.review)) }
            saveForm()
        }

        fun confirm(oilName: String) = viewModelScope.launch {
            val s = _state.value.review
            val m = meal ?: return@launch
            if (s.saving || s.done || _state.value.problem != null) return@launch // double tap
            val items = s.toNewItems(oilName)
            if (items.isEmpty()) return@launch
            edit { it.copy(saving = true) }
            // G9 / SM-F-09: log + learn + fingerprint (+ the 24 h duplicate check) are one NonCancellable transaction,
            // so a share and a copy of the same answer can't both save it, and Back can't leave half a meal.
            val outcome = if (!duplicateOk && m.fingerprint in settings.legacyClaudeImported(clock.nowMillis())) {
                null
            } else {
                food.log(
                    LogRequest(
                        FoodSource.TEXT,
                        items,
                        s.slot,
                        aiStatus = AiStatus.CONFIRMED,
                        day = day, // T408: on the earlier day he was looking at (noon of that day)
                        eatenAt = eatenAt.takeIf { day == null },
                        // Claude's assumption ("הנחתי כף שמן") stays with the meal as its note.
                        note = m.notes.ifBlank { null },
                        entryId = entryId,
                        fingerprint = m.fingerprint,
                        allowDuplicate = duplicateOk,
                        learn = true,
                    ),
                )
            }
            if (outcome == null || outcome is LogOutcome.Duplicate) {
                edit { it.copy(saving = false) }
                _state.update { it.copy(problem = ClaudeMealProblem.ALREADY_ADDED) }
                return@launch
            }
            undo.emit(outcome)
            edit { it.copy(saving = false, done = true) }
        }

        private companion object {
            const val TEXT = "claude_answer"
            const val FORM = "claude_form"
            const val ENTRY_ID = "new_entry_id"
            const val DAY = "claude_day"
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            const val MAX_SAVED_CHARS = 100_000
            val LINK = Regex("https?://\\S+")
        }
    }
