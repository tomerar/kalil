package app.kalil.ui.deleted

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.model.WorkoutType
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.repo.recentlyDeletedSince
import app.kalil.movement.MovementRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

enum class DeletedKind { FOOD, WATER, WEIGHT, WORKOUT }

/** One tombstone in "Recently deleted" (DR-04). Only the fields of its [kind] are set. */
@Immutable
data class DeletedRow(
    val kind: DeletedKind,
    val id: String,
    /** The logical day it belongs to (yyyy-MM-dd) — a restore puts it back there. */
    val day: String,
    val deletedAt: Long,
    /** Food: the item names; empty = a meal without items. */
    val names: List<String> = emptyList(),
    val kcal: Int? = null,
    val ml: Int? = null,
    val kg: Double? = null,
    val workout: WorkoutType? = null,
    val minutes: Int? = null,
)

data class RecentlyDeletedUiState(val loading: Boolean = true, val rows: List<DeletedRow> = emptyList())

enum class RestoreMessage { RESTORED, FAILED }

/**
 * DR-04 / FR-008 "Recently deleted": meals, water, weights and workouts deleted in the last 30 days, each with
 * Restore. Every restore goes through its repository (G20: a new updatedAt, newer than the tombstone's).
 */
@HiltViewModel
class RecentlyDeletedViewModel
    @Inject
    constructor(
        private val food: FoodRepository,
        private val water: WaterRepository,
        private val weight: WeightRepository,
        private val movement: MovementRepository,
        private val clock: DayClock,
    ) : ViewModel() {
        private val _state = MutableStateFlow(RecentlyDeletedUiState())
        val state: StateFlow<RecentlyDeletedUiState> = _state
        private val messagesOut = Channel<RestoreMessage>(Channel.BUFFERED)
        val messages = messagesOut.receiveAsFlow()

        init {
            refresh()
        }

        fun refresh() = viewModelScope.launch { _state.value = RecentlyDeletedUiState(false, load()) }

        fun restore(row: DeletedRow) = viewModelScope.launch {
            val ok = runCatching {
                when (row.kind) {
                    DeletedKind.FOOD -> food.restore(row.id)
                    DeletedKind.WATER -> water.restore(row.id).let { true }
                    DeletedKind.WEIGHT -> weight.restore(row.id)
                    DeletedKind.WORKOUT -> movement.restoreWorkout(row.id)
                }
            }.getOrDefault(false)
            _state.value = RecentlyDeletedUiState(false, load())
            messagesOut.send(if (ok) RestoreMessage.RESTORED else RestoreMessage.FAILED)
        }

        private suspend fun load(): List<DeletedRow> {
            val since = recentlyDeletedSince(clock.nowMillis())
            val meals = food.deletedSince(since).map { e ->
                DeletedRow(
                    DeletedKind.FOOD,
                    e.entry.id,
                    e.entry.logicalDay,
                    e.entry.deletedAt ?: 0L,
                    names = e.items.map { it.name },
                    kcal = e.kcal.roundToInt(),
                )
            }
            val drinks = water.deletedSince(since).map {
                DeletedRow(DeletedKind.WATER, it.id, it.logicalDay, it.deletedAt ?: 0L, ml = it.ml)
            }
            val weights = weight.deletedSince(since).map {
                DeletedRow(DeletedKind.WEIGHT, it.id, it.logicalDay, it.deletedAt ?: 0L, kg = it.kg)
            }
            val workouts = movement.deletedWorkoutsSince(since).map {
                DeletedRow(
                    DeletedKind.WORKOUT,
                    it.id,
                    it.logicalDay,
                    it.deletedAt ?: 0L,
                    workout = it.type,
                    minutes = it.durationMin,
                )
            }
            return (meals + drinks + weights + workouts).sortedByDescending { it.deletedAt }
        }
    }
