package app.kalil.ui.progress

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.chart.DayMacros
import app.kalil.data.KalilDatabase
import app.kalil.data.dao.TargetHistoryDao
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.domain.CurrentTarget
import app.kalil.ui.today.SelectedDay
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * 014 T670 (FR-G07): the day inputs of one bar topic — what the full view's chart, tiles and table all read, so the
 * table is the plot (SC-G2). Weight and the targets come from [ProgressViewModel].
 */
@Immutable
data class ChartFullData(
    val loading: Boolean = true,
    val today: LocalDate? = null,
    val days: Map<LocalDate, DayInput> = emptyMap(),
    /** Calories: each day's confirmed macro grams (the „חלוקה ממוצעת“ bar). */
    val macros: Map<LocalDate, DayMacros> = emptyMap(),
    /** The goal line: water and steps goals, the protein target; calories use each day's own target. */
    val goal: Double? = null,
    /** 014 T675: whose days these are (null = any: previews, tests); Progress never draws one topic's days as
     * another's. */
    val topic: ChartTopic? = null,
    /** 015 FR-D31: calories — (week start, estimated burn) of the learned weeks only ([learnedWeeks]). */
    val learned: List<Pair<LocalDate, Int>> = emptyList(),
)

/**
 * 015 FR-D31 (A-15): the learned weeks — live rows whose reason has an `observed=` part (the one `Reason.parse`),
 * with their `estimatedTdee`. Formula-only weeks (early weeks, not enough data) never draw the line.
 */
internal fun learnedWeeks(history: List<app.kalil.data.entity.TargetHistoryEntity>): List<Pair<LocalDate, Int>> =
    history.filter { it.deletedAt == null && "observed" in app.kalil.target.Reason.parse(it.reason).second }
        .mapNotNull { row ->
            runCatching { LocalDate.parse(row.weekStart) }.getOrNull()?.let { it to row.estimatedTdee }
        }
        .sortedBy { it.first }

/** 014 T670 (plan §3.4): reads only; a row tap moves the app's [SelectedDay] as History does (T416). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ChartFullViewModel
    @Inject
    constructor(
        private val clock: DayClock,
        private val food: FoodRepository,
        private val water: WaterRepository,
        private val weights: WeightRepository,
        private val profiles: ProfileRepository,
        private val targetHistory: TargetHistoryDao,
        private val db: KalilDatabase,
        private val selectedDay: SelectedDay,
    ) : ViewModel() {
        private val topic = MutableStateFlow<ChartTopic?>(null)

        // BUG-167: a full view open across the day start moves to the new day.
        val state: StateFlow<ChartFullData> = combine(topic.filterNotNull(), clock.todays()) { t, d -> t to d }
            .flatMapLatest { (t, day) ->
                val today = LocalDate.parse(day)
                val since = today.minusDays(HISTORY_DAYS).toString()
                load(t, today, since).map { it.copy(loading = false, today = today, topic = t) }
            }.flowOn(Dispatchers.Default) // R-4 (D15-02): 801 days of targets, never built on Main
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), ChartFullData())

        fun show(t: ChartTopic) {
            topic.value = t
        }

        /** A table row: Food and Water show [day] (today itself = back to today), as History's day list does. */
        fun openDay(day: LocalDate) {
            // BUG-169: set before the screen navigates (the data holds the logical day), so Food opens on [day].
            val today = state.value.today
            if (today != null) {
                selectedDay.jumpTo(day, today)
            } else {
                viewModelScope.launch { selectedDay.jumpTo(day, LocalDate.parse(clock.today())) }
            }
        }

        private fun load(t: ChartTopic, today: LocalDate, since: String): Flow<ChartFullData> = when (t) {
            ChartTopic.CALORIES -> combine(
                food.observeDayTotals(since),
                profiles.observe(),
                weights.observeLatest(),
                targetHistory.observeAll(),
                db.foodEntryDao().observeDayMacros(since),
            ) { totals, profile, weight, history, macros ->
                val target: (LocalDate) -> Double? = { day ->
                    profile?.let { CurrentTarget.kcal(it, weight?.kg, day.toString(), history).toDouble() }
                }
                val byDay = totals.associateBy { it.day }
                val now = clock.nowMillis() // R-4: once per emission, not per day
                val days = (0..HISTORY_DAYS).map { today.minusDays(it) }.associateWith { day ->
                    DayInput.calories(byDay[day], target(day), now)
                }
                ChartFullData(
                    days = days,
                    macros = macros.mapNotNull { r ->
                        parse(r.logicalDay)?.let { it to DayMacros(r.proteinG, r.carbsG, r.fatG) }
                    }.toMap(),
                    learned = learnedWeeks(history),
                )
            }
            ChartTopic.PROTEIN -> combine(db.foodEntryDao().observeDayMacros(since), profiles.observe()) { rows, p ->
                val goal = p?.proteinTargetG?.takeIf { it > 0 }?.toDouble()
                ChartFullData(
                    days = rows.mapNotNull { r ->
                        parse(r.logicalDay)?.let { it to DayInput.protein(r.proteinG, goal, r.missing) }
                    }.toMap(),
                    goal = goal,
                )
            }
            ChartTopic.WATER -> combine(water.observeDayTotals(since, today.toString()), profiles.observe()) {
                rows,
                p,
                ->
                val goal = p?.waterGoalMl?.toDouble()
                ChartFullData(
                    days = rows.mapNotNull { r ->
                        parse(r.day)?.let { it to DayInput.measured(r.ml.toDouble(), goal) }
                    }.toMap(),
                    goal = goal,
                )
            }
            ChartTopic.STEPS -> combine(db.stepDayDao().observeSince(since), profiles.observe()) { rows, p ->
                val goal = (p?.stepGoal ?: app.kalil.movement.MovementRepository.DEFAULT_STEP_GOAL).toDouble()
                ChartFullData(
                    days = rows.mapNotNull { r ->
                        parse(r.logicalDay)?.let { it to DayInput.measured(r.steps.toDouble(), goal) }
                    }.toMap(),
                    goal = goal,
                )
            }
            ChartTopic.MICRO -> micro(today, since)
            ChartTopic.WEIGHT -> kotlinx.coroutines.flow.flowOf(ChartFullData())
        }

        /** 015 T702b (A-11, A-43): done micro-workouts per day from his first micro log; no goal. */
        private fun micro(today: LocalDate, since: String): Flow<ChartFullData> = combine(
            db.microWorkoutLogDao().observeSince(since),
            db.microWorkoutLogDao().observeFirstDay(),
        ) { rows, first ->
            ChartFullData(
                days = app.kalil.core.chart.ChartSeries.micro(
                    done = rows.filter { it.status == app.kalil.core.model.MicroStatus.DONE }
                        .mapNotNull { parse(it.logicalDay) },
                    firstLog = first?.let(::parse),
                    today = today,
                    since = LocalDate.parse(since),
                ),
            )
        }

        private fun parse(day: String): LocalDate? = runCatching { LocalDate.parse(day) }.getOrNull()

        private companion object {
            const val STOP_TIMEOUT = 5_000L

            /** 015 FR-D30: the year range and the 12 months before it (at most 731 days). */
            const val HISTORY_DAYS = 800L
        }
    }
