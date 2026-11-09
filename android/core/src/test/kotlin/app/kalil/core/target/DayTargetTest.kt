package app.kalil.core.target

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** DR-09: the day's calorie target and the day-file `complete` flag are decided in `:core`. */
class DayTargetTest {
    private val input = TargetInput(
        sex = Sex.MALE,
        age = 38,
        heightCm = 178.0,
        weightKg = 92.0,
        activity = ActivityLevel.LIGHT,
        goalWeightKg = 80.0,
        paceKgPerWeek = 0.5,
        calorieFloorKcal = 1500,
    )
    private val weeks = listOf(WeeklyTarget("2026-10-25", 2100), WeeklyTarget("2026-11-01", 2000))

    @Test
    fun `DR-09 a manual target wins, but never below the floor`() {
        assertThat(DayTarget.kcal(1800, 1500, weeks, "2026-11-07", input)).isEqualTo(1800)
        assertThat(DayTarget.kcal(1200, 1500, weeks, "2026-11-07", input)).isEqualTo(1500)
    }

    @Test
    fun `DR-09 the latest weekly target in effect on that day comes next`() {
        assertThat(DayTarget.kcal(null, 1500, weeks, "2026-11-07", input)).isEqualTo(2000)
        assertThat(DayTarget.kcal(null, 1500, weeks, "2026-10-31", input)).isEqualTo(2100)
        assertThat(DayTarget.kcal(null, 2050, weeks, "2026-11-07", input)).isEqualTo(2050)
        assertThat(DayTarget.adaptive(weeks, "2026-10-24")).isNull()
    }

    @Test
    fun `DR-09 without a weekly target the initial formula is used, else the floor`() {
        val initial = TargetCalculator.compute(input).targetKcal
        assertThat(DayTarget.kcal(null, 1500, weeks, "2026-10-01", input)).isEqualTo(initial)
        assertThat(DayTarget.kcal(null, 1500, emptyList(), "2026-11-07", null)).isEqualTo(1500)
        // An impossible profile (out-of-range weight) falls back to the floor instead of crashing.
        assertThat(DayTarget.kcal(null, 1500, emptyList(), "2026-11-07", input.copy(weightKg = 5.0)))
            .isEqualTo(1500)
        assertThat(DayTarget.initial(input.copy(weightKg = 5.0))).isNull()
    }

    @Test
    fun `DR-09 a day is complete by the same rule the adaptive target uses`() {
        val day = LocalDate.parse("2026-11-07")
        assertThat(DayTarget.isComplete(kcal = 1300, meals = 2, markedComplete = false, targetKcal = 2000)).isTrue()
        assertThat(DayTarget.isComplete(kcal = 1100, meals = 3, markedComplete = false, targetKcal = 2000)).isFalse()
        assertThat(DayTarget.isComplete(kcal = 1900, meals = 1, markedComplete = false, targetKcal = 2000)).isFalse()
        assertThat(DayTarget.isComplete(kcal = 0, meals = 0, markedComplete = true, targetKcal = 2000)).isTrue()
        assertThat(DayTarget.isComplete(1300, 2, false, 2000))
            .isEqualTo(AdaptiveTdee.isComplete(DayIntake(day, 1300, 2, false), 2000))
    }
}
