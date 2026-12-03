package app.kalil.core.target

/**
 * 010 T589 (FR-L21, K-8, NC-3): the goal weight against height — under BMI 18.5 asks once more and suggests a
 * professional (never silent, never blocking); under 18 years old, a kind note. Kalil never says "too heavy".
 */
object GoalCheck {
    const val HEALTHY_BMI_MIN = 18.5
    const val ADULT_AGE = 18
    private const val CM_PER_M = 100.0

    fun bmi(weightKg: Double, heightCm: Double): Double = weightKg / (heightCm / CM_PER_M).let { it * it }

    /** A goal under BMI 18.5 for this height. */
    fun lowGoal(goalKg: Double, heightCm: Double): Boolean = bmi(goalKg, heightCm) < HEALTHY_BMI_MIN

    fun minor(age: Int): Boolean = age < ADULT_AGE
}
