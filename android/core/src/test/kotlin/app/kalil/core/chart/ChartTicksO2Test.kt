package app.kalil.core.chart

import app.kalil.core.trend.WeightPoint
import app.kalil.core.trend.WeightTrend
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate
import kotlin.random.Random

/**
 * Acceptance O-2 (owner 2026-12-08, S2; BUG-174): the 1.9.3 weight chart showed one axis label. The value axis has
 * at least 3 labelled ticks, and they cover every trend point and every weigh-in — on the owner's own data shape:
 * 117.0 (8.11), 120.0 (5.12, 3 kg off the trend, unconfirmed), 117.5 (8.12 = today).
 */
class ChartTicksO2Test {
    private val today = LocalDate.of(2026, 12, 8)
    private val weighIns = mapOf(
        LocalDate.of(2026, 11, 8) to 117.0,
        LocalDate.of(2026, 12, 5) to 120.0,
        today to 117.5,
    )

    @Test
    fun `O-2 ticks never fall below 3 - a request for fewer is refused`() {
        assertThrows<IllegalArgumentException> { ChartSeries.ticks(117.0, 120.0, startAtZero = false, maxTicks = 2) }
    }

    @Test
    fun `O-2 ticks give 3 to 4 clean labels for any span, weight or bars`() {
        val random = Random(2026_12_08)
        repeat(20_000) {
            val min = random.nextDouble(0.0, 200.0)
            val max = min + Math.pow(10.0, random.nextDouble(-3.0, 4.0))
            val zero = random.nextBoolean()
            val t = ChartSeries.ticks(min, max, zero)
            assertThat(t.size).isAtLeast(3)
            assertThat(t.size).isAtMost(4)
            assertThat(t.first()).isAtMost(if (zero) 0.0 else min)
            assertThat(t.last()).isAtLeast(max)
        }
        // The smallest axis asked for (3) still ends with 3 covering ticks.
        repeat(5_000) {
            val min = random.nextDouble(0.0, 200.0)
            val max = min + Math.pow(10.0, random.nextDouble(-3.0, 4.0))
            val t = ChartSeries.ticks(min, max, startAtZero = false, maxTicks = 3)
            assertThat(t).hasSize(3)
            assertThat(t.first()).isAtMost(min)
            assertThat(t.last()).isAtLeast(max)
        }
        // A flat series too.
        assertThat(ChartSeries.ticks(117.5, 117.5, startAtZero = false).size).isAtLeast(3)
    }

    @Test
    fun `O-2 the owner's fixture - every trend point and every weigh-in lies within 3 or more ticks`() {
        // 120.0 is 3 kg off the trend and imported (unconfirmed): the trend leaves it out, the chart still shows it.
        val trend = WeightTrend.compute(weighIns.map { (d, kg) -> WeightPoint(d, kg) })
        assertThat(trend.single { it.day == LocalDate.of(2026, 12, 5) }.outlier).isTrue()
        val byDay = trend.associate { it.day to it.trendKg }
        for (range in listOf(ChartRange.WEEK, ChartRange.MONTH, ChartRange.QUARTER)) {
            val points = ChartSeries.weight(weighIns, byDay, today, range)
            val shown = points.mapNotNull { it.trend } + points.mapNotNull { it.value }
            val t = ChartSeries.ticks(shown.min(), shown.max(), startAtZero = false)
            assertThat(t.size).isAtLeast(3)
            assertThat(t.first()).isAtMost(shown.min())
            assertThat(t.last()).isAtLeast(shown.max())
            assertThat(points.mapNotNull { it.value }).contains(120.0) // 5.12 is in every one of these ranges
        }
        // The readout's „מגמה היום“: the real trend on this fixture (117.36 → 117.4).
        assertThat(byDay.getValue(today)).isWithin(0.05).of(117.4)
    }
}
