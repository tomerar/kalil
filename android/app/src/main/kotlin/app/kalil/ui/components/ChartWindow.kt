package app.kalil.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver

/**
 * 015 FR-D10 (A-22, A-40): the days a full-view plot shows — indices into the full series, [count] days ending at
 * [end]. Fit = every day. The plot, its axes and its lines follow the window; the readout, tiles and table don't.
 * [end] never passes the last day (today), so R-02 holds by construction.
 */
@Immutable
data class ChartWindow(val end: Int, val count: Int) {
    val start: Int get() = end - count + 1

    fun isFit(n: Int): Boolean = count >= n

    /** A pinch by [factor] (> 1 = in) around [fraction] (0 = the plot's left edge, 1 = its right edge). */
    fun zoomed(factor: Float, fraction: Float, n: Int, minCount: Int): ChartWindow {
        if (!factor.isFinite() || factor <= 0f || !fraction.isFinite()) return this
        // Math.round, not roundToInt: never throws (BUG-102 RR3).
        val newCount = Math.round(count / factor).coerceIn(minOf(minCount, n), n)
        val day = start + fraction * count
        val newStart = Math.round(day - fraction * newCount)
        return ChartWindow((newStart + newCount - 1).coerceIn(newCount - 1, n - 1), newCount)
    }

    /** A pan by whole [days] (negative = older). */
    fun panned(days: Int, n: Int): ChartWindow = copy(end = (end + days).coerceIn(count - 1, n - 1))

    /** The window inside a series of [n] days (the data changed). */
    fun clampedTo(n: Int): ChartWindow = if (count >= n) fit(n) else ChartWindow(end.coerceIn(count - 1, n - 1), count)

    companion object {
        fun fit(n: Int) = ChartWindow(n - 1, n)

        /** The most zoom: 7 days of daily points, 4 buckets (weeks, months). */
        fun minCount(daily: Boolean): Int = if (daily) MIN_DAYS else MIN_BUCKETS

        /** Rotation and process death keep the zoom (FR-D11, SC-D6). */
        val Saver: Saver<ChartWindow?, Any> = listSaver(
            save = { w -> if (w == null) emptyList() else listOf(w.end, w.count) },
            restore = { l -> if (l.size == 2) ChartWindow(l[0], l[1]) else null },
        )

        private const val MIN_DAYS = 7
        private const val MIN_BUCKETS = 4
    }
}
