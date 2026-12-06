package app.kalil.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.food.AmountUnit
import app.kalil.core.food.CopyPlan
import app.kalil.core.food.NutritionValidator
import app.kalil.core.food.Portion
import app.kalil.core.food.PortionLabel
import app.kalil.core.food.PortionMath
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.EditOutcome
import app.kalil.data.repo.EntryEdit
import app.kalil.data.repo.EntryWithItems
import app.kalil.data.repo.FoodRepository
import app.kalil.food.UndoEvents
import app.kalil.ui.add.ItemForm
import app.kalil.ui.add.itemProblem
import app.kalil.ui.components.typedDecimal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/** An item's values as the owner typed them ("," accepted as the decimal separator). */
@Serializable
data class ItemValues(
    val name: String,
    val kcal: String,
    val protein: String,
    val carbs: String,
    val fat: String,
)

/**
 * One item of the meal in the edit sheet (US-L1, G11). [base] is the reference the live rescale works from: a new
 * [amount] scales it (L2); typed [values] become the new reference at the current amount.
 */
@Serializable
data class EditItem(
    val id: String,
    val createdAt: Long,
    val amount: String,
    val unit: AmountUnit,
    val values: ItemValues,
    val baseGrams: Double?,
    val baseQty: Double?,
    val baseKcal: Double,
    val baseProtein: Double,
    val baseCarbs: Double,
    val baseFat: Double,
    val origin: ItemOrigin,
    val aiConfidence: Double? = null,
    val libraryFoodId: String? = null,
    /** The stored count unit (e.g. "cup" from Claude); kept unless he picks portion/piece. */
    val unitLabel: String? = null,
    val ml: Double? = null,
    /**
     * V1-04: `food_item.unit` as stored. [unitLabel] may be only its display ("serving" for a portion that left the
     * food); while [keptUnit] (the unit untouched — V2-04: a new amount keeps it) the save writes this back, never
     * the display fallback.
     */
    val storedUnit: String? = null,
    val keptUnit: Boolean = false,
    /** R3-07: the unit the item was loaded in; back in it, the stored unit is kept again. */
    val loadUnit: AmountUnit? = null,
    /** 007 A-18: the item as it was before a swap (the editor's Undo); null = not swapped. */
    val swapped: EditSwap? = null,
) {
    val base: Portion get() = Portion(baseGrams, baseQty, baseKcal, baseProtein, baseCarbs, baseFat)
}

/** 007 A-18: what a swap replaced — values, reference and link — so Undo (and a process death) gets it back. */
@Serializable
data class EditSwap(
    val values: ItemValues,
    val baseGrams: Double?,
    val baseQty: Double?,
    val baseKcal: Double,
    val baseProtein: Double,
    val baseCarbs: Double,
    val baseFat: Double,
    val libraryFoodId: String?,
)

/** The whole sheet's draft: survives process death in the SavedStateHandle (G21). */
@Serializable
data class EditForm(
    val entryId: String,
    val expectedUpdatedAt: Long,
    val slot: MealSlot,
    val day: String,
    val time: String,
    val note: String,
    val items: List<EditItem>,
    val loadedDay: String,
    val loadedTime: String,
    val today: String,
)

data class EditEntryUiState(
    val form: EditForm? = null,
    /** Items with a value that can't be saved (P3: the field is marked). */
    val invalid: Set<Int> = emptySet(),
    /** Someone else changed the meal after the sheet opened: nothing saved, the draft stays (G21). */
    val conflict: Boolean = false,
    val entryDeleted: Boolean = false,
    val saving: Boolean = false,
    /** The sheet may close (saved, deleted, duplicated, moved, or the meal is gone). */
    val done: Boolean = false,
    /** Bumped on every refused save: one REJECT + shake per attempt. */
    val rejects: Int = 0,
    /**
     * T409 (BUG-024): a new item being typed — name, amount, kcal, macros optional, as in manual entry. A meal
     * with no items (an old pending photo) opens with it, so "Enter manually" is never a dead end.
     */
    val newItem: ItemForm? = null,
    /** The new item can't be added as typed (the field is marked, the same rules as manual entry). */
    val newItemInvalid: Boolean = false,
    /** 007 T529: the item whose name shows [suggestions] (-1 = none). */
    val suggestFor: Int = -1,
    val suggestions: List<app.kalil.food.Suggestion> = emptyList(),
    /**
     * 012 T629 (FR-W51): the item the sheet opened on — its item editor, with „כל הארוחה (N פריטים)“ to the whole
     * meal; null = the whole meal.
     */
    val focusItem: String? = null,
) {
    /** FR-W51: the focused item's index in the draft; -1 = the whole meal (none, or it is gone). */
    val focusIndex: Int get() = focusItem?.let { id -> form?.items?.indexOfFirst { it.id == id } } ?: -1

    val kcal: Int get() = form?.items?.sumOf { it.values.kcal.num() ?: 0.0 }?.let(Math::round)?.toInt() ?: 0

    /** ‹ › bounds: the next day is allowed up to a week ahead (G19 planned meals). */
    val canGoLater: Boolean
        get() = form?.let { LocalDate.parse(it.day) < LocalDate.parse(it.today).plusDays(CopyPlan.MAX_DAYS_AHEAD) }
            ?: false
}

/**
 * T403 edit sheet (US-L1, G11, G21): every change to a logged meal. Saves through
 * [FoodRepository.saveIfUnchanged] (expected updatedAt) with Keep mine / Use theirs; one write per save (a double tap
 * finds `saving`); every action offers its Undo on Today's snackbar.
 */
@Suppress("TooManyFunctions") // one sheet, one handler per control
@HiltViewModel
class EditEntryViewModel
    @Inject
    constructor(
        private val handle: SavedStateHandle,
        private val food: FoodRepository,
        private val undo: UndoEvents,
        private val clock: DayClock,
        /** 007 T529: the item editor's suggestions; none (a view model built by hand) = no suggestions. */
        private val library: app.kalil.food.LibraryRepository? = null,
        private val bank: app.kalil.food.FoodBank? = null,
    ) : ViewModel() {
        private val suggest = library?.let { app.kalil.food.FoodSuggest(it, bank, viewModelScope) }
        private var suggestJob: kotlinx.coroutines.Job? = null
        private var hebrew = false

        fun setHebrew(on: Boolean) {
            hebrew = on
        }

        /** FR-M01: a typed name asks for ≤ 5 suggestions (off the main thread). */
        private fun suggestFor(index: Int, name: String) {
            suggestJob?.cancel()
            val s = suggest ?: return
            if (name.isBlank()) {
                _state.update { it.copy(suggestFor = -1, suggestions = emptyList()) }
                return
            }
            suggestJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.Default) {
                val found = runCatching { s.suggest(name, hebrew) }.getOrDefault(emptyList())
                // R11: results for a name no longer in the field are dropped (as manual entry does)
                _state.update {
                    if (it.form?.items?.getOrNull(index)?.values?.name == name) {
                        it.copy(suggestFor = index, suggestions = found)
                    } else {
                        it
                    }
                }
            }
        }

        /**
         * 007 T529 (FR-M27, A-18): item [index] becomes [s] with its values for the current amount — his food links
         * the item; a bank food is copied by value (no link, no library write, 006 A-14). Undo is [unswap].
         */
        fun swap(index: Int, s: app.kalil.food.Suggestion) {
            suggestJob?.cancel()
            _state.update { it.copy(suggestFor = -1, suggestions = emptyList()) }
            editItem(index) { item ->
                val now = item.current()
                val n = app.kalil.ui.add.ItemPick.swapItem(s.entity, now.grams) ?: return@editItem item
                // R8: the grams follow the new food (null when it has no weight), so later rescales are right
                val p = now.copy(
                    grams = n.grams,
                    kcal = n.kcal,
                    proteinG = n.proteinG,
                    carbsG = n.carbsG,
                    fatG = n.fatG,
                )
                item.rebased(p).copy(
                    amount = if (item.unit == AmountUnit.GRAM) n.grams?.fmt().orEmpty() else item.amount,
                    values = ItemValues(n.name, n.kcal.fmt(), n.proteinG.fmt(), n.carbsG.fmt(), n.fatG.fmt()),
                    libraryFoodId = s.entity.id.takeIf { s.mine },
                    swapped = item.swapped ?: EditSwap(
                        item.values,
                        item.baseGrams,
                        item.baseQty,
                        item.baseKcal,
                        item.baseProtein,
                        item.baseCarbs,
                        item.baseFat,
                        item.libraryFoodId,
                    ),
                )
            }
        }

        /** A-18: the swap undone in the editor — the item's own values and link back. */
        fun unswap(index: Int) = editItem(index) { item ->
            val o = item.swapped ?: return@editItem item
            item.copy(
                values = o.values,
                baseGrams = o.baseGrams,
                baseQty = o.baseQty,
                baseKcal = o.baseKcal,
                baseProtein = o.baseProtein,
                baseCarbs = o.baseCarbs,
                baseFat = o.baseFat,
                libraryFoodId = o.libraryFoodId,
                swapped = null,
            )
        }

        private val _state = MutableStateFlow(
            EditEntryUiState(form = restored(), newItem = restoredNewItem(), focusItem = handle.get<String>(FOCUS)),
        )
        val state: StateFlow<EditEntryUiState> = _state.asStateFlow()

        private val unsavedOut =
            kotlinx.coroutines.channels.Channel<NotSaved>(kotlinx.coroutines.channels.Channel.BUFFERED)

        /**
         * FT2-01 (P9): one event per dismiss that closed the sheet with a draft that couldn't be saved — the meal stays
         * as it was and Today offers "Not saved — an item needs a fix · Keep editing" (FT3-01: or "Not saved — the
         * meal changed" for a conflict). The draft stays here: Keep editing reopens this sheet (same session) with it,
         * its problem still marked.
         */
        val closedUnsaved: kotlinx.coroutines.flow.Flow<NotSaved> = unsavedOut.receiveAsFlow()

        init {
            val id = handle.get<String>(ENTRY_ID)
            if (id != null && _state.value.form == null) viewModelScope.launch { load(id) }
        }

        /**
         * The sheet opened for [entryId] (a restored draft for the same meal is kept); 012 T629: on [itemId], the
         * item's editor (FR-W51).
         */
        fun open(entryId: String, itemId: String? = null) {
            if (_state.value.form?.entryId == entryId || handle.get<String>(ENTRY_ID) == entryId) return
            handle[FOCUS] = itemId
            _state.update { it.copy(focusItem = itemId) }
            handle[ENTRY_ID] = entryId
            viewModelScope.launch { load(entryId) }
        }

        private fun restored(): EditForm? =
            handle.get<String>(FORM)?.let { runCatching { json.decodeFromString<EditForm>(it) }.getOrNull() }

        private fun restoredNewItem(): ItemForm? =
            handle.get<String>(NEW_ITEM)?.let { runCatching { json.decodeFromString<ItemForm>(it) }.getOrNull() }

        private suspend fun load(id: String, conflict: Boolean = false) {
            val e = food.get(id)?.takeIf { it.entry.deletedAt == null }
            if (e == null) {
                _state.update { it.copy(done = true) }
                return
            }
            val form = formOf(e)
            handle[FORM] = json.encodeToString(form)
            // One state change (T409): the form never shows before its flags are reset, so a change made as soon as
            // it shows is never undone by this load. A meal with nothing in it opens on the new-item form (a typed
            // one restored after process death stays).
            val next = _state.updateAndGet {
                it.copy(
                    form = form,
                    conflict = conflict,
                    entryDeleted = false,
                    invalid = emptySet(),
                    newItem = it.newItem ?: ItemForm().takeIf { form.items.isEmpty() },
                )
            }
            handle[NEW_ITEM] = next.newItem?.let { json.encodeToString(it) }
        }

        private suspend fun formOf(e: EntryWithItems): EditForm {
            val time = LogicalDay.localTime(e.entry.loggedAt, e.entry.tzOffsetMin).hhmm()
            return EditForm(
                entryId = e.entry.id,
                expectedUpdatedAt = e.entry.updatedAt,
                slot = e.entry.mealSlot,
                day = e.entry.logicalDay,
                time = time,
                note = e.entry.note.orEmpty(),
                // T464: a portion name shows only while it is still one of its food's portions, else "serving".
                items = e.items.sortedBy { it.createdAt }.map {
                    it.toEditItem(PortionLabel.shown(it.unit, food.portionNamesOf(it.libraryFoodId)))
                },
                loadedDay = e.entry.logicalDay,
                loadedTime = time,
                today = clock.today(),
            )
        }

        private fun setForm(form: EditForm) {
            _state.update { it.copy(form = form) }
            handle[FORM] = json.encodeToString(form)
        }

        private fun edit(change: (EditForm) -> EditForm) {
            val form = _state.value.form ?: return
            setForm(change(form))
        }

        private fun editItem(index: Int, change: (EditItem) -> EditItem) {
            edit { f -> f.copy(items = f.items.mapIndexed { i, item -> if (i == index) change(item) else item }) }
            _state.update { it.copy(invalid = it.invalid - index) }
        }

        /** Live rescale (L2): kcal and macros follow the amount as he types. */
        fun onAmount(index: Int, text: String) = editItem(index) { item ->
            val value = text.num()
            val scaled = value?.let { PortionMath.rescale(item.base, item.unit, it) }
            if (scaled == null || scaled == item.base && value != PortionMath.amountOf(item.base, item.unit)) {
                item.copy(amount = text)
            } else {
                // V2-04: a new amount in the same unit keeps the stored unit; only a unit change resets it.
                item.copy(amount = text, values = item.values.withNumbers(scaled))
            }
        }

        fun onUnit(index: Int, unit: AmountUnit) = editItem(index) { item ->
            val base = PortionMath.withUnit(item.current(), unit)
            item.rebased(base)
                .copy(
                    unit = unit,
                    amount = PortionMath.amountOf(base, unit)?.fmt().orEmpty(),
                    // R3-07: the stored unit is kept whenever the unit is the load-time one (away and back too).
                    keptUnit = unit == item.loadUnit,
                )
        }

        /** Name, kcal or macros typed directly: they become the reference at the current amount. */
        fun onValues(index: Int, values: ItemValues) {
            val before = _state.value.form?.items?.getOrNull(index)?.values?.name
            setValues(index, values)
            if (before != null && values.name != before) suggestFor(index, values.name)
        }

        private fun setValues(index: Int, values: ItemValues) = editItem(index) { item ->
            val current = item.current()
            // CR-17: a value he didn't retype stays exact (the text is only its rounded display).
            val typed = current.copy(
                kcal = values.kcal.exactOr(current.kcal),
                proteinG = values.protein.exactOr(current.proteinG),
                carbsG = values.carbs.exactOr(current.carbsG),
                fatG = values.fat.exactOr(current.fatG),
            )
            item.rebased(typed).copy(values = values)
        }

        /** Meal-level ×½ / ×2: every item, amount and values. */
        fun scale(factor: Double) = edit { f ->
            f.copy(
                items = f.items.map { item ->
                    val base = PortionMath.multiply(item.current(), factor)
                    val amount = PortionMath.amountOf(base, item.unit)?.fmt() ?: item.amount
                    item.rebased(base).copy(amount = amount, values = item.values.withNumbers(base))
                },
            )
        }

        /** 012 T629 (FR-W51): „כל הארוחה (N פריטים)“ — the same draft, now the whole meal (time, meal, delete all). */
        fun wholeMeal() {
            handle[FOCUS] = null
            _state.update { it.copy(focusItem = null) }
        }

        /**
         * 012 T629 (FR-W51): the item editor's ×½ ×1 ×2 — [factor] times the item as it was logged (×1 = back to it);
         * an item added in this sheet scales from what is typed.
         */
        fun scaleItem(index: Int, factor: Double) = viewModelScope.launch {
            val form = _state.value.form ?: return@launch
            val id = form.items.getOrNull(index)?.id ?: return@launch
            val logged = food.get(form.entryId)?.items?.firstOrNull { it.id == id }
                ?.let { it.toEditItem(PortionLabel.shown(it.unit, food.portionNamesOf(it.libraryFoodId))) }
            editItem(index) { item ->
                val from = logged?.takeIf { it.unit == item.unit } ?: item
                val base = PortionMath.multiply(from.current(), factor)
                val amount = PortionMath.amountOf(base, item.unit)?.fmt() ?: item.amount
                item.rebased(base).copy(amount = amount, values = item.values.withNumbers(base))
            }
        }

        /**
         * 012 T629 (FR-W51, FR-W52): the item editor's „מחק“ — the item leaves the meal in one save (one journal
         * group, „נמחק: חומוס“); the meal's last item deletes the meal. Never asks: the change bar undoes it.
         */
        fun deleteItem() = viewModelScope.launch {
            val s = _state.value
            val form = s.form ?: return@launch
            val index = s.focusIndex.takeIf { it >= 0 } ?: return@launch
            if (s.done || s.saving) return@launch
            if (form.items.size <= 1) {
                delete()
                return@launch
            }
            setForm(form.copy(items = form.items.filterIndexed { i, _ -> i != index }))
            _state.update { it.copy(invalid = emptySet()) }
            saveNow()
        }

        fun removeItem(index: Int) = edit { f ->
            if (f.items.size <= 1) f else f.copy(items = f.items.filterIndexed { i, _ -> i != index })
        }.also { _state.update { it.copy(invalid = emptySet()) } }

        private fun setNewItem(item: ItemForm?) {
            _state.update { it.copy(newItem = item, newItemInvalid = false) }
            handle[NEW_ITEM] = item?.let { json.encodeToString(it) }
        }

        /** "+ Add item": opens the new-item form; with one already open, adds it first and opens the next one. */
        fun startNewItem() {
            if (_state.value.newItem == null || commitNewItem()) setNewItem(ItemForm())
        }

        fun onNewItem(item: ItemForm) = setNewItem(item)

        /** The ✕ on the new-item form: nothing is added (a meal with no items keeps its form open). */
        fun cancelNewItem() {
            if (_state.value.form?.items?.isEmpty() == true) setNewItem(ItemForm()) else setNewItem(null)
        }

        /**
         * The typed new item joins the meal's items (saved with the meal on Save). False = it can't be added as
         * typed: the field is marked (manual entry's rules, [itemProblem]) and nothing changes.
         */
        private fun commitNewItem(): Boolean {
            val typed = _state.value.newItem ?: return true
            if (itemProblem(typed) != null) {
                _state.update { it.copy(newItemInvalid = true) }
                return false
            }
            val form = _state.value.form ?: return false
            val createdAt = maxOf(clock.nowMillis(), (form.items.maxOfOrNull { it.createdAt } ?: 0L) + 1)
            setForm(form.copy(items = form.items + typed.toEditItem(createdAt)))
            setNewItem(null)
            return true
        }

        fun onSlot(slot: MealSlot) = edit { it.copy(slot = slot) }

        fun onNote(note: String) = edit { it.copy(note = note.take(MAX_NOTE)) }

        /** ‹ › day: back any day, ahead up to a week (planned, G19). */
        fun stepDay(days: Long) = edit { f ->
            val next = LocalDate.parse(f.day).plusDays(days)
            val last = LocalDate.parse(f.today).plusDays(CopyPlan.MAX_DAYS_AHEAD)
            if (next > last) f else f.copy(day = next.toString())
        }

        fun onTime(hour: Int, minute: Int) = edit { it.copy(time = LocalTime.of(hour, minute).hhmm()) }

        /** Save: one write (a second tap while saving, or after done, does nothing — SM-F-05). */
        fun save() = viewModelScope.launch { saveNow() }

        /**
         * FT-05 (P9): the sheet was swiped away, tapped outside or closed with Back. His changes are kept — saved,
         * with Undo on Today ("Meal updated · Undo"); nothing changed = it just closes. FT2-01: the sheet never comes
         * back by itself — an empty meal with a blank new-item form closes and writes nothing; a draft that can't be
         * saved (or a meal changed meanwhile) closes too, the meal as it was, with "Changes not saved · Restore"
         * ([closedUnsaved]). FT2-16: a save already running finishes first (no second write, no flash).
         */
        fun dismiss() = viewModelScope.launch {
            _state.first { !it.saving }
            if (_state.value.done) return@launch
            val s = _state.value
            val form = s.form
            // CR3-04: dismissed before the meal loaded - nothing of his to keep, so it just closes.
            if (form == null) {
                _state.update { it.copy(done = true) }
                return@launch
            }
            // CR3-03 = FT3-07: an empty meal closes at once only when nothing changed - a new meal, time or note is
            // his work, so it goes the save way (and "Not saved · Keep editing" when it can't be saved).
            if (form.items.isEmpty() && s.newItem?.isEmpty() != false && !dirty(form)) {
                setNewItem(null)
                _state.update { it.copy(done = true) } // nothing to save, nothing lost
                return@launch
            }
            if (!saveNow() && !_state.value.done) {
                unsavedOut.trySend(if (_state.value.conflict) NotSaved.MEAL_CHANGED else NotSaved.NEEDS_FIX)
            }
        }

        /** [close] false: a save on the way to Duplicate/Move; "done" is signalled by that action, never before. */
        private suspend fun saveNow(close: Boolean = true): Boolean {
            val s = _state.value
            val form = s.form ?: return false
            if (s.saving || s.done || !takeNewItem(form)) return false
            return saveForm(_state.value.form ?: return false, close)
        }

        /**
         * T409: a typed new item is saved with the meal; a meal can't be saved with no items at all. False = the new
         * item can't be added as typed (marked, one REJECT).
         */
        private fun takeNewItem(form: EditForm): Boolean {
            val typed = _state.value.newItem ?: return true
            if (typed.isEmpty() && form.items.isNotEmpty()) {
                setNewItem(null) // an untouched form is not an item
                return true
            }
            val added = commitNewItem()
            if (!added) _state.update { it.copy(rejects = it.rejects + 1) }
            return added
        }

        private suspend fun saveForm(form: EditForm, close: Boolean = true): Boolean {
            val invalid = form.items.indices.filter { form.items[it].toEntity(form.entryId) == null }.toSet()
            if (invalid.isNotEmpty()) {
                _state.update { it.copy(invalid = invalid, rejects = it.rejects + 1) }
                return false
            }
            _state.update { it.copy(saving = true) }
            try {
                return persist(form, close)
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }

        private suspend fun persist(form: EditForm, close: Boolean = true): Boolean {
            if (!dirty(form)) {
                if (close) _state.update { it.copy(done = true) }
                return true
            }
            val out = try {
                food.saveIfUnchanged(form.entryId, form.expectedUpdatedAt, entryEdit(form))
            } catch (e: app.kalil.data.journal.DayClosedException) {
                // F1-20 (D-94): once reopened, this same save runs here — the sheet closes with its Undo (or shows
                // the meal changed meanwhile), never a save it doesn't know about.
                food.changes.dayLockAsks.instead(e) { persist(form, close) }
                throw e
            }
            return when (out) {
                is EditOutcome.Saved -> {
                    undo.emit(out.undo)
                    if (close) _state.update { it.copy(done = true) }
                    true
                }
                is EditOutcome.Changed -> conflict(deleted = false)
                EditOutcome.Gone -> conflict(deleted = true)
            }
        }

        private fun conflict(deleted: Boolean): Boolean {
            _state.update { it.copy(conflict = true, entryDeleted = deleted) }
            return false
        }

        private fun entryEdit(form: EditForm) = EntryEdit(
            slot = form.slot,
            items = form.items.mapNotNull { it.toEntity(form.entryId) },
            day = LocalDate.parse(form.day).takeIf { form.day != form.loadedDay || form.time != form.loadedTime },
            time = LocalTime.parse(form.time).takeIf { form.day != form.loadedDay || form.time != form.loadedTime },
            note = form.note.trim().ifEmpty { null },
        )

        private suspend fun dirty(form: EditForm): Boolean {
            val now = food.get(form.entryId) ?: return true
            if (now.entry.updatedAt != form.expectedUpdatedAt || now.entry.deletedAt != null) return true
            return formOf(now).copy(today = form.today) != form
        }

        /** "Use theirs": drop the draft and show the meal as it is now (a deleted meal closes the sheet). */
        fun useLatest() = viewModelScope.launch {
            val form = _state.value.form ?: return@launch
            if (_state.value.entryDeleted) _state.update { it.copy(done = true) } else load(form.entryId)
        }

        /** "Keep mine": his draft over the newer meal; a meal deleted meanwhile comes back with it (SM-F-11). */
        fun keepMine() = viewModelScope.launch {
            val form = _state.value.form ?: return@launch
            if (_state.value.entryDeleted) {
                food.restoreWithEdit(form.entryId, entryEdit(form))?.let(undo::emit)
                _state.update { it.copy(done = true, conflict = false) }
                return@launch
            }
            val latest = food.get(form.entryId)?.entry?.updatedAt ?: return@launch
            setForm(form.copy(expectedUpdatedAt = latest))
            _state.update { it.copy(conflict = false) }
            saveNow()
        }

        /** F1-35d (H3-10): a double tap deletes and offers its Undo once (as [duplicate], CR-02). */
        fun delete() = viewModelScope.launch {
            val form = _state.value.form ?: return@launch
            if (_state.value.done || deleting) return@launch
            deleting = true
            try {
                food.deleteWithUndo(form.entryId)?.let { undo.emit(it) }
                _state.update { it.copy(done = true) }
            } finally {
                deleting = false
            }
        }

        private var deleting = false

        /** Duplicate the meal as he sees it: a pending edit is saved first. CR-02: a double tap duplicates once. */
        fun duplicate() {
            if (duplicating || _state.value.done) return
            duplicating = true
            viewModelScope.launch {
                try {
                    val form = _state.value.form ?: return@launch
                    if (!saveFirst(form)) return@launch
                    food.duplicate(form.entryId)?.let(undo::emit)
                    _state.update { it.copy(done = true) }
                } finally {
                    duplicating = false
                }
            }
        }

        private var duplicating = false

        /** G11 "העבר את הפריט": the item becomes its own meal in [slot], same day (a pending edit is saved first). */
        fun moveItem(index: Int, slot: MealSlot?, day: LocalDate? = null) = viewModelScope.launch {
            val form = _state.value.form ?: return@launch
            val itemId = form.items.getOrNull(index)?.id ?: return@launch
            if (!saveFirst(form)) return@launch
            // T406 (G19): the shown day by default, or another day up to a week ahead; null slot = this meal's.
            val target = CopyPlan.Target(day ?: LocalDate.parse(form.day), slot)
            food.moveItem(form.entryId, itemId, target)?.let(undo::emit)
            _state.update { it.copy(done = true) }
        }

        private suspend fun saveFirst(form: EditForm): Boolean {
            if (_state.value.saving || _state.value.done) return false
            if (!dirty(form)) return true
            // Root cause of the T403 Duplicate flake: saveNow() used to set done = true and this reset it, so "done"
            // flickered before the copy was written (a test, or the sheet, could close on the edit alone).
            return saveNow(close = false)
        }

        /** A checked new item ([itemProblem] is null) as a sheet item: grams when given, origin MANUAL. */
        private fun ItemForm.toEditItem(createdAt: Long): EditItem {
            val g = grams.num()
            val values = ItemValues(
                name = name.trim(),
                kcal = (kcal.num() ?: 0.0).fmt(),
                protein = (protein.num() ?: 0.0).fmt(),
                carbs = (carbs.num() ?: 0.0).fmt(),
                fat = (fat.num() ?: 0.0).fmt(),
            )
            return EditItem(
                id = DayClock.newId(),
                createdAt = createdAt,
                amount = g?.fmt().orEmpty(),
                unit = AmountUnit.GRAM,
                values = values,
                baseGrams = g,
                baseQty = null,
                baseKcal = values.kcal.num() ?: 0.0,
                baseProtein = values.protein.num() ?: 0.0,
                baseCarbs = values.carbs.num() ?: 0.0,
                baseFat = values.fat.num() ?: 0.0,
                origin = ItemOrigin.MANUAL,
            )
        }

        private fun FoodItemEntity.toEditItem(label: String?): EditItem {
            val unit = when {
                unit == UNIT_PIECE && qty != null -> AmountUnit.PIECE
                grams != null -> AmountUnit.GRAM
                qty != null -> AmountUnit.PORTION
                else -> AmountUnit.GRAM
            }
            val portion = Portion(grams, qty, kcal, proteinG, carbsG, fatG)
            return EditItem(
                id = id,
                createdAt = createdAt,
                amount = PortionMath.amountOf(portion, unit)?.fmt().orEmpty(),
                unit = unit,
                values = ItemValues(name, kcal.fmt(), proteinG.fmt(), carbsG.fmt(), fatG.fmt()),
                baseGrams = grams,
                baseQty = qty,
                baseKcal = kcal,
                baseProtein = proteinG,
                baseCarbs = carbsG,
                baseFat = fatG,
                origin = origin,
                aiConfidence = aiConfidence,
                libraryFoodId = libraryFoodId,
                unitLabel = label,
                ml = ml,
                storedUnit = this.unit,
                keptUnit = true,
                loadUnit = unit,
            )
        }

        private companion object {
            const val ENTRY_ID = "entryId"
            const val FORM = "edit_form"
            const val NEW_ITEM = "edit_new_item"
            const val FOCUS = "edit_focus_item"
            const val MAX_NOTE = 200
            const val UNIT_PIECE = "piece"
            const val UNIT_SERVING = "serving"
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        }

        /** The item now: amounts from the typed amount, values from the typed values. */
        private fun EditItem.current(): Portion {
            // CR-17: what he didn't change keeps its exact value — never re-read from the rounded text he sees.
            val untouched = amount == PortionMath.amountOf(base, unit)?.fmt().orEmpty()
            val scaled = if (untouched) base else amount.num()?.let { PortionMath.rescale(base, unit, it) } ?: base
            return scaled.copy(
                kcal = values.kcal.exactOr(scaled.kcal),
                proteinG = values.protein.exactOr(scaled.proteinG),
                carbsG = values.carbs.exactOr(scaled.carbsG),
                fatG = values.fat.exactOr(scaled.fatG),
            )
        }

        /** The typed number, unless the text is just [exact] as shown (rounded): then [exact] itself (CR-17). */
        private fun String.exactOr(exact: Double): Double = if (this == exact.fmt()) exact else num() ?: exact

        private fun EditItem.rebased(p: Portion) = copy(
            baseGrams = p.grams,
            baseQty = p.qty,
            baseKcal = p.kcal,
            baseProtein = p.proteinG,
            baseCarbs = p.carbsG,
            baseFat = p.fatG,
        )

        /** The typed amount is usable: above 0 and in range, or blank when the item never had one. */
        private fun EditItem.amountOk(): Boolean {
            val typed = amount.num()
            return when {
                amount.isBlank() -> PortionMath.amountOf(base, unit) == null
                typed == null || typed <= 0.0 -> false
                unit == AmountUnit.GRAM -> typed <= NutritionValidator.MAX_GRAMS_PER_ITEM
                else -> typed <= MAX_COUNT
            }
        }

        private fun ItemValues.ok(): Boolean = name.isNotBlank() &&
            kcal.num()?.let { it in 0.0..NutritionValidator.MAX_KCAL_PER_ITEM } == true &&
            listOf(protein, carbs, fat).all { v -> v.isBlank() || (v.num() ?: -1.0) >= 0 } &&
            !app.kalil.ui.components.macrosAboveMax(protein, carbs, fat) // F1-24b (FR-L53)

        private fun EditItem.countLabel(): String? = if (keptUnit) storedUnit else changedLabel()

        private fun EditItem.changedLabel(): String? = when (unit) {
            AmountUnit.PIECE -> UNIT_PIECE
            AmountUnit.PORTION -> unitLabel?.takeUnless { it == UNIT_PIECE || it == "g" } ?: UNIT_SERVING
            AmountUnit.GRAM -> unitLabel
        }

        /** The row to save; null = something can't be saved (P3 marks the item). */
        private fun EditItem.toEntity(entryId: String): FoodItemEntity? {
            if (!amountOk() || !values.ok()) return null
            val p = current()
            val label = countLabel()
            return FoodItemEntity(
                id = id,
                createdAt = createdAt,
                updatedAt = 0,
                entryId = entryId,
                name = values.name.trim(),
                grams = p.grams,
                kcal = p.kcal,
                proteinG = p.proteinG,
                carbsG = p.carbsG,
                fatG = p.fatG,
                origin = origin,
                aiConfidence = aiConfidence,
                libraryFoodId = libraryFoodId,
                qty = p.qty,
                unit = label.takeIf { p.qty != null },
                ml = ml,
            )
        }
    }

private const val MAX_COUNT = 1000.0

/** T407: the item's count and grams at the typed amount ("2 slices · 60 g" scales together as he types). */
fun EditItem.shownPortion(): Portion =
    typedDecimal(amount).toDoubleOrNull()?.let { PortionMath.rescale(base, unit, it) } ?: base

private fun ItemValues.withNumbers(p: Portion) =
    copy(kcal = p.kcal.fmt(), protein = p.proteinG.fmt(), carbs = p.carbsG.fmt(), fat = p.fatG.fmt())

internal fun String.num(): Double? = typedDecimal(this).takeIf { it.isNotEmpty() }?.toDoubleOrNull()

/** Nothing typed in the new-item form yet (Save ignores it unless the meal has no items). */
private fun ItemForm.isEmpty() = listOf(name, grams, kcal, protein, carbs, fat).all { it.isBlank() }

/** One decimal at most, no trailing ".0" (what he reads back is what is saved, rounded). */
internal fun Double.fmt(): String {
    val r = Math.round(this * TENTHS) / TENTHS
    return if (r % 1.0 == 0.0) r.toLong().toString() else r.toString()
}

private const val TENTHS = 10.0

private fun LocalTime.hhmm(): String = "%02d:%02d".format(hour, minute)

/** FT3-01: why a dismissed draft wasn't saved - the snackbar says which. */
enum class NotSaved {
    /** An item can't be saved as typed (a half-typed item, a cleared amount, an empty meal). */
    NEEDS_FIX,

    /** The meal changed (or was deleted) since the sheet opened. */
    MEAL_CHANGED,
}
