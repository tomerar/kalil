package app.kalil.ui.components

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** 015 T707 (FR-D10, A-22, A-40): the zoom window — indices into the full series, never past today. */
class T707ChartWindowTest {
    private val n = 30

    @Test
    fun `fit is every day, ending today`() {
        val fit = ChartWindow.fit(n)
        assertThat(fit).isEqualTo(ChartWindow(end = 29, count = 30))
        assertThat(fit.start).isEqualTo(0)
        assertThat(fit.isFit(n)).isTrue()
    }

    @Test
    fun `a pinch keeps the day under the fingers under the fingers`() {
        // The middle of a 30-day fit (day 15) under the centroid; zoom ×2 → 15 days, the middle still day 15.
        val w = ChartWindow.fit(n).zoomed(2f, 0.5f, n, minCount = 7)
        assertThat(w.count).isEqualTo(15)
        assertThat(w.start + w.count * 0.5f).isWithin(1f).of(15f)
    }

    @Test
    fun `a pinch stops at 7 days and at fit, never past today`() {
        val max = ChartWindow.fit(n).zoomed(100f, 1f, n, minCount = 7)
        assertThat(max).isEqualTo(ChartWindow(end = 29, count = 7)) // the right edge stays today
        assertThat(max.zoomed(0.01f, 0.5f, n, minCount = 7)).isEqualTo(ChartWindow.fit(n))
    }

    @Test
    fun `a pan moves whole days and stops at the first day and at today`() {
        val w = ChartWindow(end = 29, count = 7)
        assertThat(w.panned(-3, n)).isEqualTo(ChartWindow(end = 26, count = 7))
        assertThat(w.panned(-100, n)).isEqualTo(ChartWindow(end = 6, count = 7))
        assertThat(w.panned(5, n)).isEqualTo(w) // never past today (R-02)
    }

    @Test
    fun `a series that grew or shrank keeps the window inside it`() {
        assertThat(ChartWindow(end = 29, count = 7).clampedTo(20)).isEqualTo(ChartWindow(end = 19, count = 7))
        assertThat(ChartWindow(end = 29, count = 25).clampedTo(10)).isEqualTo(ChartWindow.fit(10))
    }

    @Test
    fun `the slot under x - left is older, clamped to the window`() {
        val g = PlotGeometry().apply {
            x0 = 5f
            spacing = 10f
        } // 10 slots, centres at 5, 15 … 95
        assertThat(g.slotAt(4f, 10)).isEqualTo(0)
        assertThat(g.slotAt(96f, 10)).isEqualTo(9)
        assertThat(g.slotAt(500f, 10)).isEqualTo(9)
        assertThat(g.fraction(0f, 10)).isEqualTo(0f)
        assertThat(g.fraction(50f, 10)).isWithin(0.001f).of(0.5f)
    }

    @Test
    fun `BUG-102 RR3 a NaN or zero pinch, or a NaN position, leaves the window as it was - never throws`() {
        val w = ChartWindow(29, 30)
        assertThat(w.zoomed(Float.NaN, 0.5f, 30, 7)).isEqualTo(w)
        assertThat(w.zoomed(0f, 0.5f, 30, 7)).isEqualTo(w)
        assertThat(w.zoomed(Float.POSITIVE_INFINITY, 0.5f, 30, 7)).isEqualTo(w)
        assertThat(w.zoomed(2f, Float.NaN, 30, 7)).isEqualTo(w)
        val g = PlotGeometry().apply { spacing = 0f }
        assertThat(g.slotAt(4f, 10)).isIn(0..9)
    }

    @Test
    fun `minCount - 7 days for daily points, 4 buckets otherwise`() {
        assertThat(ChartWindow.minCount(daily = true)).isEqualTo(7)
        assertThat(ChartWindow.minCount(daily = false)).isEqualTo(4)
    }
}
