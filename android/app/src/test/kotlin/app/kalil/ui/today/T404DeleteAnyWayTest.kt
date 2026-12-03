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
import androidx.compose.ui.test.onAllNodesWithText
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
 * T404 Delete any way (US-L2, G22, FR-L05, FR-L11) and the G20 Undo snackbar: full swipe (RTL toward the start), the
 * ⋮ row menu with its TalkBack twins, one-time hints, Undo with no confirm. P10: delete one item = 1 (+ undo); move an
 * item to another meal ≤ 3.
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
    fun `F23_U1 T404 L4 P10 a full swipe deletes one item in 1 action, with Undo and no confirm`() {
        val id = rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        rig.taps++ // the swipe is one action
        swipeTowardStart(rtl = false, "Toast")
        until { rig.live().isEmpty() }
        until { rig.lastUndo() == UndoEvent.Deleted(id) }
        compose.onNode(isDialog()).assertDoesNotExist() // P9: no confirm
        assertThat(rig.taps).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F23_U1 T404 FR-L05 RTL Hebrew - the swipe toward the start (right) deletes, toward the end does not`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        swipeTowardStart(rtl = false, "Toast") // toward the end in Hebrew: nothing happens
        compose.waitForIdle()
        assertThat(rig.live()).hasSize(1)
        swipeTowardStart(rtl = true, "Toast")
        until { rig.live().isEmpty() }
    }

    @Test
    fun `F23_U1 T404 FR-L05 LayoutDirection Rtl - the row swipe follows the layout direction`() {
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
        compose.waitForIdle()
        assertThat(deleted).isEqualTo(0)
        compose.onNodeWithText("Toast").performTouchInput { swipeRight(startX = left + 8f, endX = right - 8f) }
        compose.waitForIdle()
        assertThat(deleted).isEqualTo(1)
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
    fun `F23_U1 F24_U1 T404 FR-L11 the swipe hint shows once, then the long-press hint, then none`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        val swipe = "Tip: swipe a meal to the left to delete it, or tap ⋮ for more. You can always undo." // FT-18
        compose.scrollTo(swipe)
        compose.onNodeWithText("Got it").performClick()
        until { kotlinx.coroutines.runBlocking { rig.settings.current().gestureHint } == 1 }
        compose.scrollTo("Tip: press and hold", substring = true)
        compose.onNodeWithText("Got it").performClick()
        until { kotlinx.coroutines.runBlocking { rig.settings.current().gestureHint } == null }
        // 010 K-40: the setting is written before Today recomposes — wait for the UI, not one frame.
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Got it").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Got it").assertDoesNotExist()
    }

    @Test
    fun `T404 FR-L11 no hint on an empty day or while the first-Today tips run`() {
        var state by androidx.compose.runtime.mutableStateOf(TodaySamples.emptyDay.copy(gestureHint = 0))
        compose.setContent { KalilTheme { TodayScreen(state, {}) } }
        compose.onNodeWithText("Got it").assertDoesNotExist()
        state = TodaySamples.lunchtime.copy(gestureHint = 0, coachMark = 1)
        compose.waitForIdle()
        compose.onNodeWithText("Got it").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F23_U1 T404 Hebrew at 200 percent - the menu, the hint and the picker read in Hebrew`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        compose.scrollTo("הבנתי")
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
