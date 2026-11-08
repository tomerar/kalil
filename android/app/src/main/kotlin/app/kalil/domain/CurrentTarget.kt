package app.kalil.domain

import app.kalil.core.target.TargetCalculator
import app.kalil.core.target.TargetInput
import app.kalil.data.entity.ProfileEntity

/** The day's calorie target from the profile and latest weight (adaptive updates join in US5). */
object CurrentTarget {
    private const val YEAR_LENGTH = 4

    fun kcal(profile: ProfileEntity, weightKg: Double?, logicalDay: String): Int {
        val weight = weightKg ?: return profile.manualTargetKcal ?: profile.calorieFloorKcal
        val input = TargetInput(
            sex = profile.sex,
            age = TargetCalculator.ageFrom(profile.birthYear, logicalDay.take(YEAR_LENGTH).toInt()),
            heightCm = profile.heightCm,
            weightKg = weight,
            activity = profile.activityLevel,
            goalWeightKg = profile.goalWeightKg,
            paceKgPerWeek = profile.paceKgPerWeek,
            mode = profile.mode,
            calorieFloorKcal = profile.calorieFloorKcal,
            manualTargetKcal = profile.manualTargetKcal,
        )
        return runCatching { TargetCalculator.compute(input).targetKcal }.getOrDefault(profile.calorieFloorKcal)
    }
}
