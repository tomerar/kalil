package app.kalil.core.trend

import app.kalil.core.target.TargetCalculator
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 015 FR-D20: how fast the trend moves, or what is still missing to say it honestly. */
sealed interface Pace {
    /**
     * [kgPerWeek] negative = losing. [trendNow] is the trend on [lastWeighIn], the last real weigh-in in the window
     * (A-1, A-29): a tail carried past it is never fitted.
     */
    data class Known(
        val kgPerWeek: Double,
        val percentPerWeek: Double,
        val trendNow: Double,
        val lastWeighIn: LocalDate,
        /** FR-D24: the trend on the first fitted day — the sheet's „from“. */
        val trendStart: Double = trendNow,
    ) : Pace

    data class NotEnough(val weighInsNeeded: Int, val daysNeeded: Int) : Pace
}

/**
 * 015 FR-D20, FR-D23 (A-1, A-4, A-16, A-52): the least-squares slope of the trend over the [WINDOW_DAYS] days ending
 * on a day, from at least [MIN_WEIGH_INS] real weigh-ins (neither interpolated nor an outlier) [MIN_SPREAD_DAYS] apart.
 */
object WeightPace {
    /** The same 21 days as [app.kalil.core.target.AdaptiveTdee.WINDOW_DAYS] (a test keeps them equal). */
    const val WINDOW_DAYS = 21
    const val MIN_WEIGH_INS = 6
    const val MIN_SPREAD_DAYS = 14

    /** The pace over the [WINDOW_DAYS] days ending on [end] (today, or 7 days ago for [tooFast]). */
    fun of(trend: List<TrendPoint>, end: LocalDate): Pace {
        val start = end.minusDays(WINDOW_DAYS - 1L)
        val window = trend.filter { !it.day.isBefore(start) && !it.day.isAfter(end) }.sortedBy { it.day }
        val real = window.filter { !it.interpolated && !it.outlier }
        val spread = if (real.isEmpty()) 0 else ChronoUnit.DAYS.between(real.first().day, real.last().day).toInt()
        if (real.size < MIN_WEIGH_INS || spread < MIN_SPREAD_DAYS) {
            return Pace.NotEnough(
                weighInsNeeded = (MIN_WEIGH_INS - real.size).coerceAtLeast(0),
                daysNeeded = (MIN_SPREAD_DAYS - spread).coerceAtLeast(0),
            )
        }
        val last = real.last()
        val fitted = window.filter { !it.day.isAfter(last.day) }
        val kgPerWeek = slopePerDay(fitted) * DAYS_PER_WEEK
        return Pace.Known(kgPerWeek, kgPerWeek / last.trendKg * PERCENT, last.trendKg, last.day, fitted.first().trendKg)
    }

    /**
     * FR-D23 (A-52): losing faster than 1 % of the body weight a week over the window ending [today] AND the one
     * ending a week before; either unknown → false. Nothing is stored; the line goes when either window slows.
     */
    fun tooFast(trend: List<TrendPoint>, today: LocalDate): Boolean = listOf(today, today.minusDays(DAYS_PER_WEEK))
        .all { end ->
            val pace = of(trend, end)
            pace is Pace.Known && pace.percentPerWeek < -TargetCalculator.MAX_WEEKLY_LOSS_FRACTION * PERCENT
        }

    /** Ordinary least squares of trendKg on the day number. */
    private fun slopePerDay(points: List<TrendPoint>): Double {
        val xs = points.map { it.day.toEpochDay().toDouble() }
        val ys = points.map { it.trendKg }
        val mx = xs.average()
        val my = ys.average()
        val num = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) }
        val den = xs.sumOf { (it - mx) * (it - mx) }
        return if (den == 0.0) 0.0 else num / den
    }

    private const val DAYS_PER_WEEK = 7L
    private const val PERCENT = 100.0
}
