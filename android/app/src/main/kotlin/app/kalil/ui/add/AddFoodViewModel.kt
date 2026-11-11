package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.food.NutritionValidator
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoods
import app.kalil.food.UndoEvents
import app.kalil.ui.library.AmountDraft
import app.kalil.ui.library.AmountStep
import app.kalil.ui.library.amountStep
import app.kalil.ui.library.usualStep
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class AddFoodUiState(
    val query: String = "",
    /** null = automatic (by meal window). */
    val slot: MealSlot? = null,
    val favorites: List<LibraryFoodEntity> = emptyList(),
    val recents: List<LibraryFoodEntity> = emptyList(),
    val results: List<LibraryFoodEntity> = emptyList(),
    /** T407: the amount step of the tapped food (null = closed). */
    val step: AmountStep? = null,
    /** T407: quick calories as typed (kcal only, not saved as a food). */
    val quickKcal: String = "",
    /** T408: an earlier day the food goes to (yyyy-MM-dd); null = now. */
    val day: String? = null,
)

/**
 * Add Food hub (T037, T407): favorites (top 8), recents, search, methods. A tap on a food opens its amount step with
 * the usual amount (G23); the row's "+" logs that amount in one tap; quick calories at the top. On an earlier day
 * (T408) everything lands on that day.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AddFoodViewModel
    @Inject
    constructor(
        private val handle: SavedStateHandle,
        private val library: LibraryRepository,
        private val undo: UndoEvents,
        private val food: FoodRepository,
    ) : ViewModel() {
        // V2-01: what he typed survives process death like the fields showing it (their rememberSaveable).
        private val query = MutableStateFlow(handle.get<String>(QUERY).orEmpty())
        private val slot = MutableStateFlow(
            handle.get<String>("slot")?.let { s -> MealSlot.entries.firstOrNull { it.name == s } },
        )
        private val day: String? = handle.get<String>("day")
        private val step = MutableStateFlow<AmountStep?>(null)
        private val quickKcal = MutableStateFlow(handle.get<String>(QUICK_KCAL).orEmpty())

        private val _logged = MutableStateFlow(false)
        val logged: StateFlow<Boolean> = _logged

        private val lists = combine(
            library.observeFavorites(),
            library.observeRecents(),
            query.flatMapLatest { q -> if (q.isBlank()) flowOf(emptyList()) else library.search(q) },
        ) { fav, rec, res -> Triple(fav.take(FAVORITES_SHOWN), rec, res) }

        val state: StateFlow<AddFoodUiState> = combine(query, slot, lists, step, quickKcal) { q, s, l, st, k ->
            AddFoodUiState(q, s, l.first, l.second, l.third, st, k, day)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            AddFoodUiState(query = query.value, slot = slot.value, quickKcal = quickKcal.value, day = day),
        )

        fun onQuery(q: String) {
            query.value = q
            handle[QUERY] = q
        }

        fun onSlot(s: MealSlot?) {
            slot.value = s
            handle["slot"] = s?.name // SM-F-10: the chosen meal survives process death
        }

        /** One log per screen: its id is made once and kept in the saved state (SM-F-05). */
        private val entryId: String = handle.get<String>(ENTRY_ID) ?: DayClock.newId().also { handle[ENTRY_ID] = it }
        private var saving = false

        /** T407 "+": [foodId] at its usual amount, in one tap (a double tap logs once). */
        fun log(foodId: String) = once { library.quickLog(foodId, slot.value, entryId, day) }

        /** T407: a tap on a food opens the amount step with its usual amount, in the unit he used last. */
        fun open(f: LibraryFoodEntity) {
            step.value = usualStep(f, MyFoods.usual(f))
            viewModelScope.launch {
                val usual = library.usual(f) // in the unit of his last item ("2 slices")
                step.update { s -> if (s?.food?.id == f.id && s.draft == s.usual) usualStep(f, usual) else s }
            }
        }

        fun onDraft(draft: AmountDraft) = step.update { s -> s?.let { amountStep(it.food, draft, it.usual) } }

        fun dismissStep() {
            step.value = null
        }

        /** The amount step's Log (2nd tap). */
        fun logStep() {
            val s = step.value ?: return
            val amount = s.draft.amount() ?: return
            once { library.logMyFood(s.food.id, amount, slot.value, entryId, day) }
        }

        fun onQuickKcal(text: String) {
            quickKcal.value = quickKcalText(text)
            handle[QUICK_KCAL] = quickKcal.value
        }

        /** T407 quick calories (US-L4): kcal only, logged as one item named [name]; never saved as a food. */
        fun logQuickKcal(name: String) {
            val kcal = quickKcal.value.toDoubleOrNull()?.takeIf { it > 0 && it <= NutritionValidator.MAX_KCAL_PER_ITEM }
                ?: return
            val item = NewItem(name, null, kcal, 0.0, 0.0, 0.0, ItemOrigin.MANUAL)
            once { food.log(LogRequest(FoodSource.MANUAL, listOf(item), slot.value, day = day, entryId = entryId)) }
        }

        private fun once(write: suspend () -> LogOutcome?) = viewModelScope.launch {
            if (saving || _logged.value) return@launch // a double tap logs once
            saving = true
            try {
                val outcome = withContext(NonCancellable) { write() }
                outcome?.let(undo::emit)
                if (outcome != null) {
                    step.value = null
                    _logged.value = true
                }
            } finally {
                saving = false
            }
        }

        companion object {
            private const val ENTRY_ID = "new_entry_id"
            private const val QUERY = "add_query"
            private const val QUICK_KCAL = "add_quick_kcal"
            const val FAVORITES_SHOWN = 8
            private const val STOP_TIMEOUT = 5_000L
            private const val MAX_KCAL_CHARS = 4

            /** Quick calories as the field keeps them: digits only, at most 4. */
            fun quickKcalText(text: String) = text.filter { it.isDigit() }.take(MAX_KCAL_CHARS)
        }
    }
