package app.kalil.core.trend

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** DR-01: the day file's `trendKg` — the trend on that day, carried forward after the last weigh-in. */
class WeightTrendAtTest {
    private val d0 = LocalDate.of(2026, 11, 1)

    private fun w(day: Int, kg: Double) = WeightPoint(d0.plusDays(day.toLong()), kg)

    @Test
    fun `DR-01 trend on a weigh-in day, between weigh-ins and after the last one`() {
        val trend = WeightTrend.compute(listOf(w(0, 90.0), w(2, 92.0)))
        assertThat(WeightTrend.at(trend, d0)).isWithin(1e-9).of(90.0)
        assertThat(WeightTrend.at(trend, d0.plusDays(1))).isWithin(1e-9).of(trend[1].trendKg)
        assertThat(WeightTrend.at(trend, d0.plusDays(5))).isWithin(1e-9).of(trend.last().trendKg)
    }

    @Test
    fun `DR-01 no trend before the first weigh-in`() {
        val trend = WeightTrend.compute(listOf(w(3, 90.0)))
        assertThat(WeightTrend.at(trend, d0)).isNull()
        assertThat(WeightTrend.at(emptyList(), d0)).isNull()
    }
}
