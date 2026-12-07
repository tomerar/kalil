package app.kalil.core.target

import kotlin.math.min
import kotlin.math.roundToInt

enum class Sex { MALE, FEMALE }

enum class ActivityLevel(val factor: Double) {
    SEDENTARY(1.2),
    LIGHT(1.375),
    MODERATE(1.55),
    ACTIVE(1.725),
}

enum class Mode { LOSS, MAINTENANCE }

/** Which rule decided the final target — shown to the owner as a plain-language reason. */
enum class Limit { PACE, ONE_PERCENT, MAX_DEFICIT, FLOOR, MANUAL, NONE }

object Bmr {
    internal const val KG = 10.0
    internal const val CM = 6.25
    internal const val AGE = 5.0
    internal const val MALE = 5.0
    internal const val FEMALE = -161.0

    /** Mifflin-St Jeor resting energy (kcal/day). */
    fun mifflinStJeor(sex: Sex, weightKg: Double, heightCm: Double, age: Int): Double =
        KG * weightKg + CM * heightCm - AGE * age + if (sex == Sex.MALE) MALE else FEMALE
}

data class TargetInput(
    val sex: Sex,
    val age: Int,
    val heightCm: Double,
    val weightKg: Double,
    val activity: ActivityLevel,
    val goalWeightKg: Double,
    val paceKgPerWeek: Double,
    val mode: Mode = Mode.LOSS,
    val calorieFloorKcal: Int = TargetCalculator.DEFAULT_FLOOR_KCAL,
    val manualTargetKcal: Int? = null,
)

data class TargetResult(
    val bmrKcal: Int,
    val tdeeKcal: Int,
    val deficitKcal: Int,
    val targetKcal: Int,
    val limitedBy: Limit,
    /** 010 D-91: the floor is at or above maintenance → the target is maintenance (the kind line shows). */
    val atMaintenance: Boolean = false,
)

/**
 * Initial calorie target (plan.md §2, FR-042, Constitution IV):
 * deficit = min(pace·7700/7, 1%·weight·7700/7, 1000); target = [SafeTarget.of] = min(max(TDEE − deficit, floor), TDEE)
 * (010 D-91). A manual override (e.g. from a dietitian) replaces the algorithm and follows the same rule.
 */
object TargetCalculator {
    const val DEFAULT_FLOOR_KCAL = 1500
    const val KCAL_PER_KG = 7700.0
    const val MAX_DEFICIT_KCAL = 1000.0
    const val MAX_WEEKLY_LOSS_FRACTION = 0.01
    private const val DAYS_PER_WEEK = 7.0
    private const val MIN_HEIGHT_CM = 100.0
    private const val MAX_HEIGHT_CM = 250.0

    /** Plausible adult body weight range; shared by validation everywhere (WeightRepository). */
    const val MIN_WEIGHT_KG = 25.0
    const val MAX_WEIGHT_KG = 350.0
    private const val MAX_AGE = 120

    internal const val PROTEIN_G_PER_KG = 1.6
    private const val FLOAT_EPSILON = 1e-9
    internal const val PROTEIN_ROUNDING = 5

    fun ageFrom(birthYear: Int, currentYear: Int): Int = currentYear - birthYear

    /** Default protein target: 1.6 g per kg of goal weight, rounded to the nearest 5 g. */
    fun defaultProteinG(goalWeightKg: Double): Int = proteinG(goalWeightKg, PROTEIN_G_PER_KG)

    /** [perKg] grams of protein per kg of [kg], rounded to the nearest 5 g (013 review PT-8: one rounding rule). */
    internal fun proteinG(kg: Double, perKg: Double): Int =
        (kg * perKg / PROTEIN_ROUNDING).roundToInt() * PROTEIN_ROUNDING

    /** 013 FR-C02: a NEW profile starts at „יושבני“ — most people pick one level too high (D-102, PT-11). */
    val DEFAULT_ACTIVITY: ActivityLevel = ActivityLevel.SEDENTARY

    /** Highest selectable pace (Constitution IV): 1% of body weight per week. */
    fun maxPaceKgPerWeek(weightKg: Double): Double = weightKg * MAX_WEEKLY_LOSS_FRACTION

    /** Whole weeks to reach the goal at [paceKgPerWeek] (rounded up); null when the pace is 0. */
    fun weeksToGoal(weightKg: Double, goalWeightKg: Double, paceKgPerWeek: Double): Int? = when {
        weightKg <= goalWeightKg -> 0
        paceKgPerWeek <= 0.0 -> null
        else -> kotlin.math.ceil((weightKg - goalWeightKg) / paceKgPerWeek - FLOAT_EPSILON).toInt()
    }

    fun compute(input: TargetInput): TargetResult {
        validate(input)
        val bmr = Bmr.mifflinStJeor(input.sex, input.weightKg, input.heightCm, input.age)
        val tdee = bmr * input.activity.factor
        val (deficit, deficitLimit) = deficit(input)
        val floor = input.calorieFloorKcal
        val (raw, limit) = when (val manual = input.manualTargetKcal) {
            null -> (tdee - deficit).roundToInt() to deficitLimit
            else -> manual to Limit.MANUAL
        }
        val tdeeKcal = tdee.roundToInt()
        val safe = SafeTarget.of(raw, floor, tdeeKcal.takeIf { input.mode == Mode.LOSS }) // D-91: LOSS mode
        val target = safe.targetKcal
        return TargetResult(
            bmrKcal = bmr.roundToInt(),
            tdeeKcal = tdeeKcal,
            // The deficit actually planned (after floor / manual override), never the algorithm's wish.
            deficitKcal = (tdeeKcal - target).coerceAtLeast(0),
            targetKcal = target,
            limitedBy = if (safe.floored || safe.atMaintenance) Limit.FLOOR else limit,
            atMaintenance = safe.atMaintenance,
        )
    }

    private fun deficit(input: TargetInput): Pair<Double, Limit> =
        plannedDeficit(input.mode, input.weightKg, input.goalWeightKg, input.paceKgPerWeek)

    /** The safe daily deficit (also re-applied by the weekly adaptive update, plan.md §2). */
    fun plannedDeficit(mode: Mode, weightKg: Double, goalWeightKg: Double, paceKgPerWeek: Double): Pair<Double, Limit> {
        if (mode == Mode.MAINTENANCE || goalWeightKg >= weightKg || paceKgPerWeek == 0.0) {
            return 0.0 to Limit.NONE
        }
        val pace = paceKgPerWeek * KCAL_PER_KG / DAYS_PER_WEEK
        val onePercent = MAX_WEEKLY_LOSS_FRACTION * weightKg * KCAL_PER_KG / DAYS_PER_WEEK
        val smallest = min(pace, min(onePercent, MAX_DEFICIT_KCAL))
        val limit = when (smallest) {
            pace -> Limit.PACE
            onePercent -> Limit.ONE_PERCENT
            else -> Limit.MAX_DEFICIT
        }
        return smallest to limit
    }

    private fun validate(i: TargetInput) {
        require(i.weightKg in MIN_WEIGHT_KG..MAX_WEIGHT_KG) { "weightKg out of range: ${i.weightKg}" }
        require(i.heightCm in MIN_HEIGHT_CM..MAX_HEIGHT_CM) { "heightCm out of range: ${i.heightCm}" }
        require(i.age in 1..MAX_AGE) { "age out of range: ${i.age}" }
        require(i.paceKgPerWeek >= 0) { "pace must be >= 0" }
        require(i.goalWeightKg > 0) { "goal weight must be > 0" }
        require(i.calorieFloorKcal > 0) { "floor must be > 0" }
    }
}
