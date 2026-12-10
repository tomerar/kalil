package app.kalil.data

import androidx.room.Database
import androidx.room.RoomDatabase
import app.kalil.data.dao.CheckInDao
import app.kalil.data.dao.ClaudeMessageDao
import app.kalil.data.dao.CoachNoteDao
import app.kalil.data.dao.DayStatusDao
import app.kalil.data.dao.FastLogDao
import app.kalil.data.dao.FastingConfigDao
import app.kalil.data.dao.FoodEntryDao
import app.kalil.data.dao.FoodItemDao
import app.kalil.data.dao.LibraryFoodDao
import app.kalil.data.dao.MealWindowDao
import app.kalil.data.dao.MicroExerciseDao
import app.kalil.data.dao.MicroWorkoutLogDao
import app.kalil.data.dao.ProfileDao
import app.kalil.data.dao.ReminderConfigDao
import app.kalil.data.dao.StepDayDao
import app.kalil.data.dao.TargetHistoryDao
import app.kalil.data.dao.WaterEntryDao
import app.kalil.data.dao.WeeklySummaryDao
import app.kalil.data.dao.WeightEntryDao
import app.kalil.data.dao.WorkoutLogDao
import app.kalil.data.dao.WorkoutPlanDao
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

/**
 * Source of truth (Constitution I). Schema exported to android/app/schemas/ and committed.
 * Every version bump: Migration + MigrationTest (skill kalil-migration). NEVER use
 * fallbackToDestructiveMigration — see [KalilDatabaseFactory].
 */
@Database(
    version = KalilDatabase.VERSION,
    exportSchema = true,
    entities = [
        ProfileEntity::class, FastingConfigEntity::class, FoodEntryEntity::class, FoodItemEntity::class,
        LibraryFoodEntity::class, WaterEntryEntity::class, WeightEntryEntity::class, TargetHistoryEntity::class,
        MealWindowEntity::class, WorkoutPlanEntity::class, WorkoutLogEntity::class, MicroExerciseEntity::class,
        MicroWorkoutLogEntity::class, StepDayEntity::class, ReminderConfigEntity::class, CheckInEntity::class,
        DayStatusEntity::class, FastLogEntity::class, ClaudeMessageEntity::class, WeeklySummaryEntity::class,
        CoachNoteEntity::class, app.kalil.data.entity.LifeModeEntity::class,
        app.kalil.data.entity.WeeklyStoryEntity::class,
        // 009 (schema 5, D-81): the optional medication module — MedTables.ALL.
        app.kalil.data.entity.MedSettingsEntity::class, app.kalil.data.entity.MedicationEntity::class,
        app.kalil.data.entity.MedDoseEntity::class, app.kalil.data.entity.MedSideEffectEntity::class,
        app.kalil.data.entity.MedTaskEntity::class,
        // 016 (schema 7, D-126): hunger answers (module data).
        app.kalil.data.entity.MedHungerEntity::class,
        // 011 (schema 6, D-88): the device-only change journal.
        app.kalil.data.entity.ChangeJournalEntity::class,
    ],
)
abstract class KalilDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao

    abstract fun fastingConfigDao(): FastingConfigDao

    abstract fun foodEntryDao(): FoodEntryDao

    abstract fun foodItemDao(): FoodItemDao

    abstract fun libraryFoodDao(): LibraryFoodDao

    abstract fun waterEntryDao(): WaterEntryDao

    abstract fun weightEntryDao(): WeightEntryDao

    abstract fun targetHistoryDao(): TargetHistoryDao

    abstract fun mealWindowDao(): MealWindowDao

    abstract fun workoutPlanDao(): WorkoutPlanDao

    abstract fun workoutLogDao(): WorkoutLogDao

    abstract fun microExerciseDao(): MicroExerciseDao

    abstract fun microWorkoutLogDao(): MicroWorkoutLogDao

    abstract fun stepDayDao(): StepDayDao

    abstract fun reminderConfigDao(): ReminderConfigDao

    abstract fun checkInDao(): CheckInDao

    abstract fun dayStatusDao(): DayStatusDao

    abstract fun fastLogDao(): FastLogDao

    abstract fun claudeMessageDao(): ClaudeMessageDao

    abstract fun weeklySummaryDao(): WeeklySummaryDao

    abstract fun coachNoteDao(): CoachNoteDao

    abstract fun lifeModeDao(): app.kalil.data.dao.LifeModeDao

    abstract fun weeklyStoryDao(): app.kalil.data.dao.WeeklyStoryDao

    abstract fun medSettingsDao(): app.kalil.data.dao.MedSettingsDao

    abstract fun medicationDao(): app.kalil.data.dao.MedicationDao

    abstract fun medDoseDao(): app.kalil.data.dao.MedDoseDao

    abstract fun medSideEffectDao(): app.kalil.data.dao.MedSideEffectDao

    abstract fun medTaskDao(): app.kalil.data.dao.MedTaskDao

    abstract fun medHungerDao(): app.kalil.data.dao.MedHungerDao

    abstract fun changeJournalDao(): app.kalil.data.dao.ChangeJournalDao

    companion object {
        const val VERSION = 7
        const val NAME = "kalil.db"
    }
}
