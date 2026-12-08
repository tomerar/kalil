package app.kalil.ui.deleted

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.food.roundKcal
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
    /** Drinks: the G12 drink code — the row is named by its type ("Coffee with milk · 250 ml"). */
    val drink: String? = null,
    val kg: Double? = null,
    val workout: WorkoutType? = null,
    val minutes: Int? = null,
)

data class RecentlyDeletedUiState(val loading: Boolean = true, val rows: List<DeletedRow> = emptyList())

/**
 * [ALREADY_ADDED] (BUG-180): another live meal holds the same Claude answer — nothing restored, never counted twice.
 */
enum class RestoreMessage { RESTORED, FAILED, ALREADY_ADDED }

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
            val message = try {
                restoreNow(row)
            } catch (e: app.kalil.data.journal.DayClosedException) {
                // D11-03 (owner 2026-12-04): the row's day is closed — the app asks „היום סגור. לפתוח ולהוסיף?“; this
                // screen's own ask runs the same restore once the day is open, then reloads the list. No failure.
                val writer = e.ask
                food.changes.dayLockAsks.instead(e) {
                    writer?.then?.invoke() ?: restoreNow(row)
                    refresh().join()
                }
                return@launch
            }
            _state.value = RecentlyDeletedUiState(false, load())
            messagesOut.send(message)
        }

        private suspend fun restoreNow(row: DeletedRow): RestoreMessage {
            // BUG-180 (R9, A-20): the same Claude answer is live again — the per-row path below must not revive a 2nd.
            if (row.kind == DeletedKind.FOOD) {
                val twin = runCatching { food.liveTwin(row.id) }.getOrElse { return RestoreMessage.FAILED }
                if (twin != null) return RestoreMessage.ALREADY_ADDED
            }
            val ok = runCatching {
                // 011 T606: a delete made in 1.9 of this row alone is undone as its journal group; a row of a bulk
                // delete (review R12), a weigh-in whose day was weighed again (R4) and a delete from before 1.9 use
                // the per-row restore, itself journaled.
                if (food.revertWrites(tableOf(row.kind), listOf(row.id), soleRow = true).isEmpty()) {
                    return@runCatching true
                }
                when (row.kind) {
                    DeletedKind.FOOD -> food.restore(row.id)
                    // FT-02 (G13): the drink and its linked calories come back together.
                    DeletedKind.WATER -> food.restoreDrink(row.id)
                    DeletedKind.WEIGHT -> weight.restore(row.id)
                    DeletedKind.WORKOUT -> movement.restoreWorkout(row.id)
                }
            }
            // A closed day is a question, not a failure (D11-03).
            ok.exceptionOrNull()?.let { if (it is app.kalil.data.journal.DayClosedException) throw it }
            return if (ok.getOrDefault(false)) RestoreMessage.RESTORED else RestoreMessage.FAILED
        }

        private fun tableOf(kind: DeletedKind) = when (kind) {
            DeletedKind.FOOD -> app.kalil.core.journal.JournalTables.FOOD_ENTRY
            DeletedKind.WATER -> app.kalil.core.journal.JournalTables.WATER_ENTRY
            DeletedKind.WEIGHT -> app.kalil.core.journal.JournalTables.WEIGHT_ENTRY
            DeletedKind.WORKOUT -> app.kalil.core.journal.JournalTables.WORKOUT_LOG
        }

        private suspend fun load(): List<DeletedRow> {
            val since = recentlyDeletedSince(clock.nowMillis())
            val deletedDrinks = water.deletedSince(since)
            val deletedMeals = food.deletedSince(since)
            // FT-02: a drink deleted with its own drink-diary food (one item, the same stamp) is one row, the drink.
            // CR2-01: a meal's plain water is never its meal's drink (it stays with the meal row).
            val ownDrinks = deletedDrinks.filterNot { app.kalil.data.repo.FoodDrinkStep.isMealWater(it) }
            val drinkFoods = ownDrinks.mapNotNull { w ->
                deletedMeals.firstOrNull { it.entry.id == w.foodEntryId && it.entry.deletedAt == w.deletedAt }
                    ?.takeIf { e -> e.items.all { w.foodItemId == null || it.id == w.foodItemId } && e.items.size <= 1 }
                    ?.entry?.id
            }.toSet()
            // A bigger meal deleted with its drink stays the meal row: its restore brings the drink back too.
            val mealDrinks = deletedDrinks.filter { w ->
                w.foodEntryId != null &&
                    w.foodEntryId !in drinkFoods &&
                    deletedMeals.any { it.entry.id == w.foodEntryId && it.entry.deletedAt == w.deletedAt }
            }.map { it.id }.toSet()
            val meals = deletedMeals.filter { it.entry.id !in drinkFoods }.map { e ->
                DeletedRow(
                    DeletedKind.FOOD,
                    e.entry.id,
                    e.entry.logicalDay,
                    e.entry.deletedAt ?: 0L,
                    names = e.items.map { it.name },
                    kcal = e.kcal.roundKcal(),
                )
            }
            val drinks = deletedDrinks.filter { it.id !in mealDrinks }.map {
                DeletedRow(DeletedKind.WATER, it.id, it.logicalDay, it.deletedAt ?: 0L, ml = it.ml, drink = it.drink)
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
