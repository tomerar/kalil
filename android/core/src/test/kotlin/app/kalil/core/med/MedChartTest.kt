package app.kalil.core.med

import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartSeries
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** 016 T732 (FR-MA70…MA80, A-13): the chart card's rules — the tab it opens on, its ranges, axis and table. */
class MedChartTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val today = LocalDate.of(2026, 12, 10)
    private val tirz = DoseLevel.PARAMS.getValue(Ingredient.TIRZEPATIDE)

    private fun at(d: LocalDate, h: Int) = ZonedDateTime.of(d.atTime(h, 0), zone).toInstant().toEpochMilli()

    @Test
    fun `FR-MA70 no curve - the card has only the weight view`() {
        assertThat(MedChart.initialTab(level = false, marksWithMg = 5, hero = HeroKind.BETWEEN))
            .isEqualTo(MedChartTab.WEIGHT)
    }

    @Test
    fun `FR-MA73 never the level tab when a dose is LATE or DUE`() {
        assertThat(MedChart.initialTab(level = true, marksWithMg = 6, hero = HeroKind.DUE))
            .isEqualTo(MedChartTab.WEIGHT)
        assertThat(MedChart.initialTab(level = true, marksWithMg = 6, hero = HeroKind.LATE))
            .isEqualTo(MedChartTab.WEIGHT)
    }

    @Test
    fun `G - fewer than 2 marks with mg opens on weight, otherwise on the level`() {
        assertThat(MedChart.initialTab(level = true, marksWithMg = 1, hero = HeroKind.BETWEEN))
            .isEqualTo(MedChartTab.WEIGHT)
        assertThat(MedChart.initialTab(level = true, marksWithMg = 2, hero = HeroKind.BETWEEN))
            .isEqualTo(MedChartTab.LEVEL)
        assertThat(MedChart.initialTab(level = true, marksWithMg = 2, hero = null))
            .isEqualTo(MedChartTab.LEVEL)
    }

    @Test
    fun `FR-MA77 the weight range - from the start day or 28 days, whichever is longer`() {
        assertThat(MedChart.weightFrom(today.minusDays(60), today)).isEqualTo(today.minusDays(60))
        assertThat(MedChart.weightFrom(today.minusDays(5), today)).isEqualTo(today.minusDays(27))
        assertThat(MedChart.weightFrom(null, today)).isEqualTo(today.minusDays(27))
    }

    @Test
    fun `FR-MA72 the axis - 0 to the next whole mg above the peak, 3 even ticks`() {
        assertThat(MedChart.levelTicks(2.7)).containsExactly(0.0, 2.0, 4.0).inOrder()
        assertThat(MedChart.levelTicks(4.0)).containsExactly(0.0, 3.0, 6.0).inOrder()
        assertThat(MedChart.levelTicks(0.4)).containsExactly(0.0, 1.0, 2.0).inOrder()
        assertThat(MedChart.levelTicks(11.2)).containsExactly(0.0, 6.0, 12.0).inOrder()
    }

    @Test
    fun `FR-MA72 TalkBack table - one value a day at 12 00, oldest first, today last`() {
        val doses = listOf(at(today.minusDays(7), 10) to 2.5, at(today, 10) to 2.5)
        val rows = MedChart.dailyNoon(today.minusDays(27), today, doses, tirz, zone)
        assertThat(rows).hasSize(28)
        assertThat(rows.first().first).isEqualTo(today.minusDays(27))
        assertThat(rows.last().first).isEqualTo(today)
        assertThat(rows.last().second).isWithin(1e-9).of(DoseLevel.at(at(today, 12), doses, tirz))
        assertThat(rows.first().second).isEqualTo(0.0)
    }

    @Test
    fun `A-13 eight weekly doses - the level adds up above one dose (steady state)`() {
        val doses = (0 until 8).map { at(today.minusDays(7L * (7 - it)), 10) to 2.5 }
        val now = at(today, 22)
        val peak = DoseLevel.series(now - 28 * 24 * 3_600_000L, now, doses, tirz).maxOf { it.second }
        assertThat(peak).isGreaterThan(2.5)
    }

    @Test
    fun `hint - a weekly injection without an ingredient or an mg, until dismissed`() {
        fun hint(ing: Ingredient?, mg: Double?, hidden: Boolean = false, form: MedForm = MedForm.INJECTION) =
            MedChart.levelHint(form, MedSchedule.WEEKLY, ing, mg, hidden)
        assertThat(hint(null, 2.5)).isTrue()
        assertThat(hint(Ingredient.TIRZEPATIDE, null)).isTrue()
        assertThat(hint(Ingredient.TIRZEPATIDE, 2.5)).isFalse()
        assertThat(hint(null, null, hidden = true)).isFalse()
        assertThat(hint(null, null, form = MedForm.PILL)).isFalse()
        assertThat(MedChart.levelHint(MedForm.INJECTION, MedSchedule.DAILY, null, null, false)).isFalse()
    }

    @Test
    fun `FR-MA77 weight span - the days from the start to today, as the 30-day range plots them`() {
        val trend = (0..40L).associate { today.minusDays(it) to 90.0 - it * 0.1 }
        val weighIns = mapOf(today.minusDays(3) to 89.5)
        val span = ChartSeries.weightSpan(weighIns, trend, today.minusDays(29), today)
        assertThat(span).isEqualTo(ChartSeries.weight(weighIns, trend, today, ChartRange.MONTH))
        val longer = ChartSeries.weightSpan(weighIns, trend, today.minusDays(40), today)
        assertThat(longer).hasSize(41)
        assertThat(longer.first().start).isEqualTo(today.minusDays(40))
        assertThat(longer.last().start).isEqualTo(today)
    }

    @Test
    fun `FR-MA74 the How sheet's numbers - whole hours to the peak and whole percent`() {
        assertThat(tirz.peakHours).isEqualTo(30)
        assertThat(tirz.bioavailabilityPercent).isEqualTo(80)
        val sema = DoseLevel.PARAMS.getValue(Ingredient.SEMAGLUTIDE)
        assertThat(sema.peakHours).isEqualTo(54)
        assertThat(sema.bioavailabilityPercent).isEqualTo(89)
    }
}
