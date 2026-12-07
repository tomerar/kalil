package app.kalil.domain

import app.kalil.core.target.DayTarget
import app.kalil.core.target.Mode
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
        // 010 D-91: the maintenance in effect that day — the weekly estimate, else the formula's TDEE.
        maintenanceKcal = learnedMaintenance(history, logicalDay)?.takeIf { profile.mode == Mode.LOSS },
    )

    /**
     * The learned maintenance in effect on [logicalDay]: the latest live weekly row's estimate up to that day, if it
     * has one (> 0). One rule for the target's cap and „איך קליל מחשב“ (013 review PT-2).
     */
    fun learnedMaintenance(history: List<TargetHistoryEntity>, logicalDay: String): Int? =
        history.filter { it.deletedAt == null && it.weekStart <= logicalDay }
            .maxByOrNull { it.weekStart }?.estimatedTdee?.takeIf { it > 0 }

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
