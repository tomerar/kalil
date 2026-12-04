package app.kalil.core.target

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 010 T589 (FR-L21, NC-3): the goal against height, and the age note. */
class T589GoalCheckTest {
    @Test
    fun `a goal under BMI 18_5 is low - at 178 cm that is under 58_6 kg`() {
        assertThat(GoalCheck.bmi(58.6, 178.0)).isWithin(0.01).of(18.49)
        assertThat(GoalCheck.lowGoal(58.0, 178.0)).isTrue()
        assertThat(GoalCheck.lowGoal(59.0, 178.0)).isFalse()
        assertThat(GoalCheck.lowGoal(41.0, 150.0)).isTrue() // 18.2
        assertThat(GoalCheck.lowGoal(45.0, 150.0)).isFalse() // 20.0
    }

    @Test
    fun `the age note is for under 18`() {
        assertThat(GoalCheck.minor(17)).isTrue()
        assertThat(GoalCheck.minor(18)).isFalse()
    }
}
