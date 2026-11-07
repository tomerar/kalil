package app.kalil.core.target

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class TargetCalculatorTest {
    private val base = TargetInput(
        sex = Sex.MALE,
        age = 38,
        heightCm = 178.0,
        weightKg = 92.0,
        activity = ActivityLevel.LIGHT,
        goalWeightKg = 80.0,
        paceKgPerWeek = 0.5,
    )

    @Test
    fun `mifflin st jeor male and female`() {
        // 10*92 + 6.25*178 - 5*38 + 5 = 920 + 1112.5 - 190 + 5 = 1847.5
        assertThat(Bmr.mifflinStJeor(Sex.MALE, 92.0, 178.0, 38)).isWithin(0.001).of(1847.5)
        assertThat(Bmr.mifflinStJeor(Sex.FEMALE, 92.0, 178.0, 38)).isWithin(0.001).of(1681.5)
    }

    @Test
    fun `activity factors`() {
        assertThat(ActivityLevel.SEDENTARY.factor).isEqualTo(1.2)
        assertThat(ActivityLevel.LIGHT.factor).isEqualTo(1.375)
        assertThat(ActivityLevel.MODERATE.factor).isEqualTo(1.55)
        assertThat(ActivityLevel.ACTIVE.factor).isEqualTo(1.725)
    }

    @Test
    fun `pace deficit applied when it is the smallest cap`() {
        val r = TargetCalculator.compute(base)
        // TDEE = 1847.5 * 1.375 = 2540.3; deficit = 0.5*7700/7 = 550; target = 1990
        assertThat(r.tdeeKcal).isEqualTo(2540)
        assertThat(r.deficitKcal).isEqualTo(550)
        assertThat(r.targetKcal).isEqualTo(1990)
        assertThat(r.limitedBy).isEqualTo(Limit.PACE)
    }

    @Test
    fun `1 percent of body weight per week caps an aggressive pace`() {
        val r = TargetCalculator.compute(
            base.copy(paceKgPerWeek = 1.0, weightKg = 70.0, goalWeightKg = 60.0, activity = ActivityLevel.ACTIVE),
        )
        // 1% of 70 = 0.7 kg/week -> 770 kcal/day (< pace 1100, < 1000)
        assertThat(r.deficitKcal).isEqualTo(770)
        assertThat(r.limitedBy).isEqualTo(Limit.ONE_PERCENT)
    }

    @Test
    fun `absolute 1000 kcal deficit cap`() {
        val r = TargetCalculator.compute(
            base.copy(weightKg = 150.0, paceKgPerWeek = 1.5, activity = ActivityLevel.ACTIVE),
        )
        assertThat(r.deficitKcal).isEqualTo(1000)
        assertThat(r.limitedBy).isEqualTo(Limit.MAX_DEFICIT)
    }

    @Test
    fun `calorie floor is never undercut`() {
        val r = TargetCalculator.compute(
            base.copy(
                weightKg = 60.0,
                heightCm = 160.0,
                age = 60,
                activity = ActivityLevel.SEDENTARY,
                goalWeightKg = 55.0,
            ),
        )
        assertThat(r.targetKcal).isEqualTo(1500)
        assertThat(r.limitedBy).isEqualTo(Limit.FLOOR)
        // Reported deficit is the real one (TDEE − target), not the algorithm's wish.
        assertThat(r.deficitKcal).isEqualTo(r.tdeeKcal - 1500)
    }

    @Test
    fun `manual override is used but still floored`() {
        val manual = TargetCalculator.compute(base.copy(manualTargetKcal = 1800))
        assertThat(manual.targetKcal).isEqualTo(1800)
        assertThat(manual.deficitKcal).isEqualTo(2540 - 1800)
        val low = TargetCalculator.compute(base.copy(manualTargetKcal = 1200))
        assertThat(low.targetKcal).isEqualTo(1500)
        assertThat(low.limitedBy).isEqualTo(Limit.FLOOR)
    }

    @Test
    fun `custom floor set by owner is respected`() {
        val r = TargetCalculator.compute(base.copy(manualTargetKcal = 1200, calorieFloorKcal = 1600))
        assertThat(r.targetKcal).isEqualTo(1600)
    }

    @Test
    fun `maintenance mode and goal reached have no deficit`() {
        assertThat(TargetCalculator.compute(base.copy(mode = Mode.MAINTENANCE)).targetKcal).isEqualTo(2540)
        assertThat(TargetCalculator.compute(base.copy(goalWeightKg = 95.0)).deficitKcal).isEqualTo(0)
    }

    @Test
    fun `age from birth year`() {
        assertThat(TargetCalculator.ageFrom(birthYear = 1988, currentYear = 2026)).isEqualTo(38)
    }

    @Test
    fun `invalid input is rejected`() {
        assertThrows<IllegalArgumentException> { TargetCalculator.compute(base.copy(weightKg = 0.0)) }
        assertThrows<IllegalArgumentException> { TargetCalculator.compute(base.copy(paceKgPerWeek = -0.1)) }
        assertThrows<IllegalArgumentException> { TargetCalculator.compute(base.copy(heightCm = 30.0)) }
        assertThrows<IllegalArgumentException> { TargetCalculator.compute(base.copy(weightKg = 351.0)) }
    }

    @Test
    fun `default protein target is 1_6 g per kg of goal weight rounded to 5`() {
        assertThat(TargetCalculator.defaultProteinG(goalWeightKg = 80.0)).isEqualTo(130) // 128 → 130
        assertThat(TargetCalculator.defaultProteinG(goalWeightKg = 72.0)).isEqualTo(115) // 115.2 → 115
    }

    @Test
    fun `max pace is 1 percent of body weight per week`() {
        assertThat(TargetCalculator.maxPaceKgPerWeek(92.0)).isWithin(1e-9).of(0.92)
    }

    @Test
    fun `weeks to goal`() {
        assertThat(TargetCalculator.weeksToGoal(92.0, 80.0, 0.5)).isEqualTo(24)
        assertThat(TargetCalculator.weeksToGoal(92.0, 80.0, 0.7)).isEqualTo(18) // 17.1 → 18 (round up)
        assertThat(TargetCalculator.weeksToGoal(80.0, 80.0, 0.5)).isEqualTo(0)
        assertThat(TargetCalculator.weeksToGoal(92.0, 80.0, 0.0)).isNull()
    }
}
