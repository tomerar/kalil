package app.kalil.ui.movement

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.habits.MicroWorkouts
import app.kalil.core.habits.WorkoutStats
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.MicroStatus
import app.kalil.core.model.WorkoutType
import app.kalil.core.today.WeekSeries
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.WorkoutLogEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.SettingsStore
import app.kalil.movement.HealthConnectSteps
import app.kalil.movement.MovementRepository
import app.kalil.movement.MovementSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** Movement on Today and Progress (FR-051, FR-052, FR-055). */
@Immutable
data class MovementUi(
    val summary: MovementSummary? = null,
    val stepGoal: Int = MovementRepository.DEFAULT_STEP_GOAL,
    val stepsOn: Boolean = false,
    val microTarget: Int = 0,
    val ring: Float = 0f,
    /** Newest first, last 30 days. */
    val recent: List<WorkoutLogEntity> = emptyList(),
    val microThisWeek: Int = 0,
    /** DR-B03: the last 30 days of steps and micro-workouts done, oldest first. */
    val history: List<app.kalil.core.habits.DayMovement> = emptyList(),
    /** T461 (DR-31): the 7 days ending today, oldest first — Health Connect steps (null = not counted)… */
    val stepsWeek: List<Int?> = emptyList(),
    /** …workouts logged per day… */
    val workoutsWeek: List<Int> = emptyList(),
    /** …and quick exercises done per day. */
    val microWeek: List<Int> = emptyList(),
    /** 009 FR-RX42: this week's brisk walking minutes and goal (null until read). */
    val walk: app.kalil.movement.WalkWeek? = null,
    /** 012 A-18: the zone a watch workout's start time is shown in (the DayClock's; fixed in screenshots). */
    val zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    /** 014 T677: the logical day [stepsWeek] ends on (null = not read yet; a chart then has no days). */
    val today: LocalDate? = null,
)

/** 012 A-6: the workout editor's save — id, type, minutes, distance (m), note (T634 PT-13: a plain function type). */
typealias WorkoutEdit = (id: String, type: WorkoutType, durationMin: Int, distanceM: Int?, note: String?) -> Unit

@HiltViewModel
class MovementViewModel
    @Inject
    constructor(
        private val movement: MovementRepository,
        private val steps: HealthConnectSteps,
        private val db: KalilDatabase,
        private val clock: DayClock,
        settings: SettingsStore,
        private val watch: app.kalil.health.HealthConnectWorkouts,
        private val deviceLocal: app.kalil.data.local.DeviceLocalStore,
    ) : ViewModel() {
        /**
         * 012 FR-W02 (P8 second way): Movement's „לחבר את השעון“ — while the switch is off and Health Connect is here,
         * until connected or ✕ (hidden for good, device-only).
         */
        val watchLink: StateFlow<Boolean> = combine(settings.healthConnectWorkouts, deviceLocal.changes) { on, _ ->
            !on && watch.available() && !deviceLocal.watchLinkHidden()
        }.flowOn(kotlinx.coroutines.Dispatchers.IO) // T634 R-6: the SDK status and the file read, never on Main
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), false)

        /** What the link's permission dialog asks (the same as Settings' switch). */
        fun watchPermissions(): Set<String> = watch.permissions()

        /** Connected → the link is gone for good; [watch] owns that rule (T634 PT-8). */
        fun onWatchPermissionResult(granted: Set<String>) = viewModelScope.launch { watch.onPermissionResult(granted) }

        /** ✕ on the link (a file write with fsync: off the main thread, R-6). */
        fun hideWatchLink() = viewModelScope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { deviceLocal.hideWatchLink() }
        }

        /** FR-W03 (c): the Movement area opened — the watch's workouts come in (nothing when the switch is off). */
        fun importWatch() = viewModelScope.launch { watch.importIfEnabled() }

        val state: StateFlow<MovementUi> = combine(
            movement.observeSummary(),
            movement.observeSettings(),
            settings.settings.map { it.healthConnectSteps },
            db.profileDao().observe(),
            clock.todays(), // BUG-184: the hero and the week move at the day start, as Progress (BUG-167)
        ) { sum, s, stepsSetting, profile, day ->
            // Permission revoked in Health Connect → the tile offers "Turn on" again (review L7).
            val stepsOn = stepsSetting && runCatching { steps.granted() }.getOrDefault(false)
            val goal = profile?.stepGoal ?: MovementRepository.DEFAULT_STEP_GOAL
            val target = if (s.microEnabled) {
                MicroWorkouts.promptTimes(
                    s.microPerDay,
                    s.microStartMin,
                    s.microEndMin,
                ).size
            } else {
                0
            }
            val today = LocalDate.parse(day)
            val weekStart = WorkoutStats.weekStart(today).toString()
            val from = today.minusDays(RECENT_DAYS).toString()
            val recent = db.workoutLogDao().all().filter { it.deletedAt == null && it.logicalDay >= from }
                .sortedByDescending { it.createdAt }
            val history = movement.history(HISTORY_DAYS)
            MovementUi(
                summary = sum,
                stepGoal = goal,
                stepsOn = stepsOn,
                microTarget = target,
                ring = WorkoutStats.moveRing(sum.doneToday, sum.microDone, target, sum.steps, goal),
                recent = recent,
                microThisWeek = db.microWorkoutLogDao().all().count {
                    it.deletedAt == null && it.status == MicroStatus.DONE && it.logicalDay >= weekStart
                },
                history = history,
                stepsWeek = WeekSeries.of(history.mapNotNull { d -> d.steps?.let { d.day to it } }.toMap(), today),
                workoutsWeek = WeekSeries.counts(
                    recent.mapNotNull { runCatching { LocalDate.parse(it.logicalDay) }.getOrNull() },
                    today,
                ),
                microWeek = WeekSeries.of(history.associate { it.day to it.microDone }, today).map { it ?: 0 },
                walk = movement.walkWeek(keep = stepsOn),
                zone = clock.zone(),
                today = today,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), MovementUi())

        init {
            viewModelScope.launch { steps.refresh() }
        }

        fun logWorkout(type: WorkoutType, durationMin: Int, distanceM: Int?, note: String?) = viewModelScope.launch {
            runCatching { movement.logWorkout(type, durationMin, distanceM, note) }
        }

        /** Today's "+1": the current suggestion, done. */
        fun microDone() = viewModelScope.launch {
            val s = movement.settings()
            val minute = clock.stamp().let { LogicalDay.minuteOfDay(it.epochMillis, it.tzOffsetMin) }
            val index = MicroWorkouts.promptTimes(s.microPerDay, s.microStartMin, s.microEndMin).count { it <= minute }
            movement.suggestion(index)?.let { movement.logMicro(it.id, MicroStatus.DONE) }
        }

        fun deleteWorkout(id: String) = viewModelScope.launch { movement.deleteWorkout(id) }

        /** 012 A-6: the one workout editor, typed or from the watch (keeps id, source and start). */
        fun editWorkout(id: String, type: WorkoutType, durationMin: Int, distanceM: Int?, note: String?) =
            viewModelScope.launch { runCatching { movement.updateWorkout(id, type, durationMin, distanceM, note) } }

        companion object {
            private const val STOP_TIMEOUT = 5_000L
            private const val RECENT_DAYS = 30L
            const val HISTORY_DAYS = 30
        }
    }
