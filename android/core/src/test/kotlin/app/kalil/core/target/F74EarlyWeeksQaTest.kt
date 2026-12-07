package app.kalil.core.target

import app.kalil.core.trend.WeightPoint
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * 013 T650 F74 (FR-C01, A-8, A-34): the early-weeks cases [EarlyWeeksTest] does not name — weigh-ins only in the first
 * two weeks (B1) and the day 13 / 14 / 15 boundary (E1). Day 0 = `planStart`.
 */
class F74EarlyWeeksQaTest {
    private val start = LocalDate.of(2027, 1, 3) // a Sunday, a plan started with 1.9.3

    private fun day(i: Int) = start.plusDays(i.toLong())

    private fun kg(i: Int) = if (i < 14) 96.0 - 0.15 * i else 96.0 - 0.15 * 14 - 0.07 * (i - 14)

    private fun intake(days: IntRange, extra: Map<Int, Int> = emptyMap()) =
        days.map { DayIntake(day(it), 1900 + (extra[it] ?: 0), 3, markedComplete = false) }

    private fun input(today: LocalDate, intake: List<DayIntake>, weights: List<WeightPoint>) = AdaptiveInput(
        today = today,
        intake = intake.filter { it.day < today },
        weights = weights.filter { it.day < today },
        previousEstimateKcal = 2600,
        previousTargetKcal = 2050,
        mode = Mode.LOSS,
        goalWeightKg = 80.0,
        paceKgPerWeek = 0.5,
        calorieFloorKcal = 1500,
        planStart = start,
    )

    @Test
    fun `F74_B1 weigh-ins only in the first two weeks - day 28 still waits, for the honest reason, not EARLY_WEEKS`() {
        val weights = (0..13).map { WeightPoint(day(it), kg(it)) }
        val d27 = AdaptiveTdee.weekly(input(day(27), intake(0..40), weights)) as AdaptiveResult.NotEnoughData
        assertThat(d27.reason).isEqualTo(NotEnoughReason.EARLY_WEEKS)
        for (i in 28..40) {
            val r = AdaptiveTdee.weekly(input(day(i), intake(0..40), weights))
            assertWithMessage("day $i").that(r).isInstanceOf(AdaptiveResult.NotEnoughData::class.java)
            r as AdaptiveResult.NotEnoughData
            // The water-weeks weigh-ins are not learned from: the window has none, and the line says so (A-8: DATA,
            // shown as „no weigh-ins“ from weighIns < 2) — never "early weeks" after day 28.
            assertWithMessage("day $i").that(r.reason).isEqualTo(NotEnoughReason.DATA)
            assertWithMessage("day $i").that(r.weighIns).isLessThan(2)
        }
    }

    @Test
    fun `F74_E1 days 13, 14 and 15 after the plan start are dropped, kept and kept`() {
        val weights = (0..40).map { WeightPoint(day(it), kg(it)) }

        fun observed(extraOn: Int?): Int {
            val extra = extraOn?.let { mapOf(it to 600) }.orEmpty()
            val r = AdaptiveTdee.weekly(input(day(28), intake(0..40, extra), weights))
            return (r as AdaptiveResult.Updated).observedKcal
        }
        val base = observed(null)
        assertWithMessage("day 13 is dropped").that(observed(13)).isEqualTo(base)
        assertWithMessage("day 14 is kept").that(observed(14)).isGreaterThan(base)
        assertWithMessage("day 15 is kept").that(observed(15)).isGreaterThan(base)
        // Day 12 too is dropped; day 27 (the last day before the run) is kept.
        assertThat(observed(12)).isEqualTo(base)
        assertThat(observed(27)).isGreaterThan(base)
    }
}
