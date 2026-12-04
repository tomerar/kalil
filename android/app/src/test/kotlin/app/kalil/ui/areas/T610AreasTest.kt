package app.kalil.ui.areas

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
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

    @Test
    fun `F64_G1 Weight area - a weigh-in opens its editor, Delete is journaled, Changes is one tap`() {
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

    @Test
    fun `F64_G2 Movement area - Changes and + Workout`() {
        var opened = 0
        compose.setContent {
            KalilTheme { MovementAreaScreen(MovementUi(), {}, { opened++ }, {}) { _, _, _, _ -> } }
        }
        compose.onNodeWithContentDescription("Changes").performClick()
        assertThat(opened).isEqualTo(1)
        compose.onNodeWithText("+ Workout").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Save"), 10_000)
    }
}
