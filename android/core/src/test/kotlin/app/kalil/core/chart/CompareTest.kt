package app.kalil.core.chart

import app.kalil.core.day.DayStateKind
import app.kalil.core.history.DayTotals
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * 015 T713 (FR-D30; qa F88 G1, B2, E1): the window just before the visible one, of the same length (YEAR: the 12
 * calendar months before), and the delta of the averages under the same counted-day rule — NotEnough unless both
 * periods have at least max(3, 40 % of their days) counted.
 */
class CompareTest {
    private val today = LocalDate.of(2027, 1, 14)

    private fun kcal(day: LocalDate, v: Int, state: DayStateKind? = null) =
        day to DayInput.calories(DayTotals(day, v, 3, 3, false, state = state), 1900.0)

    @Test
    fun `F88 G1 previous - each range is the same length just before, YEAR the 12 months before across January`() {
        val week = ChartSeries.previous(ChartRange.WEEK, today)
        assertThat(week.first()).isEqualTo(LocalDate.of(2027, 1, 1))
        assertThat(week.last()).isEqualTo(LocalDate.of(2027, 1, 7))
        val month = ChartSeries.previous(ChartRange.MONTH, today)
        assertThat(month).hasSize(30)
        assertThat(month.last()).isEqualTo(ChartSeries.days(ChartRange.MONTH, today).first().minusDays(1))
        val quarter = ChartSeries.previous(ChartRange.QUARTER, today)
        assertThat(quarter).hasSize(91)
        assertThat(quarter.last()).isEqualTo(ChartSeries.days(ChartRange.QUARTER, today).first().minusDays(1))
        val year = ChartSeries.previous(ChartRange.YEAR, today)
        assertThat(year.first()).isEqualTo(LocalDate.of(2025, 2, 1))
        assertThat(year.last()).isEqualTo(LocalDate.of(2026, 1, 31))
    }

    @Test
    fun `F88 G1 compare - the delta of the two averages, fasts count as 0, today and partial days never`() {
        val now = ChartSeries.days(ChartRange.WEEK, today)
        val before = ChartSeries.previous(ChartRange.WEEK, today)
        val days = (now.map { kcal(it, 1800) } + before.map { kcal(it, 2000) }).toMap() +
            mapOf(
                kcal(today, 100), // today never counts
                kcal(now[0], 0, DayStateKind.FASTED), // a fast is a counted 0
                kcal(before[0], 500, DayStateKind.PARTIAL), // partial never counts
            )
        val c = ChartSeries.compare(days, today, ChartRange.WEEK)
        val nowAvg = (1800.0 * 5 + 0) / 6
        assertThat(c).isEqualTo(Comparison.Known(delta = nowAvg - 2000.0, before = 2000.0))
    }

    @Test
    fun `F88 B2 NotEnough below 40 percent of the days - 12 of 30 is enough, 11 is not`() {
        val now = ChartSeries.days(ChartRange.MONTH, today).filter { it != today }.associate { kcal(it, 1800) }
        val before = ChartSeries.previous(ChartRange.MONTH, today)
        val twelve = now + before.take(12).associate { kcal(it, 2000) }
        val eleven = now + before.take(11).associate { kcal(it, 2000) }
        assertThat(ChartSeries.compare(twelve, today, ChartRange.MONTH)).isInstanceOf(Comparison.Known::class.java)
        assertThat(ChartSeries.compare(eleven, today, ChartRange.MONTH)).isEqualTo(Comparison.NotEnough)
    }

    @Test
    fun `NotEnough under 3 counted days even on a week, and when the visible period is thin`() {
        val nowDays = ChartSeries.days(ChartRange.WEEK, today)
        val before = ChartSeries.previous(ChartRange.WEEK, today)
        val thinBefore = nowDays.associate { kcal(it, 1800) } + before.take(2).associate { kcal(it, 2000) }
        assertThat(ChartSeries.compare(thinBefore, today, ChartRange.WEEK)).isEqualTo(Comparison.NotEnough)
        val thinNow = nowDays.take(2).associate { kcal(it, 1800) } + before.associate { kcal(it, 2000) }
        assertThat(ChartSeries.compare(thinNow, today, ChartRange.WEEK)).isEqualTo(Comparison.NotEnough)
    }

    @Test
    fun `F88 E1 YEAR compares with the year before from 800 days of history`() {
        val start = LocalDate.of(2026, 2, 1) // the year range starts here
        val days = (0L until 800L).map { today.minusDays(it) }.associate { kcal(it, if (it >= start) 1800 else 2100) }
        val c = ChartSeries.compare(days, today, ChartRange.YEAR) as Comparison.Known
        assertThat(c.before).isEqualTo(2100.0)
    }

    @Test
    fun `plan 3-3 801 day inputs and the year compare stay under 50 ms`() {
        fun run() = (0L..800L).map { today.minusDays(it) }.associate { kcal(it, 1800) }
            .let { ChartSeries.compare(it, today, ChartRange.YEAR) }
        repeat(WARM_UP) { run() } // the JIT, as on a phone that has opened the view before
        val ms = (1..RUNS).minOf { kotlin.system.measureNanoTime { run() } } / 1_000_000.0
        println("T713 801 inputs + YEAR compare: $ms ms")
        assertThat(ms).isLessThan(50.0)
    }

    private companion object {
        const val WARM_UP = 5
        const val RUNS = 5
    }
}
