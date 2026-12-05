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
    /** 007 A-6/A-7: picked from a suggestion — his row ([pickId]) or a bank food ([bankId], promoted on log). */
    val pickId: String? = null,
    val bankId: String? = null,
    /** A-7: the picked food's amount as typed and its unit (a portion name, "serving" or "g"), and the choices. */
    val qty: String = "",
    val unit: String? = null,
    val units: List<String> = emptyList(),
    /** FR-M02: „מתוך: שלך“ / „מקור: …“, and „הערכים שלך“ once he typed a value ([typed]). */
    val source: app.kalil.ui.components.ItemSource? = null,
    /** A-7: he typed a value after the pick — amount changes now scale his values linearly (CR-17). */
    val typed: Boolean = false,
) {
    val linked: Boolean get() = pickId != null || bankId != null

    /** A-6: the plain manual item this becomes when the link drops (the name changed, or was cleared). */
    fun unlinked() = copy(pickId = null, bankId = null, qty = "", unit = null, units = emptyList(), source = null)
}

data class ManualEntryUiState(
    val slot: MealSlot? = null,
    val items: List<ItemForm> = listOf(ItemForm()),
    /** 007 FR-M14: „גם לשמור לאוכל שלי“ (off by default) — the one save writer (T520), never a ★. */
    val saveToMyFoods: Boolean = false,
    /** 007 A-8: a save whose name is taken waits for „עדכן אותו / שמור כחדש“ — nothing is written while it shows. */
    val clash: app.kalil.ui.library.ClashPrompt? = null,
    /** 007 FR-M23: the meal came from an earlier screen (Add food, a meal "+") — shown as „לארוחת X ▾“. */
    val slotGiven: Boolean = false,
    /** 007 A-2: a barcode not found — carried to the saved food (per 100 g from its grams, which are required). */
    val barcode: String? = null,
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
    /**
     * R7/R13 (007 review): the log (and its save) could not be written — nothing was written, the form stays, and a
     * kind line says so; the next tap on „רשום“ tries again.
     */
    val failed: Boolean = false,
    /** 007 FR-M01: the item whose name field shows [suggestions] (-1 = none). Not saved (recomputed as he types). */
    val suggestFor: Int = -1,
    val suggestions: List<app.kalil.food.Suggestion> = emptyList(),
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
        /** 007 T522: the autocomplete also finds bank foods; none = his foods only (tests built by hand). */
        private val bank: app.kalil.food.FoodBank? = null,
    ) : ViewModel() {
        private val suggest = app.kalil.food.FoodSuggest(library, bank, viewModelScope)
        private var suggestJob: kotlinx.coroutines.Job? = null

        /** 006 A-16: the language on screen (the route sets it) — bank names, and the name a promoted food keeps. */
        private var hebrew = false

        fun setHebrew(on: Boolean) {
            hebrew = on
        }

        /** 007 A-5: the localized „קלוריות מהירות“ (the route sets it) — the name of an unnamed kcal-only item. */
        private var quickName = "Quick calories"

        fun setQuickName(name: String) {
            quickName = name
        }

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
                // A-2: with a carried barcode „גם לשמור לאוכל שלי“ starts on (it is what keeps the barcode)
                saveToMyFoods = handle.get<Boolean>(FAVORITE) ?: (handle.get<String>("barcode") != null),
                slotGiven = handle.get<String>("slot") != null,
                barcode = handle.get<String>("barcode")?.takeIf { it.isNotBlank() },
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
            if (saved != null) {
                _state.update { it.copy(items = saved, mismatch = mismatches(saved)) }
            } else {
                // 007 FR-M05 / A-14: Add food's „לא מצאת…“ brings the typed name, or the typed kcal.
                val name = handle.get<String>("name").orEmpty()
                val kcal = handle.get<String>("kcal").orEmpty()
                if (name.isNotBlank() ||
                    kcal.isNotBlank()
                ) {
                    edit { it.copy(items = listOf(ItemForm(name = name, kcal = kcal))) }
                }
            }
            // 007 A-11: no "by the time" — the picker opens on the clock's meal (OTHER outside windows / earlier day).
            viewModelScope.launch {
                if (_state.value.slot == null) {
                    val s = runCatching { food.preselect(null, day) }.getOrNull()
                    if (s != null && _state.value.slot == null) onSlot(s)
                }
            }
        }

        fun onItem(index: Int, item: ItemForm) {
            val before = _state.value.items.getOrNull(index) ?: return
            val next = linkRules(before, item)
            edit {
                val items = it.items.toMutableList().also { l -> l[index] = next }
                it.copy(items = items, invalid = it.invalid - index, mismatch = mismatches(items))
            }
            if (next.name != before.name) suggestFor(index, next)
        }

        /**
         * A-6/A-7: a new name (not the picked one, by the normalised compare) drops the link; a typed value after a
         * pick keeps the link for identity but makes the values his („הערכים שלך“).
         */
        private fun linkRules(before: ItemForm, item: ItemForm): ItemForm {
            if (!item.linked) return item
            val renamed = app.kalil.core.food.search.FoodSearchText.exact(item.name) !=
                app.kalil.core.food.search.FoodSearchText.exact(before.name)
            if (renamed) return item.unlinked()
            val typed = item.kcal != before.kcal ||
                item.protein != before.protein ||
                item.carbs != before.carbs ||
                item.fat != before.fat ||
                item.grams != before.grams
            return if (typed) item.copy(typed = true, source = app.kalil.ui.components.ItemSource.EDITED) else item
        }

        /** FR-M01: ≤ 5 suggestions for the name being typed (off the main thread); none once it is linked. */
        private fun suggestFor(index: Int, item: ItemForm) {
            suggestJob?.cancel()
            if (item.linked || item.name.isBlank()) {
                _state.update { it.copy(suggestFor = -1, suggestions = emptyList()) }
                return
            }
            // off the main thread end to end (A-6): the index wait and the search never hold Main
            suggestJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.Default) {
                val found = runCatching { suggest.suggest(item.name, hebrew) }.getOrDefault(emptyList())
                _state.update {
                    if (it.items.getOrNull(index)?.name == item.name) {
                        it.copy(suggestFor = index, suggestions = found)
                    } else {
                        it
                    }
                }
            }
        }

        /** FR-M02: a pick fills the name, the usual amount and its values, and links the item (A-6). */
        fun onPick(index: Int, s: app.kalil.food.Suggestion) = viewModelScope.launch {
            val form = _state.value.items.getOrNull(index) ?: return@launch
            val source = suggest.sourceOf(s)
            val filled = ItemPick.fill(form, s.entity, s.amount, source, s.entity.id.takeIf { s.mine }, s.bank?.id)
                ?: return@launch
            suggestJob?.cancel()
            edit {
                val items = it.items.toMutableList().also { l -> l[index] = filled }
                it.copy(
                    items = items,
                    invalid = it.invalid - index,
                    mismatch = mismatches(items),
                    suggestFor = -1,
                    suggestions = emptyList(),
                )
            }
        }

        /** A-7: a portion chip or a typed amount of a picked food — its values follow (or scale his typed ones). */
        fun onAmount(index: Int, qty: String, unit: String) = viewModelScope.launch {
            val form = _state.value.items.getOrNull(index) ?: return@launch
            val q = qty.replace(',', '.').toDoubleOrNull()
            val f = suggest.food(form.pickId, form.bankId, hebrew)
            val next = q?.takeIf { it > 0 }?.let { f?.let { food -> ItemPick.rescale(form, food, it, unit) } }
                ?: form.copy(qty = qty, unit = unit)
            edit {
                val items = it.items.toMutableList().also { l -> l[index] = next }
                it.copy(items = items, mismatch = mismatches(items))
            }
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
        @Suppress("TooGenericExceptionCaught") // R13: any failure ends the log with the kind line, never a stuck save
        private fun save(mode: app.kalil.food.SaveMode?) = viewModelScope.launch {
            val s = _state.value
            if (s.saving || s.done || s.clash != null) return@launch // a double tap saves once (SM-F-05)
            val gramsNeeded = s.barcode != null && s.saveToMyFoods
            val parsed = s.items.map { it.parse(save = s.saveToMyFoods, gramsNeeded = gramsNeeded) }
            val invalid = parsed.indices.filter { parsed[it] == null }.toSet()
            if (invalid.isNotEmpty()) {
                _state.update { it.copy(invalid = invalid, rejects = it.rejects + 1) }
                return@launch
            }
            _state.update { it.copy(saving = true, failed = false) }
            try {
                logOrAsk(s, parsed.filterNotNull(), mode)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // R13: whatever failed, the log ends — the form stays and a kind line says nothing was written
                app.kalil.util.KLog.w("ManualEntry", "log failed", e)
                _state.update { it.copy(failed = true, saving = false) }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }

        /** A-8: a taken name asks first (nothing written); otherwise the log (and its save) in one transaction. */
        private suspend fun logOrAsk(s: ManualEntryUiState, items: List<NewItem>, mode: app.kalil.food.SaveMode?) {
            // A-8: a retry after the log was written (process death) is AlreadySaved — never a second save or a
            // clash with the row the first one made.
            if (food.get(newEntryId) != null) return persist(s, items, null)
            val single = s.items.singleOrNull()?.takeIf { s.barcode == null && it.linked }
            // R1: his food (or a bank food) picked and left as it was is already his — nothing to save, no dialog
            val wanted = s.saveToMyFoods && !(single != null && !single.typed)
            val save = if (wanted) ownerSave(items, mode ?: app.kalil.food.SaveMode.New) else null
            val clash = if (save != null && mode == null) library.clash(save.name, save.shape) else null
            if (clash == null) return persist(s, items, save)
            _state.update { it.copy(saving = false) } // the answer starts a new save (no lost tap)
            // A-1/A-2: a food saved with a barcode is per 100 g — it never updates a per-serving row. R1: a picked
            // item's values are for its amount (2 servings…), never one serving of a row.
            val canUpdate = clash.canUpdate && s.barcode == null && single == null
            setClash(app.kalil.ui.library.ClashPrompt(clash.row.name, canUpdate, clash.row.id))
        }

        /**
         * A-6: each picked bank food is promoted on log (006 rules), remembering its amount. R13: a bank food that
         * can't be read now fails the log (an item is never linked to a row that wasn't made).
         */
        private suspend fun promotions(forms: List<ItemForm>): List<app.kalil.data.repo.Promotion> =
            forms.mapNotNull { form ->
                val id = form.bankId ?: return@mapNotNull null
                val b = checkNotNull(suggest.bankFood(id)) { "bank food $id not readable" }
                val q = form.qty.replace(',', '.').toDoubleOrNull()
                val amount = q?.let { qty -> form.unit?.let { ItemPick.amount(qty, it) } }
                val grams = form.grams.replace(',', '.').toDoubleOrNull()
                val (qty, last) = amount?.let { app.kalil.food.MyFoods.remembered(it, grams) } ?: (null to grams)
                app.kalil.data.repo.Promotion(b, hebrew, qty, last)
            }

        private fun ownerSave(items: List<NewItem>, mode: app.kalil.food.SaveMode) = app.kalil.food.OwnerSave(
            items.joinToString(" + ") { it.name },
            items.map { app.kalil.food.LibraryComponent(it.name, it.grams, it.kcal, it.proteinG, it.carbsG, it.fatG) },
            mode,
            // A-2: one food with grams carries the barcode (saved per 100 g); several items never do
            barcode = _state.value.barcode?.takeIf { items.size == 1 },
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
                promote = promotions(s.items),
            )
            val outcome = try {
                food.log(request)
            } catch (e: app.kalil.data.journal.DayClosedException) {
                // F1-20 (D-94): once reopened, this same log runs here — the form closes with its Undo.
                food.changes.dayLockAsks.instead(e) { persist(s, items, save) }
                throw e
            }
            if (outcome is app.kalil.data.repo.LogOutcome.SaveRefused) {
                // R7: the save couldn't happen, so nothing was logged — the form stays, he can try again
                _state.update { it.copy(failed = true, saving = false) }
                return
            }
            undo.emit(outcome)
            _state.update { it.copy(done = true, saved = true) }
        }

        private fun ItemForm.parse(save: Boolean = false, gramsNeeded: Boolean = false): NewItem? {
            if (itemProblem(this, unnamedOk = !save, gramsNeeded = gramsNeeded) != null) return null
            val kcal = kcal.num() ?: return null
            // 007 A-5: kcal alone is quick calories — the same item as Add food's quick row, never learned.
            if (quickOnly(this)) return NewItem(quickName, null, kcal, 0.0, 0.0, 0.0, ItemOrigin.MANUAL, learn = false)
            // A-6: a picked item points at his row (or the bank food's promoted id) and is never learned.
            val link = pickId ?: bankId?.let { app.kalil.food.BankFoods.promotedId(it) }
            val count = qty.num()?.takeIf { link != null && unit != null && unit != ItemPick.UNIT_G }
            return NewItem(
                name.trim(),
                grams.num(),
                kcal,
                protein.num() ?: 0.0,
                carbs.num() ?: 0.0,
                fat.num() ?: 0.0,
                origin,
                libraryFoodId = link,
                qty = count,
                unit = unit.takeIf { count != null },
                picked = link != null,
            )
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

/** 007 A-5: kcal and nothing else (no name, grams or macros) — quick calories. */
fun quickOnly(item: ItemForm): Boolean = item.name.isBlank() &&
    item.kcal.isNotBlank() &&
    listOf(item.grams, item.protein, item.carbs, item.fat).all { it.isBlank() }

/**
 * [unnamedOk] (007 A-5, FR-M09): kcal alone is valid and becomes „קלוריות מהירות“; a name with no kcal is refused
 * with the kcal field marked (A-25). Saving to My foods needs a name ([unnamedOk] false).
 */
fun itemProblem(item: ItemForm, unnamedOk: Boolean = true, gramsNeeded: Boolean = false): ItemProblem? =
    nameProblem(item, unnamedOk) ?: barcodeProblem(item, gramsNeeded) ?: valueProblem(item)

/** A-2: a carried barcode is saved per 100 g — its grams are the one thing it can't do without. */
private fun barcodeProblem(item: ItemForm, gramsNeeded: Boolean): ItemProblem? {
    val grams = item.grams.replace(',', '.').trim().toDoubleOrNull()
    return ItemProblem.GRAMS.takeIf { gramsNeeded && (grams == null || grams <= 0) }
}

private fun valueProblem(item: ItemForm): ItemProblem? {
    fun String.num(): Double? = replace(',', '.').trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val kcal = item.kcal.num()
    val grams = item.grams.num()
    val macros = listOf(item.protein, item.carbs, item.fat).map { it.num() ?: 0.0 }
    val badNumber = listOf(item.protein, item.carbs, item.fat).any { it.isNotBlank() && it.num() == null }
    val maxGrams = app.kalil.core.food.NutritionValidator.MAX_GRAMS_PER_ITEM
    return when {
        kcal == null || kcal !in 0.0..app.kalil.core.food.NutritionValidator.MAX_KCAL_PER_ITEM -> ItemProblem.KCAL
        item.grams.isNotBlank() && (grams == null || grams !in 0.0..maxGrams) -> ItemProblem.GRAMS
        // F1-24 (FR-L53): each macro ≤ 1,000 g per item, as everywhere else.
        badNumber || macros.any { it !in 0.0..app.kalil.core.food.NutritionValidator.MAX_MACRO_G } ->
            ItemProblem.MACROS
        else -> null
    }
}

/** F1-24: a macro is a number above the per-item cap (the message says the limit). */
fun macroAboveMax(item: ItemForm): Boolean = macrosAboveMax(item.protein, item.carbs, item.fat)

/** F1-24b: one of the typed [grams] (protein, carbs, fat) above the per-item cap — every item editor's rule. */
fun macrosAboveMax(vararg grams: String): Boolean = grams.any {
    (it.replace(',', '.').trim().toDoubleOrNull() ?: 0.0) > app.kalil.core.food.NutritionValidator.MAX_MACRO_G
}

/** An unnamed item: empty = kcal is what's missing; kcal alone is fine (quick); anything more needs a name. */
private fun nameProblem(item: ItemForm, unnamedOk: Boolean): ItemProblem? {
    if (item.name.isNotBlank()) return null
    val empty = item.kcal.isBlank() && listOf(item.grams, item.protein, item.carbs, item.fat).all { it.isBlank() }
    return when {
        empty -> ItemProblem.KCAL
        unnamedOk && quickOnly(item) -> null
        else -> ItemProblem.NAME
    }
}
