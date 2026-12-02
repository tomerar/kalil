package app.kalil.core.target

import java.time.LocalDate

/** One weekly adaptive target, in effect from [weekStart] (ISO yyyy-MM-dd) until the next one. */
data class WeeklyTarget(val weekStart: String, val targetKcal: Int)

/**
 * The calorie target of one logical day (DR-09, US5, plan.md §2): a manual target wins (floored); else
 * the latest weekly adaptive target in effect on that day (floored); else the initial formula from
 * the profile and the latest weight; else the floor.
 */
object DayTarget {
    fun kcal(
        manualTargetKcal: Int?,
        calorieFloorKcal: Int,
        weekly: List<WeeklyTarget>,
        logicalDay: String,
        initial: TargetInput?,
    ): Int {
        val chosen = manualTargetKcal
            ?: adaptive(weekly, logicalDay)
            ?: initial?.let { initial(it)?.targetKcal }
            ?: calorieFloorKcal
        return maxOf(chosen, calorieFloorKcal)
    }

    /** Latest weekly target that started on or before [logicalDay], or null. */
    fun adaptive(weekly: List<WeeklyTarget>, logicalDay: String): Int? =
        weekly.filter { it.weekStart <= logicalDay }.maxByOrNull { it.weekStart }?.targetKcal

    /** The initial formula (FR-040), or null when the profile is out of the calculator's bounds. */
    fun initial(input: TargetInput): TargetResult? = runCatching { TargetCalculator.compute(input) }.getOrNull()

    /**
     * Whether a day counts as complete — exactly the rule the adaptive target uses ([AdaptiveTdee.isComplete]),
     * so the day file Claude reads and the weekly algorithm agree.
     */
    @Suppress("LongParameterList") // FR-E42: the day's numbers, its state and its pending photos
    fun isComplete(
        kcal: Int,
        meals: Int,
        markedComplete: Boolean,
        targetKcal: Int,
        state: app.kalil.core.day.DayStateKind? = null,
        pendingPhotos: Int = 0,
    ): Boolean = AdaptiveTdee.isComplete(
        DayIntake(LocalDate.MIN, kcal, meals, markedComplete, state, pendingPhotos),
        targetKcal,
    )
}
