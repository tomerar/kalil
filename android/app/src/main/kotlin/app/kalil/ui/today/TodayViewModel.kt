package app.kalil.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.habits.WindowSpec
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.AiStatus
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.target.TargetCalculator
import app.kalil.core.target.TargetInput
import app.kalil.core.today.Energy
import app.kalil.core.today.NextAction
import app.kalil.core.today.SlotState
import app.kalil.core.today.TodayRules
import app.kalil.data.dao.MealWindowDao
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.EntryWithItems
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.ui.components.EntryBadge
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EntryUi(
    val id: String,
    val name: String,
    val kcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val photoPath: String?,
    val badge: EntryBadge,
    /** Pending/proposed/failed AI entry → opens the review screen, not the editor. */
    val needsReview: Boolean = false,
)

data class MealSectionUi(
    val slot: MealSlot,
    val startMin: Int?,
    val endMin: Int?,
    val state: SlotState,
    val kcal: Int,
    val entries: List<EntryUi>,
)

data class TodayUiState(
    val loading: Boolean = true,
    val day: String = "",
    val energy: Energy = TodayRules.energy(0, 0),
    val proteinG: Int = 0,
    val proteinTargetG: Int = 0,
    val logRing: Float = 0f,
    val waterRing: Float = 0f,
    val moveRing: Float = 0f,
    val waterMl: Int = 0,
    val waterGoalMl: Int = 0,
    val weightKg: Double? = null,
    val nextAction: NextAction = NextAction.None,
    val meals: List<MealSectionUi> = emptyList(),
    val backupBroken: Boolean = false,
)

/** Today (ux-flows §2, T036). All numbers come from :core rules; this class only combines flows. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel
    @Inject
    constructor(
        private val clock: DayClock,
        profiles: ProfileRepository,
        private val food: FoodRepository,
        private val water: WaterRepository,
        private val weights: WeightRepository,
        mealWindows: MealWindowDao,
        settings: SettingsStore,
        private val undoEvents: UndoEvents,
    ) : ViewModel() {
        /** Logged/deleted entries to show as "Undo" snackbars. */
        val undo = undoEvents.flow

        fun undoShown() = undoEvents.consumed()

        fun undo(event: UndoEvent) = viewModelScope.launch {
            when (event) {
                is UndoEvent.Logged -> food.softDelete(event.entryId)
                is UndoEvent.Deleted -> food.restore(event.entryId)
            }
        }

        fun logWeight(kg: Double) = viewModelScope.launch { runCatching { weights.logToday(kg) } }

        /** (logical day, minute of day), re-evaluated every minute so windows and day roll over. */
        private val now: Flow<Pair<String, Int>> = flow {
            while (true) {
                val s = clock.stamp()
                emit(s.logicalDay to LogicalDay.minuteOfDay(s.epochMillis, s.tzOffsetMin))
                delay(TICK_MILLIS)
            }
        }.distinctUntilChanged()

        private val dayData = now.flatMapLatest { (day, minute) ->
            combine(food.observeDay(day), water.observeTotal(day)) { entries, ml -> DayData(day, minute, entries, ml) }
        }

        val state: StateFlow<TodayUiState> = combine(
            dayData,
            profiles.observe(),
            weights.observeLatest(),
            mealWindows.observeAll(),
            settings.settings,
        ) { d, profile, weight, windows, s ->
            build(d, profile, weight?.kg, windows.map { WindowSpec(it.mealSlot, it.startMin, it.endMin) })
                .copy(backupBroken = s.backupFolderUri == null || s.lastBackupError != null)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), TodayUiState())

        private data class DayData(
            val day: String,
            val minute: Int,
            val entries: List<EntryWithItems>,
            val waterMl: Int,
        )

        private fun build(
            d: DayData,
            profile: ProfileEntity?,
            weightKg: Double?,
            windows: List<WindowSpec>,
        ): TodayUiState {
            val target = profile?.let { targetFor(it, weightKg, d.day) } ?: 0
            val counted = d.entries.filter { it.counts }
            val eaten = counted.sumOf { it.kcal }.toInt()
            val bySlot = d.entries.groupBy { it.entry.mealSlot }
            val sections = windows.sortedBy { it.startMin }.map { w ->
                val entries = bySlot[w.slot].orEmpty()
                MealSectionUi(
                    w.slot,
                    w.startMin,
                    w.endMin,
                    TodayRules.slotState(w, d.minute, entries.isNotEmpty()),
                    entries.kcal(),
                    entries.ui(),
                )
            }
            val windowSlots = windows.map { it.slot }.toSet()
            val other = d.entries.filter { it.entry.mealSlot !in windowSlots }
            val otherSection = if (other.isEmpty()) {
                emptyList()
            } else {
                listOf(MealSectionUi(MealSlot.OTHER, null, null, SlotState.LOGGED, other.kcal(), other.ui()))
            }
            // Pending/proposed/failed photos don't make a meal "logged" yet (review P4 #11).
            val loggedSlots = counted.map { it.entry.mealSlot }.toSet()
            val passed = windows.filter { it.startMin <= d.minute }
            return TodayUiState(
                loading = false,
                day = d.day,
                energy = TodayRules.energy(target, eaten),
                proteinG = counted.sumOf { it.proteinG }.toInt(),
                proteinTargetG = profile?.proteinTargetG ?: 0,
                logRing = if (passed.isEmpty()) 0f else passed.count { it.slot in loggedSlots }.toFloat() / passed.size,
                waterRing = TodayRules.fraction(d.waterMl.toDouble(), profile?.waterGoalMl ?: 0),
                waterMl = d.waterMl,
                waterGoalMl = profile?.waterGoalMl ?: 0,
                weightKg = weightKg,
                nextAction = TodayRules.nextAction(windows, loggedSlots, d.minute, d.entries.isNotEmpty()),
                meals = sections + otherSection,
            )
        }

        /** Initial target from the profile (adaptive weekly updates arrive with US5). */
        private fun targetFor(p: ProfileEntity, weightKg: Double?, day: String): Int {
            val weight = weightKg ?: return p.manualTargetKcal ?: 0
            val input = TargetInput(
                sex = p.sex,
                age = TargetCalculator.ageFrom(p.birthYear, day.take(YEAR_LENGTH).toInt()),
                heightCm = p.heightCm,
                weightKg = weight,
                activity = p.activityLevel,
                goalWeightKg = p.goalWeightKg,
                paceKgPerWeek = p.paceKgPerWeek,
                mode = p.mode,
                calorieFloorKcal = p.calorieFloorKcal,
                manualTargetKcal = p.manualTargetKcal,
            )
            return runCatching { TargetCalculator.compute(input).targetKcal }.getOrDefault(p.calorieFloorKcal)
        }

        fun addWater(ml: Int) = viewModelScope.launch { water.add(ml) }

        private fun List<EntryWithItems>.kcal() = filter { it.counts }.sumOf { it.kcal }.toInt()

        private fun List<EntryWithItems>.ui() = sortedBy { it.entry.loggedAt }.map { e ->
            EntryUi(
                id = e.entry.id,
                name = e.items.joinToString(" + ") { it.name }.ifBlank { e.entry.note.orEmpty() },
                needsReview = !e.counts,
                kcal = e.kcal.toInt(),
                proteinG = e.proteinG.toInt(),
                carbsG = e.carbsG.toInt(),
                fatG = e.fatG.toInt(),
                photoPath = e.entry.photoPath,
                badge = when {
                    e.entry.aiStatus != AiStatus.NONE && e.entry.aiStatus != AiStatus.CONFIRMED -> EntryBadge.PENDING
                    e.items.any { it.origin == ItemOrigin.AI } -> EntryBadge.AI
                    else -> EntryBadge.NONE
                },
            )
        }

        companion object {
            private const val TICK_MILLIS = 60_000L
            private const val STOP_TIMEOUT = 5_000L
            private const val YEAR_LENGTH = 4
        }
    }
