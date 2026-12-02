package app.kalil.core.target

import app.kalil.core.trend.WeightPoint
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.math.roundToInt

/** T069: weekly adaptive expenditure (plan.md §2, FR-043…FR-045) with 21-day fixtures. */
class AdaptiveTdeeTest {
    private val today = LocalDate.of(2026, 11, 22) // Sunday; window = Nov 1…21

    private fun day(i: Int) = today.minusDays(21L - i) // i = 0..20

    private fun intake(kcal: Int = 2000, meals: Int = 2, days: IntRange = 0..20, marked: Boolean = false) =
        days.map { DayIntake(day(it), kcal, meals, marked) }

    private fun weights(
        kg: (Int) -> Double = {
            92.0
        },
        days: IntRange = 0..20,
    ) = days.map { WeightPoint(day(it), kg(it)) }

    private fun input(
        intake: List<DayIntake> = intake(),
        weights: List<WeightPoint> = weights(),
        previousEstimate: Int = 2400,
        previousTarget: Int = 1850,
        mode: Mode = Mode.LOSS,
        goal: Double = 80.0,
        pace: Double = 0.5,
        floor: Int = 1500,
    ) = AdaptiveInput(today, intake, weights, previousEstimate, previousTarget, mode, goal, pace, floor)

    @Test
    fun `F08_G1 steady weight - observed equals intake, smoothed 0_7 0_3, deficit re-applied`() {
        val r = AdaptiveTdee.weekly(input()) as AdaptiveResult.Updated
        assertThat(r.observedKcal).isEqualTo(2000)
        assertThat(r.estimateKcal).isEqualTo(2280) // 0.7·2400 + 0.3·2000
        assertThat(r.targetKcal).isEqualTo(1730) // 2280 − 550 (0.5 kg/week)
        assertThat(r.reason).isEqualTo(TargetReason.UPDATED)
    }

    @Test
    fun `falling trend - expenditure is higher than intake`() {
        val r = AdaptiveTdee.weekly(input(weights = weights({ 92.0 - it * 0.1 }))) as AdaptiveResult.Updated
        assertThat(r.observedKcal).isGreaterThan(2000)
    }

    @Test
    fun `F08_E1 change limited to 150 kcal per week, floor re-applied`() {
        val clamped = AdaptiveTdee.weekly(input(previousTarget = 2000)) as AdaptiveResult.Updated
        assertThat(clamped.targetKcal).isEqualTo(1850)
        assertThat(clamped.reason).isEqualTo(TargetReason.CLAMPED)
        val floored = AdaptiveTdee.weekly(input(floor = 1800)) as AdaptiveResult.Updated
        assertThat(floored.targetKcal).isEqualTo(1800)
        assertThat(floored.reason).isEqualTo(TargetReason.FLOOR)
    }

    @Test
    fun `complete-day rule - marked, or at least 2 meals and 60 percent of target`() {
        val target = 1850
        assertThat(AdaptiveTdee.isComplete(DayIntake(day(0), 2000, 1, false), target)).isFalse()
        assertThat(AdaptiveTdee.isComplete(DayIntake(day(0), 1000, 2, false), target)).isFalse() // < 1110
        assertThat(AdaptiveTdee.isComplete(DayIntake(day(0), 1110, 2, false), target)).isTrue()
        assertThat(AdaptiveTdee.isComplete(DayIntake(day(0), 300, 1, true), target)).isTrue()
    }

    @Test
    fun `F08_B1 fewer than 10 complete days in the last 14 - no change, with the count`() {
        // Last 14 days = 7..20: complete 7..15 (9 days), single-meal 16..20.
        val sparse = intake(days = 0..15) + intake(meals = 1, days = 16..20)
        val r = AdaptiveTdee.weekly(input(intake = sparse))
        assertThat(r).isEqualTo(
            AdaptiveResult.NotEnoughData(completeDays = 9, required = 10, historyDays = 21, weighIns = 21),
        )
    }

    @Test
    fun `less than 14 days of history - no change`() {
        val r = AdaptiveTdee.weekly(input(intake = intake(days = 8..20), weights = weights(days = 8..20)))
        assertThat(r).isEqualTo(
            AdaptiveResult.NotEnoughData(completeDays = 13, required = 10, historyDays = 13, weighIns = 13),
        )
    }

    @Test
    fun `F08_M1 goal reached - propose maintenance, maintenance target equals the estimate`() {
        val reached = AdaptiveTdee.weekly(input(goal = 92.5)) as AdaptiveResult.Updated
        assertThat(reached.proposeMaintenance).isTrue()
        val m = AdaptiveTdee.weekly(
            input(mode = Mode.MAINTENANCE, goal = 92.0, previousTarget = 2280),
        ) as AdaptiveResult.Updated
        assertThat(m.targetKcal).isEqualTo(2280)
        assertThat(m.proposeMaintenance).isFalse()
    }

    @Test
    fun `maintenance regain alert when the trend is more than 1_5 kg above goal for 7 days`() {
        val heavy = weights({ 92.0 })
        assertThat(
            (
                AdaptiveTdee.weekly(
                    input(mode = Mode.MAINTENANCE, goal = 90.0, weights = heavy),
                ) as AdaptiveResult.Updated
            ).regainAlert,
        )
            .isTrue()
        assertThat(
            (
                AdaptiveTdee.weekly(
                    input(mode = Mode.MAINTENANCE, goal = 91.0, weights = heavy),
                ) as AdaptiveResult.Updated
            ).regainAlert,
        )
            .isFalse()
    }

    @Test
    fun `F08_E1 the weekly limit never makes the deficit bigger than the pace allows`() {
        // Estimate jumps up: wanted 2600 − 550 = 2050 > previous 1800 + 150 → keep the safe 2050.
        val r = AdaptiveTdee.weekly(
            input(previousEstimate = 3000, previousTarget = 1800, intake = intake(kcal = 2000)),
        ) as AdaptiveResult.Updated
        assertThat(r.targetKcal).isEqualTo(r.estimateKcal - 550)
        assertThat(r.reason).isEqualTo(TargetReason.PACE)
    }

    @Test
    fun `confirmed weigh-ins are trusted - a real 2_5 kg change moves the trend`() {
        val jump = weights({ if (it < 10) 90.0 else 92.5 })
        val unconfirmed = AdaptiveTdee.weekly(input(weights = jump)) as AdaptiveResult.Updated
        val confirmed = AdaptiveTdee.weekly(
            input(weights = jump).copy(
                confirmedDays = jump.map {
                    it.day
                }.toSet(),
            ),
        ) as AdaptiveResult.Updated
        assertThat(unconfirmed.trendChangeKg).isWithin(1e-9).of(0.0)
        assertThat(confirmed.trendChangeKg).isGreaterThan(1.0)
    }

    @Test
    fun `F08_B3 no weigh-ins is its own reason - not blamed on logging`() {
        val r = AdaptiveTdee.weekly(input(weights = weights(days = 20..20))) as AdaptiveResult.NotEnoughData
        assertThat(r.completeDays).isEqualTo(14)
        assertThat(r.weighIns).isEqualTo(1)
    }

    // --- 008 T542 (FR-E42, SC-E4) ---

    @Test
    fun `F45_B1 regression - a PARTIAL day with 2 meals and 60 percent is not complete (complete in 1_6_0)`() {
        val partial = DayIntake(day(0), 1500, 2, false, state = app.kalil.core.day.DayStateKind.PARTIAL)
        assertThat(AdaptiveTdee.isComplete(partial.copy(state = null), 1850)).isTrue() // the 1.6 reading
        assertThat(AdaptiveTdee.isComplete(partial, 1850)).isFalse()
    }

    @Test
    fun `F45_B2 a day with a pending photo is not complete even when marked COMPLETE by an old row`() {
        val pending = DayIntake(day(0), 1800, 3, true, pendingPhotos = 1)
        assertThat(AdaptiveTdee.isComplete(pending, 1850)).isFalse()
        val closed = pending.copy(state = app.kalil.core.day.DayStateKind.COMPLETE)
        assertThat(AdaptiveTdee.isComplete(closed, 1850)).isFalse()
    }

    @Test
    fun `F45_G2 FASTED is complete at its kcal (0), COMPLETE is complete, a v3 marked row reads as COMPLETE`() {
        val fasted = DayIntake(day(0), 0, 0, true, state = app.kalil.core.day.DayStateKind.FASTED)
        assertThat(AdaptiveTdee.isComplete(fasted, 1850)).isTrue()
        assertThat(
            AdaptiveTdee.isComplete(DayIntake(day(0), 300, 1, true, app.kalil.core.day.DayStateKind.COMPLETE), 1850),
        )
            .isTrue()
        assertThat(AdaptiveTdee.isComplete(DayIntake(day(0), 300, 1, true), 1850)).isTrue() // v3 row, no state
        assertThat(AdaptiveTdee.isComplete(DayIntake(day(0), 300, 1, false), 1850)).isFalse() // heuristic
    }

    @Test
    fun `SC-E4 the weekly update - PARTIAL and pending days excluded, FASTED counted at 0, unknown days skipped`() {
        // 10 complete days at 2000 in the last 14 + 4 PARTIAL days at 2600 + 2 pending days at 2600: only the 10 count.
        val base = intake(days = 0..13)
        val partial = (14..17).map {
            DayIntake(day(it), 2600, 3, false, state = app.kalil.core.day.DayStateKind.PARTIAL)
        }
        val pending = (18..19).map { DayIntake(day(it), 2600, 3, false, pendingPhotos = 1) }
        val r = AdaptiveTdee.weekly(input(intake = base + partial + pending)) // day 20 unknown: nothing logged
        assertThat(r).isEqualTo(
            AdaptiveResult.NotEnoughData(completeDays = 7, required = 10, historyDays = 21, weighIns = 21),
        )
        // With a FASTED day at 0 among 10+ complete days, the average falls by its 0.
        val withFasted = intake(days = 0..19) + DayIntake(day(20), 0, 0, true, app.kalil.core.day.DayStateKind.FASTED)
        val updated = AdaptiveTdee.weekly(input(intake = withFasted)) as AdaptiveResult.Updated
        assertThat(updated.observedKcal).isEqualTo((2000.0 * 20 / 21).roundToInt())
    }
}
