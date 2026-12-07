package app.kalil.core.target

import app.kalil.core.trend.TrendPoint
import app.kalil.core.trend.WeightPoint
import app.kalil.core.trend.WeightTrend
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * 014 T690 (plan §3.5, spec FR-V23 „הדרך ליעד“, A-27, F82 E2): the share of the way from the first confirmed
 * weigh-in to the goal, `(start − trend) / (start − goal)`, clamped 0–1, only in `Mode.LOSS` with start above the
 * goal.
 */
class GoalProgressTest {
    private val d0 = LocalDate.of(2026, 11, 1)

    private fun point(
        day: Int,
        kg: Double,
        trend: Double = kg,
        outlier: Boolean = false,
        interpolated: Boolean = false,
    ) = TrendPoint(d0.plusDays(day.toLong()), kg, trend, interpolated = interpolated, outlier = outlier)

    @Test
    fun `F82_E2 LOSS - the share of the way from the first weigh-in to the goal`() {
        val trend = listOf(point(0, 100.0), point(10, 96.0, trend = 98.0), point(20, 94.0, trend = 96.0))
        assertThat(GoalProgress.of(trend, goalKg = 90.0, mode = Mode.LOSS)).isWithin(1e-9).of(0.4)
        assertThat(GoalProgress.percent(0.4)).isEqualTo(40)
    }

    @Test
    fun `F82_E2 clamped to 0 when the trend is above the start, 1 at or past the goal`() {
        val up = listOf(point(0, 100.0), point(5, 102.0, trend = 101.0))
        assertThat(GoalProgress.of(up, 90.0, Mode.LOSS)).isEqualTo(0.0)
        val past = listOf(point(0, 100.0), point(60, 88.0, trend = 89.0))
        assertThat(GoalProgress.of(past, 90.0, Mode.LOSS)).isEqualTo(1.0)
    }

    @Test
    fun `F82_E2 maintenance, no goal, start at or below the goal, or no weigh-in - null`() {
        val trend = listOf(point(0, 100.0), point(10, 98.0))
        assertThat(GoalProgress.of(trend, 90.0, Mode.MAINTENANCE)).isNull()
        assertThat(GoalProgress.of(trend, null, Mode.LOSS)).isNull()
        assertThat(GoalProgress.of(trend, 100.0, Mode.LOSS)).isNull()
        assertThat(GoalProgress.of(trend, 105.0, Mode.LOSS)).isNull()
        assertThat(GoalProgress.of(emptyList(), 90.0, Mode.LOSS)).isNull()
    }

    @Test
    fun `A-27 the start is the first confirmed weigh-in - an unconfirmed first one is skipped`() {
        // The first weigh-in on record is an unconfirmed outlier (a typo 110): the start is the next real one, 100.
        val trend = listOf(
            point(0, 110.0, trend = 100.0, outlier = true),
            point(1, 100.0),
            point(10, 95.0),
        )
        assertThat(GoalProgress.of(trend, 90.0, Mode.LOSS)).isWithin(1e-9).of(0.5)
    }

    @Test
    fun `A-27 an interpolated day is never the start`() {
        val trend = listOf(point(0, 100.0, interpolated = true), point(1, 99.0), point(5, 94.0))
        assertThat(GoalProgress.of(trend, 89.0, Mode.LOSS)).isWithin(1e-9).of(0.5)
    }

    @Test
    fun `reads the real WeightTrend series - the start is the first logged weight, the end the last trend`() {
        val trend = WeightTrend.compute(listOf(WeightPoint(d0, 100.0), WeightPoint(d0.plusDays(30), 97.0)))
        val share = GoalProgress.of(trend, 90.0, Mode.LOSS)!!
        assertThat(share).isWithin(1e-9).of((100.0 - trend.last().trendKg) / 10.0)
    }

    @Test
    fun `F82_E2 the whole percent never shows 100 before the goal`() {
        assertThat(GoalProgress.percent(0.0)).isEqualTo(0)
        assertThat(GoalProgress.percent(0.996)).isEqualTo(99)
        assertThat(GoalProgress.percent(1.0)).isEqualTo(100)
    }
}
