package app.kalil.core.target

import app.kalil.core.trend.Pace
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToLong

/**
 * 015 FR-D22 (A-2, A-29): when the trend reaches the goal at the pace so far — never at a pace above 1 % a week, never
 * stored, snapped to a Sunday so small daily changes don't move it.
 */
sealed interface GoalDate {
    /** [weeks] is fractional (the sheet shows it); [capped] = the real pace was above 1 % a week. */
    data class OnDate(val day: LocalDate, val weeks: Double, val capped: Boolean) : GoalDate

    data object Far : GoalDate

    data object NotDown : GoalDate

    data object Reached : GoalDate

    data object None : GoalDate

    data class NotEnough(val weighInsNeeded: Int, val daysNeeded: Int) : GoalDate

    companion object {
        /** Losing less than this a week is "not going down". */
        const val MOVING_KG = 0.1

        /** More weeks than this (two years) shows no date. */
        const val FAR_WEEKS = 104

        fun of(pace: Pace, trendNow: Double?, goalKg: Double?, mode: Mode, today: LocalDate): GoalDate = when {
            mode == Mode.MAINTENANCE || goalKg == null || trendNow == null -> None
            trendNow <= goalKg -> Reached
            pace is Pace.NotEnough -> NotEnough(pace.weighInsNeeded, pace.daysNeeded)
            (pace as Pace.Known).kgPerWeek > -MOVING_KG -> NotDown
            else -> dated(pace, goalKg, today)
        }

        /** The weeks at the capped pace (FR-D22), then Far or the snapped day (A-29). */
        private fun dated(pace: Pace.Known, goalKg: Double, today: LocalDate): GoalDate {
            val cap = TargetCalculator.maxPaceKgPerWeek(pace.trendNow)
            val weeks = (pace.trendNow - goalKg) / minOf(-pace.kgPerWeek, cap)
            if (weeks > FAR_WEEKS) return Far
            val day = pace.lastWeighIn.plusDays((weeks * DAYS_PER_WEEK).roundToLong())
            return OnDate(snap(maxOf(day, today)), weeks, capped = -pace.kgPerWeek > cap)
        }

        /** The Sunday on or after [day] (the Sun–Sat weeks of D-73). */
        fun snap(day: LocalDate): LocalDate = day.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))

        private const val DAYS_PER_WEEK = 7
    }
}
