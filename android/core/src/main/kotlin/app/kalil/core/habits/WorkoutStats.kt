package app.kalil.core.habits

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/** Done vs planned workouts in a week (FR-051). */
data class Adherence(val done: Int, val planned: Int) {
    val met: Boolean get() = planned > 0 && done >= planned
}

/** One day of the Progress › Workouts charts (DR-B03): steps (null = not known) and micro-workouts done. */
data class DayMovement(val day: LocalDate, val steps: Int?, val microDone: Int)

/** Workout rules (US6, FR-050…FR-055): adherence, week streaks, evening nudge, run pace. */
object WorkoutStats {
    /** "Still possible — even 15 minutes counts" goes out once at 19:00 on a planned day. */
    const val EVENING_NUDGE_MIN = 19 * 60
    private const val SECONDS_PER_MINUTE = 60
    private const val METERS_PER_KM = 1000.0

    /** Planned workout days per week from the plans' day masks; two plans on one day = one day (done counts days). */
    fun plannedDays(masks: List<Int>): Int = Integer.bitCount(masks.fold(0) { acc, m -> acc or m })

    fun adherence(planned: Int, doneDays: Int) = Adherence(minOf(doneDays, planned), planned)

    /** Weeks run Sunday → Saturday (like the weekly target). */
    fun weekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))

    /**
     * Consecutive weeks meeting the plan, counted back from the last full week ([weeks] oldest → newest);
     * the current week adds one once it is met (never breaks the streak while still in progress).
     */
    fun weekStreak(weeks: List<Adherence>, current: Adherence): Int {
        val past = weeks.asReversed().takeWhile { it.met }.size
        return past + if (current.met) 1 else 0
    }

    fun eveningNudgeDue(plannedToday: Boolean, doneToday: Boolean): Boolean = plannedToday && !doneToday

    /**
     * Today's Move ring (design-system §TripleRings): a logged workout closes it; otherwise progress
     * is the better of micro-workouts done vs prompts and steps vs the goal.
     */
    fun moveRing(workoutDone: Boolean, microDone: Int, microTarget: Int, steps: Int?, stepGoal: Int): Float {
        if (workoutDone) return 1f
        val micro = if (microTarget > 0) microDone.toFloat() / microTarget else 0f
        val walk = if (steps != null && stepGoal > 0) steps.toFloat() / stepGoal else 0f
        return maxOf(micro, walk).coerceIn(0f, 1f)
    }

    /**
     * DR-B03: the last [days] days ending [today], oldest first — so the charts run left → right in time.
     * [steps] holds one total per day; [microDone] one entry per micro-workout done.
     */
    fun dailyMovement(
        today: LocalDate,
        days: Int,
        steps: Map<LocalDate, Int>,
        microDone: List<LocalDate>,
    ): List<DayMovement> {
        if (days <= 0) return emptyList()
        val micro = microDone.groupingBy { it }.eachCount()
        return (days - 1 downTo 0).map { back ->
            val day = today.minusDays(back.toLong())
            DayMovement(day, steps[day], micro[day] ?: 0)
        }
    }

    /** Seconds per km, or null without a distance. */
    fun paceSecPerKm(durationMin: Int, distanceM: Int?): Int? {
        if (distanceM == null || distanceM <= 0 || durationMin <= 0) return null
        return (durationMin * SECONDS_PER_MINUTE / (distanceM / METERS_PER_KM)).roundToInt()
    }
}

/** Micro-workout prompts (FR-054): N per day, evenly spread over the window (default 3, 10:00–19:00). */
object MicroWorkouts {
    fun promptTimes(count: Int, startMin: Int, endMin: Int): List<Int> = when {
        count <= 0 || endMin <= startMin -> emptyList()
        count == 1 -> listOf((startMin + endMin) / 2)
        else -> (0 until count).map { startMin + (endMin - startMin) * it / (count - 1) }
    }

    fun next(count: Int, startMin: Int, endMin: Int, nowMin: Int): Int? =
        promptTimes(count, startMin, endMin).firstOrNull { it > nowMin }
}
