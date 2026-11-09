package app.kalil.domain

import app.kalil.core.target.DayTarget
import app.kalil.core.target.TargetCalculator
import app.kalil.core.target.TargetInput
import app.kalil.core.target.WeeklyTarget
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.TargetHistoryEntity

/**
 * Maps Room rows to the `:core` target rule ([DayTarget], DR-09): a manual target wins (floored); else the
 * latest weekly adaptive target in effect on that day; else the initial formula from the profile and weight.
 */
object CurrentTarget {
    private const val YEAR_LENGTH = 4

    fun kcal(
        profile: ProfileEntity,
        weightKg: Double?,
        logicalDay: String,
        history: List<TargetHistoryEntity> = emptyList(),
    ): Int = DayTarget.kcal(
        manualTargetKcal = profile.manualTargetKcal,
        calorieFloorKcal = profile.calorieFloorKcal,
        weekly = weekly(history),
        logicalDay = logicalDay,
        initial = weightKg?.let { input(profile, it, logicalDay) },
    )

    fun initial(profile: ProfileEntity, weightKg: Double, logicalDay: String) =
        DayTarget.initial(input(profile, weightKg, logicalDay))

    private fun weekly(history: List<TargetHistoryEntity>) =
        history.filter { it.deletedAt == null }.map { WeeklyTarget(it.weekStart, it.targetKcal) }

    private fun input(profile: ProfileEntity, weightKg: Double, logicalDay: String) = TargetInput(
        sex = profile.sex,
        age = TargetCalculator.ageFrom(profile.birthYear, logicalDay.take(YEAR_LENGTH).toInt()),
        heightCm = profile.heightCm,
        weightKg = weightKg,
        activity = profile.activityLevel,
        goalWeightKg = profile.goalWeightKg,
        paceKgPerWeek = profile.paceKgPerWeek,
        mode = profile.mode,
        calorieFloorKcal = profile.calorieFloorKcal,
    )
}
