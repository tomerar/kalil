package app.kalil.ui.progress

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.target.Mode
import app.kalil.core.trend.WeightPoint
import app.kalil.core.trend.WeightTrend
import app.kalil.data.dao.TargetHistoryDao
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.target.Reason
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** The latest weekly review (T090). */
@Immutable
data class WeeklyReviewUi(val weekStart: String, val stats: app.kalil.core.coach.WeeklyStats, val narrative: String?)

/** One week's target with its reason (code + numbers, rendered in the owner's language). */
@Immutable
data class TargetRow(
    val id: String,
    val weekStart: String,
    val targetKcal: Int,
    val code: String,
    val values: Map<String, String>,
)

@Immutable
data class ProgressUiState(
    val loading: Boolean = true,
    /** x = day index from [firstDay]; every logged weight (O-2: an unconfirmed outlier too, at its logged value). */
    val weighIns: List<Pair<Int, Double>> = emptyList(),
    /** Trend per day from [firstDay]. */
    val trend: List<Double> = emptyList(),
    val firstDay: LocalDate? = null,
    val latestTrendKg: Double? = null,
    val change7Kg: Double? = null,
    val change30Kg: Double? = null,
    val goalKg: Double? = null,
    /** An imported weigh-in far off the trend is waiting for the owner (re-enter it to confirm). */
    val unconfirmedDays: List<LocalDate> = emptyList(),
    val targets: List<TargetRow> = emptyList(),
    val proposeMaintenance: Boolean = false,
    /** Maintenance: the trend has been > 1.5 kg above goal for a week (shown, not only notified). */
    val regainAlert: Boolean = false,
    val mode: Mode = Mode.LOSS,
    /** 014 T676 (FR-V23, A-27): „הדרך ליעד“ — the share done (0–1) in LOSS, from `:core` `GoalProgress`; else null. */
    val goalShare: Double? = null,
    /** The road's start: the first confirmed weigh-in on record (no start weight is stored). */
    val startKg: Double? = null,
    /** 014 T668: the logical today (the clock) — the charts end on it; null = the trend's last day. */
    val today: LocalDate? = null,
    /** 015 FR-D20 (A-1): the pace over the 21 days ending today; null = no trend. */
    val pace: app.kalil.core.trend.Pace? = null,
    /** 015 FR-D22: the projected date, or why there is none. */
    val goalDate: app.kalil.core.target.GoalDate = app.kalil.core.target.GoalDate.None,
    /** 015 FR-D23 (A-4, A-52): faster than 1 % a week over this window and the one a week before; LOSS only. */
    val paceTooFast: Boolean = false,
)

/** Progress (T071, US5 #2–#5): weigh-ins + trend, 7/30-day change, weekly targets with reasons. */
@HiltViewModel
class ProgressViewModel
    @Inject
    constructor(
        private val weights: WeightRepository,
        private val profiles: ProfileRepository,
        targetHistory: TargetHistoryDao,
        private val weekly: app.kalil.target.WeeklyTarget,
        private val insights: app.kalil.habits.InsightsLoader,
        private val weeklyRows: app.kalil.data.dao.WeeklySummaryDao,
        private val clock: app.kalil.data.repo.DayClock,
        habits: app.kalil.habits.HabitsRepository,
        /** 008 T552: none in a view model built by hand (tests) = no „ימים עם רישום“ card. */
        consistencySource: app.kalil.day.ConsistencySource? = null,
    ) : ViewModel() {
        /** 008 FR-E62: the 8 weekly bars, the same reading as Today's chip. */
        val consistency: StateFlow<List<app.kalil.core.day.WeekBar>> = (
            consistencySource?.observe(clock.todays()) // BUG-184: moves at the day start, as `state` (BUG-167)
                ?.map { it.bars } ?: kotlinx.coroutines.flow.flowOf(emptyList())
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

        /** T463: "Past fasts" opens the same history as Today's fasting hero (DR-05; D-55/D-57 unchanged). */
        val fastHistory: StateFlow<List<app.kalil.ui.today.FastHistoryRow>> =
            combine(habits.observePlan(), habits.observeFastLog()) { plan, logs ->
                app.kalil.ui.today.fastHistoryRows(plan, logs, clock.zone(), clock.nowMillis())
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

        /** The latest weekly summary (T090), loaded when Progress opens. */
        val weeklyReview = kotlinx.coroutines.flow.MutableStateFlow<WeeklyReviewUi?>(null)

        /** Eating patterns (T080): loaded when Progress opens; facts only, never judgments. */
        val patterns = kotlinx.coroutines.flow.MutableStateFlow<app.kalil.habits.PatternsUi?>(null)

        fun loadPatterns() = viewModelScope.launch {
            patterns.value = insights.load()
            // Only last week's summary: an old one isn't shown as "this week's review" (review L5).
            // DR-10: the logical day from DayClock (04:00 day start, injected clock), never LocalDate.now().
            val recent = java.time.LocalDate.parse(clock.today()).minusDays(RECENT_DAYS).toString()
            weeklyReview.value = weeklyRows.all().filter { it.deletedAt == null && it.weekStart >= recent }
                .maxByOrNull { it.weekStart }
                ?.let { row ->
                    app.kalil.coach.WeeklySummary.parse(row)?.let { WeeklyReviewUi(row.weekStart, it, row.narrative) }
                }
        }

        val state: StateFlow<ProgressUiState> =
            // BUG-167: the day ticks too — Progress open across the day start draws the new day.
            combine(weights.observeAll(), profiles.observe(), targetHistory.observeAll(), clock.todays()) {
                w,
                p,
                h,
                d,
                ->
                build(w, p?.goalWeightKg, p?.mode ?: Mode.LOSS, h, LocalDate.parse(d))
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), ProgressUiState())

        fun logWeight(kg: Double) = viewModelScope.launch { runCatching { weights.logToday(kg) } }

        /** US5 #5: the owner accepts maintenance — target = estimated expenditure from now on. */
        fun switchToMaintenance() = viewModelScope.launch {
            profiles.get()?.let { profiles.save(it.copy(mode = Mode.MAINTENANCE)) }
            weekly.startMaintenance() // target = estimated expenditure from today (review M3)
        }

        companion object {
            private const val STOP_TIMEOUT = 5_000L
            private const val RECENT_DAYS = 14L
            private const val WEEK = 7
            private const val MONTH = 30

            fun build(
                rows: List<WeightEntryEntity>,
                goalKg: Double?,
                mode: Mode,
                history: List<TargetHistoryEntity>,
                /** The logical today; null (tests) = the trend's last day. */
                today: LocalDate? = null,
            ): ProgressUiState {
                val live = rows.filter { it.deletedAt == null }
                val points = live.map { WeightPoint(LocalDate.parse(it.logicalDay), it.kg) }
                val confirmed = app.kalil.domain.ConfirmedWeights.days(live)
                val trend = WeightTrend.compute(points, confirmed)
                val first = trend.firstOrNull()?.day
                val targets = history.filter { it.deletedAt == null }.sortedByDescending { it.weekStart }.map {
                    val (code, values) = Reason.parse(it.reason)
                    TargetRow(it.id, it.weekStart, it.targetKcal, code, values)
                }
                return ProgressUiState(
                    loading = false,
                    // O-2 (BUG-174): every stored weigh-in is a dot on the chart — one far off the trend and not yet
                    // confirmed too (at the value he logged); the trend still leaves it out until he confirms it.
                    weighIns = trend.filter { !it.interpolated || it.outlier }.mapNotNull { t ->
                        val kg = if (t.outlier) points.lastOrNull { it.day == t.day }?.kg else t.weightKg
                        kg?.let { (t.day.toEpochDay() - first!!.toEpochDay()).toInt() to it }
                    },
                    trend = trend.map { it.trendKg },
                    firstDay = first,
                    latestTrendKg = trend.lastOrNull()?.trendKg,
                    change7Kg = WeightTrend.change(trend, WEEK),
                    change30Kg = WeightTrend.change(trend, MONTH),
                    goalKg = goalKg,
                    unconfirmedDays = trend.filter { it.outlier }.map { it.day },
                    targets = targets,
                    proposeMaintenance =
                        mode == Mode.LOSS && targets.firstOrNull()?.values?.containsKey("maintenance") == true,
                    regainAlert =
                        mode == Mode.MAINTENANCE && targets.firstOrNull()?.values?.containsKey("regain") == true,
                    mode = mode,
                    goalShare = app.kalil.core.target.GoalProgress.of(trend, goalKg, mode),
                    startKg = trend.firstOrNull { !it.interpolated && !it.outlier }?.weightKg,
                    today = today,
                ).withPace(trend, today ?: trend.lastOrNull()?.day, goalKg, mode)
            }
        }
    }

/** 015 FR-D20…D23 (A-1): the pace, the projected date and the too-fast line, from the `TrendPoint`s on [end]. */
private fun ProgressUiState.withPace(
    trend: List<app.kalil.core.trend.TrendPoint>,
    end: LocalDate?,
    goalKg: Double?,
    mode: Mode,
): ProgressUiState {
    if (end == null || trend.isEmpty()) return this
    val pace = app.kalil.core.trend.WeightPace.of(trend, end)
    return copy(
        pace = pace,
        goalDate = app.kalil.core.target.GoalDate.of(pace, trend.lastOrNull()?.trendKg, goalKg, mode, end),
        paceTooFast = mode == Mode.LOSS && app.kalil.core.trend.WeightPace.tooFast(trend, end),
    )
}
