package app.kalil.core.target

import app.kalil.core.trend.Pace
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * 015 FR-D22 (A-2, A-29): when the trend reaches the goal at the pace so far — never at a pace above 1 % a week, never
 * stored, snapped to a Sunday so small daily changes don't move it.
 */
sealed interface GoalDate {
    /**
     * [weeks] is fractional (the sheet shows it); [capped] = the real pace was above 1 % a week. R-2: [kgLeft] = trend
     * now − goal and [kgPerWeekUsed] = the (capped) loss a week the date used, so [weeks] = [kgLeft] ÷ [kgPerWeekUsed].
     */
    data class OnDate(
        val day: LocalDate,
        val weeks: Double,
        val capped: Boolean,
        val kgLeft: Double,
        val kgPerWeekUsed: Double,
    ) : GoalDate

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
            (pace as Pace.Known).kgPerWeek > 0 || !moving(pace.kgPerWeek) -> NotDown
            else -> dated(pace, goalKg, today)
        }

        /** D15-01 (A-52): the trend moves at [MOVING_KG] a week or more; slower, the pace tile reads 0.0. */
        fun moving(kgPerWeek: Double): Boolean = abs(kgPerWeek) >= MOVING_KG

        /** The weeks at the capped pace (FR-D22), then Far or the snapped day (A-29). */
        private fun dated(pace: Pace.Known, goalKg: Double, today: LocalDate): GoalDate {
            val cap = TargetCalculator.maxPaceKgPerWeek(pace.trendNow)
            val left = pace.trendNow - goalKg
            val used = minOf(-pace.kgPerWeek, cap)
            val weeks = left / used
            if (weeks > FAR_WEEKS) return Far
            val day = pace.lastWeighIn.plusDays((weeks * DAYS_PER_WEEK).roundToLong())
            return OnDate(snap(maxOf(day, today)), weeks, capped = -pace.kgPerWeek > cap, left, used)
        }

        /** The Sunday on or after [day] (the Sun–Sat weeks of D-73). */
        fun snap(day: LocalDate): LocalDate = day.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))

        private const val DAYS_PER_WEEK = 7
    }
}
