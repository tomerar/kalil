package app.kalil.core.target

import app.kalil.core.trend.WeightPoint
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * 010 T588 (FR-L20, FR-L22, SC-L5, A-7, A-8, A-9, D-91): one rule — `target = min(max(raw, floor), TDEE)` — for the
 * initial formula, the weekly update and the day's target; a per-body default floor for new profiles only; the
 * adaptive update needs two real weigh-ins 7 days apart and keeps the pace exception.
 */
class T588SafeTargetTest {
    private fun input(
        sex: Sex,
        age: Int,
        cm: Double,
        kg: Double,
        floor: Int,
        goal: Double = kg - 10,
        manual: Int? = null,
    ) =
        TargetInput(
            sex,
            age,
            cm,
            kg,
            ActivityLevel.SEDENTARY,
            goal,
            0.5,
            calorieFloorKcal = floor,
            manualTargetKcal = manual,
        )

    @Test
    fun `F57_B2 SC-L5 a woman of 60, 150 cm, 50 kg, sedentary - floor 1200, target = TDEE 1172, the kind line`() {
        val bmr = Bmr.mifflinStJeor(Sex.FEMALE, 50.0, 150.0, 60)
        assertThat(bmr).isWithin(0.01).of(976.5)
        val floor = SafeTarget.defaultFloor(bmr)
        assertThat(floor).isEqualTo(1200)
        val r = TargetCalculator.compute(input(Sex.FEMALE, 60, 150.0, 50.0, floor, goal = 48.0))
        assertThat(r.tdeeKcal).isEqualTo(1172)
        assertThat(r.targetKcal).isEqualTo(1172) // never above maintenance
        assertThat(r.atMaintenance).isTrue()
        assertThat(r.deficitKcal).isEqualTo(0)
    }

    @Test
    fun `a 100 kg sedentary man - floor from BMR, a real deficit, no kind line`() {
        val bmr = Bmr.mifflinStJeor(Sex.MALE, 100.0, 180.0, 40) // 1930
        assertThat(SafeTarget.defaultFloor(bmr)).isEqualTo(1950)
        val r = TargetCalculator.compute(input(Sex.MALE, 40, 180.0, 100.0, 1950))
        assertThat(r.tdeeKcal).isEqualTo(2316)
        assertThat(r.targetKcal).isEqualTo(1950) // TDEE − 550 = 1766 < floor → the floor, still below TDEE
        assertThat(r.limitedBy).isEqualTo(Limit.FLOOR)
        assertThat(r.atMaintenance).isFalse()
    }

    @Test
    fun `A-8 the owner-like profile keeps a stored 1500 - the rule never moves a stored floor`() {
        val r = TargetCalculator.compute(input(Sex.MALE, 38, 178.0, 95.0, 1500, goal = 80.0))
        assertThat(r.targetKcal).isEqualTo(maxOf(1500, r.tdeeKcal - 550))
        assertThat(TargetInput(Sex.MALE, 38, 178.0, 95.0, ActivityLevel.LIGHT, 80.0, 0.5).calorieFloorKcal)
            .isEqualTo(1500) // the model default is unchanged (backups, schema 5)
    }

    @Test
    fun `a manual target below TDEE is kept, above TDEE in LOSS stops at maintenance, below the floor is floored`() {
        val base = input(Sex.MALE, 40, 180.0, 100.0, 1500, manual = 2000)
        assertThat(TargetCalculator.compute(base).targetKcal).isEqualTo(2000)
        assertThat(TargetCalculator.compute(base.copy(manualTargetKcal = 2600)).targetKcal).isEqualTo(2316)
        assertThat(TargetCalculator.compute(base.copy(manualTargetKcal = 1300)).targetKcal).isEqualTo(1500)
    }

    @Test
    fun `the settable floor - 1000 to 3000 in steps of 50`() {
        assertThat(SafeTarget.clampFloor(980)).isEqualTo(1000)
        assertThat(SafeTarget.clampFloor(1234)).isEqualTo(1250)
        assertThat(SafeTarget.clampFloor(3100)).isEqualTo(3000)
        assertThat(SafeTarget.defaultFloor(3500.0)).isEqualTo(3000)
    }

    @Test
    fun `the day's target uses the same rule - a weekly target is capped at maintenance`() {
        val weekly = listOf(WeeklyTarget("2026-11-01", 1400))
        assertThat(DayTarget.kcal(null, 1500, weekly, "2026-11-05", null, maintenanceKcal = 1450)).isEqualTo(1450)
        assertThat(DayTarget.kcal(null, 1500, weekly, "2026-11-05", null)).isEqualTo(1500)
        assertThat(DayTarget.kcal(null, 1200, weekly, "2026-11-05", null, maintenanceKcal = 2000)).isEqualTo(1400)
    }

    private val today = LocalDate.of(2026, 11, 29)

    private fun adaptive(
        weights: List<WeightPoint>,
        prevTarget: Int = 1800,
        prevEstimate: Int = 2300,
        floor: Int = 1500,
    ) =
        AdaptiveTdee.weekly(
            AdaptiveInput(
                today = today,
                intake = (1..21).map { DayIntake(today.minusDays(it.toLong()), 1800, 3, true) },
                weights = weights,
                previousEstimateKcal = prevEstimate,
                previousTargetKcal = prevTarget,
                mode = Mode.LOSS,
                goalWeightKg = 80.0,
                paceKgPerWeek = 0.5,
                calorieFloorKcal = floor,
            ),
        )

    @Test
    fun `A-9 FR-L22 two weigh-ins one day apart - not enough data`() {
        val w = listOf(WeightPoint(today.minusDays(3), 95.0), WeightPoint(today.minusDays(2), 94.8))
        assertThat(adaptive(w)).isInstanceOf(AdaptiveResult.NotEnoughData::class.java)
    }

    @Test
    fun `A-9 an estimate far above - the target rises with reason PACE, not just +150`() {
        // Flat weight over 14 days while eating 1800 → observed ≈ 1800; a previous estimate of 3600 → estimate ≈ 3060.
        val w = listOf(WeightPoint(today.minusDays(15), 95.0), WeightPoint(today.minusDays(1), 95.0))
        val r = adaptive(w, prevTarget = 1800, prevEstimate = 3600) as AdaptiveResult.Updated
        assertThat(r.targetKcal).isGreaterThan(1800 + AdaptiveTdee.MAX_WEEKLY_CHANGE)
        assertThat(r.reason).isEqualTo(TargetReason.PACE)
    }

    @Test
    fun `D-91 the weekly target never goes above the estimate even when the floor is higher`() {
        val w = listOf(WeightPoint(today.minusDays(15), 60.0), WeightPoint(today.minusDays(1), 60.0))
        val r = adaptive(w, prevTarget = 1300, prevEstimate = 1300, floor = 1500) as AdaptiveResult.Updated
        assertThat(r.targetKcal).isAtMost(r.estimateKcal)
        assertThat(r.reason).isEqualTo(TargetReason.FLOOR)
    }

    @Test
    fun `A-8 the low-intake threshold stays sane with a user-set floor - 1000 and 2000`() {
        assertThat(app.kalil.core.med.LowIntake.threshold(1500)).isEqualTo(900) // 1.8.0's value
        assertThat(app.kalil.core.med.LowIntake.threshold(1000)).isEqualTo(720)
        assertThat(app.kalil.core.med.LowIntake.threshold(2000)).isEqualTo(900)
    }

    @Test
    fun `D-91 the maintenance cap bounds weight-loss targets only - maintenance mode keeps the floor`() {
        val r = TargetCalculator.compute(input(Sex.FEMALE, 60, 150.0, 50.0, 1200).copy(mode = Mode.MAINTENANCE))
        assertThat(r.targetKcal).isEqualTo(1200)
        assertThat(r.atMaintenance).isFalse()
    }
}
