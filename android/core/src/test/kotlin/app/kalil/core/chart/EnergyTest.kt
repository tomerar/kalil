package app.kalil.core.chart

import app.kalil.core.day.DayStateKind
import app.kalil.core.history.DayTotals
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * 015 T712 (FR-D31, FR-D32, A-5, A-27): the estimated burn in effect on each day — only from learned weeks — and the
 * „מאזן משוער“ over the days that have both a counted intake and an estimate.
 */
class EnergyTest {
    private val today = LocalDate.of(2026, 12, 9)

    private fun day(back: Long, kcal: Int, state: DayStateKind? = null) = today.minusDays(back).let { d ->
        d to DayInput.calories(DayTotals(d, kcal, 3, 3, false, state = state), 1900.0)
    }

    /** 30 days: 1,800 kcal a day, a fast 10 days ago, nothing logged 5 days ago. */
    private val input = (1L..29L).filter { it != 5L }.associate { back ->
        if (back == 10L) day(back, 0, DayStateKind.FASTED) else day(back, 1800)
    } + listOf(day(0, 900)).toMap()

    private val learned = listOf(
        today.minusDays(20) to 2400, // week of 19.11
        today.minusDays(6) to 2300, // week of 3.12
    )

    @Test
    fun `F88 G2 each day takes the latest learned week starting on or before it - none before the first`() {
        val points = ChartSeries.series(input, today, ChartRange.MONTH)
        val e = ChartSeries.energy(points, learned)
        assertThat(e).hasSize(points.size)
        points.zip(e).forEach { (p, burn) ->
            val expected = when {
                p.start < today.minusDays(20) -> null
                p.start < today.minusDays(6) -> 2400.0
                else -> 2300.0
            }
            assertThat(burn).isEqualTo(expected)
        }
    }

    @Test
    fun `F88 E2 a bucket takes the average of its days that have an estimate`() {
        val points = ChartSeries.series(input, today, ChartRange.QUARTER)
        val e = ChartSeries.energy(points, learned)
        val last = points.last() // today and the 6 days before: all 2,300
        assertThat(e.last()).isEqualTo(2300.0)
        val idx = points.indexOfFirst { today.minusDays(20) in it.start..it.end }
        val bucket = points[idx]
        val days = generateSequence(bucket.start) { it.plusDays(1) }.takeWhile { it <= bucket.end }.toList()
        val burns = days.map {
            if (it < today.minusDays(20)) {
                null
            } else if (it < today.minusDays(6)) {
                2400.0
            } else {
                2300.0
            }
        }
        assertThat(e[idx]).isWithin(0.001).of(burns.filterNotNull().average())
        assertThat(e.first()).isNull() // weeks before the first learned week
        assertThat(last.end).isEqualTo(today)
    }

    @Test
    fun `F88 E2 QUARTER and YEAR buckets - each the average of its days with an estimate, none without`() {
        val long = (1L..400L).associate { day(it, 1800) }
        val weeks = listOf(today.minusDays(200) to 2500, today.minusDays(100) to 2400, today.minusDays(6) to 2300)

        fun burn(d: LocalDate): Double? = weeks.lastOrNull { it.first <= d }?.second?.toDouble()
        for (range in listOf(ChartRange.QUARTER, ChartRange.YEAR)) {
            val points = ChartSeries.series(long, today, range)
            val e = ChartSeries.energy(points, weeks)
            assertThat(e).hasSize(points.size)
            points.zip(e).forEach { (p, got) ->
                val burns = generateSequence(p.start) { it.plusDays(1) }.takeWhile { it <= p.end }
                    .mapNotNull(::burn).toList()
                if (burns.isEmpty()) assertThat(got).isNull() else assertThat(got).isWithin(0.001).of(burns.average())
            }
            assertThat(e.count { it != null }).isGreaterThan(1) // the line steps across buckets
        }
        // YEAR: the bucket holding the first learned week has days before it; they are left out, never counted as 0.
        val year = ChartSeries.series(long, today, ChartRange.YEAR)
        val first = year.indexOfFirst { today.minusDays(200) in it.start..it.end }
        assertThat(year[first].start).isLessThan(today.minusDays(200))
        assertThat(ChartSeries.energy(year, weeks)[first]).isEqualTo(2500.0)
    }

    @Test
    fun `F88 B1 no learned week - no line, no balance`() {
        val points = ChartSeries.series(input, today, ChartRange.MONTH)
        assertThat(ChartSeries.energy(points, emptyList()).all { it == null }).isTrue()
        assertThat(ChartSeries.balance(points, emptyList())).isNull()
    }

    @Test
    fun `F88 G2 M1 A-5 the balance - intake minus burn over days with both, rounded to 10`() {
        val points = ChartSeries.series(input, today, ChartRange.MONTH)
        val b = ChartSeries.balance(points, learned)!!
        // Days 1…20 back except 5 (not logged); day 10 is a fast (0 kcal, counted); today is not counted.
        val counted = (1L..20L).filter { it != 5L }
        val intake = counted.map { if (it == 10L) 0.0 else 1800.0 }.average()
        val burn = counted.map { if (it <= 6L) 2300.0 else 2400.0 }.average()
        assertThat(b.intake).isWithin(0.001).of(intake)
        assertThat(b.burn).isWithin(0.001).of(burn)
        assertThat(b.delta).isEqualTo(Math.round((intake - burn) / 10.0).toInt() * 10)
        assertThat(b.delta % 10).isEqualTo(0)
        assertThat(b.delta).isLessThan(0)
    }

    @Test
    fun `F88 M1 A-5 eating above the estimate gives a positive balance`() {
        val over = (1L..7L).associate { day(it, 2500) }
        val b = ChartSeries.balance(ChartSeries.series(over, today, ChartRange.WEEK), learned)!!
        assertThat(b.delta).isEqualTo(200)
    }
}
