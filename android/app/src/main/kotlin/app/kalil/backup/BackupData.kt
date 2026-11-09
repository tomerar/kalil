package app.kalil.backup

import app.kalil.data.entity.CheckInEntity
import app.kalil.data.entity.ClaudeMessageEntity
import app.kalil.data.entity.CoachNoteEntity
import app.kalil.data.entity.DayStatusEntity
import app.kalil.data.entity.FastLogEntity
import app.kalil.data.entity.FastingConfigEntity
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.entity.MicroExerciseEntity
import app.kalil.data.entity.MicroWorkoutLogEntity
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.ReminderConfigEntity
import app.kalil.data.entity.StepDayEntity
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.data.entity.WaterEntryEntity
import app.kalil.data.entity.WeeklySummaryEntity
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.entity.WorkoutLogEntity
import app.kalil.data.entity.WorkoutPlanEntity
import app.kalil.data.settings.PortableSettings
import kotlinx.serialization.Serializable

/**
 * `data` of the backup envelope, formatVersion 2 (contracts/backup-format.md). Every record is
 * the table row in camelCase including tombstones. Every field has a default so older/partial
 * files still decode; the last five arrays were added as optional in v1 (ops/questions.md P0-04).
 */
@Serializable
data class BackupData(
    val profile: ProfileEntity? = null,
    val foodEntries: List<FoodEntryEntity> = emptyList(),
    val foodItems: List<FoodItemEntity> = emptyList(),
    val libraryFoods: List<LibraryFoodEntity> = emptyList(),
    val waterEntries: List<WaterEntryEntity> = emptyList(),
    val weightEntries: List<WeightEntryEntity> = emptyList(),
    val targetHistory: List<TargetHistoryEntity> = emptyList(),
    val mealWindows: List<MealWindowEntity> = emptyList(),
    val workoutPlans: List<WorkoutPlanEntity> = emptyList(),
    val workoutLogs: List<WorkoutLogEntity> = emptyList(),
    val stepDays: List<StepDayEntity> = emptyList(),
    val reminderConfigs: List<ReminderConfigEntity> = emptyList(),
    val checkIns: List<CheckInEntity> = emptyList(),
    val dayStatuses: List<DayStatusEntity> = emptyList(),
    val weeklySummaries: List<WeeklySummaryEntity> = emptyList(),
    val coachNotes: List<CoachNoteEntity> = emptyList(),
    val microExercises: List<MicroExerciseEntity> = emptyList(),
    val microWorkoutLogs: List<MicroWorkoutLogEntity> = emptyList(),
    val fastingConfig: FastingConfigEntity? = null,
    val fastLogs: List<FastLogEntity> = emptyList(),
    val claudeMessages: List<ClaudeMessageEntity> = emptyList(),
    /** 002 (optional, DB v2): life mode periods and stored Weekly Stories — absent in older files. */
    val lifeModes: List<app.kalil.data.entity.LifeModeEntity> = emptyList(),
    val weeklyStories: List<app.kalil.data.entity.WeeklyStoryEntity> = emptyList(),
    /** Non-secret app preferences (optional; absent in tests and older files). */
    val settings: PortableSettings? = null,
    /** Settings › Appearance (002, optional; absent in older files → the phone keeps its own). */
    val appearance: app.kalil.data.settings.AppearanceSettings? = null,
) {
    val recordCount: Int get() = records().sumOf { it.size }

    /** B1: the newest write stamp in the data (the envelope's informational `writeSeq`); 0 when empty. */
    fun maxStamp(): Long =
        records().flatten().maxOfOrNull { maxOf(it.updatedAt, it.deletedAt ?: 0L) } ?: 0L

    private fun records(): List<List<app.kalil.core.model.Versioned>> =
        listOf(listOfNotNull(profile, fastingConfig)) + listOf(
            foodEntries,
            foodItems,
            libraryFoods,
            waterEntries,
            weightEntries,
            targetHistory,
            mealWindows,
            workoutPlans,
            workoutLogs,
            stepDays,
            reminderConfigs,
            checkIns,
            dayStatuses,
            weeklySummaries,
            coachNotes,
            microExercises,
            microWorkoutLogs,
            fastLogs,
            claudeMessages,
            lifeModes,
            weeklyStories,
        )

    /** Same content with every list sorted by id — for comparisons and stable output. */
    fun sorted(): BackupData = copy(
        foodEntries = foodEntries.sortedBy { it.id },
        foodItems = foodItems.sortedBy { it.id },
        libraryFoods = libraryFoods.sortedBy { it.id },
        waterEntries = waterEntries.sortedBy { it.id },
        weightEntries = weightEntries.sortedBy { it.id },
        targetHistory = targetHistory.sortedBy { it.id },
        mealWindows = mealWindows.sortedBy { it.id },
        workoutPlans = workoutPlans.sortedBy { it.id },
        workoutLogs = workoutLogs.sortedBy { it.id },
        stepDays = stepDays.sortedBy { it.id },
        reminderConfigs = reminderConfigs.sortedBy { it.id },
        checkIns = checkIns.sortedBy { it.id },
        dayStatuses = dayStatuses.sortedBy { it.id },
        weeklySummaries = weeklySummaries.sortedBy { it.id },
        coachNotes = coachNotes.sortedBy { it.id },
        microExercises = microExercises.sortedBy { it.id },
        microWorkoutLogs = microWorkoutLogs.sortedBy { it.id },
        fastLogs = fastLogs.sortedBy { it.id },
        claudeMessages = claudeMessages.sortedBy { it.id },
        lifeModes = lifeModes.sortedBy { it.id },
        weeklyStories = weeklyStories.sortedBy { it.id },
    )
}
