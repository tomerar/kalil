package app.kalil.ui.claudemeal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.claude.ClaudeMealInbox
import app.kalil.core.claude.ClaudeMealParse
import app.kalil.core.claude.ClaudeMealParser
import app.kalil.core.claude.ClaudeMealTime
import app.kalil.core.claude.ClaudeUpdate
import app.kalil.core.food.DrinkCatalog
import app.kalil.core.food.HiddenFat
import app.kalil.core.food.NutritionItem
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.ClaudeReplace
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.DrinkOutcome
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.EntryWithItems
import app.kalil.data.repo.FoodDrinkStep
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.ReplaceOutcome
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
import app.kalil.ui.add.withSwap
import app.kalil.ui.add.withUnswap
import app.kalil.ui.add.without
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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

    /** T420b (G10): the same ref and nothing changed since he added it — nothing to save. */
    UNCHANGED,
}

/**
 * T420b (G10, D-59): this answer is a correction of a meal he imported in the last 24 h (same `ref`). [choice] is what
 * Confirm does; it starts at [default] and the other choice is one tap away (P8).
 */
data class ClaudeUpdateUi(
    val entryId: String,
    /** The meal as the review loaded it: Replace writes only over this version (G21). */
    val expectedUpdatedAt: Long,
    val kcalBefore: Int,
    /** "13:10" — the meal it updates. */
    val time: String,
    /** The meal's own day (yyyy-MM-dd) when it is not the day this import goes to (moved, or an earlier day). */
    val otherDay: String?,
    val default: ClaudeUpdate.Action,
    val choice: ClaudeUpdate.Action = default,
    /** FT-21: which meal it is — its meal and day, said above the diff. */
    val slot: app.kalil.core.model.MealSlot? = null,
    val day: String? = null,
)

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
    /** T420b (G10): a correction of a meal he already imported; null = a new meal. */
    val update: ClaudeUpdateUi? = null,
    /** G10: the earlier version (same ref) was deleted — this one is added as new, and said so. */
    val earlierDeleted: Boolean = false,
    /** G13 "לקשר?": drink code → his hand-logged drink of that type near the meal; [linkDrinks] = link them. */
    val drinkLinks: Map<String, String> = emptyMap(),
    val linkDrinks: Boolean = true,
    /** DR-22: a block of water only → the drinks diary, no food entry. */
    val waterOnly: Boolean = false,
    /** D4-03 (G9): the meal this one was already added as — "Open it" edits it; null = not known. */
    val existingEntryId: String? = null,
    /** 008 FR-E28: a round's queue „תמונה 1 מתוך 3“ — this block completes that pending photo; null = no round. */
    val round: RoundStep? = null,
    /** 008 FR-E28: a non-ref import whose meal and day hold exactly one pending photo — „השלם אותה“ (checked). */
    val completes: PendingOffer? = null,
)

/** One step of a round's review queue: block [index] of [total] (from 1) for the pending photo [entryId]. */
data class RoundStep(val index: Int, val total: Int, val entryId: String?)

/** „זו התמונה מ-13:10 — השלם אותה“: [checked] = Confirm completes [entryId] instead of adding a second meal. */
data class PendingOffer(val entryId: String, val time: String, val checked: Boolean = true)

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
    val drink: String? = null,
    val ml: Double? = null,
    /** 006 A-14: Claude's English name (added in 1.5.0; older saved forms have none). */
    val nameEn: String? = null,
    /** 007 A-18 (review R3): the swap (a bank food, the whole item before it) survives process death. */
    val bankId: String? = null,
    val prior: SavedItem? = null,
) {
    fun toReview(): ReviewItem = ReviewItem(
        NutritionItem(name, grams, kcal, proteinG, carbsG, fatG, confidence),
        lowConfidence,
        matchedLibraryId,
        qty?.let { ItemAmount(it, unit) },
        drink,
        ml,
        nameEn,
        bankId,
        prior?.toReview(),
    )

    companion object {
        fun of(r: ReviewItem): SavedItem = r.item.let {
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
                r.drink,
                r.ml,
                r.nameEn,
                r.bankId,
                r.orig?.let(::of),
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
    /** T420b: his Replace / add-as-new / keep-mine choice and his "לקשר?" answer. */
    val choice: ClaudeUpdate.Action? = null,
    val linkDrinks: Boolean = true,
)

/**
 * 003 T351 "ארוחה מ-Claude" (contracts/claude-meal-share.md): the answer from Share / clipboard / paste →
 * the editable review (slot and time prefilled, totals by the app, low-confidence items marked) → Confirm.
 * Nothing is written before Confirm (Constitution II); the fingerprint stops a second import (T352).
 */
@Suppress("TooManyFunctions") // the review's actions: amount, edit, swap / undo (A-18), add, remove, meal, Confirm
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
        /** 005: the Snap loop on this phone ("זה עבד?", loop stats). P-04: always given (tests use testSnapLoop()). */
        private val loop: app.kalil.claude.SnapLoop,
        /** 007 T529: the item editor's suggestions; none (a view model built by hand) = no suggestions. */
        private val library: app.kalil.food.LibraryRepository? = null,
        private val bank: app.kalil.food.FoodBank? = null,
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

        /**
         * 007 A-23 (FR-M06): „הזנה ידנית“ goes to manual entry for this meal and day — the review's meal when there is
         * one, else the meal he chose before going to Claude. Nothing from Claude is written.
         */
        fun manualTarget(): Pair<MealSlot?, String?> {
            val hinted = inbox.peekMealHint(clock.nowMillis())?.let { h ->
                MealSlot.entries.firstOrNull { it.name == h }
            }
            val s = _state.value
            val reviewed = s.review.slot.takeIf { s.problem == null && s.review.items.isNotEmpty() }
            return (reviewed ?: hinted) to day
        }

        init {
            _state.update { it.copy(day = day) }
            // Saved with the screen: the answer survives process death; the inbox hands it over only once.
            // Review M6: only the end is kept (the last block wins, and a whole shared chat could exceed a Bundle).
            val saved = handle.get<String>(TEXT)
            val text = saved ?: inbox.take()?.takeLast(MAX_SAVED_CHARS)?.also { handle[TEXT] = it }
            viewModelScope.launch {
                load(text.orEmpty())
                // 005 (A-10, A-15): a fresh answer that is a meal — never again for the same screen after a restore.
                if (saved == null && meal != null) loop.answerImported()
            }
        }

        /** 008 FR-E28: the round's steps — each photo block (entry id) — then the 1.6 meal of the rest, if any. */
        private var steps: List<Pair<ClaudeMealParse.Meal, EntryWithItems?>> = emptyList()
        private var position = 0

        private suspend fun load(text: String) {
            val pending = food.pendingByRef()
            val all = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                // 010 A-27
                ClaudeMealParser.parseAll(text) { it in pending }
            }
            if (all.photos.isNotEmpty()) {
                steps =
                    all.photos.map { it to pending[it.ref] } +
                    listOfNotNull((all.rest as? ClaudeMealParse.Meal)?.let { it to null })
                // A finished photo is no longer pending: after a process death the queue holds only the rest.
                if (handle.get<Int>(TOTAL) == null) handle[TOTAL] = steps.size
                loadStep(0)
                return
            }
            val problem = when (val r = all.rest) {
                is ClaudeMealParse.Meal -> loadMeal(r)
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

        /** 008 FR-E28: step [index] of the round's queue; a step past the photos is the rest's meal (the 1.6 path). */
        private suspend fun loadStep(index: Int) {
            val (block, entry) = steps.getOrNull(index) ?: return finish()
            position = index
            val done = handle.get<Int>(STEP) ?: 0
            val round = RoundStep(done + 1, handle.get<Int>(TOTAL) ?: steps.size, entry?.entry?.id)
            if (entry == null) {
                val problem = loadMeal(block)
                _state.update { it.copy(loading = false, problem = problem, round = round) }
                return
            }
            meal = block
            show(block, null)
            eatenAt = entry.entry.loggedAt
            _state.update {
                it.copy(
                    loading = false,
                    problem = null,
                    round = round,
                    completes = null,
                    eatenAtMinute = null,
                    eatenYesterday = false,
                    review = it.review.copy(
                        photoPath = entry.entry.photoPath,
                        slot = block.slot ?: entry.entry.mealSlot,
                    ),
                )
            }
            restoreForm()
        }

        /** 008 FR-E28: exactly one pending photo in this meal and day → offer to complete it (checked). */
        private suspend fun offer() {
            val st = _state.value
            if (st.update != null) return
            val target = day ?: clock.stamp(eatenAt).logicalDay
            val one = food.observeDay(target).first().filter {
                it.entry.mealSlot == st.review.slot &&
                    app.kalil.core.day.DayState.waitingPhoto(it.entry.aiStatus, it.entry.photoPath != null)
            }.singleOrNull() ?: return
            val minute = LogicalDay.minuteOfDay(one.entry.loggedAt, one.entry.tzOffsetMin)
            val time = "%02d:%02d".format(minute / MINUTES, minute % MINUTES)
            val checked = handle.get<Boolean>(OFFER) ?: true
            _state.update { it.copy(completes = PendingOffer(one.entry.id, time, checked)) }
        }

        /** „השלם אותה“ on or off. */
        fun completePending(on: Boolean) {
            handle[OFFER] = on
            _state.update { s -> s.copy(completes = s.completes?.copy(checked = on)) }
        }

        /** T420b: a correction of a meal he imported (G10), the same meal again (G9), or a new one. */
        private suspend fun loadMeal(r: ClaudeMealParse.Meal): ClaudeMealProblem? {
            meal = r
            val match = r.ref?.let { food.claudeMatch(it) }
            show(r, match?.live)
            restoreForm()
            drinks(r)
            _state.update { it.copy(earlierDeleted = match?.deleted == true) }
            val live = match?.live
            if (live == null) offer()
            return when {
                // G10: the same ref, nothing changed (the fingerprint ignores the ref, G9).
                live != null && live.entry.claudeFingerprint == r.fingerprint -> ClaudeMealProblem.UNCHANGED
                live != null -> null // a correction: Replace / add as new / keep mine
                !duplicateOk && imported(r.fingerprint) -> {
                    val existing = food.importedEntry(r.fingerprint)
                    _state.update { it.copy(existingEntryId = existing) }
                    ClaudeMealProblem.ALREADY_ADDED
                }
                else -> null
            }
        }

        private suspend fun show(m: ClaudeMealParse.Meal, earlier: EntryWithItems?) {
            val now = clock.nowMillis()
            eatenAt = ClaudeMealTime.eatenAt(m.minuteOfDay, now, clock.zone())
            val yesterday = clock.stamp(eatenAt).logicalDay != clock.stamp(now).logicalDay
            // Claude's slot → the meal he picked before going to Claude (C-06) → the meal window → snack. A correction
            // with no slot keeps the meal's own (G10).
            val hinted = inbox.takeMealHint(now)?.let { h -> MealSlot.entries.firstOrNull { it.name == h } }
            val slot = m.slot ?: earlier?.entry?.mealSlot ?: hinted
                ?: food.slotAt(eatenAt).takeUnless { it == MealSlot.OTHER } ?: MealSlot.SNACK
            val update = earlier?.let { updateOf(m, it, day ?: clock.stamp(eatenAt).logicalDay) }
            _state.update {
                it.copy(
                    eatenAtMinute = m.minuteOfDay,
                    eatenYesterday = yesterday,
                    fatIncluded = m.hiddenFatLikely,
                    droppedCount = m.dropped.size,
                    droppedNames = m.dropped.map { it.item.name }.filter { it.isNotBlank() },
                    update = update,
                    review = ReviewUiState(
                        phase = ReviewPhase.PROPOSED,
                        description = m.notes.ifBlank { null },
                        slot = slot,
                        items = m.items.map { i ->
                            ReviewItem(
                                i.item,
                                i.lowConfidence,
                                matchedLibraryId = null,
                                i.qty?.let { ItemAmount(it, i.unit) },
                                drink = i.drink,
                                ml = i.ml,
                                nameEn = i.nameEn,
                            )
                        },
                    ),
                )
            }
        }

        /** G10 / D-59: what this correction would replace, and the default (Replace / Keep mine / add as new). */
        private fun updateOf(m: ClaudeMealParse.Meal, e: EntryWithItems, targetDay: String): ClaudeUpdateUi {
            val minute = LogicalDay.minuteOfDay(e.entry.loggedAt, e.entry.tzOffsetMin)
            val edited = ClaudeUpdate.editedAfterImport(e.entry.updatedAt, e.entry.importedAt)
            return ClaudeUpdateUi(
                entryId = e.entry.id,
                expectedUpdatedAt = e.entry.updatedAt,
                kcalBefore = Math.round(e.kcal).toInt(),
                time = "%02d:%02d".format(minute / MINUTES, minute % MINUTES),
                otherDay = e.entry.logicalDay.takeIf { it != targetDay },
                default = ClaudeUpdate.default(e.items.map { it.name }, m.items.map { it.item.name }, edited),
                slot = e.entry.mealSlot,
                day = e.entry.logicalDay,
            )
        }

        /**
         * G13 / DR-22: a block of water only goes to the drinks diary; a drink he already logged by hand near the
         * meal is offered for linking ("לקשר?") instead of a second row.
         */
        private suspend fun drinks(m: ClaudeMealParse.Meal) {
            val drinks = m.items.filter { it.drink != null && it.ml != null }
            val waterOnly = drinks.size == m.items.size && drinks.all { it.drink == DrinkCatalog.WATER }
            val links = drinks.mapNotNull { it.drink }.distinct()
                .takeIf { _state.value.update == null } // a correction keeps the drinks it already has
                .orEmpty()
                .mapNotNull { code -> food.linkableDrink(code, eatenAt)?.let { code to it } }
                .toMap()
            _state.update { it.copy(waterOnly = waterOnly, drinkLinks = links) }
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
                    update = it.update?.let { u -> u.copy(choice = saved.choice ?: u.choice) },
                    linkDrinks = saved.linkDrinks,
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
                    st.update?.choice,
                    st.linkDrinks,
                ),
            )
        }

        /** T420b (G10): Replace / add as new / keep mine — what Confirm does with a correction. */
        fun choose(action: ClaudeUpdate.Action) {
            _state.update { s -> s.copy(update = s.update?.copy(choice = action)) }
            saveForm()
        }

        /** G13 "לקשר?": link his hand-logged drink (default) or log this one as another drink. */
        fun linkDrinks(link: Boolean) {
            _state.update { it.copy(linkDrinks = link) }
            saveForm()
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

        /** 007 T522/T529: the item editor's name suggestions (his foods first, then the bank). */
        private val suggest = library?.let { app.kalil.food.FoodSuggest(it, bank, viewModelScope) }

        suspend fun suggestions(query: String): List<app.kalil.food.Suggestion> =
            runCatching { suggest?.suggest(query, hebrew) }.getOrNull().orEmpty()

        /** 007 A-18: swap item [index] for [s] with [item]'s values; Undo in the editor is [unswap]. */
        fun swap(index: Int, s: app.kalil.food.Suggestion, item: NutritionItem) =
            swap(index, app.kalil.ui.add.ItemPickRef(s.entity.id.takeIf { s.mine }, s.bank?.id), item)

        /** R4: the editor's pick as saveable ids (it survives a rotation). */
        fun swap(index: Int, ref: app.kalil.ui.add.ItemPickRef, item: NutritionItem) =
            edit { it.withSwap(index, item, ref.libraryId, ref.bankId) }

        /** R4: the source line of a pick — the bank's own (USDA or MoH), or his. */
        suspend fun sourceOf(s: app.kalil.food.Suggestion): app.kalil.ui.components.ItemSource =
            suggest?.sourceOf(s) ?: if (s.mine) {
                app.kalil.ui.components.ItemSource.MINE
            } else {
                app.kalil.ui.components.ItemSource.MOH
            }

        fun unswap(index: Int) = edit { it.withUnswap(index) }

        fun add(item: NutritionItem) = edit { it.withAdded(item) }

        fun remove(index: Int) = edit { it.without(index) }

        fun hiddenFat(amount: HiddenFat) = edit { it.copy(hiddenFat = amount) }

        fun slot(slot: MealSlot) = edit { it.copy(slot = slot) }

        private fun edit(change: (ReviewUiState) -> ReviewUiState) {
            _state.update { it.copy(review = change(it.review)) }
            saveForm()
        }

        fun confirm(oilName: String) = viewModelScope.launch {
            _state.first { !it.loading } // a tap that comes before the answer is read waits for it
            val s = _state.value.review
            val m = meal ?: return@launch
            if (s.saving || s.done || _state.value.problem != null) return@launch // double tap
            val st = _state.value
            // CR-10: his hand-logged drink is linked to the first item of its type only; the others are new drinks.
            val linkedCodes = mutableSetOf<String>()
            val items = s.toNewItems(oilName).map { n ->
                val link = n.drink?.takeIf { st.linkDrinks }?.let { code ->
                    st.drinkLinks[code]?.takeIf { linkedCodes.add(code) }
                }
                n.copy(linkWaterId = link)
            }
            if (items.isEmpty()) return@launch
            edit { it.copy(saving = true) }
            val update = st.update
            val pending = st.round?.entryId ?: st.completes?.takeIf { it.checked }?.entryId
            when {
                pending != null -> complete(m, pending, items)
                update?.choice == ClaudeUpdate.Action.KEEP_MINE -> finish() // his version stays, nothing written
                update?.choice == ClaudeUpdate.Action.REPLACE -> replace(m, update, items)
                st.waterOnly -> logWater(items)
                else -> logNew(m, items)
            }
        }

        private fun finish() = edit { it.copy(saving = false, done = true) }

        /** 008 FR-E28: Claude's items onto the pending photo [entryId]; in a round, then the next photo's block. */
        private suspend fun complete(m: ClaudeMealParse.Meal, entryId: String, items: List<NewItem>) {
            val request = app.kalil.data.repo.PendingCompletion(
                entryId,
                _state.value.review.slot,
                items.map { it.copy(linkWaterId = null) },
                m.fingerprint,
                ref = m.ref,
                note = m.notes.ifBlank { null },
            )
            // 011 review R7 (D-94): a closed day — nothing written, the review stays readable, and „פתח והוסף“ runs
            // this same completion (then the next photo of the round, or the end).
            val out = try {
                food.completePending(request)
            } catch (e: app.kalil.data.journal.DayClosedException) {
                askDay(e) { complete(m, entryId, items) }
                return
            }
            (out as? app.kalil.data.repo.ConfirmOutcome.Confirmed)?.let { undo.emit(it.undo) }
            val round = _state.value.round ?: return finish()
            if (position + 1 >= steps.size) return finish()
            _state.update { it.copy(review = it.review.copy(saving = false)) }
            handle[STEP] = round.index
            handle.remove<String>(FORM) // the next photo starts from its own block
            loadStep(position + 1)
        }

        /** G10 Replace: one transaction, one `Replaced` Undo; a meal changed or deleted meanwhile is said. */
        private suspend fun replace(m: ClaudeMealParse.Meal, u: ClaudeUpdateUi, items: List<NewItem>) {
            val request = ClaudeReplace(
                u.entryId,
                u.expectedUpdatedAt,
                items,
                m.fingerprint,
                slot = _state.value.review.slot,
                minuteOfDay = _state.value.eatenAtMinute,
                note = m.notes.ifBlank { null },
            )
            val outcome = try {
                food.replaceClaude(request)
            } catch (e: app.kalil.data.journal.DayClosedException) {
                askDay(e) { replace(m, u, items) } // 011 review R7 (D-94), as [complete]
                return
            }
            when (val out = outcome) {
                is ReplaceOutcome.Replaced -> {
                    undo.emit(out.undo)
                    finish()
                }
                // Changed after the review loaded: show the new numbers; Keep mine is the default now.
                is ReplaceOutcome.Changed -> {
                    val target = day ?: clock.stamp(eatenAt).logicalDay
                    _state.update { it.copy(update = updateOf(m, out.latest, target)) }
                    edit { it.copy(saving = false) }
                }
                ReplaceOutcome.Gone -> {
                    _state.update { it.copy(update = null, earlierDeleted = true) }
                    edit { it.copy(saving = false) }
                }
            }
        }

        /** DR-22: water only → one drinks-diary row (or none, when he links the one he already logged). */
        private suspend fun logWater(items: List<NewItem>) {
            // CR-10: the glasses not linked to one he already logged are logged (one row together).
            val rest = items.filter { it.linkWaterId == null }.ifEmpty { return finish() }
            val ml = rest.sumOf { it.ml ?: 0.0 }.let(FoodDrinkStep::mlOf)
            val request = DrinkRequest(DrinkCatalog.WATER, ml, rest.first().name, id = entryId, day = day)
            (food.logDrink(request) as? DrinkOutcome.Logged)?.let { undo.emit(it.undo) }
            finish()
        }

        private suspend fun promotions(s: ReviewUiState): List<app.kalil.data.repo.Promotion> =
            s.items.mapNotNull { r ->
                val b = r.bankId?.let { suggest?.bankFood(it) } ?: return@mapNotNull null
                app.kalil.data.repo.Promotion(b, hebrew, null, r.item.grams)
            }

        /** 006 A-16: the language on screen (the route sets it) — bank names, and a promoted food's name. */
        private var hebrew = false

        fun setHebrew(on: Boolean) {
            hebrew = on
        }

        private suspend fun logNew(m: ClaudeMealParse.Meal, items: List<NewItem>) {
            // G9 / SM-F-09: log + learn + fingerprint (+ the 24 h duplicate check) are one NonCancellable transaction,
            // so a share and a copy of the same answer can't both save it, and Back can't leave half a meal.
            val outcome = if (!duplicateOk && m.fingerprint in settings.legacyClaudeImported(clock.nowMillis())) {
                null
            } else {
                logOrAsk(m, items) ?: return
            }
            if (outcome == null || outcome is LogOutcome.Duplicate) {
                edit { it.copy(saving = false) }
                val existing = outcome?.entryId // null, or the duplicate's entry
                _state.update { it.copy(problem = ClaudeMealProblem.ALREADY_ADDED, existingEntryId = existing) }
                return
            }
            undo.emit(outcome)
            // 005 T473 (A-10 rule 2): only a new Claude meal closes a loop — never a D-59 replace or Keep mine.
            loop.record(app.kalil.core.claude.LoopEventType.SAVED)
            finish()
        }

        /**
         * D-94 (T612a): the meal's day is closed — nothing is written; the review stays on screen with its meal, and
         * „היום סגור. לפתוח ולהוסיף?“ waits: „פתח והוסף“ saves this same meal (and closes the review), „ביטול“
         * keeps it.
         */
        private suspend fun logOrAsk(m: ClaudeMealParse.Meal, items: List<NewItem>): LogOutcome? = try {
            val s = _state.value.review
            food.log(
                LogRequest(
                    FoodSource.CLAUDE, // T420b (FR-L13): 1.3 imports stay TEXT (B13)
                    items,
                    s.slot,
                    aiStatus = AiStatus.CONFIRMED,
                    day = day, // T408: on the earlier day he was looking at (noon of that day)
                    eatenAt = eatenAt.takeIf { day == null },
                    // Claude's assumption ("הנחתי כף שמן") stays with the meal as its note.
                    note = m.notes.ifBlank { null },
                    entryId = entryId,
                    fingerprint = m.fingerprint,
                    // A second meal under the same ref (add as new) keeps it: the newest is the one updated next.
                    claudeRef = m.ref,
                    allowDuplicate = duplicateOk,
                    learn = true,
                    // 007 A-6/A-18: each swapped bank food is promoted with this log
                    promote = promotions(s),
                ),
            )
        } catch (e: app.kalil.data.journal.DayClosedException) {
            askDay(e) { logNew(m, items) }
            null
        }

        /** D-94: the review leaves "saving" and the ask, once answered, runs [again] — this screen's own write. */
        private fun askDay(e: app.kalil.data.journal.DayClosedException, again: suspend () -> Unit) {
            edit { it.copy(saving = false) }
            food.changes.dayLockAsks.post(app.kalil.data.journal.DayLockAsks.Ask(e.day, again))
        }

        private companion object {
            const val TEXT = "claude_answer"
            const val FORM = "claude_form"
            const val ENTRY_ID = "new_entry_id"
            const val DAY = "claude_day"
            const val STEP = "claude_round_step"
            const val TOTAL = "claude_round_total"
            const val OFFER = "claude_complete_pending"
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            const val MAX_SAVED_CHARS = ClaudeMealParser.MAX_TEXT_CHARS
            const val MINUTES = 60
            val LINK = Regex("https?://\\S+")
        }
    }
