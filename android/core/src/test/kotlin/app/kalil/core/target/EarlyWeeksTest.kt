package app.kalil.core.target

import app.kalil.core.trend.WeightPoint
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * 013 T646 FR-C01 (A-1, A-8, A-34, SC-C1, SC-C2): the first two weeks don't teach the weekly learning. Day 0 =
 * `planStart`; a new plan's first update comes on day 28; existing plans (null, old, or started before 1.9.3) are
 * untouched. Dates after [AdaptiveTdee.EARLY_WEEKS_FROM] are new 1.9.3 plans.
 */
class EarlyWeeksTest {
    private val start = LocalDate.of(2027, 1, 3) // a Sunday, after the 1.9.3 rule date

    private fun day(i: Int) = start.plusDays(i.toLong())

    /** A real start: fast early (water) loss for two weeks, then 0.5 kg a week; every day logged and complete. */
    private fun kg(i: Int) = if (i < 14) 96.0 - 0.15 * i else 96.0 - 0.15 * 14 - 0.07 * (i - 14)

    private fun intake(days: IntRange) = days.map { DayIntake(day(it), 1900, 3, markedComplete = false) }

    private fun weights(days: IntRange) = days.map { WeightPoint(day(it), kg(it)) }

    private fun input(
        today: LocalDate,
        planStart: LocalDate?,
        intake: List<DayIntake> = intake(0..80),
        weights: List<WeightPoint> = weights(0..80),
    ) = AdaptiveInput(
        today = today,
        intake = intake.filter { it.day < today },
        weights = weights.filter { it.day < today },
        previousEstimateKcal = 2600,
        previousTargetKcal = 2050,
        mode = Mode.LOSS,
        goalWeightKg = 80.0,
        paceKgPerWeek = 0.5,
        calorieFloorKcal = 1500,
        planStart = planStart,
    )

    @Test
    fun `F74_G2 SC-C2 A-34 a new plan - day 27 is EARLY_WEEKS, day 28 is the first update`() {
        val d27 = AdaptiveTdee.weekly(input(day(27), start))
        assertThat(d27).isInstanceOf(AdaptiveResult.NotEnoughData::class.java)
        assertThat((d27 as AdaptiveResult.NotEnoughData).reason).isEqualTo(NotEnoughReason.EARLY_WEEKS)
        assertThat(d27.historyDays).isEqualTo(13) // days 14…26: the first two weeks are not counted
        val d28 = AdaptiveTdee.weekly(input(day(28), start))
        assertThat(d28).isInstanceOf(AdaptiveResult.Updated::class.java)
    }

    @Test
    fun `SC-C2 every day before day 28 is EARLY_WEEKS - never an update`() {
        for (i in 0..27) {
            val r = AdaptiveTdee.weekly(input(day(i), start))
            assertThat(r).isInstanceOf(AdaptiveResult.NotEnoughData::class.java)
            assertThat((r as AdaptiveResult.NotEnoughData).reason).isEqualTo(NotEnoughReason.EARLY_WEEKS)
        }
    }

    @Test
    fun `FR-C01 the day-28 update learns only from day 14 on - the water weeks are ignored`() {
        val withEarly = AdaptiveTdee.weekly(input(day(28), start)) as AdaptiveResult.Updated
        val withoutEarly = AdaptiveTdee.weekly(
            input(day(28), null, intake = intake(14..80), weights = weights(14..80)),
        ) as AdaptiveResult.Updated
        assertThat(withEarly).isEqualTo(withoutEarly)
        // Without the rule the water weeks would make expenditure look higher (the reason for FR-C01).
        val learnedFromWater = AdaptiveTdee.weekly(input(day(28), null)) as AdaptiveResult.Updated
        assertThat(learnedFromWater.observedKcal).isGreaterThan(withEarly.observedKcal)
    }

    @Test
    fun `D-91 the first update is never above maintenance (SafeTarget) and never below the floor`() {
        for (i in 28..60) {
            val r = AdaptiveTdee.weekly(input(day(i), start)) as AdaptiveResult.Updated
            assertThat(r.targetKcal).isAtMost(r.estimateKcal)
            assertThat(r.targetKcal).isAtLeast(1500)
        }
    }

    @Test
    fun `A-8 EARLY_WEEKS wins over no weigh-ins, and day 28 on a missing week is DATA again`() {
        val noWeights = AdaptiveTdee.weekly(input(day(10), start, weights = emptyList()))
            as AdaptiveResult.NotEnoughData
        assertThat(noWeights.reason).isEqualTo(NotEnoughReason.EARLY_WEEKS)
        assertThat(noWeights.weighIns).isLessThan(2)
        val later = AdaptiveTdee.weekly(input(day(40), start, intake = intake(0..20))) as AdaptiveResult.NotEnoughData
        assertThat(later.reason).isEqualTo(NotEnoughReason.DATA)
        val nullPlan = AdaptiveTdee.weekly(input(day(10), null, weights = emptyList())) as AdaptiveResult.NotEnoughData
        assertThat(nullPlan.reason).isEqualTo(NotEnoughReason.DATA)
    }

    @Test
    fun `F74_G1 SC-C1 planStart null and an old planStart give the same result on every day`() {
        for (i in 14..80) {
            val none = AdaptiveTdee.weekly(input(day(i), null))
            assertThat(AdaptiveTdee.weekly(input(day(i), day(-400)))).isEqualTo(none)
            assertThat(AdaptiveTdee.weekly(input(day(i), day(-35)))).isEqualTo(none)
        }
    }

    @Test
    fun `FR-C01 once the first two weeks are out of the 21-day window nothing changes (day 35 on)`() {
        for (i in 35..80) {
            assertThat(AdaptiveTdee.weekly(input(day(i), start))).isEqualTo(AdaptiveTdee.weekly(input(day(i), null)))
        }
    }

    @Test
    fun `A-1 planStart is the earliest of profile day, first weigh-in and first target week`() {
        assertThat(AdaptiveTdee.planStart(day(20), day(5), day(9))).isEqualTo(day(5))
        assertThat(AdaptiveTdee.planStart(day(2), day(5), null)).isEqualTo(day(2))
        assertThat(AdaptiveTdee.planStart(day(20), null, day(9))).isEqualTo(day(9))
        assertThat(AdaptiveTdee.planStart(day(20), null, null)).isEqualTo(day(20))
    }

    @Test
    fun `F74_E4 A-1 Merge restore - a fresh profile day with 60 days of weights learns as if planStart were null`() {
        // Reinstall on day 60: onboarding writes createdAt = today, the Merge restore brings the old weights back.
        val plan = AdaptiveTdee.planStart(day(60), day(0), null)
        assertThat(plan).isEqualTo(day(0))
        assertThat(AdaptiveTdee.weekly(input(day(60), plan))).isEqualTo(AdaptiveTdee.weekly(input(day(60), null)))
    }

    @Test
    fun `F74_M1 SC-C1 a plan that started before 1_9_3 is an existing plan - no early weeks for it`() {
        val before = AdaptiveTdee.EARLY_WEEKS_FROM.minusDays(1)
        assertThat(AdaptiveTdee.planStart(before, null, null)).isNull()
        assertThat(AdaptiveTdee.planStart(day(30), before, null)).isNull() // Merge restore of an old plan
        assertThat(AdaptiveTdee.planStart(day(30), null, before)).isNull()
        assertThat(AdaptiveTdee.planStart(AdaptiveTdee.EARLY_WEEKS_FROM, null, null))
            .isEqualTo(AdaptiveTdee.EARLY_WEEKS_FROM)
    }

    @Test
    fun `F74_U1 FR-C02 new profiles start at SEDENTARY - the one default`() {
        assertThat(TargetCalculator.DEFAULT_ACTIVITY).isEqualTo(ActivityLevel.SEDENTARY)
    }
}
