package app.kalil.core.trend

import app.kalil.core.target.AdaptiveTdee
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * 015 T704 (FR-D20, FR-D23, A-1, A-4, A-29; SC-D1): the pace is the least-squares slope of the trend over the 21 days
 * ending today, fitted only up to the last real weigh-in (a trend point that is neither interpolated nor an outlier),
 * and only from ≥ 6 real weigh-ins spread over ≥ 14 days.
 */
class WeightPaceTest {
    private val today = LocalDate.of(2026, 12, 9)

    private fun trend(vararg weighIns: Pair<Long, Double>, confirmed: Set<LocalDate> = emptySet()) =
        WeightTrend.compute(weighIns.map { (back, kg) -> WeightPoint(today.minusDays(back), kg) }, confirmed)

    /** Daily weigh-ins for [days] days ending [endBack] days ago, falling [perWeek] kg a week from [start]. */
    private fun linear(days: Int, perWeek: Double, start: Double = 90.0, endBack: Long = 0): List<TrendPoint> =
        WeightTrend.compute(
            (0 until days).map { i ->
                WeightPoint(today.minusDays(endBack + days - 1 - i), start + perWeek * i / 7.0)
            },
        )

    @Test
    fun `F87_G1 the window is AdaptiveTdee's 21 days`() {
        assertThat(WeightPace.WINDOW_DAYS).isEqualTo(AdaptiveTdee.WINDOW_DAYS)
    }

    @Test
    fun `F87_G1 daily weigh-ins falling 0_5 kg a week give a pace near minus 0_5 and its percent`() {
        val pace = WeightPace.of(linear(60, -0.5), today) as Pace.Known
        assertThat(pace.kgPerWeek).isWithin(0.03).of(-0.5)
        assertThat(pace.percentPerWeek).isWithin(1e-9).of(pace.kgPerWeek / pace.trendNow * 100)
        assertThat(pace.lastWeighIn).isEqualTo(today)
        assertThat(pace.trendNow).isEqualTo(WeightTrend.at(linear(60, -0.5), today))
    }

    @Test
    fun `F87_B1 five weigh-ins in 21 days - not enough, one more weigh-in needed`() {
        val t = trend(20L to 90.0, 16L to 89.8, 12L to 89.7, 6L to 89.5, 0L to 89.3)
        assertThat(WeightPace.of(t, today)).isEqualTo(Pace.NotEnough(weighInsNeeded = 1, daysNeeded = 0))
    }

    @Test
    fun `F87_B1 six weigh-ins only 10 days apart - not enough, 4 more days needed`() {
        val t = trend(10L to 90.0, 8L to 89.9, 6L to 89.8, 4L to 89.7, 2L to 89.6, 0L to 89.5)
        assertThat(WeightPace.of(t, today)).isEqualTo(Pace.NotEnough(weighInsNeeded = 0, daysNeeded = 4))
    }

    @Test
    fun `F87_B1 no weigh-ins at all - 6 weigh-ins and 14 days needed`() {
        assertThat(WeightPace.of(emptyList(), today)).isEqualTo(Pace.NotEnough(6, 14))
    }

    @Test
    fun `six weigh-ins exactly 14 days apart are enough - weigh-ins before the window don't count`() {
        val t = trend(
            40L to 92.0,
            30L to 91.0,
            14L to 90.0,
            11L to 89.9,
            8L to 89.8,
            5L to 89.7,
            2L to 89.6,
            0L to 89.5,
        )
        assertThat(WeightPace.of(t, today)).isInstanceOf(Pace.Known::class.java)
        val thin = trend(40L to 92.0, 30L to 91.0, 20L to 90.0, 13L to 89.9, 8L to 89.8, 0L to 89.5)
        assertThat(WeightPace.of(thin, today)).isEqualTo(Pace.NotEnough(weighInsNeeded = 2, daysNeeded = 0))
    }

    @Test
    fun `A-1 the fit stops at the last real weigh-in - trendNow and lastWeighIn are that day`() {
        val t = linear(40, -0.7, endBack = 3) // last weigh-in 3 days ago
        val pace = WeightPace.of(t, today) as Pace.Known
        assertThat(pace.lastWeighIn).isEqualTo(today.minusDays(3))
        assertThat(pace.trendNow).isEqualTo(t.last().trendKg)
        // A flat tail carried to today (1.9.5 #7 style) is never fitted: the same pace with or without it.
        val carried = t + (2 downTo 0).map { back ->
            t.last().copy(day = today.minusDays(back.toLong()), interpolated = true)
        }
        assertThat((WeightPace.of(carried, today) as Pace.Known).kgPerWeek).isEqualTo(pace.kgPerWeek)
    }

    @Test
    fun `FR-D24 trendStart is the trend on the window's first day - the sheet's from`() {
        val t = linear(40, -0.7, endBack = 3)
        val pace = WeightPace.of(t, today) as Pace.Known
        val first = today.minusDays(WeightPace.WINDOW_DAYS - 1L)
        assertThat(pace.trendStart).isEqualTo(t.single { it.day == first }.trendKg)
        assertThat(pace.trendStart).isGreaterThan(pace.trendNow)
    }

    @Test
    fun `F87_E4 an unconfirmed outlier and interpolated days don't count - a confirmed far weigh-in does`() {
        val base = arrayOf(20L to 90.0, 16L to 89.8, 12L to 89.7, 8L to 89.5, 4L to 89.4)
        val far = 0L to 85.0 // more than 2 kg off the trend: an outlier until confirmed
        assertThat(WeightPace.of(trend(*base, far), today)).isInstanceOf(Pace.NotEnough::class.java)
        val confirmed = trend(*base, far, confirmed = setOf(today))
        assertThat(WeightPace.of(confirmed, today)).isInstanceOf(Pace.Known::class.java)
    }

    @Test
    fun `a gaining trend has a positive pace - a flat one about 0`() {
        assertThat((WeightPace.of(linear(60, 0.4), today) as Pace.Known).kgPerWeek).isGreaterThan(0.3)
        assertThat((WeightPace.of(linear(60, 0.0), today) as Pace.Known).kgPerWeek).isWithin(1e-9).of(0.0)
    }

    @Test
    fun `gaps between weigh-ins - the interpolated days are fitted as the trend gives them`() {
        val t = trend(*(20L downTo 0L step 3).map { it to 90.0 - (20 - it) * 0.07 }.toTypedArray())
        val pace = WeightPace.of(t, today) as Pace.Known
        assertThat(pace.kgPerWeek).isLessThan(0.0)
    }

    @Test
    fun `F87_M1 tooFast - both windows faster than 1 percent a week`() {
        // −1.2 kg a week ≈ 1.5 % of ~80 kg; faster daily data would sit > 2 kg from the lagging trend (all outliers).
        assertThat(WeightPace.tooFast(linear(80, -1.2), today)).isTrue()
        assertThat(WeightPace.tooFast(linear(80, -0.5), today)).isFalse()
    }

    @Test
    fun `F87_M1 A-4 tooFast is false when only one window is above 1 percent or one is NotEnough`() {
        // A trend flat for weeks, then falling 1 kg a day in the last 6 days: the window ending today is far above
        // 1 % a week (≈ 1.6 kg of 100), the window ending a week ago is flat.
        val flatThenFast = (40L downTo 0L).map { back ->
            val kg = 100.0 - maxOf(0L, 6L - back)
            TrendPoint(today.minusDays(back), kg, kg, interpolated = false, outlier = false)
        }
        assertThat((WeightPace.of(flatThenFast, today) as Pace.Known).percentPerWeek).isLessThan(-1.0)
        assertThat(WeightPace.tooFast(flatThenFast, today)).isFalse()
        // Only 18 days of weigh-ins: the window ending 7 days ago is NotEnough.
        val short = (17L downTo 0L).map { back ->
            val kg = 90.0 - 1.5 * (17 - back) / 7.0 // 1.5 kg a week, about 1.7 %
            TrendPoint(today.minusDays(back), kg, kg, interpolated = false, outlier = false)
        }
        assertThat((WeightPace.of(short, today) as Pace.Known).percentPerWeek).isLessThan(-1.0)
        assertThat(WeightPace.tooFast(short, today)).isFalse()
    }

    @Test
    fun `the window can end on another day - weigh-ins after it don't count`() {
        val t = linear(60, -0.5)
        val weekAgo = WeightPace.of(t, today.minusDays(7)) as Pace.Known
        assertThat(weekAgo.lastWeighIn).isEqualTo(today.minusDays(7))
    }
}
