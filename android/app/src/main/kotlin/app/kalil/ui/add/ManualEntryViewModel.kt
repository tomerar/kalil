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
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvents
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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
    val saveAsFavorite: Boolean = false,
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
                saveAsFavorite = handle.get<Boolean>(FAVORITE) == true,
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

        fun onFavorite(on: Boolean) {
            _state.update { it.copy(saveAsFavorite = on) }
            handle[FAVORITE] = on
        }

        fun save() = viewModelScope.launch {
            val s = _state.value
            if (s.saving || s.done) return@launch // a double tap saves once (SM-F-05)
            val parsed = s.items.map { it.parse() }
            val invalid = parsed.indices.filter { parsed[it] == null }.toSet()
            if (invalid.isNotEmpty()) {
                _state.update { it.copy(invalid = invalid, rejects = it.rejects + 1) }
                return@launch
            }
            _state.update { it.copy(saving = true) }
            try {
                persist(s, parsed.filterNotNull())
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }

        private suspend fun persist(s: ManualEntryUiState, items: List<NewItem>) {
            // 006 T508 (FR-B08, A-14): a manual entry is remembered like every other route — except when he saves it
            // as a favorite, which is its own library row (learning too would count it twice).
            val request = LogRequest(
                FoodSource.MANUAL,
                items,
                s.slot,
                day = day,
                entryId = newEntryId,
                learn = !s.saveAsFavorite,
            )
            val outcome = food.log(request)
            undo.emit(outcome)
            // A save repeated after a process death (the meal is already there): nothing is counted twice.
            val retried = outcome is LogOutcome.AlreadySaved
            if (s.saveAsFavorite) {
                val name = items.joinToString(" + ") { i -> i.name }
                // BUG-022 (F28 I1): a retry saves the favorite only if the first save died before it did.
                val saved = retried &&
                    library.observeFavorites().first().any { it.name.equals(name, ignoreCase = true) }
                if (!saved) food.get(newEntryId)?.let { library.saveAsFavorite(it, name) }
            }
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
