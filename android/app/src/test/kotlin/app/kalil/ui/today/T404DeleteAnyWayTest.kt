package app.kalil.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.food.UndoEvent
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T404 Delete any way (US-L2, G22) and the G20 Undo snackbar: the ⋮ row menu with its TalkBack twins, Undo with no
 * confirm. 011 T604 (FR-H50): no swipe deletes, and the one-time swipe/long-press hints are gone. P10: delete one
 * item = 1 (+ undo); move an item to another meal ≤ 3.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T404DeleteAnyWayTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun row(name: String) = compose.scrollTo(name).let { compose.onNodeWithText(name) }

    private fun swipeTowardStart(rtl: Boolean, name: String) = row(name).performTouchInput {
        if (rtl) swipeRight(startX = left + 8f, endX = right - 8f) else swipeLeft(startX = right - 8f, endX = left + 8f)
    }

    @Test
    fun `011 T604 FR-H50 a full swipe deletes nothing, in either direction, LTR and RTL`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        swipeTowardStart(rtl = false, "Toast")
        swipeTowardStart(rtl = true, "Toast")
        compose.waitForIdle()
        assertThat(rig.live()).hasSize(1)
        assertThat(rig.lastUndo()).isNull()
    }

    @Test
    fun `011 T604 FR-H50 LayoutDirection Rtl - the bare row has no swipe delete`() {
        var deleted = 0
        compose.setContent {
            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides LayoutDirection.Rtl,
            ) {
                KalilTheme {
                    app.kalil.ui.components.EntryRow("Toast", 160, 6, 30, 2, onDelete = { deleted++ })
                }
            }
        }
        compose.onNodeWithText("Toast").performTouchInput { swipeLeft(startX = right - 8f, endX = left + 8f) }
        compose.onNodeWithText("Toast").performTouchInput { swipeRight(startX = left + 8f, endX = right - 8f) }
        compose.waitForIdle()
        assertThat(deleted).isEqualTo(0)
    }

    @Test
    fun `F23_U1 T404 P8 the row menu offers Edit, Move, Copy, Duplicate, Delete - Delete takes 2 actions with Undo`() {
        val id = rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        var opened: String? = null
        compose.setContent { rig.Today(onOpenEntry = { opened = it.id }) }
        row("Toast")
        compose.onNodeWithContentDescription("More options: Toast").let { with(rig) { it.tap() } }
        listOf("Edit", "Move", "Copy", "Duplicate").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("Delete").let { with(rig) { it.tap() } }
        until { rig.live().isEmpty() }
        until { rig.lastUndo() == UndoEvent.Deleted(id) }
        assertThat(rig.taps).isEqualTo(2)
        assertThat(opened).isNull()
    }

    @Test
    fun `F24_G1 T404 G19 P10 move an item to another meal - more, Move, Lunch = 3 actions, one Undo puts it back`() {
        val id = rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        row("Toast")
        with(rig) {
            compose.onNodeWithContentDescription("More options: Toast").tap()
            compose.onNodeWithText("Move").tap()
            compose.onNode(hasText("Lunch") and hasAnyAncestor(isDialog())).tap()
        }
        until { rig.live().single().entry.mealSlot == MealSlot.LUNCH }
        assertThat(rig.taps).isAtMost(3)
        until { rig.lastUndo() is UndoEvent.Moved }
        val moved = rig.lastUndo() as UndoEvent.Moved
        assertThat(moved.before.single().entry.id).isEqualTo(id)
        kotlinx.coroutines.runBlocking { rig.food.undo(moved) }
        assertThat(rig.live().single().entry.mealSlot).isEqualTo(MealSlot.BREAKFAST)
    }

    @Test
    fun `T404 the row menu Duplicate adds a copy on the same meal, Undo removes it`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        row("Toast")
        compose.onNodeWithContentDescription("More options: Toast").performClick()
        compose.onNodeWithText("Duplicate").performClick()
        until { rig.live().size == 2 }
        assertThat(rig.live().map { it.entry.mealSlot }.toSet()).containsExactly(MealSlot.BREAKFAST)
        until { rig.lastUndo() is UndoEvent.Copied }
        kotlinx.coroutines.runBlocking { rig.food.undo(rig.lastUndo()!!) }
        assertThat(rig.live()).hasSize(1)
    }

    @Test
    fun `F23_U2 T404 P8 TalkBack - every menu action and Delete are custom actions on the row`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        row("Toast")
        val actions = compose.onNode(hasText("Toast") and SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
            .fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }
        assertThat(actions).containsAtLeast("Edit", "Move", "Copy", "Duplicate", "Delete").inOrder()
        val delete = compose.onNode(hasText("Toast") and SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
            .fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == "Delete" }
        compose.runOnIdle { delete.action() }
        until { rig.live().isEmpty() }
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F23_U1 T404 Hebrew at 200 percent - the menu and the picker read in Hebrew`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        row("Toast")
        compose.onNodeWithContentDescription(
            "עוד אפשרויות: Toast",
        ).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        listOf("ערוך", "העבר", "העתק", "שכפל", "מחק").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("העבר").performClick()
        compose.onNodeWithText("העבר אל").assertExists()
        compose.onNode(hasText("ארוחת צהריים") and hasAnyAncestor(isDialog())).assertExists()
    }
}
