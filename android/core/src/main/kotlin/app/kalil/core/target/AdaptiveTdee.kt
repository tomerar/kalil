package app.kalil.core.target

import app.kalil.core.trend.WeightPoint
import app.kalil.core.trend.WeightTrend
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * One past logical day: counted kcal and number of meals logged; 008 FR-E42: the day's stored [state] and its photos
 * still waiting for details ([pendingPhotos], unknown intake).
 */
data class DayIntake(
    val day: LocalDate,
    val kcal: Int,
    val meals: Int,
    val markedComplete: Boolean,
    val state: app.kalil.core.day.DayStateKind? = null,
    val pendingPhotos: Int = 0,
)

data class AdaptiveInput(
    /** The day of the update (Sunday); the window is the 21 days before it. */
    val today: LocalDate,
    val intake: List<DayIntake>,
    val weights: List<WeightPoint>,
    val previousEstimateKcal: Int,
    val previousTargetKcal: Int,
    val mode: Mode,
    val goalWeightKg: Double,
    val paceKgPerWeek: Double,
    val calorieFloorKcal: Int,
    /** Weigh-ins the owner confirmed (typed them): never dropped as outliers (same set as Progress). */
    val confirmedDays: Set<LocalDate> = emptySet(),
    /**
     * 013 FR-C01 (A-1): day 0 of the plan, from [AdaptiveTdee.planStart]. Null = an existing plan: nothing is ignored,
     * the result is exactly the 1.9.2 one (SC-C1).
     */
    val planStart: LocalDate? = null,
)

/** 013 FR-C01 (A-8): why there is no update yet. In memory only; stored as the code of `target_history.reason`. */
enum class NotEnoughReason {
    /** Not enough complete days, history or weigh-ins (as before 1.9.3). */
    DATA,

    /** Before day 28 of a new plan: the first two weeks are mostly water and are not learned from. */
    EARLY_WEEKS,
}

/** PACE: the ±150 clamp would have pushed the deficit over the safe pace — the pace cap wins. */
enum class TargetReason { UPDATED, CLAMPED, PACE, FLOOR }

sealed interface AdaptiveResult {
    /** Target unchanged; [historyDays] < 14 or [completeDays] < [required] in the last 14 days. */
    data class NotEnoughData(
        val completeDays: Int,
        val required: Int,
        val historyDays: Int = AdaptiveTdee.WINDOW_DAYS,
        /** Weigh-ins in the window: fewer than 2 → the trend can't be measured (not a logging problem). */
        val weighIns: Int = 2,
        /** 013 A-8: [NotEnoughReason.EARLY_WEEKS] before day 28 of a new plan; it wins over missing weigh-ins. */
        val reason: NotEnoughReason = NotEnoughReason.DATA,
    ) : AdaptiveResult

    data class Updated(
        val observedKcal: Int,
        val estimateKcal: Int,
        val targetKcal: Int,
        val reason: TargetReason,
        val trendChangeKg: Double,
        /** Complete days in the last 14 (≥ 10). */
        val completeDays: Int,
        /** Trend reached the goal while losing → offer Maintenance mode (FR-044). */
        val proposeMaintenance: Boolean,
        /** Maintenance: trend > goal + 1.5 kg for the last 7 days. */
        val regainAlert: Boolean,
    ) : AdaptiveResult
}

/**
 * Weekly adaptive expenditure (plan.md §2, FR-043…FR-045): from what was eaten on complete days
 * and what the weight trend did, estimate real expenditure; smooth it; move the target at most
 * ±150 kcal a week; the pace cap and the calorie floor are always re-applied.
 */
object AdaptiveTdee {
    const val WINDOW_DAYS = 21
    const val MIN_HISTORY_DAYS = 14
    const val RECENT_DAYS = 14
    const val MIN_COMPLETE_RECENT = 10
    const val MAX_WEEKLY_CHANGE = 150
    const val REGAIN_KG = 1.5
    const val REGAIN_DAYS = 7

    /** 010 FR-L22: the trend change is measured over at least a week of real weigh-ins. */
    const val MIN_SPAN_DAYS = 7

    /** 013 FR-C01: the first two weeks of a plan (mostly water and glycogen, Hall et al. 2011) are not learned from. */
    const val EARLY_SKIP_DAYS = 14

    /** 013 A-8/A-34: day 0 = plan start; before day 28 there is no update (14 skipped + 14 of history). */
    const val EARLY_WEEKS_DAYS = EARLY_SKIP_DAYS + MIN_HISTORY_DAYS

    /**
     * 013 SC-C1 (owner rule: existing profiles get identical targets): the early-weeks rule is for plans that start
     * with 1.9.3. A plan whose earliest day is before this date is an existing plan → `planStart` null.
     */
    val EARLY_WEEKS_FROM: LocalDate = LocalDate.of(2026, 12, 7)

    /**
     * 013 A-1: day 0 of the plan = the earliest of the profile's logical creation day, the day the first live
     * weigh-in was written (review R-1: its `createdAt`, so imported or back-dated readings don't count) and the first
     * live target week — so a reinstall + Merge restore (a fresh `createdAt`) never restarts the learning.
     * Null for an existing plan (started before [EARLY_WEEKS_FROM]).
     */
    fun planStart(profileDay: LocalDate, firstWeighIn: LocalDate?, firstTargetWeek: LocalDate?): LocalDate? {
        val earliest = listOfNotNull(profileDay, firstWeighIn, firstTargetWeek).min()
        return earliest.takeIf { !it.isBefore(EARLY_WEEKS_FROM) }
    }

    private const val COMPLETE_FRACTION = 0.6
    private const val MIN_MEALS = 2
    internal const val KEEP = 0.7
    internal const val NEW = 0.3

    /**
     * estimate − planned deficit, moved at most ±150 kcal a week — but the limit never makes the deficit
     * bigger than the safe pace, and the floor always holds (plan.md §2, Constitution IV).
     */
    private fun safeTarget(i: AdaptiveInput, estimate: Int, trendNow: Double): Pair<Int, TargetReason> {
        val (deficit, _) = TargetCalculator.plannedDeficit(i.mode, trendNow, i.goalWeightKg, i.paceKgPerWeek)
        val wanted = (estimate - deficit).roundToInt()
        val clamped = wanted.coerceIn(
            i.previousTargetKcal - MAX_WEEKLY_CHANGE,
            i.previousTargetKcal + MAX_WEEKLY_CHANGE,
        )
        val safe = maxOf(clamped, wanted.takeIf { clamped < it } ?: clamped)
        // 010 D-91: one rule — floored, never above the estimate (maintenance).
        val rule = SafeTarget.of(safe, i.calorieFloorKcal, estimate.takeIf { i.mode == Mode.LOSS })
        val target = rule.targetKcal
        val reason = when {
            target != safe || rule.atMaintenance -> TargetReason.FLOOR
            safe != clamped -> TargetReason.PACE
            abs(wanted - i.previousTargetKcal) > MAX_WEEKLY_CHANGE -> TargetReason.CLAMPED
            else -> TargetReason.UPDATED
        }
        return target to reason
    }

    /**
     * 008 FR-E42, in this order: a pending photo → not complete (unknown intake); PARTIAL → not complete; FASTED →
     * complete at its counted kcal (usually 0); COMPLETE (or a ≤ 1.6 row marked complete) → complete; else the 1.6
     * heuristic (≥ 2 meals and ≥ 60 % of the target).
     */
    fun isComplete(d: DayIntake, targetKcal: Int): Boolean = when {
        d.pendingPhotos > 0 -> false
        d.state == app.kalil.core.day.DayStateKind.PARTIAL -> false
        d.state == app.kalil.core.day.DayStateKind.FASTED -> true
        d.state == app.kalil.core.day.DayStateKind.COMPLETE || d.markedComplete -> true
        else -> d.meals >= MIN_MEALS && d.kcal >= COMPLETE_FRACTION * targetKcal
    }

    fun weekly(input: AdaptiveInput): AdaptiveResult {
        val start = input.today.minusDays(WINDOW_DAYS.toLong())
        val i = withoutEarlyWeeks(input, start)
        val early = input.planStart != null && input.today < input.planStart.plusDays(EARLY_WEEKS_DAYS.toLong())
        return when (val r = learn(i, start)) {
            is AdaptiveResult.NotEnoughData -> if (early) r.copy(reason = NotEnoughReason.EARLY_WEEKS) else r
            is AdaptiveResult.Updated -> r
        }
    }

    /**
     * 013 FR-C01: while the first two weeks still reach into the 21-day window, their intake and weigh-ins are
     * dropped before every count (and before the trend, so water loss never seeds it). Once they are out of the
     * window the input is untouched — the result is exactly the `planStart = null` one (SC-C1, A-1).
     */
    private fun withoutEarlyWeeks(i: AdaptiveInput, start: LocalDate): AdaptiveInput {
        val learnFrom = i.planStart?.plusDays(EARLY_SKIP_DAYS.toLong())?.takeIf { it > start } ?: return i
        return i.copy(
            intake = i.intake.filter { it.day >= learnFrom },
            weights = i.weights.filter { it.day >= learnFrom },
        )
    }

    private fun learn(i: AdaptiveInput, start: LocalDate): AdaptiveResult {
        val end = i.today.minusDays(1)
        val days = i.intake.filter { it.day in start..end }
        val history = if (days.isEmpty()) 0 else ChronoUnit.DAYS.between(days.minOf { it.day }, end).toInt() + 1
        val complete = days.filter { isComplete(it, i.previousTargetKcal) }
        val recentComplete = complete.count { it.day > end.minusDays(RECENT_DAYS.toLong()) }
        val trend = WeightTrend.compute(i.weights.filter { it.day <= end }, i.confirmedDays)
        val inWindow = trend.filter { it.day in start..end }
        val weighIns = inWindow.count { !it.interpolated && !it.outlier }
        if (history < MIN_HISTORY_DAYS || inWindow.size < 2) {
            return AdaptiveResult.NotEnoughData(recentComplete, MIN_COMPLETE_RECENT, history, weighIns)
        }
        if (recentComplete <
            MIN_COMPLETE_RECENT
        ) {
            return AdaptiveResult.NotEnoughData(recentComplete, MIN_COMPLETE_RECENT, history, weighIns)
        }

        // 010 FR-L22 (A-9): the two points are real weigh-ins (not filled in, not outliers) at least 7 days apart.
        val real = inWindow.filter { !it.interpolated && !it.outlier }
        val span = if (real.size < 2) 0 else ChronoUnit.DAYS.between(real.first().day, real.last().day).toInt()
        if (span < MIN_SPAN_DAYS) {
            return AdaptiveResult.NotEnoughData(recentComplete, MIN_COMPLETE_RECENT, history, weighIns)
        }
        val trendChange = real.last().trendKg - real.first().trendKg
        val observed = complete.map { it.kcal }.average() - trendChange * TargetCalculator.KCAL_PER_KG / span
        val estimate = (KEEP * i.previousEstimateKcal + NEW * observed).roundToInt()
        val trendNow = real.last().trendKg
        val (target, reason) = safeTarget(i, estimate, trendNow)
        return AdaptiveResult.Updated(
            observedKcal = observed.roundToInt(),
            estimateKcal = estimate,
            targetKcal = target,
            reason = reason,
            trendChangeKg = trendChange,
            completeDays = recentComplete,
            proposeMaintenance = i.mode == Mode.LOSS && trendNow <= i.goalWeightKg,
            regainAlert = i.mode == Mode.MAINTENANCE &&
                trend.takeLast(REGAIN_DAYS).let { last ->
                    last.size == REGAIN_DAYS && last.all { it.trendKg > i.goalWeightKg + REGAIN_KG }
                },
        )
    }
}
