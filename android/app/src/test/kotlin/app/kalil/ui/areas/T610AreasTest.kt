package app.kalil.ui.areas

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Area
import app.kalil.core.journal.Kind
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.repo.WeightRepository
import app.kalil.data.repo.WriteClock
import app.kalil.ui.eventually
import app.kalil.ui.movement.MovementUi
import app.kalil.ui.progress.ProgressUiState
import app.kalil.ui.progress.WeighInsViewModel
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 011 T610 (FR-H11, ux §5, A-26): the Weight and Movement areas — each a screen with 🕒 „שינויים“; a weigh-in row
 * opens its editor whose „מחק“ is one journaled change; „+ אימון“ opens the workout dialog.
 */
@RunWith(AndroidJUnit4::class)
class T610AreasTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)

    @After fun close() = t.close()

    /** QA-21: a repository write from the test, run off Main while Main keeps idling (so the app's own work ends). */
    private fun <T> offMain(block: suspend () -> T): T {
        val job = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).async { block() }
        compose.eventually { job.isCompleted }
        return runBlocking { job.await() }
    }

    @Test
    fun `T610 Weight area - a weigh-in opens its editor, Delete is journaled, Changes is one tap`() {
        val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock, stamps, changes)
        val row = runBlocking { weights.logForDay("2026-11-05", 90.4) }
        val vm = WeighInsViewModel(weights)
        var opened = 0
        var weighed: Double? = null
        compose.setContent {
            val rows by vm.rows.collectAsStateWithLifecycle()
            KalilTheme {
                WeightAreaScreen(ProgressUiState(), rows, {}, { opened++ }, { weighed = it }, vm::edit, vm::delete)
            }
        }
        compose.onNodeWithContentDescription("Changes").performClick()
        assertThat(opened).isEqualTo(1)
        compose.waitUntilAtLeastOneExists(hasText("90.4 kg", substring = true), 10_000)
        compose.onNodeWithText("90.4 kg", substring = true).performClick() // 1: the row opens its editor
        compose.onNodeWithTag("weight_delete").performClick() // 2: „מחק“
        compose.eventually { runBlocking { t.db.weightEntryDao().get(row.id) }?.deletedAt != null }
        val groups = runBlocking { t.db.changeJournalDao().all() }.groupBy { it.groupId }.values
        assertThat(groups.count { it.first().kind == Kind.DELETE && it.first().area == Area.WEIGHT }).isEqualTo(1)
        compose.onNodeWithText("Weigh in").performClick() // „שקילה“ opens the 1.8 weight dialog
        compose.waitUntilAtLeastOneExists(hasText("Save"), 10_000)
        assertThat(weighed).isNull()
    }

    /**
     * D21 (R4): a weigh-in deleted in the Weight area, then a new weigh-in the same day — the delete's Restore in
     * „שינויים“ says it was changed since and writes nothing: one live weigh-in a day.
     */
    @Test
    fun `D21 R4 in the Weight area - Restore of a deleted weigh-in after a new one says so, one weigh-in stays`() {
        val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock, stamps, changes)
        val old = runBlocking { weights.logToday(82.0) }
        val vm = WeighInsViewModel(weights)
        val sheet = app.kalil.ui.changes.ChangesViewModel(
            app.kalil.data.journal.ChangeJournalRepository(t.db, changes),
            t.dayClock,
        ).also { it.tapWindowMs = 0 }
        var inChanges by androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            KalilTheme {
                if (inChanges) {
                    val ui by sheet.state.collectAsStateWithLifecycle()
                    ui?.let { app.kalil.ui.changes.ChangesContent(it, sheet, onOpenRecentlyDeleted = {}) }
                } else {
                    val rows by vm.rows.collectAsStateWithLifecycle()
                    WeightAreaScreen(ProgressUiState(), rows, {}, { inChanges = true }, {}, vm::edit, vm::delete)
                }
            }
        }
        compose.waitUntilAtLeastOneExists(hasText("82", substring = true), 10_000)
        compose.onAllNodes(hasText("82", substring = true) and androidx.compose.ui.test.hasClickAction())[0]
            .performClick() // its editor
        compose.onNodeWithTag("weight_delete").performClick()
        compose.eventually { runBlocking { t.db.weightEntryDao().get(old.id) }?.deletedAt != null }
        // QA-21 (the gate's 15-min hang): the Delete's coroutine still holds the repository's write lock after its
        // commit until it resumes on Main; a runBlocking write here blocked Main and waited for that lock forever.
        val fresh = offMain { weights.logToday(81.6) } // weighed again
        val before = runBlocking { t.db.changeJournalDao().count() }
        compose.onNodeWithContentDescription("Changes").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Restore"), 10_000)
        compose.onNodeWithText("Restore").performClick()
        compose.waitUntilAtLeastOneExists(hasText("can’t be undone here", substring = true), 10_000)
        assertThat(runBlocking { t.db.changeJournalDao().count() }).isEqualTo(before)
        val live = runBlocking { t.db.weightEntryDao().all() }.filter { it.deletedAt == null }
        assertThat(live.map { it.id }).containsExactly(fresh.id)
        assertThat(live.single().kg).isEqualTo(81.6)
    }

    @Test
    fun `T610 Movement area - Changes and + Workout`() {
        var opened = 0
        compose.setContent {
            KalilTheme { MovementAreaScreen(MovementUi(), {}, { opened++ }, {}) { _, _, _, _ -> } }
        }
        compose.onNodeWithContentDescription("Changes").performClick()
        assertThat(opened).isEqualTo(1)
        // 014 FR-V23: the taller area header (back 48, 24 dp to the content) puts the button below the fold here.
        compose.onNodeWithTag(AREA_LIST_TAG).performScrollToNode(hasText("+ Workout"))
        compose.onNodeWithText("+ Workout").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Save"), 10_000)
    }
}
