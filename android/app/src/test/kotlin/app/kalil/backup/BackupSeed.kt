package app.kalil.backup

import app.kalil.core.day.DayStateKind
import app.kalil.core.model.AiStatus
import app.kalil.core.model.CheckInReason
import app.kalil.core.model.CoachNoteSource
import app.kalil.core.model.ExerciseUnit
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.Language
import app.kalil.core.model.MealSlot
import app.kalil.core.model.MeasureSource
import app.kalil.core.model.MessageOutcome
import app.kalil.core.model.MessageState
import app.kalil.core.model.MessageType
import app.kalil.core.model.MicroStatus
import app.kalil.core.model.NotificationIntensity
import app.kalil.core.model.ReminderType
import app.kalil.core.model.WorkoutType
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Mode
import app.kalil.core.target.Sex
import app.kalil.data.KalilDatabase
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

/** One representative row in every table (incl. a tombstone, Hebrew text, nulls and non-nulls). */
object BackupSeed {
    const val T = 1_762_500_000_000L

    suspend fun seed(db: KalilDatabase) {
        db.profileDao().upsert(
            ProfileEntity(
                createdAt = T,
                updatedAt = T,
                sex = Sex.MALE,
                birthYear = 1988,
                heightCm = 178.0,
                activityLevel = ActivityLevel.LIGHT,
                goalWeightKg = 80.0,
                paceKgPerWeek = 0.5,
                proteinTargetG = 140,
                manualTargetKcal = null,
                mode = Mode.LOSS,
                language = Language.HE,
                notificationIntensity = NotificationIntensity.INTENSE,
            ),
        )
        db.fastingConfigDao().upsert(
            FastingConfigEntity(
                createdAt = T,
                updatedAt = T,
                mode = FastingMode.INTERMITTENT,
                windowStartMin = 720,
                windowEndMin = 1200,
                preset = "16:8",
            ),
        )
        db.foodEntryDao().upsert(
            FoodEntryEntity(
                "e1",
                T,
                T + 1,
                null,
                T,
                420,
                "2026-11-07",
                MealSlot.LUNCH,
                FoodSource.PHOTO,
                "photos/2026/11/e1.jpg",
                AiStatus.CONFIRMED,
                false,
                "with friends",
            ),
        )
        db.foodEntryDao().upsert(
            FoodEntryEntity("e2", T, T + 9, T + 9, T, 420, "2026-11-07", MealSlot.SNACK, FoodSource.MANUAL),
        )
        db.foodItemDao().upsert(
            FoodItemEntity("i1", T, T, null, "e1", "שקשוקה", 300.0, 330.0, 18.0, 14.0, 22.0, ItemOrigin.AI, 0.7, "l1"),
        )
        db.foodItemDao().upsert(
            FoodItemEntity("i2", T, T + 9, T + 9, "e2", "Cookie", null, 120.5, 1.5, 16.0, 5.5, ItemOrigin.MANUAL),
        )
        db.libraryFoodDao().upsert(
            LibraryFoodEntity(
                "l1",
                T,
                T,
                null,
                "שקשוקה",
                "[\"shakshuka\"]",
                300.0,
                330.0,
                18.0,
                14.0,
                22.0,
                null,
                true,
                "[]",
                3,
                T,
                true,
            ),
        )
        db.waterEntryDao().upsert(WaterEntryEntity("w1", T, T, null, T, 420, "2026-11-07", 250))
        db.weightEntryDao().upsert(WeightEntryEntity("kg1", T, T, null, "2026-11-07", 92.4, MeasureSource.MANUAL))
        db.targetHistoryDao().upsert(
            TargetHistoryEntity("t1", T, T, null, "2026-11-01", 2540, 1990, 12, "Initial target", 1),
        )
        db.mealWindowDao().upsert(MealWindowEntity("mw1", T, T, null, "Lunch", MealSlot.LUNCH, 750, 840, 127))
        db.workoutPlanDao().upsert(WorkoutPlanEntity("wp1", T, T, null, 0b0010101, 1080, WorkoutType.RUN, 30))
        db.workoutLogDao().upsert(
            WorkoutLogEntity("wl1", T, T, null, "2026-11-07", WorkoutType.RUN, 35, 5200, "easy", MeasureSource.MANUAL),
        )
        db.microExerciseDao().upsert(MicroExerciseEntity("mx1", T, T, null, "Push-ups", 10, ExerciseUnit.REPS, true))
        db.microWorkoutLogDao().upsert(
            MicroWorkoutLogEntity("ml1", T, T, null, T, "2026-11-07", "mx1", 10, MicroStatus.DONE),
        )
        db.stepDayDao().upsert(StepDayEntity("s1", T, T, null, "2026-11-07", 7400))
        db.reminderConfigDao().upsert(
            ReminderConfigEntity("r1", T, T, null, ReminderType.WATER, true, "{\"everyMin\":90}", 1350, 420),
        )
        db.checkInDao().upsert(CheckInEntity("c1", T, T, null, T, CheckInReason.BORED, "e2"))
        db.dayStatusDao().upsert(DayStatusEntity("d1", T, T, null, "2026-11-07", true))
        db.fastLogDao().upsert(FastLogEntity("f1", T, T, null, T, T + 57_600_000, null, FastStatus.ACTIVE))
        db.claudeMessageDao().upsert(
            ClaudeMessageEntity(
                "m1",
                T,
                T,
                null,
                "2026-11-07T14:02-lunch-oil",
                MessageType.CORRECTION,
                title = "תיקון לארוחת הצהריים",
                bodyMd = "נראה שהאורז מוקפץ בשמן.",
                cardJson = "{\"kind\":\"diff\"}",
                deliverAt = T,
                expiresAt =
                    T + 1000,
                dedupeKey = "correction:e1",
                proposedChangeJson = "{\"op\":\"ADD_ITEM\"}",
                state = MessageState.NOTIFIED,
                notifiedAt = T,
                outcome = MessageOutcome.IGNORED,
            ),
        )
        db.weeklySummaryDao().upsert(
            WeeklySummaryEntity("ws1", T, T, null, "2026-11-01", "{\"avgKcal\":1900}", null, T),
        )
        db.coachNoteDao().upsert(
            CoachNoteEntity("cn1", T, T, null, CoachNoteSource.CLAUDE_REPO, "# Focus\nWater before lunch", T, "abc123"),
        )
        // DB v2 (002): a finished trip and a stored story.
        db.lifeModeDao().upsert(
            app.kalil.data.entity.LifeModeEntity(
                "lm1",
                T,
                T,
                null,
                app.kalil.core.layout.LifeMode.TRAVEL,
                "2026-10-20",
                "2026-10-23",
                null,
                "Eilat",
            ),
        )
        db.weeklyStoryDao().upsert(
            app.kalil.data.entity.WeeklyStoryEntity("st1", T, T, null, "2026-10-26", "{\"rough\":false}", null, T),
        )
    }

    /**
     * 008 (format 3, schema 4): what 1.7.0 adds — an estimate entry, a pending photo, a FASTED day, a PARTIAL day with
     * skips and the CLOSE_DAY reminder row. Kept apart from [seed] so the older fixtures' counts never change.
     */
    suspend fun seedV3(db: KalilDatabase) {
        db.foodEntryDao().upsert(
            FoodEntryEntity("e3", T, T + 2, null, T + 3, 420, "2026-11-08", MealSlot.LUNCH, FoodSource.ESTIMATE),
        )
        db.foodItemDao().upsert(
            FoodItemEntity(
                "i3",
                T,
                T + 2,
                null,
                "e3",
                "ארוחת צהריים · רגילה (בערך)",
                null,
                640.0,
                0.0,
                0.0,
                0.0,
                ItemOrigin.MANUAL,
            ),
        )
        db.foodEntryDao().upsert(
            FoodEntryEntity(
                "e4",
                T,
                T + 4,
                null,
                T + 5,
                420,
                "2026-11-08",
                MealSlot.DINNER,
                FoodSource.PHOTO,
                "photos/2026/11/e4.jpg",
                AiStatus.PENDING,
                claudeRef = "photo-k7q2xz",
            ),
        )
        db.dayStatusDao().upsert(
            DayStatusEntity("d2", T, T + 6, null, "2026-11-08", false, DayStateKind.PARTIAL, "BREAKFAST,SNACK"),
        )
        db.dayStatusDao().upsert(
            DayStatusEntity("d3", T, T + 7, null, "2026-11-09", true, DayStateKind.FASTED, "BREAKFAST,LUNCH,DINNER"),
        )
        db.reminderConfigDao().upsert(
            ReminderConfigEntity("r2", T, T, null, ReminderType.CLOSE_DAY, true, "{\"atMin\":1260}", 1350, 420),
        )
    }
}
