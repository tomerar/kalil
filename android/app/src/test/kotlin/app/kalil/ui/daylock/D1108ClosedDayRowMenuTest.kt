package app.kalil.ui.daylock

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.day.DayStateKind
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.DayStatusRepository
import app.kalil.ui.eventually
import app.kalil.ui.today.TodayRig
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 011 drift D11-08 (owner 2026-12-04, D-94): a closed day's meal ⋮ shows only „פתח מחדש כדי לערוך“ and „העתק להיום“
 * (the copy is hidden when the closed day is today). No edit, move, copy-to-another-day, duplicate or delete until the
 * day is reopened — in the menu and in TalkBack's actions; a tap opens the same short menu, never the editor.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class D1108ClosedDayRowMenuTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val today = "2026-11-07"
    private val yesterday = "2026-11-06"

    @After fun close() = rig.close()

    private fun days() = DayStatusRepository(rig.t.db.dayStatusDao(), rig.t.dayClock, changes = rig.food.changes)

    private fun s(id: Int) = ctx.getString(id)

    private val forbidden = listOf(
        R.string.action_edit,
        R.string.action_move,
        R.string.action_copy,
        R.string.action_duplicate,
        R.string.action_delete,
    )

    private fun customActions(name: String) = compose.onNodeWithText(name).fetchSemanticsNode().config
        .getOrElse(androidx.compose.ui.semantics.SemanticsActions.CustomActions) { emptyList() }.map { it.label }

    @Test
    fun `today closed - the row menu offers only Reopen to edit, and it reopens the day`() {
        rig.log("Toast", 250.0, MealSlot.BREAKFAST)
        runBlocking { days().setState(today, DayStateKind.COMPLETE) }
        var opened = 0
        compose.setContent { rig.Food(onOpenEntry = { opened++ }) }
        compose.eventually { !rig.vm.state.value.loading && rig.vm.state.value.dayComplete }
        assertThat(customActions("Toast")).containsExactly(s(R.string.locked_reopen_to_edit))
        compose.onNodeWithContentDescription(ctx.getString(R.string.cd_more_options, "Toast")).performClick()
        compose.onNodeWithText(s(R.string.locked_reopen_to_edit)).assertExists()
        compose.onAllNodesWithText(s(R.string.copy_meal_today)).assertCountEquals(0) // the closed day is today
        forbidden.forEach { compose.onAllNodesWithText(s(it)).assertCountEquals(0) }
        compose.onNodeWithText(s(R.string.locked_reopen_to_edit)).performClick()
        compose.eventually { runBlocking { days().get(today)?.state } == null }
        assertThat(opened).isEqualTo(0)
    }

    @Test
    fun `a tap on a closed day's row opens the short menu, never the editor`() {
        rig.log("Toast", 250.0, MealSlot.BREAKFAST)
        runBlocking { days().setState(today, DayStateKind.PARTIAL) }
        var opened = 0
        compose.setContent { rig.Food(onOpenEntry = { opened++ }) }
        compose.eventually { !rig.vm.state.value.loading && rig.vm.state.value.dayComplete }
        compose.onNodeWithText("Toast").performClick()
        compose.onNodeWithText(s(R.string.locked_reopen_to_edit)).assertExists()
        assertThat(opened).isEqualTo(0)
    }

    @Test
    fun `a closed past day - Reopen to edit and Copy to today, and the copy lands in today's same meal`() {
        rig.log("Soup", 300.0, MealSlot.LUNCH, day = yesterday)
        runBlocking { days().setState(yesterday, DayStateKind.COMPLETE) }
        compose.setContent { rig.Food() }
        compose.eventually { !rig.vm.state.value.loading }
        rig.vm.previousDay()
        compose.eventually { rig.vm.state.value.day == yesterday && rig.vm.state.value.dayComplete }
        compose.waitForIdle()
        assertThat(customActions("Soup"))
            .containsExactly(s(R.string.locked_reopen_to_edit), s(R.string.copy_meal_today))
        compose.onNodeWithContentDescription(ctx.getString(R.string.cd_more_options, "Soup")).performClick()
        forbidden.forEach { compose.onAllNodesWithText(s(it)).assertCountEquals(0) }
        // The header's „העתק להיום“ is a TextButton; the menu's item is the second node with that text.
        compose.onAllNodesWithText(s(R.string.copy_meal_today)).let { nodes ->
            nodes.fetchSemanticsNodes().last().let { node ->
                compose.onNode(androidx.compose.ui.test.SemanticsMatcher("menu copy") { it.id == node.id })
                    .performClick()
            }
        }
        compose.eventually { rig.live(today).any { it.entry.mealSlot == MealSlot.LUNCH } }
        assertThat(runBlocking { days().get(yesterday)?.state }).isEqualTo(DayStateKind.COMPLETE)
        assertThat(rig.live(yesterday)).hasSize(1)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `Hebrew - the menu speaks his language`() {
        assertThat(s(R.string.locked_reopen_to_edit)).isEqualTo("פתח מחדש כדי לערוך")
        assertThat(s(R.string.copy_meal_today)).isEqualTo("העתק להיום")
    }
}
