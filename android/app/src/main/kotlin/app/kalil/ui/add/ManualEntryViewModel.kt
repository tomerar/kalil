package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.food.NutritionValidator
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvents
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One editable item row (text fields as typed; "," accepted as decimal separator). */
@kotlinx.serialization.Serializable
data class ItemForm(
    val id: String? = null,
    val name: String = "",
    val grams: String = "",
    val kcal: String = "",
    val protein: String = "",
    val carbs: String = "",
    val fat: String = "",
    val origin: ItemOrigin = ItemOrigin.MANUAL,
)

data class ManualEntryUiState(
    val slot: MealSlot? = null,
    val items: List<ItemForm> = listOf(ItemForm()),
    /** 007 FR-M14: „גם לשמור לאוכל שלי“ (off by default) — the one save writer (T520), never a ★. */
    val saveToMyFoods: Boolean = false,
    /** 007 A-8: a save whose name is taken waits for „עדכן אותו / שמור כחדש“ — nothing is written while it shows. */
    val clash: app.kalil.ui.library.ClashPrompt? = null,
    /** Indexes of items with invalid numbers. */
    val invalid: Set<Int> = emptySet(),
    /** F04 B2: items whose kcal and macros disagree by > 25 % — a warning, saving still allowed. */
    val mismatch: Set<Int> = emptySet(),
    val done: Boolean = false,
    /** A save went through (morph + CONFIRM + "Saved"). */
    val saved: Boolean = false,
    /** Bumped on every refused save: one REJECT + shake per attempt. */
    val rejects: Int = 0,
    /** A save is running: a second tap does nothing (SM-F-05). */
    val saving: Boolean = false,
)

/** Manual entry of a new meal (T038). Editing a logged meal is the edit sheet's job (T403, G21). */
@HiltViewModel
class ManualEntryViewModel
    @Inject
    constructor(
        private val handle: SavedStateHandle,
        private val food: FoodRepository,
        private val library: LibraryRepository,
        private val undo: UndoEvents,
    ) : ViewModel() {
        /** A forgotten meal for an earlier day (Today's ‹ day › view, T318). */
        private val day: String? = handle.get<String>("day")

        /** A new meal's id: made once and kept in the saved state, so a repeated save logs it once (SM-F-05). */
        private val newEntryId: String = handle.get<String>(NEW_ID) ?: DayClock.newId().also { handle[NEW_ID] = it }
        private val _state = MutableStateFlow(
            ManualEntryUiState(
                // SM-F-10: the chosen meal and "save as favorite" survive process death (the "slot" route arg is
                // only the start value).
                slot = (handle.get<String>(SLOT) ?: handle.get<String>("slot"))?.let { s ->
                    MealSlot.entries.firstOrNull { it.name == s }
                },
                saveToMyFoods = handle.get<Boolean>(FAVORITE) == true,
                // A-8 (F38 I1): the open clash question survives process death.
                clash = handle.get<String>(CLASH)?.let {
                    runCatching { json.decodeFromString<app.kalil.ui.library.ClashPrompt>(it) }.getOrNull()
                },
            ),
        )
        val state: StateFlow<ManualEntryUiState> = _state.asStateFlow()

        init {
            // F04 I1: what was typed survives process death (restored from the saved state).
            val saved = handle.get<String>(FORM)?.let {
                runCatching { json.decodeFromString<List<ItemForm>>(it) }.getOrNull()
            }
            if (saved != null) _state.update { it.copy(items = saved, mismatch = mismatches(saved)) }
        }

        fun onItem(index: Int, item: ItemForm) = edit {
            val items = it.items.toMutableList().also { l -> l[index] = item }
            it.copy(items = items, invalid = it.invalid - index, mismatch = mismatches(items))
        }

        fun addItem() = edit { it.copy(items = it.items + ItemForm()) }

        /** Every form change is mirrored into the saved state. */
        private fun edit(change: (ManualEntryUiState) -> ManualEntryUiState) {
            _state.update(change)
            handle[FORM] = json.encodeToString(_state.value.items)
        }

        private fun mismatches(items: List<ItemForm>): Set<Int> = items.indices.filter { i ->
            val f = items[i]
            val kcal = f.kcal.num() ?: return@filter false
            NutritionValidator.macroMismatch(kcal, f.protein.num() ?: 0.0, f.carbs.num() ?: 0.0, f.fat.num() ?: 0.0)
        }.toSet()

        fun removeItem(index: Int) = edit { s ->
            if (s.items.size <=
                1
            ) {
                s
            } else {
                val items = s.items.filterIndexed { i, _ -> i != index }
                s.copy(items = items, invalid = emptySet(), mismatch = mismatches(items))
            }
        }

        fun onSlot(slot: MealSlot?) {
            _state.update { it.copy(slot = slot) }
            handle[SLOT] = slot?.name ?: NO_SLOT
        }

        fun onSaveToMyFoods(on: Boolean) {
            _state.update { it.copy(saveToMyFoods = on) }
            handle[FAVORITE] = on
        }

        /** 007 A-8: the clash answer — Cancel writes nothing; Update / Save as new log and save in one transaction. */
        fun onClash(answer: app.kalil.ui.library.ClashAnswer) {
            val prompt = _state.value.clash ?: return
            setClash(null)
            val mode = when (answer) {
                app.kalil.ui.library.ClashAnswer.CANCEL -> return
                app.kalil.ui.library.ClashAnswer.UPDATE ->
                    if (prompt.canUpdate) app.kalil.food.SaveMode.Update(prompt.rowId) else return
                app.kalil.ui.library.ClashAnswer.NEW -> app.kalil.food.SaveMode.New
            }
            save(mode)
        }

        /** The saved state first: whoever sees the question can rely on it surviving process death. */
        private fun setClash(prompt: app.kalil.ui.library.ClashPrompt?) {
            handle[CLASH] = prompt?.let { json.encodeToString(it) }
            _state.update { it.copy(clash = prompt) }
        }

        fun save() = save(null)

        /** [mode] null = not asked yet: a taken name asks first (A-8), a free one saves as new. */
        private fun save(mode: app.kalil.food.SaveMode?) = viewModelScope.launch {
            val s = _state.value
            if (s.saving || s.done || s.clash != null) return@launch // a double tap saves once (SM-F-05)
            val parsed = s.items.map { it.parse() }
            val invalid = parsed.indices.filter { parsed[it] == null }.toSet()
            if (invalid.isNotEmpty()) {
                _state.update { it.copy(invalid = invalid, rejects = it.rejects + 1) }
                return@launch
            }
            _state.update { it.copy(saving = true) }
            try {
                val items = parsed.filterNotNull()
                // A-8: a retry after the log was written (process death) is AlreadySaved — never a second save or a
                // clash with the row the first one made.
                if (food.get(newEntryId) != null) return@launch persist(s, items, null)
                val save = if (s.saveToMyFoods) ownerSave(items, mode ?: app.kalil.food.SaveMode.New) else null
                val clash = if (save != null && mode == null) library.clash(save.name, save.shape) else null
                if (clash != null) {
                    setClash(app.kalil.ui.library.ClashPrompt(clash.row.name, clash.canUpdate, clash.row.id))
                    return@launch
                }
                persist(s, items, save)
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }

        private fun ownerSave(items: List<NewItem>, mode: app.kalil.food.SaveMode) = app.kalil.food.OwnerSave(
            items.joinToString(" + ") { it.name },
            items.map { app.kalil.food.LibraryComponent(it.name, it.grams, it.kcal, it.proteinG, it.carbsG, it.fatG) },
            mode,
        )

        private suspend fun persist(s: ManualEntryUiState, items: List<NewItem>, save: app.kalil.food.OwnerSave?) {
            // 006 T508 (FR-B08, A-14): a manual entry is remembered like every other route — except when he saves it
            // to My foods, which is its own library row (learning too would count it twice). 007 A-8: the save runs in
            // the log's transaction and its Undo; a retry of the same entry id writes neither twice.
            val request = LogRequest(
                FoodSource.MANUAL,
                items,
                s.slot,
                day = day,
                entryId = newEntryId,
                learn = save == null,
                save = save,
            )
            undo.emit(food.log(request))
            _state.update { it.copy(done = true, saved = true) }
        }

        private fun ItemForm.parse(): NewItem? {
            val kcal = kcal.num() ?: return null
            val p = protein.num() ?: 0.0
            val c = carbs.num() ?: 0.0
            val f = fat.num() ?: 0.0
            val g = grams.num()
            val ok = name.isNotBlank() &&
                kcal in 0.0..NutritionValidator.MAX_KCAL_PER_ITEM &&
                listOf(p, c, f).all { it >= 0 } &&
                (g == null || g in 0.0..NutritionValidator.MAX_GRAMS_PER_ITEM)
            return if (ok) NewItem(name.trim(), g, kcal, p, c, f, origin) else null
        }

        private fun String.num(): Double? = replace(',', '.').trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()

        private companion object {
            const val FORM = "form"
            const val NEW_ID = "new_entry_id"
            const val SLOT = "form_slot"
            const val FAVORITE = "form_favorite"
            const val CLASH = "form_clash"

            /** "By time" chosen explicitly (null slot) — distinct from "not chosen yet". */
            const val NO_SLOT = "-"
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        }
    }

/** Which field of a meal item is wrong, first problem first (003 re-audit R-03); null = the item is fine. */
enum class ItemProblem { NAME, KCAL, GRAMS, MACROS }

fun itemProblem(item: ItemForm): ItemProblem? {
    fun String.num(): Double? = replace(',', '.').trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val kcal = item.kcal.num()
    val grams = item.grams.num()
    val macros = listOf(item.protein, item.carbs, item.fat).map { it.num() ?: 0.0 }
    val badNumber = listOf(item.protein, item.carbs, item.fat).any { it.isNotBlank() && it.num() == null }
    return when {
        item.name.isBlank() -> ItemProblem.NAME
        kcal == null || kcal !in 0.0..app.kalil.core.food.NutritionValidator.MAX_KCAL_PER_ITEM -> ItemProblem.KCAL
        item.grams.isNotBlank() &&
            (grams == null || grams !in 0.0..app.kalil.core.food.NutritionValidator.MAX_GRAMS_PER_ITEM) ->
            ItemProblem.GRAMS
        badNumber || macros.any { it < 0 } -> ItemProblem.MACROS
        else -> null
    }
}
