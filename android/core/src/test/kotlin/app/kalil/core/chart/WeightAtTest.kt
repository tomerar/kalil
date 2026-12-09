package app.kalil.core.chart

import app.kalil.core.history.DayTotals
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * 015 T714 (FR-D33, plan §3.4): the weight plot under the calories plot has the same x positions — a day takes that
 * day's trend and weigh-in; a QUARTER / YEAR bucket takes the trend on its last day that has one (no dot: a bucket is
 * not a weigh-in), and nothing when the bucket has no trend.
 */
class WeightAtTest {
    private val today = LocalDate.of(2026, 12, 7)
    private val calories = (0L until 400L).associate { b ->
        val d = today.minusDays(b)
        d to DayInput.calories(DayTotals(d, 1800, 3, 3, false), 1900.0)
    }

    /** A trend from 200 days ago to 2 days ago (his last weigh-in), weigh-ins every 3 days. */
    private val trend = (2L until 200L).associate { today.minusDays(it) to 90.0 - (200 - it) * 0.01 }
    private val weighIns = (2L until 200L step 3).associate { today.minusDays(it) to 90.1 - (200 - it) * 0.01 }

    @Test
    fun `F89 G2 daily ranges - the same days, each with its own trend and weigh-in`() {
        for (range in listOf(ChartRange.WEEK, ChartRange.MONTH)) {
            val cal = ChartSeries.series(calories, today, range)
            val w = ChartSeries.weightAt(cal, ChartSeries.weight(weighIns, trend, today, range))
            assertThat(w.map { it.start }).isEqualTo(cal.map { it.start })
            w.forEach { p ->
                assertThat(p.trend).isEqualTo(trend[p.start])
                assertThat(p.value).isEqualTo(weighIns[p.start])
            }
        }
    }

    @Test
    fun `F89 G2 M1 buckets - the trend on the bucket's last day with one, no dot`() {
        for (range in listOf(ChartRange.QUARTER, ChartRange.YEAR)) {
            val cal = ChartSeries.series(calories, today, range)
            val daily = ChartSeries.weight(weighIns, trend, today, range)
            val w = ChartSeries.weightAt(cal, daily)
            assertThat(w).hasSize(cal.size)
            cal.zip(w).forEach { (c, p) ->
                assertThat(p.start).isEqualTo(c.start)
                assertThat(p.end).isEqualTo(c.end)
                val last = trend.keys.filter { it in c.start..c.end }.maxOrNull()
                assertThat(p.trend).isEqualTo(last?.let { trend[it] })
                assertThat(p.value).isNull()
            }
        }
    }

    @Test
    fun `F89 B1 no weigh-ins in the range - every weight point is empty`() {
        val cal = ChartSeries.series(calories, today, ChartRange.QUARTER)
        val w = ChartSeries.weightAt(cal, ChartSeries.weight(emptyMap(), emptyMap(), today, ChartRange.QUARTER))
        assertThat(w.all { it.trend == null && it.value == null }).isTrue()
    }
}
