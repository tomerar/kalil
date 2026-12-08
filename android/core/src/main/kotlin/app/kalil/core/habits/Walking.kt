package app.kalil.core.habits

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * 009 FR-RX40/RX41 (NC-2 (a)): brisk walking minutes. A minute counts when Health Connect's steps for that minute
 * reach [BRISK_STEPS] (moderate intensity); the day's minutes are the larger of those and his logged WALK + RUN
 * minutes — conservative, never added together.
 */
object WalkMinutes {
    const val BRISK_STEPS = 100L

    /** 014 T690: the longest walk Kalil suggests, in minutes. */
    const val MAX_SUGGESTION_MIN = 90
    private const val DAYS_IN_WEEK = 7L
    private const val MINUTES_PER_HOUR = 60

    /**
     * 014 T690 (plan §3.5, A-26): the brisk walk that covers [remainingSteps] to the day's goal —
     * ⌈remaining ÷ [BRISK_STEPS]⌉ minutes, at most [MAX_SUGGESTION_MIN]; null at or past the goal.
     */
    fun forRemaining(remainingSteps: Long): Int? {
        if (remainingSteps <= 0) return null
        val minutes = (remainingSteps + BRISK_STEPS - 1) / BRISK_STEPS
        return minutes.coerceAtMost(MAX_SUGGESTION_MIN.toLong()).toInt()
    }

    fun cadence(buckets: List<Long>): Int = buckets.count { it >= BRISK_STEPS }

    fun ofDay(buckets: List<Long>, loggedMin: Int): Int = maxOf(cadence(buckets), loggedMin.coerceAtLeast(0))

    /** The logical day (04:00–04:00 local) as instants — 23 or 25 hours on a DST day. */
    fun dayRange(
        day: LocalDate,
        zone: ZoneId,
        dayStartHour: Int = FastingPlan.DEFAULT_DAY_START / MINUTES_PER_HOUR,
    ): Pair<Instant, Instant> =
        day.atTime(dayStartHour, 0).atZone(zone).toInstant() to
            day.plusDays(1).atTime(dayStartHour, 0).atZone(zone).toInstant()

    /** The Sunday–Saturday week holding [anyDay]: the sum of its known days (an unknown day adds nothing). */
    fun week(days: Map<LocalDate, Int>, anyDay: LocalDate): Int {
        val start = WorkoutStats.weekStart(anyDay)
        return (0 until DAYS_IN_WEEK).sumOf { days[start.plusDays(it)] ?: 0 }
    }
}

/** The weekly walking goal ([goal] minutes) as set for the week starting [week] (a Sunday). */
data class WalkGoalState(val goal: Int, val week: LocalDate)

/**
 * 009 FR-RX42: the gradual weekly goal toward [DEFAULT_TARGET] minutes (the WHO's general figure; editable
 * [MIN_TARGET]…[MAX_TARGET]). First goal = his last two full weeks' average rounded to 10, at least [FLOOR] and at most
 * the target; each week that ends at or above the goal adds [STEP_UP]; Kalil never lowers it — only a lower target
 * he sets does.
 */
object WalkGoal {
    const val DEFAULT_TARGET = 150
    const val MIN_TARGET = 30
    const val MAX_TARGET = 300
    const val TARGET_STEP = 10
    const val FLOOR = 60
    const val STEP_UP = 15
    private const val ROUND = 10.0
    private const val FIRST_WEEKS = 2L

    fun clampTarget(minutes: Int): Int =
        ((minutes / ROUND).roundToInt() * TARGET_STEP).coerceIn(MIN_TARGET, MAX_TARGET)

    /**
     * The goal for the week starting [thisWeek], rolled forward from [state] over [weekly] (week start → minutes).
     * No state yet → the first goal. A [state] newer than [thisWeek] (the clock set back) stays as it is.
     */
    fun next(state: WalkGoalState?, weekly: Map<LocalDate, Int>, thisWeek: LocalDate, target: Int): WalkGoalState {
        val cap = clampTarget(target)
        if (state == null) {
            val avg = (1..FIRST_WEEKS).map { weekly[thisWeek.minusWeeks(it)] ?: 0 }.average()
            val first = ((avg / ROUND).roundToInt() * TARGET_STEP).coerceIn(minOf(FLOOR, cap), cap)
            return WalkGoalState(first, thisWeek)
        }
        if (!state.week.isBefore(thisWeek)) return state.copy(goal = minOf(state.goal, cap))
        var goal = minOf(state.goal, cap)
        var week = state.week
        while (week.isBefore(thisWeek)) {
            if ((weekly[week] ?: 0) >= goal) goal = minOf(goal + STEP_UP, cap)
            week = week.plusWeeks(1)
        }
        return WalkGoalState(goal, thisWeek)
    }
}
