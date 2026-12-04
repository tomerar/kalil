package app.kalil.ui.progress

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Area
import app.kalil.core.journal.Kind
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.journal.RevertResult
import app.kalil.data.repo.WeightRepository
import app.kalil.data.repo.WriteClock
import app.kalil.movement.MovementRepository
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 011 T604, owner clarification 2026-12-04 #2 (A-27, round 5 Q4): Progress has no trash icon, but a weigh-in and a
 * workout are still deleted from inside their editor — one tap to open, „מחק“ — and that delete is a journaled change
 * the bar's „בטל“ reverts.
 */
@RunWith(AndroidJUnit4::class)
class T604DeleteFromEditorTest {
    @get:org.junit.Rule val compose = createComposeRule()

    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)

    @After fun close() = t.close()

    private fun groups() = runBlocking { t.db.changeJournalDao().all() }.groupBy { it.groupId }.values

    @Test
    fun `A-27 a weigh-in is deleted from its editor - one journaled group, and Undo brings it back`() {
        val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock, stamps, changes)
        val row = runBlocking { weights.logToday(84.2) }
        // The sheet's editor, with the view model's delete (the sheet's wiring is pinned below).
        val vm = WeighInsViewModel(weights)
        compose.setContent {
            KalilTheme {
                app.kalil.ui.components.WeightDialog(
                    initial = row.kg,
                    referenceKg = null,
                    onDismiss = {},
                    onDelete = { vm.delete(row.id) },
                ) {}
            }
        }
        compose.onNodeWithTag("weight_delete").performClick() // „מחק“
        compose.eventually { runBlocking { t.db.weightEntryDao().get(row.id) }?.deletedAt != null }
        val delete = groups().single { it.first().kind == Kind.DELETE }
        assertThat(delete.first().area).isEqualTo(Area.WEIGHT)
        assertThat(
            runBlocking {
                changes.revert(delete.first().groupId)
            },
        ).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(runBlocking { t.db.weightEntryDao().get(row.id) }!!.deletedAt).isNull()
    }

    @Test
    fun `A-27 a workout is deleted from its editor - one journaled group, and Undo brings it back`() {
        val movement = MovementRepository(t.db, t.dayClock, stamps, changes)
        val id = runBlocking { movement.logWorkout(app.kalil.core.model.WorkoutType.WALK, 30, null, null) }
        val workout = runBlocking { t.db.workoutLogDao().get(id) }!!
        val summary = app.kalil.movement.MovementSummary(
            app.kalil.core.habits.Adherence(1, 3),
            0,
            null,
            true,
            0,
            null,
        )
        compose.setContent {
            KalilTheme {
                app.kalil.ui.movement.WorkoutsCard(
                    app.kalil.ui.movement.MovementUi(summary = summary, recent = listOf(workout)),
                    onDelete = { runBlocking { movement.deleteWorkout(it) } },
                )
            }
        }
        compose.onNodeWithText("Walk").performClick() // 1: open the workout
        compose.onNodeWithTag("workout_delete").performClick() // 2: „מחק“
        compose.eventually { runBlocking { t.db.workoutLogDao().get(id) }?.deletedAt != null }
        val delete = groups().single { it.first().kind == Kind.DELETE }
        assertThat(delete.first().area).isEqualTo(Area.MOVEMENT)
        assertThat(
            runBlocking {
                changes.revert(delete.first().groupId)
            },
        ).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(runBlocking { t.db.workoutLogDao().get(id) }!!.deletedAt).isNull()
    }

    @Test
    fun `A-27 the weigh-ins sheet opens this editor with its delete`() {
        val sheet = java.io.File("src/main/kotlin/app/kalil/ui/progress/WeighInsSheet.kt").readText()
        assertThat(sheet).contains("WeightDialog(")
        assertThat(sheet).contains("viewModel.delete(row.id)")
        assertThat(sheet).doesNotContain("IconButton")
    }
}
