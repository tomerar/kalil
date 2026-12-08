package app.kalil.core.trend

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** T067: plan.md §2 — linear interpolation over missing days, EWMA α = 0.1, >2 kg outliers need confirming. */
class WeightTrendTest {
    private val d0 = LocalDate.of(2026, 11, 1)

    private fun w(day: Int, kg: Double) = WeightPoint(d0.plusDays(day.toLong()), kg)

    @Test
    fun `steady weight - the trend equals it`() {
        val t = WeightTrend.compute((0..6).map { w(it, 92.0) })
        assertThat(t.map { it.trendKg }).containsExactlyElementsIn(List(7) { 92.0 })
    }

    @Test
    fun `F08_E1 missing days are interpolated linearly, then smoothed with alpha 0_1`() {
        val t = WeightTrend.compute(listOf(w(0, 90.0), w(2, 92.0)))
        assertThat(t.map { it.day }).containsExactly(d0, d0.plusDays(1), d0.plusDays(2)).inOrder()
        assertThat(t[1].interpolated).isTrue()
        assertThat(t[1].weightKg).isWithin(1e-9).of(91.0)
        assertThat(t[0].trendKg).isWithin(1e-9).of(90.0)
        assertThat(t[1].trendKg).isWithin(1e-9).of(90.1) // 90 + 0.1·(91 − 90)
        assertThat(t[2].trendKg).isWithin(1e-9).of(90.29) // 90.1 + 0.1·(92 − 90.1)
    }

    @Test
    fun `F82_E1 an entry more than 2 kg off the trend is ignored until confirmed`() {
        val points = listOf(w(0, 92.0), w(1, 92.0), w(2, 95.5), w(3, 92.0))
        val t = WeightTrend.compute(points)
        assertThat(t[2].outlier).isTrue()
        assertThat(t[2].trendKg).isWithin(1e-9).of(92.0) // treated as missing → interpolated 92
        assertThat(WeightTrend.needsConfirmation(95.5, previousTrendKg = 92.0)).isTrue()
        assertThat(WeightTrend.needsConfirmation(93.9, previousTrendKg = 92.0)).isFalse()

        val confirmed = WeightTrend.compute(points, confirmed = setOf(d0.plusDays(2)))
        assertThat(confirmed[2].outlier).isFalse()
        assertThat(confirmed[2].trendKg).isWithin(1e-9).of(92.35) // 92 + 0.1·3.5
    }

    @Test
    fun `change over 7 and 30 days uses the trend, null without enough history`() {
        val t = WeightTrend.compute((0..10).map { w(it, 92.0 - it * 0.1) })
        val change7 = WeightTrend.change(t, days = 7)!!
        assertThat(change7).isWithin(1e-9).of(t.last().trendKg - t[t.size - 1 - 7].trendKg)
        assertThat(change7).isLessThan(0.0)
        assertThat(WeightTrend.change(t, days = 30)).isNull()
        assertThat(WeightTrend.compute(emptyList())).isEmpty()
    }

    @Test
    fun `two weigh-ins on the same day never crash, the last one counts`() {
        val t = WeightTrend.compute(listOf(w(0, 92.0), w(1, 91.0), w(1, 91.5), w(2, 91.0)))
        assertThat(t).hasSize(3)
        assertThat(t[1].weightKg).isWithin(1e-9).of(91.5)
    }
}
