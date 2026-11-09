package app.kalil.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.food.AmountUnit
import app.kalil.core.food.CopyPlan
import app.kalil.core.food.NutritionValidator
import app.kalil.core.food.Portion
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
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
) {
    val base: Portion get() = Portion(baseGrams, baseQty, baseKcal, baseProtein, baseCarbs, baseFat)
}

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
) {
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
    ) : ViewModel() {
        private val _state = MutableStateFlow(EditEntryUiState(form = restored()))
        val state: StateFlow<EditEntryUiState> = _state.asStateFlow()

        init {
            val id = handle.get<String>(ENTRY_ID)
            if (id != null && _state.value.form == null) viewModelScope.launch { load(id) }
        }

        /** The sheet opened for [entryId] (a restored draft for the same meal is kept). */
        fun open(entryId: String) {
            if (_state.value.form?.entryId == entryId || handle.get<String>(ENTRY_ID) == entryId) return
            handle[ENTRY_ID] = entryId
            viewModelScope.launch { load(entryId) }
        }

        private fun restored(): EditForm? =
            handle.get<String>(FORM)?.let { runCatching { json.decodeFromString<EditForm>(it) }.getOrNull() }

        private suspend fun load(id: String, conflict: Boolean = false) {
            val e = food.get(id)?.takeIf { it.entry.deletedAt == null }
            if (e == null) {
                _state.update { it.copy(done = true) }
                return
            }
            setForm(formOf(e))
            _state.update { it.copy(conflict = conflict, entryDeleted = false, invalid = emptySet()) }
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
                items = e.items.sortedBy { it.createdAt }.map { it.toEditItem() },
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
                item.copy(amount = text, values = item.values.withNumbers(scaled))
            }
        }

        fun onUnit(index: Int, unit: AmountUnit) = editItem(index) { item ->
            val base = PortionMath.withUnit(item.current(), unit)
            item.rebased(base).copy(unit = unit, amount = PortionMath.amountOf(base, unit)?.fmt().orEmpty())
        }

        /** Name, kcal or macros typed directly: they become the reference at the current amount. */
        fun onValues(index: Int, values: ItemValues) = editItem(index) { item ->
            val current = item.current()
            val typed = current.copy(
                kcal = values.kcal.num() ?: current.kcal,
                proteinG = values.protein.num() ?: current.proteinG,
                carbsG = values.carbs.num() ?: current.carbsG,
                fatG = values.fat.num() ?: current.fatG,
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

        fun removeItem(index: Int) = edit { f ->
            if (f.items.size <= 1) f else f.copy(items = f.items.filterIndexed { i, _ -> i != index })
        }.also { _state.update { it.copy(invalid = emptySet()) } }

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

        private suspend fun saveNow(): Boolean {
            val s = _state.value
            val form = s.form ?: return false
            if (s.saving || s.done) return false
            val invalid = form.items.indices.filter { form.items[it].toEntity(form.entryId) == null }.toSet()
            if (invalid.isNotEmpty()) {
                _state.update { it.copy(invalid = invalid, rejects = it.rejects + 1) }
                return false
            }
            _state.update { it.copy(saving = true) }
            try {
                return persist(form)
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }

        private suspend fun persist(form: EditForm): Boolean {
            if (!dirty(form)) {
                _state.update { it.copy(done = true) }
                return true
            }
            return when (val out = food.saveIfUnchanged(form.entryId, form.expectedUpdatedAt, entryEdit(form))) {
                is EditOutcome.Saved -> {
                    undo.emit(out.undo)
                    _state.update { it.copy(done = true) }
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

        fun delete() = viewModelScope.launch {
            val form = _state.value.form ?: return@launch
            if (_state.value.done) return@launch
            if (food.softDelete(form.entryId)) undo.emit(UndoEvent.Deleted(form.entryId))
            _state.update { it.copy(done = true) }
        }

        /** Duplicate the meal as he sees it: a pending edit is saved first. */
        fun duplicate() = viewModelScope.launch {
            val form = _state.value.form ?: return@launch
            if (!saveFirst(form)) return@launch
            food.duplicate(form.entryId)?.let(undo::emit)
            _state.update { it.copy(done = true) }
        }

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
            val saved = saveNow()
            if (saved) _state.update { it.copy(done = false) }
            return saved
        }

        private fun FoodItemEntity.toEditItem(): EditItem {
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
                unitLabel = this.unit,
                ml = ml,
            )
        }

        private companion object {
            const val ENTRY_ID = "entryId"
            const val FORM = "edit_form"
            const val MAX_NOTE = 200
            const val UNIT_PIECE = "piece"
            const val UNIT_SERVING = "serving"
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        }

        /** The item now: amounts from the typed amount, values from the typed values. */
        private fun EditItem.current(): Portion {
            val scaled = amount.num()?.let { PortionMath.rescale(base, unit, it) } ?: base
            return scaled.copy(
                kcal = values.kcal.num() ?: scaled.kcal,
                proteinG = values.protein.num() ?: scaled.proteinG,
                carbsG = values.carbs.num() ?: scaled.carbsG,
                fatG = values.fat.num() ?: scaled.fatG,
            )
        }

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
            listOf(protein, carbs, fat).all { v -> v.isBlank() || (v.num() ?: -1.0) >= 0 }

        private fun EditItem.countLabel(): String? = when (unit) {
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
    amount.replace(',', '.').trim().toDoubleOrNull()?.let { PortionMath.rescale(base, unit, it) } ?: base

private fun ItemValues.withNumbers(p: Portion) =
    copy(kcal = p.kcal.fmt(), protein = p.proteinG.fmt(), carbs = p.carbsG.fmt(), fat = p.fatG.fmt())

internal fun String.num(): Double? = replace(',', '.').trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()

/** One decimal at most, no trailing ".0" (what he reads back is what is saved, rounded). */
internal fun Double.fmt(): String {
    val r = Math.round(this * TENTHS) / TENTHS
    return if (r % 1.0 == 0.0) r.toLong().toString() else r.toString()
}

private const val TENTHS = 10.0

private fun LocalTime.hhmm(): String = "%02d:%02d".format(hour, minute)
