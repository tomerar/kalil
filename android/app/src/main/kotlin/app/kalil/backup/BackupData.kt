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
 * `data` of the backup envelope, formatVersion 5 (contracts/backup-format.md). Every record is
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
    /**
     * 009 (format 4, schema 5): the optional medication module. Absent in ≤ format-3 files and in a REPO snapshot
     * (FR-RX52) — a Replace from such a file never touches the module's tables (A-1).
     */
    val medSettings: app.kalil.data.entity.MedSettingsEntity? = null,
    val medications: List<app.kalil.data.entity.MedicationEntity> = emptyList(),
    val medDoses: List<app.kalil.data.entity.MedDoseEntity> = emptyList(),
    val medSideEffects: List<app.kalil.data.entity.MedSideEffectEntity> = emptyList(),
    val medTasks: List<app.kalil.data.entity.MedTaskEntity> = emptyList(),
    /** 016 (format 5, schema 7, D-126): hunger answers — module data, never in a REPO snapshot (A-9). */
    val medHunger: List<app.kalil.data.entity.MedHungerEntity> = emptyList(),
) {
    /** 009 FR-RX52, A-6: the same data without the module — what the data repo may ever see. */
    fun forScope(scope: BackupScope): BackupData = when (scope) {
        BackupScope.FULL -> this
        BackupScope.REPO -> copy(
            medSettings = null,
            medications = emptyList(),
            medDoses = emptyList(),
            medSideEffects = emptyList(),
            medTasks = emptyList(),
            medHunger = emptyList(),
        )
    }

    /** Live module rows (A-1: a phone with only module data still keeps a safety copy before a Replace). */
    val liveModuleRows: Int
        get() = listOfNotNull(medSettings).count { it.deletedAt == null } +
            listOf(medications, medDoses, medSideEffects, medTasks, medHunger).sumOf { l ->
                l.count {
                    it.deletedAt ==
                        null
                }
            }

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
            listOfNotNull(medSettings),
            medications,
            medDoses,
            medSideEffects,
            medTasks,
            medHunger,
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
        medications = medications.sortedBy { it.id },
        medDoses = medDoses.sortedBy { it.id },
        medSideEffects = medSideEffects.sortedBy { it.id },
        medTasks = medTasks.sortedBy { it.id },
        medHunger = medHunger.sortedBy { it.id },
    )

    companion object {
        /** The JSON keys of the module (FR-RX52): a REPO file never has them. */
        val MODULE_KEYS = listOf("medSettings", "medications", "medDoses", "medSideEffects", "medTasks", "medHunger")
    }
}

/**
 * 009 FR-RX52 (D-79): FULL = every table (folder, manual export, safety copies, Auto Backup); REPO = the data repo
 * snapshot, without the medication module — its six keys (016: + `medHunger`) are absent and the envelope says
 * `"scope":"repo"`.
 */
enum class BackupScope { FULL, REPO }
