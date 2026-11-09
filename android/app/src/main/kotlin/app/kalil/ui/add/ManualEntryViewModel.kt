package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.food.NutritionValidator
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvent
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
    val editing: Boolean = false,
    val slot: MealSlot? = null,
    val items: List<ItemForm> = listOf(ItemForm()),
    val saveAsFavorite: Boolean = false,
    /** Indexes of items with invalid numbers. */
    val invalid: Set<Int> = emptySet(),
    /** The meal changed while editing; the form was reloaded with the latest version. */
    val conflict: Boolean = false,
    /** The conflict is a delete: the meal was deleted while the form was open (review). */
    val entryDeleted: Boolean = false,
    /** F04 B2: items whose kcal and macros disagree by > 25 % — a warning, saving still allowed. */
    val mismatch: Set<Int> = emptySet(),
    val done: Boolean = false,
    /** A save went through (morph + CONFIRM + "Saved"); [done] alone = leave without saving (delete). */
    val saved: Boolean = false,
    /** Bumped on every refused save: one REJECT + shake per attempt. */
    val rejects: Int = 0,
    /** A save is running: a second tap does nothing (SM-F-05). */
    val saving: Boolean = false,
)

/** Manual entry + edit/delete (T038, FR-008). Deletes are soft and undoable from Today. */
@HiltViewModel
class ManualEntryViewModel
    @Inject
    constructor(
        private val handle: SavedStateHandle,
        private val food: FoodRepository,
        private val library: LibraryRepository,
        private val undo: UndoEvents,
        private val clock: DayClock,
    ) : ViewModel() {
        private val entryId: String? = handle.get<String>("entryId")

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
            if (saved != null) {
                _state.update { it.copy(items = saved, editing = entryId != null, mismatch = mismatches(saved)) }
            } else if (entryId != null) {
                viewModelScope.launch { load(entryId) }
            }
        }

        /** Loads the meal and remembers its version, so a change made meanwhile is never overwritten. */
        private suspend fun load(id: String, conflict: Boolean = false) {
            val e = food.get(id) ?: return
            handle[LOADED] = version(e)
            val items = e.items.ifEmpty { null }?.map { i ->
                ItemForm(
                    i.id,
                    i.name,
                    i.grams?.fmt().orEmpty(),
                    i.kcal.fmt(),
                    i.proteinG.fmt(),
                    i.carbsG.fmt(),
                    i.fatG.fmt(),
                    i.origin,
                )
            } ?: listOf(ItemForm(name = e.entry.note.orEmpty()))
            _state.update {
                it.copy(
                    editing = true,
                    slot = e.entry.mealSlot,
                    items = items,
                    mismatch = mismatches(items),
                    conflict = conflict,
                )
            }
            handle.remove<String>(FORM)
        }

        private fun version(e: app.kalil.data.repo.EntryWithItems): Long = e.version()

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
            var retried = false
            val id = if (entryId == null) {
                val outcome = food.log(LogRequest(FoodSource.MANUAL, items, s.slot, day = day, entryId = newEntryId))
                undo.emit(outcome)
                // A save repeated after a process death (the meal is already there): nothing is counted twice.
                retried = outcome is LogOutcome.AlreadySaved
                newEntryId
            } else {
                // QA C3-1 / A10: the version check and the save are one transaction. If the meal changed while
                // the form was open (e.g. a Claude correction accepted from a notification), nothing is written,
                // the owner's draft stays, and he chooses "Keep mine" or "Use latest".
                val loaded = handle.get<Long>(LOADED) ?: food.get(entryId)?.let(::version) ?: return
                val saved = food.saveIfUnchanged(entryId, loaded) { existing ->
                    val now = clock.nowMillis()
                    // Entering values for a pending/failed photo is the owner's confirmation (Constitution II).
                    val status = if (existing.entry.aiStatus == AiStatus.NONE) AiStatus.NONE else AiStatus.CONFIRMED
                    existing.entry.copy(mealSlot = s.slot ?: existing.entry.mealSlot, aiStatus = status) to
                        s.items.zip(items).map { (form, item) ->
                            val entity = item.toEntity(entryId, now)
                            if (form.id != null) entity.copy(id = form.id) else entity
                        }
                }
                if (!saved) {
                    val deleted = food.get(entryId)?.entry?.deletedAt != null
                    _state.update { it.copy(conflict = true, entryDeleted = deleted) }
                    return
                }
                entryId
            }
            if (s.saveAsFavorite) {
                val name = items.joinToString(" + ") { i -> i.name }
                // BUG-022 (F28 I1): a retry saves the favorite only if the first save died before it did.
                val saved = retried &&
                    library.observeFavorites().first().any { it.name.equals(name, ignoreCase = true) }
                if (!saved) food.get(id)?.let { library.saveAsFavorite(it, name) }
            }
            _state.update { it.copy(done = true, saved = true) }
        }

        /** "Use latest": drop the draft, show the meal as it is now. */
        fun useLatest() = viewModelScope.launch {
            val id = entryId ?: return@launch
            // Deleted meanwhile: "the latest" is no meal — close, the delete stands.
            if (_state.value.entryDeleted) _state.update { it.copy(done = true) } else load(id)
        }

        /** "Keep mine": the owner chose his draft over the newer meal — save it against the current version. */
        fun keepMine() = viewModelScope.launch {
            val id = entryId ?: return@launch
            if (_state.value.entryDeleted) {
                // SM-F-11: the meal was deleted meanwhile — it comes back with his draft, on its own day, with Undo.
                val st = _state.value
                val draft = st.items.zip(st.items.map { it.parse() }).mapNotNull { (form, item) ->
                    item?.toEntity(id, clock.nowMillis())?.let { e -> form.id?.let { e.copy(id = it) } ?: e }
                }
                if (draft.isNotEmpty()) food.restoreWithDraft(id, st.slot, draft)?.let(undo::emit)
                _state.update { it.copy(done = true, saved = true) }
                return@launch
            }
            food.get(id)?.let { handle[LOADED] = version(it) }
            _state.update { it.copy(conflict = false) }
            save().join()
        }

        fun delete() = viewModelScope.launch {
            val id = entryId ?: return@launch
            if (food.softDelete(id)) undo.emit(UndoEvent.Deleted(id))
            _state.update { it.copy(done = true) }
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
            const val LOADED = "loaded_version"
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        }

        private fun Double.fmt(): String = if (this % 1.0 == 0.0) toLong().toString() else toString()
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
