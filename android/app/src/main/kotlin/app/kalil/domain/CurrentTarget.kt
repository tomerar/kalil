package app.kalil.domain

import app.kalil.core.target.TargetCalculator
import app.kalil.core.target.TargetInput
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.TargetHistoryEntity

/**
 * The day's calorie target: a manual target wins (floored); else the latest weekly adaptive target in
 * effect on that day (US5, plan.md §2); else the initial formula from the profile and latest weight.
 */
object CurrentTarget {
    private const val YEAR_LENGTH = 4

    fun kcal(
        profile: ProfileEntity,
        weightKg: Double?,
        logicalDay: String,
        history: List<TargetHistoryEntity> = emptyList(),
    ): Int {
        profile.manualTargetKcal?.let { return maxOf(it, profile.calorieFloorKcal) }
        adaptive(history, logicalDay)?.let { return maxOf(it, profile.calorieFloorKcal) }
        val weight = weightKg ?: return profile.calorieFloorKcal
        return initial(profile, weight, logicalDay)?.targetKcal ?: profile.calorieFloorKcal
    }

    /** Latest weekly target that started on or before [logicalDay] (weekStart is ISO yyyy-MM-dd). */
    fun adaptive(history: List<TargetHistoryEntity>, logicalDay: String): Int? =
        history.filter { it.deletedAt == null && it.weekStart <= logicalDay }.maxByOrNull { it.weekStart }?.targetKcal

    fun initial(profile: ProfileEntity, weightKg: Double, logicalDay: String) = runCatching {
        TargetCalculator.compute(
            TargetInput(
                sex = profile.sex,
                age = TargetCalculator.ageFrom(profile.birthYear, logicalDay.take(YEAR_LENGTH).toInt()),
                heightCm = profile.heightCm,
                weightKg = weightKg,
                activity = profile.activityLevel,
                goalWeightKg = profile.goalWeightKg,
                paceKgPerWeek = profile.paceKgPerWeek,
                mode = profile.mode,
                calorieFloorKcal = profile.calorieFloorKcal,
            ),
        )
    }.getOrNull()
}
