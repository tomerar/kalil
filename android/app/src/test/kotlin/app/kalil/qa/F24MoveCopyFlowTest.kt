package app.kalil.qa

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.food.UndoEvent
import app.kalil.ui.eventually
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.scrollTo
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T409 F24 Move / copy / repeat on screen (004 US-L3, US-L4): Today's real view model on the test database (Sat
 * 2026-11-07 13:00 Bangkok), real long-press and taps; P10 budgets counted as performed actions. Cases already proven
 * elsewhere carry their case ID in place (T405SelectionModeTest, T406MoveCopyTargetsTest, T407RelogTest, …).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F24MoveCopyFlowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun row(name: String) = compose.scrollTo(name).let { compose.onNodeWithText(name) }

    private fun bar(label: String) = compose.onNode(hasText(label) and !hasAnyAncestor(isDialog()))

    @Test
    fun `F24_G1 P10 one item to Dinner by selection - hold, Move, Dinner = 3 actions, one Undo puts it back`() {
        val toast = rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        with(rig) {
            row("Toast").hold()
            bar("Move").tap()
            compose.onNode(hasText("Dinner") and hasAnyAncestor(isDialog())).tap()
        }
        until { rig.live().single().entry.mealSlot == MealSlot.DINNER }
        assertThat(rig.taps).isAtMost(3)
        assertThat(rig.taps).isEqualTo(3)
        until { rig.lastUndo() is UndoEvent.Moved }
        runBlocking { rig.food.undo(rig.lastUndo()!!) }
        assertThat(rig.live().single().entry.id).isEqualTo(toast)
        assertThat(rig.live().single().entry.mealSlot).isEqualTo(MealSlot.BREAKFAST)
    }

    @Test
    fun `F24_I1 process death in selection mode - Today comes back with no selection and nothing moved`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        rig.log("Egg", 80.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        with(rig) {
            row("Toast").hold()
            row("Egg").tap()
        }
        compose.onNodeWithText("2 selected").assertExists()
        bar("Move").performClick() // the picker opens; the system kills the app before a target is chosen
        val before = rig.live().map { it.entry.id to it.entry.mealSlot }
        // The process dies: the selection lives only in the view model, a new one starts empty.
        val again = rig.newVm()
        try {
            val selection = runBlocking { again.selection.first() }
            assertThat(selection).isEmpty()
            assertThat(rig.live().map { it.entry.id to it.entry.mealSlot }).isEqualTo(before)
            assertThat(before.map { it.second }.toSet()).containsExactly(MealSlot.BREAKFAST)
        } finally {
            again.viewModelScope.cancel()
        }
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F24_U1 Hebrew - the hints come once, the FAB hides while selecting, Back exits selection`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        compose.scrollTo("טיפ: החלק ארוחה ימינה", substring = true) // FT-18: names the direction
        compose.onNodeWithText("הבנתי").performClick()
        compose.scrollTo("טיפ: לחץ לחיצה ארוכה", substring = true) // the long-press hint, once
        compose.onNodeWithText("הבנתי").performClick()
        until { runBlocking { rig.settings.current().gestureHint } == null }
        // T481 (flake under the Roborazzi run): the screen follows the stored setting a moment later — wait for what
        // the owner sees, not only for the store, before asserting the hint is gone.
        until { compose.onAllNodesWithText("הבנתי").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("הבנתי").assertDoesNotExist()
        compose.onNodeWithContentDescription("רשום משהו").assertExists()
        with(rig) { row("Toast").hold() }
        compose.onNodeWithText("1 נבחר").assertExists()
        compose.onNodeWithContentDescription("רשום משהו").assertDoesNotExist() // FAB hidden while selecting
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        until { rig.vm.selection.value.isEmpty() }
        compose.onNodeWithContentDescription("רשום משהו").assertExists()
    }
}
