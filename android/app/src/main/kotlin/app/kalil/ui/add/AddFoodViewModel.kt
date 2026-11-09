package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.repo.DayClock
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvents
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddFoodUiState(
    val query: String = "",
    /** null = automatic (by meal window). */
    val slot: MealSlot? = null,
    val favorites: List<LibraryFoodEntity> = emptyList(),
    val recents: List<LibraryFoodEntity> = emptyList(),
    val results: List<LibraryFoodEntity> = emptyList(),
)

/** Add Food hub (T037): favorites (top 8), recents, search, methods. Tapping a food logs it (2 taps). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AddFoodViewModel
    @Inject
    constructor(
        private val handle: SavedStateHandle,
        private val library: LibraryRepository,
        private val undo: UndoEvents,
    ) : ViewModel() {
        private val query = MutableStateFlow("")
        private val slot = MutableStateFlow(
            handle.get<String>("slot")?.let { s ->
                MealSlot.entries.firstOrNull {
                    it.name ==
                        s
                }
            },
        )

        private val _logged = MutableStateFlow(false)
        val logged: StateFlow<Boolean> = _logged

        val state: StateFlow<AddFoodUiState> = combine(
            query,
            slot,
            library.observeFavorites(),
            library.observeRecents(),
            query.flatMapLatest { q -> if (q.isBlank()) flowOf(emptyList()) else library.search(q) },
        ) { q, s, fav, rec, res -> AddFoodUiState(q, s, fav.take(FAVORITES_SHOWN), rec, res) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), AddFoodUiState(slot = slot.value))

        fun onQuery(q: String) {
            query.value = q
        }

        fun onSlot(s: MealSlot?) {
            slot.value = s
            handle["slot"] = s?.name // SM-F-10: the chosen meal survives process death
        }

        /** One log per screen: its id is made once and kept in the saved state (SM-F-05). */
        private val entryId: String = handle.get<String>(ENTRY_ID) ?: DayClock.newId().also { handle[ENTRY_ID] = it }
        private var saving = false

        fun log(foodId: String) = viewModelScope.launch {
            if (saving || _logged.value) return@launch // a double tap logs once
            saving = true
            try {
                library.log(foodId, slot.value, entryId)?.let(undo::emit)
                _logged.value = true
            } finally {
                saving = false
            }
        }

        companion object {
            private const val ENTRY_ID = "new_entry_id"
            const val FAVORITES_SHOWN = 8
            private const val STOP_TIMEOUT = 5_000L
        }
    }
