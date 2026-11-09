package app.kalil.core.trend

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** One logged weight (one per logical day). */
data class WeightPoint(val day: LocalDate, val kg: Double)

/** One day of the smoothed series. [weightKg] is logged or interpolated; [outlier] = logged but ignored. */
data class TrendPoint(
    val day: LocalDate,
    val weightKg: Double,
    val trendKg: Double,
    val interpolated: Boolean,
    val outlier: Boolean,
)

/**
 * Weight trend (FR-041, plan.md §2): fill missing days by linear interpolation, then an EWMA with
 * α = 0.1 so the line shows the real direction, not water swings. A weigh-in more than 2 kg off
 * the previous trend is ignored until the owner confirms it (typo protection).
 */
object WeightTrend {
    const val ALPHA = 0.1
    const val OUTLIER_KG = 2.0

    fun needsConfirmation(kg: Double, previousTrendKg: Double): Boolean = abs(kg - previousTrendKg) > OUTLIER_KG

    fun compute(points: List<WeightPoint>, confirmed: Set<LocalDate> = emptySet()): List<TrendPoint> {
        // One weigh-in per day (1.0.1 hardening): a duplicate day from an old backup would make an
        // empty interpolation series below. The repository keeps one per day; keep the last here too.
        val sorted = points.groupBy { it.day }.map { it.value.last() }.sortedBy { it.day }
        if (sorted.isEmpty()) return emptyList()
        // Pass 1: which logged weights count — each is compared with the trend of the day before.
        val accepted = mutableListOf(sorted.first())
        val outliers = mutableSetOf<LocalDate>()
        for (p in sorted.drop(1)) {
            val previousTrend = series(accepted, until = p.day.minusDays(1)).lastOrNull()?.trendKg ?: p.kg
            if (needsConfirmation(p.kg, previousTrend) && p.day !in confirmed) outliers += p.day else accepted += p
        }
        // Pass 2: the final series over accepted points; outlier days are filled by interpolation.
        return series(accepted, until = sorted.last().day).map { it.copy(outlier = it.day in outliers) }
    }

    /** Trend change over [days] (last minus [days] earlier), or null without that much history. */
    fun change(trend: List<TrendPoint>, days: Int): Double? {
        if (trend.size <= days) return null
        return trend.last().trendKg - trend[trend.size - 1 - days].trendKg
    }

    /** The trend on [day]: that day's point, else the last one before it (carried forward); null before any. */
    fun at(trend: List<TrendPoint>, day: LocalDate): Double? = trend.lastOrNull { !it.day.isAfter(day) }?.trendKg

    private fun series(points: List<WeightPoint>, until: LocalDate = points.last().day): List<TrendPoint> {
        val out = mutableListOf<TrendPoint>()
        var trend = points.first().kg
        for ((i, p) in points.withIndex()) {
            val next = points.getOrNull(i + 1)
            val end = next?.day ?: until
            val gap = ChronoUnit.DAYS.between(p.day, end).toInt()
            val steps = if (next == null) gap + 1 else gap
            for (k in 0 until steps) {
                val day = p.day.plusDays(k.toLong())
                val kg = if (next == null || k == 0) p.kg else p.kg + (next.kg - p.kg) * k / gap
                trend = if (out.isEmpty()) kg else trend + ALPHA * (kg - trend)
                out += TrendPoint(day, kg, trend, interpolated = k > 0, outlier = false)
            }
        }
        return out
    }
}
