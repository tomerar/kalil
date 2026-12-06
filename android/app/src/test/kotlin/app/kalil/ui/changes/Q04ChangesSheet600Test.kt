package app.kalil.ui.changes

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.ChangeGroups
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.WriteClock
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Q04 (1.9.1 finish, Phase 5): „שינויים“ with 600 changes in one day stays light — the day's rows are built in well
 * under 100 ms, only the rows on screen are composed, and the end of the list (the oldest change and the 30-day line)
 * is reached by scrolling. Frame times on the phone are a device step (ops/manual-tests.md › Q04).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class Q04ChangesSheet600Test {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val journal = ChangeJournalRepository(t.db, changes)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)

    /** QA-23: every view model this test builds, stopped before the database closes (TestDbCloseTest). */
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    @After fun close() {
        app.kalil.ui.today.stopViewModels(made)
        t.close()
    }

    @Test
    fun `Q04 600 changes in a day - built under 100 ms, only the visible rows composed, the end reachable`() {
        runBlocking {
            repeat(GROUPS) {
                t.advance(1_000L)
                food.logDrink(DrinkRequest("water", 100 + it % 50, "Water"))
            }
        }
        assertThat(runBlocking { t.db.changeJournalDao().all() }.map { it.groupId }.toSet()).hasSize(GROUPS)

        // What the view model does on each journal change: read the groups, then build the day's rows and the days.
        fun build(): Long {
            val started = System.nanoTime()
            val groups = runBlocking { journal.groups().first() }
            val metas = groups.map { it.meta }
            val rows = ChangeGroups.sheet(metas, "2026-11-07", false, null, false)
            ChangeGroups.days(metas)
            assertThat(rows).hasSize(GROUPS)
            return (System.nanoTime() - started) / 1_000_000
        }
        assertThat(build()).isLessThan(COLD_BUDGET_MS) // the first, with class loading and JIT
        assertThat((1..3).minOf { build() }).isLessThan(BUDGET_MS)
        val vm = ChangesViewModel(journal, t.dayClock).also { made += it }
        compose.eventually { vm.state.value?.rows?.size == GROUPS }
        compose.setContent {
            KalilTheme {
                val ui by vm.state.collectAsState()
                ui?.let { ChangesContent(it, vm, onOpenRecentlyDeleted = {}) }
            }
        }
        compose.eventually { compose.onAllNodes(hasText("Remove")).fetchSemanticsNodes().isNotEmpty() }
        // A lazy list: a screenful of rows, never 600.
        assertThat(compose.onAllNodes(hasText("Remove")).fetchSemanticsNodes().size).isLessThan(30)
        val list = hasScrollToNodeAction() and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        compose.onNode(list).performScrollToNode(hasText("Changes are kept for 30 days"))
        compose.onNode(hasText("Changes are kept for 30 days")).assertExists()
        assertThat(compose.onAllNodes(hasText("Remove")).fetchSemanticsNodes().size).isLessThan(30)
    }

    private companion object {
        const val GROUPS = 600
        const val COLD_BUDGET_MS = 1_000L
        const val BUDGET_MS = 100L
    }
}
