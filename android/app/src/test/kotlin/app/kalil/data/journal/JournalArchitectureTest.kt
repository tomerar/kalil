package app.kalil.data.journal

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * 011 T603 (A-4, R61): one writer. The journaled tables' DAOs are written only from the files whose writes run inside
 * `ChangeWriter.change` (the runtime probe in [T603ChangeWriterTest] proves the paths), plus restore, the Room
 * declarations and the onboarding/settings meal windows (settings, A-24). The journal stays device-only: the coach
 * context, the data repo, widgets and diagnostics never read it.
 */
class JournalArchitectureTest {
    private val root = File("src/main/kotlin/app/kalil")
    private val sources = root.walkTopDown().filter {
        it.extension == "kt"
    }.associateBy { it.relativeTo(root).invariantSeparatorsPath }

    private val daos = "foodEntryDao|foodItemDao|libraryFoodDao|waterEntryDao|weightEntryDao|workoutLogDao|" +
        "microWorkoutLogDao|dayStatusDao|checkInDao|medDoseDao|medSideEffectDao|medTaskDao|mealWindowDao"
    private val chainedWrite = Regex("""($daos)\(\)\s*\.\s*(upsert|upsertAll|insertIfAbsent|clear|delete\w*)\b""")

    /** R14: a DAO held rather than called at once (`val d = db.foodEntryDao(); d.upsert(…)`). */
    private val heldDao = Regex("""($daos)\(\)(?!\s*\??\.\s*\w+\s*\()""")
    private val daoType = Regex(
        """\b(FoodEntryDao|FoodItemDao|LibraryFoodDao|WaterEntryDao|WeightEntryDao|WorkoutLogDao|""" +
            """MicroWorkoutLogDao|""" +
            """DayStatusDao|CheckInDao|MedDoseDao|MedSideEffectDao|MedTaskDao|MealWindowDao)\b""",
    )

    /** Repositories: every user-visible write inside `ChangeWriter.change` (each holds a writer). */
    private val repositories = setOf(
        "data/repo/FoodRepository.kt",
        "data/repo/BodyRepositories.kt",
        "movement/MovementRepository.kt",
        "habits/HabitsRepository.kt",
        "med/MedicationRepository.kt",
    )

    /** Steps run only inside FoodRepository's change; restore; Room; settings-only meal windows (A-24). */
    private val others = setOf(
        "data/repo/FoodFastStep.kt",
        "data/repo/FoodDrinkStep.kt",
        "food/LibraryRepository.kt",
        "backup/BackupSerializer.kt",
        "backup/RestoreService.kt",
        "data/KalilDatabase.kt",
        "data/dao/Daos.kt",
        "data/dao/MedDaos.kt",
        "di/DatabaseModule.kt",
        "ui/onboarding/DaySetupStep.kt",
        "ui/onboarding/SetupViewModel.kt",
        // Reads the meal windows for the meal-move card; the answer is written by HabitsRepository.moveWindow (A-24).
        "ui/today/TodayViewModel.kt",
    )

    @Test
    fun `A-4 journaled tables are written only by the change-writing repositories, their steps and restore`() {
        val writers = sources.filterValues {
            val text = it.readText()
            chainedWrite.containsMatchIn(text) || heldDao.containsMatchIn(text) || daoType.containsMatchIn(text)
        }.keys
        assertWithMessage("write through a repository that journals its change (A-4)")
            .that(writers - repositories - others).isEmpty()
        repositories.forEach { path ->
            assertWithMessage(
                "$path holds a ChangeWriter",
            ).that(sources.getValue(path).readText()).contains("ChangeWriter")
        }
        assertWithMessage("FoodRepository's write {} is a change")
            .that(sources.getValue("data/repo/FoodRepository.kt").readText()).contains("return changes.change {")
    }

    @Test
    fun `A-4 the rule catches a direct write`() {
        assertWithMessage("chained").that(chainedWrite.containsMatchIn("db.waterEntryDao().upsert(w)")).isTrue()
        assertWithMessage("injected").that(daoType.containsMatchIn("private val dao: MedTaskDao,")).isTrue()
        assertWithMessage(
            "a read is fine",
        ).that(chainedWrite.containsMatchIn("db.weightEntryDao().forDay(d)")).isFalse()
        assertWithMessage("held in a local (R14)")
            .that(heldDao.containsMatchIn("val d = db.foodEntryDao()\n        d.upsert(e)")).isTrue()
        assertWithMessage("a chained or null-safe read is not held")
            .that(heldDao.containsMatchIn("db.foodEntryDao().forDay(d) + db?.foodEntryDao()?.since(1)")).isFalse()
    }

    @Test
    fun `A-4 the journal never leaves the device - coach, data repo, widgets and diagnostics don't read it`() {
        val readers = sources.filter { (path, file) ->
            (
                path == "coach/CoachContextLoader.kt" ||
                    path == "sync/DataRepoExporter.kt" ||
                    path.startsWith("widget/") ||
                    path.startsWith("diagnostics/")
            ) &&
                file.readText().let { it.contains("changeJournalDao") || it.contains("ChangeJournal") }
        }.keys
        assertWithMessage("device-only journal (FR-H44)").that(readers).isEmpty()
    }

    @Test
    fun `A-5 notification receivers, the widget and the tile set their change source`() {
        listOf(
            "notify/ReminderActionReceiver.kt",
            "notify/MedActionReceiver.kt",
            "notify/ClaudeActionReceiver.kt",
            "movement/MovementAlarms.kt",
            "habits/FastingAlarms.kt",
            "widget/Widgets.kt",
            "widget/WaterTileService.kt",
            "health/HealthConnectWeights.kt",
            "health/HealthConnectWorkouts.kt", // 012 FR-W10
        ).forEach { path ->
            assertWithMessage(path).that(sources.getValue(path).readText()).contains("ChangeSource(")
        }
    }
}
