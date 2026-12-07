package app.kalil.core.target

import app.kalil.core.trend.TrendPoint
import kotlin.math.floor

/**
 * 014 T690 (plan §3.5, spec FR-V23 „הדרך ליעד“, A-27): how much of the way to the goal weight is done —
 * `(start − trend) / (start − goal)`, clamped to 0–1. Only in [Mode.LOSS] with the start above the goal; otherwise null
 * (the UI shows „שמירה על משקל“ with no %). No start weight is stored, so the start is the first **confirmed** weigh-in
 * on record: the first logged (not interpolated) day that is not an unconfirmed outlier. No date, no forecast.
 */
object GoalProgress {
    private const val PERCENT = 100

    fun of(trend: List<TrendPoint>, goalKg: Double?, mode: Mode): Double? {
        if (mode != Mode.LOSS || goalKg == null) return null
        val start = trend.firstOrNull { !it.interpolated && !it.outlier }?.weightKg ?: return null
        if (start <= goalKg) return null
        val now = trend.last().trendKg
        return ((start - now) / (start - goalKg)).coerceIn(0.0, 1.0)
    }

    /** A whole percent, rounded down: it never reads 100 before the goal is reached. */
    fun percent(share: Double): Int = floor(share.coerceIn(0.0, 1.0) * PERCENT).toInt()
}
