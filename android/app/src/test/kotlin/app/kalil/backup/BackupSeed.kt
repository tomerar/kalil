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
        // D-94 (T612a): a ≤ 1.6 complete mark on an earlier day — today stays open, so the seed never locks food.
        db.dayStatusDao().upsert(DayStatusEntity("d1", T, T, null, "2026-09-01", true))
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

    /**
     * v4 (1.8.0, 009): the medication module — invented names only („תרופה לדוגמה“, „כדור לדוגמה“, dose „כפי שנרשם“),
     * a dose change, every status incl. a tombstone, a severe symptom, an OTHER symptom with a note, dated and undated
     * tasks, an off range, and walking minutes on a step day.
     */
    suspend fun seedV4(db: KalilDatabase) {
        db.medSettingsDao().upsert(
            app.kalil.data.entity.MedSettingsEntity(
                createdAt = T,
                updatedAt = T + 10,
                enabled = true,
                enabledAt = T,
                introSeenAt = T + 1,
                lastSummaryTo = "2026-11-30",
                summaryOffers = "week4",
                offRangesJson = "[{\"from\":${T + 100},\"to\":${T + 200}}]",
            ),
        )
        db.medicationDao().upsertAll(
            listOf(
                app.kalil.data.entity.MedicationEntity(
                    "med1",
                    T,
                    T + 11,
                    null,
                    "תרופה לדוגמה",
                    app.kalil.core.med.MedForm.INJECTION,
                    app.kalil.core.med.MedSchedule.WEEKLY,
                    4,
                    18 * 60,
                    "כפי שנרשם",
                    "[{\"fromDay\":\"2026-11-12\",\"text\":\"כפי שנרשם\"}]",
                    "לפי העלון",
                    "https://example.org/leaflet",
                    "2026-11-01",
                    null,
                    "ARM_L,ARM_R",
                    true,
                    0,
                    0,
                ),
                app.kalil.data.entity.MedicationEntity(
                    "med2",
                    T,
                    T + 12,
                    null,
                    "Example pill",
                    app.kalil.core.med.MedForm.PILL,
                    app.kalil.core.med.MedSchedule.DAILY,
                    null,
                    8 * 60,
                    "as prescribed",
                    "[]",
                    null,
                    null,
                    "2026-11-01",
                    "2026-11-20",
                    "",
                    false,
                    1,
                    1,
                ),
            ),
        )
        db.medDoseDao().upsertAll(
            listOf(
                app.kalil.data.entity.MedDoseEntity(
                    "dose-med1-2026-11-05",
                    T,
                    T + 13,
                    null,
                    "med1",
                    "2026-11-05",
                    T + 2,
                    T + 3,
                    app.kalil.core.med.DoseStatus.TAKEN,
                    "כפי שנרשם",
                    app.kalil.core.med.InjectionSite.ABDOMEN_R,
                ),
                app.kalil.data.entity.MedDoseEntity(
                    "dose-med1-2026-11-12",
                    T,
                    T + 14,
                    null,
                    "med1",
                    "2026-11-12",
                    T + 4,
                    null,
                    app.kalil.core.med.DoseStatus.SKIPPED,
                    "כפי שנרשם",
                    note = "הערה",
                ),
                app.kalil.data.entity.MedDoseEntity(
                    "dose-med2-2026-11-06",
                    T,
                    T + 15,
                    T + 16,
                    "med2",
                    "2026-11-06",
                    T + 5,
                    T + 6,
                    app.kalil.core.med.DoseStatus.TAKEN,
                    "as prescribed",
                ),
            ),
        )
        db.medSideEffectDao().upsertAll(
            listOf(
                app.kalil.data.entity.MedSideEffectEntity(
                    "se-2026-11-06-NAUSEA",
                    T,
                    T + 17,
                    null,
                    "2026-11-06",
                    T + 7,
                    app.kalil.core.med.Symptom.NAUSEA,
                    app.kalil.core.med.Severity.SEVERE,
                ),
                app.kalil.data.entity.MedSideEffectEntity(
                    "se-other-1",
                    T,
                    T + 18,
                    null,
                    "2026-11-07",
                    T + 8,
                    app.kalil.core.med.Symptom.OTHER,
                    app.kalil.core.med.Severity.MILD,
                    "משהו אחר",
                ),
            ),
        )
        db.medTaskDao().upsertAll(
            listOf(
                app.kalil.data.entity.MedTaskEntity(
                    "task1",
                    T,
                    T + 19,
                    null,
                    app.kalil.core.med.MedTaskKind.FOLLOW_UP,
                    null,
                    "2026-12-15",
                    1,
                    9 * 60,
                    null,
                    null,
                ),
                app.kalil.data.entity.MedTaskEntity(
                    "task2",
                    T,
                    T + 20,
                    null,
                    app.kalil.core.med.MedTaskKind.RENEWAL,
                    "חידוש",
                    null,
                    null,
                    null,
                    3,
                    T + 21,
                ),
            ),
        )
        db.stepDayDao().upsert(StepDayEntity("s-v4", T, T + 22, null, "2026-11-09", 9000, walkMinutes = 34))
    }

    /**
     * v5 (1.9.7, 016): the schema-7 module fields — an ingredient, mg on the medication and on one dose, the evening
     * notice moved, a supply count, and hunger answers (one tombstoned). Invented values only.
     */
    suspend fun seedV5(db: KalilDatabase) {
        db.medicationDao().get("med1")?.let {
            db.medicationDao().upsert(
                it.copy(
                    updatedAt = T + 30,
                    ingredient = app.kalil.core.med.Ingredient.TIRZEPATIDE,
                    doseMg = 2.5,
                    eveMin = 19 * 60 + 30,
                    supplyPerPack = 4,
                    supplyCount = 3,
                    supplySetAt = T + 1,
                ),
            )
        }
        db.medDoseDao().get("dose-med1-2026-11-05")?.let {
            db.medDoseDao().upsert(it.copy(updatedAt = T + 31, doseMg = 2.5))
        }
        db.medHungerDao().upsertAll(
            listOf(
                app.kalil.data.entity.MedHungerEntity("hunger-2026-11-08", T, T + 32, null, "2026-11-08", 6),
                app.kalil.data.entity.MedHungerEntity("hunger-2026-11-09", T, T + 33, T + 33, "2026-11-09", 0),
            ),
        )
    }
}
