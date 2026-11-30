package app.kalil.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.Nutrients
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.repo.DayClock
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodFilter
import app.kalil.food.MyFoods
import app.kalil.food.UndoEvents
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** The units the amount step offers for a food (US-L4/L5). */
sealed interface AmountUnit {
    data object Grams : AmountUnit

    data object Servings : AmountUnit

    data class Portion(val name: String) : AmountUnit

    /** A recipe: a part of the pot, from the share chips. */
    data object Share : AmountUnit
}

/** The amount step's input: [text] as typed (grams / count), or [share] for a recipe. */
data class AmountDraft(val unit: AmountUnit, val text: String, val share: Double = MyFoods.DEFAULT_RECIPE_SHARE) {
    fun amount(): FoodAmount? {
        val n = text.replace(',', '.').trim().toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
        return when (unit) {
            AmountUnit.Grams -> n?.let(FoodAmount::Grams)
            AmountUnit.Servings -> n?.let(FoodAmount::Servings)
            is AmountUnit.Portion -> n?.let { FoodAmount.Portion(unit.name, it) }
            AmountUnit.Share -> FoodAmount.Share(share)
        }
    }

    companion object {
        fun of(amount: FoodAmount): AmountDraft = when (amount) {
            is FoodAmount.Grams -> AmountDraft(AmountUnit.Grams, fmt(amount.grams))
            is FoodAmount.Servings -> AmountDraft(AmountUnit.Servings, fmt(amount.count))
            is FoodAmount.Portion -> AmountDraft(AmountUnit.Portion(amount.name), fmt(amount.count))
            is FoodAmount.Share -> AmountDraft(AmountUnit.Share, "", amount.fraction)
        }

        fun fmt(x: Double): String =
            if (x % 1.0 == 0.0) x.toLong().toString() else "%.1f".format(java.util.Locale.ROOT, x)
    }
}

/** The amount step for one food: what it offers and what it would log now. */
data class AmountStep(
    val food: LibraryFoodEntity,
    val draft: AmountDraft,
    val units: List<AmountUnit>,
    /** What [draft] logs; null = not a valid amount yet (Log disabled). */
    val preview: Nutrients?,
    val previewGrams: Double?,
    /** T407: the usual amount it opened with (the ×½ / ×1 / ×2 chips scale it). */
    val usual: AmountDraft = draft,
)

data class MyFoodsUiState(
    val filter: MyFoodFilter = MyFoodFilter.ALL,
    val query: String = "",
    val foods: List<LibraryFoodEntity> = emptyList(),
    /** Nothing in the library at all (not just this filter): the first-time empty state. */
    val libraryEmpty: Boolean = false,
    val slot: MealSlot? = null,
    val step: AmountStep? = null,
    val logged: Boolean = false,
    /** 006 A-10: his foods he said "אל תציע" to — ⋮ "הצע שוב" brings one back. */
    val dismissed: Set<String> = emptySet(),
)

/** What the My foods snackbar offers to undo (P9). */
sealed interface MyFoodsUndo {
    data class Archived(val id: String, val name: String) : MyFoodsUndo

    /** [delta] (A-33): the restore as written — its Undo puts the row back archived under its own name. */
    data class Restored(val id: String, val name: String, val delta: app.kalil.food.LibraryDelta? = null) : MyFoodsUndo
}

/** T412 My foods (US-L5, G23): filters, search, star, rename, archive/restore, and logging with an amount step. */
@HiltViewModel
class MyFoodsViewModel
    @Inject
    constructor(
        private val handle: SavedStateHandle,
        private val library: LibraryRepository,
        private val undo: UndoEvents,
        /** 006 A-10: the usual-now dismissals (none in a view model built by hand = no "הצע שוב"). */
        private val local: app.kalil.data.local.DeviceLocalStore? = null,
    ) : ViewModel() {
        private val dismissedIds = MutableStateFlow<Set<String>>(emptySet())

        private val filter = MutableStateFlow(
            handle.get<String>(FILTER)?.let { f -> MyFoodFilter.entries.firstOrNull { it.name == f } }
                ?: MyFoodFilter.ALL,
        )
        private val query = MutableStateFlow("")
        private val slot = MutableStateFlow(
            handle.get<String>("slot")?.let { s -> MealSlot.entries.firstOrNull { it.name == s } },
        )

        init {
            // 007 A-11: the amount step logs into an explicit meal (the clock's when none was given).
            viewModelScope.launch {
                if (slot.value ==
                    null
                ) {
                    runCatching { library.preselect(null) }.getOrNull()?.let { slot.compareAndSet(null, it) }
                }
            }
        }

        private val step = MutableStateFlow<AmountStep?>(null)
        private val logged = MutableStateFlow(false)

        /** Archive / restore just done, for the snackbar's Undo. */
        private val _undoOffer = MutableStateFlow<MyFoodsUndo?>(null)
        val undoOffer: StateFlow<MyFoodsUndo?> = _undoOffer

        /** A-6 (T511): the index is built once per library change, off the main thread; a query runs there too. */
        @OptIn(ExperimentalCoroutinesApi::class)
        private val found = library.observeMyFoods()
            .mapLatest { all -> withContext(Dispatchers.Default) { Indexed(all) } }
            .combine(query, ::Pair)
            .mapLatest { (ix, q) -> ix.all to withContext(Dispatchers.Default) { ix.search(q) } }

        val state: StateFlow<MyFoodsUiState> = combine(
            combine(filter, query, slot, ::Triple),
            found,
            step,
            logged,
            dismissedIds,
        ) { (f, q, s), (all, hits), st, done, off ->
            MyFoodsUiState(f, q, hits.filter { f.matches(it) }, all.isEmpty(), s, st, done, off)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), MyFoodsUiState(filter = filter.value))

        init {
            refreshDismissed()
        }

        private fun refreshDismissed() {
            viewModelScope.launch { dismissedIds.value = local?.dismissedFoods().orEmpty() }
        }

        /** 006 A-10: ⋮ "הצע שוב" — usual now may suggest it again. */
        fun suggestAgain(f: LibraryFoodEntity) = viewModelScope.launch {
            MyFoods.dismissKeys(f).forEach { local?.setDismissed(it, false) } // T511: his id and its bank link
            refreshDismissed()
        }

        fun onFilter(f: MyFoodFilter) {
            filter.value = f
            handle[FILTER] = f.name
        }

        fun onQuery(q: String) {
            query.value = q
        }

        fun onSlot(s: MealSlot?) {
            slot.value = s
            handle["slot"] = s?.name
        }

        fun toggleFavorite(f: LibraryFoodEntity) = viewModelScope.launch { library.setFavorite(f.id, !f.favorite) }

        fun rename(id: String, name: String) = viewModelScope.launch { library.rename(id, name) }

        /** 007 A-33: a restore whose name is taken waits for „שחזר בכל זאת / ביטול“ (kept in the saved state). */
        private val _restoreClash = MutableStateFlow(
            handle.get<String>(RESTORE)?.let {
                runCatching { json.decodeFromString<ClashPrompt>(it) }.getOrNull()
            },
        )
        val restoreClash: StateFlow<ClashPrompt?> = _restoreClash

        private fun setRestoreClash(p: ClashPrompt?) {
            handle[RESTORE] = p?.let { json.encodeToString(it) }
            _restoreClash.value = p
        }

        fun setArchived(f: LibraryFoodEntity, archived: Boolean) = viewModelScope.launch {
            if (archived) {
                if (library.setArchived(f.id, true)) _undoOffer.value = MyFoodsUndo.Archived(f.id, f.name)
                return@launch
            }
            // A-33 (review R5): a live food of the same name → ask first; nothing changes while it asks
            val clash = library.clash(f.name, app.kalil.food.SaveShape.ITEM)
            if (clash != null) {
                setRestoreClash(ClashPrompt(clash.row.name, canUpdate = false, rowId = f.id, restore = true))
            } else {
                restore(f.id)
            }
        }

        /** A-33: „שחזר בכל זאת“ restores it under the first free " (n)"; „ביטול“ leaves it archived. */
        fun onRestoreClash(answer: ClashAnswer) = viewModelScope.launch {
            val p = _restoreClash.value ?: return@launch
            setRestoreClash(null)
            if (answer == ClashAnswer.NEW) restore(p.rowId)
        }

        private suspend fun restore(id: String) {
            val delta = library.restore(id) ?: return
            _undoOffer.value = MyFoodsUndo.Restored(id, delta.written.name, delta)
        }

        /** P9: the snackbar's Undo reverses the archive / restore. */
        fun undoLast() = viewModelScope.launch {
            when (val o = _undoOffer.value) {
                is MyFoodsUndo.Archived -> library.setArchived(o.id, false)
                is MyFoodsUndo.Restored -> o.delta?.let { library.revertSave(it) } ?: library.setArchived(o.id, true)
                null -> Unit
            }
            _undoOffer.value = null
        }

        fun undoShown() {
            _undoOffer.value = null
        }

        /** A tap on a food opens the amount step with its usual amount (G23). */
        fun open(f: LibraryFoodEntity) {
            step.value = usualStep(f, MyFoods.usual(f))
            // T407: then in the unit he used last ("2 slices"), read from his last item of this food.
            viewModelScope.launch {
                val usual = library.usual(f)
                step.update { s -> if (s?.food?.id == f.id && s.draft == s.usual) usualStep(f, usual) else s }
            }
        }

        fun onDraft(draft: AmountDraft) = step.update { it?.let { s -> stepFor(s.food, draft) } }

        fun dismiss() {
            step.value = null
        }

        /** One log per screen: its id is made once and kept in the saved state (SM-F-05). */
        private val entryId: String = handle.get<String>(ENTRY_ID) ?: DayClock.newId().also { handle[ENTRY_ID] = it }
        private var saving = false

        fun log() = viewModelScope.launch {
            val s = step.value ?: return@launch
            val amount = s.draft.amount() ?: return@launch
            if (saving || logged.value) return@launch // a double tap logs once
            saving = true
            try {
                val outcome = withContext(NonCancellable) {
                    library.logMyFood(s.food.id, amount, slot.value, entryId)
                }
                outcome?.let(undo::emit)
                if (outcome != null) {
                    step.value = null
                    logged.value = true
                }
            } finally {
                saving = false
            }
        }

        private fun stepFor(f: LibraryFoodEntity, draft: AmountDraft): AmountStep =
            amountStep(f, draft, usual = step.value?.takeIf { it.food.id == f.id }?.usual ?: draft)

        private companion object {
            const val ENTRY_ID = "new_entry_id"
            const val FILTER = "my_foods_filter"
            const val RESTORE = "my_foods_restore_clash"
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            const val STOP_TIMEOUT = 5_000L
        }
    }

/**
 * 006 A-6: My foods searches with the same [app.kalil.core.food.search.FoodSearch] as Add food (his rows only, in its
 * order; the filter then chooses which rows — archived ones under "Archived" — so none is dropped by the index).
 */
private class Indexed(val all: List<LibraryFoodEntity>) {
    private val byId = all.associateBy { it.id }
    private val index = app.kalil.core.food.search.FoodSearch(
        all.map { app.kalil.ui.add.AddFoodViewModel.searchFood(it).copy(archived = false) },
        emptyList(),
    )

    fun search(query: String): List<LibraryFoodEntity> = if (query.isBlank()) {
        all
    } else {
        index.search(query, System.currentTimeMillis()).yours.mapNotNull { byId[it] }
    }
}

/**
 * The amount step for [f] at [draft] (T412; reused by the add sheet's re-log, T407): the units this food offers and
 * what [draft] would log. [usual] = the amount it opened with — the ×½ / ×1 / ×2 chips are relative to it.
 */
fun amountStep(f: LibraryFoodEntity, draft: AmountDraft, usual: AmountDraft = draft): AmountStep {
    val def = MyFoods.definition(f)
    val units = buildList {
        if (f.totalGrams != null) add(AmountUnit.Share)
        if (def.referenceGrams != null) add(AmountUnit.Grams)
        if (f.totalGrams == null && (f.isMeal || FoodBasis.fromStored(f.basis) == FoodBasis.PER_SERVING)) {
            add(AmountUnit.Servings)
        }
        def.portions.forEach { add(AmountUnit.Portion(it.name)) }
    }
    val item = draft.amount()?.let { a ->
        if (f.isMeal && f.totalGrams == null) {
            mealPreview(f, a)
        } else {
            MyFoods.item(def, a)?.let { i -> i.grams to Nutrients.of(i) }
        }
    }
    return AmountStep(f, draft, units, item?.second, item?.first, usual)
}

/** The amount step opened at [usual] (the ×½ / ×1 / ×2 chips scale it). */
fun usualStep(f: LibraryFoodEntity, usual: FoodAmount): AmountStep =
    AmountDraft.of(usual).let { amountStep(f, it, it) }

/** A meal × servings (same math as [LibraryRepository.logMyFood]). */
private fun mealPreview(f: LibraryFoodEntity, amount: FoodAmount): Pair<Double?, Nutrients>? {
    val k = (amount as? FoodAmount.Servings)?.count ?: return null
    val v = Nutrients(f.kcalPerServing, f.proteinG, f.carbsG, f.fatG) * k
    return f.servingGrams?.times(k) to v
}

/** T407 (US-L4): ×½ / ×1 / ×2 of the usual amount, in its unit (a recipe: of its share). */
fun AmountDraft.times(k: Double): AmountDraft = if (unit == AmountUnit.Share) {
    copy(share = share * k)
} else {
    text.replace(',', '.').toDoubleOrNull()?.let { copy(text = AmountDraft.fmt(it * k)) } ?: this
}
