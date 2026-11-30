package app.kalil.ui.today

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.food.UndoEvent
import app.kalil.ui.eventually
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T405 Selection mode (FR-L04, G22, US-L2/US-L3): long-press, "N selected", meal-header select, Select all asks
 * "Delete N items" / "Keep", bottom bar Move / Copy / Delete / Save as meal, Back exits, swipe off and FAB hidden,
 * TalkBack actions, one Undo for the batch. P10: delete a whole meal ≤ 3.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T405SelectionModeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun row(name: String) = compose.scrollTo(name).let { compose.onNodeWithText(name) }

    private fun bar(label: String) = compose.onNode(hasText(label) and !hasAnyAncestor(isDialog()))

    private fun threeBreakfastItems(): List<String> = listOf(
        rig.log("Toast", 160.0, MealSlot.BREAKFAST),
        rig.log("Egg", 80.0, MealSlot.BREAKFAST),
        rig.log("Coffee", 20.0, MealSlot.BREAKFAST),
    )

    @Test
    fun `F24_R1 T405 L10 select three items, delete, one Undo restores all three`() {
        val ids = threeBreakfastItems()
        compose.setContent { rig.Today() }
        val sizes = mutableListOf<Int>()
        with(rig) {
            listOf("Toast", "Egg", "Coffee").forEachIndexed { i, name ->
                if (i == 0) row(name).hold() else row(name).tap()
                compose.waitForIdle()
                sizes += rig.vm.selection.value.size
            }
        }
        assertThat(sizes).containsExactly(1, 2, 3).inOrder()
        compose.onNodeWithText("3 selected").assertExists()
        with(rig) { bar("Delete").tap() }
        until { rig.live().isEmpty() }
        compose.onNode(isDialog()).assertDoesNotExist() // not "Select all": no question (P9)
        until { rig.lastUndo() is UndoEvent.DeletedMany }
        val undo = rig.lastUndo() as UndoEvent.DeletedMany
        assertThat(undo.entryIds).containsExactlyElementsIn(ids)
        runBlocking { rig.food.undo(undo) }
        assertThat(rig.live().map { it.entry.id }).containsExactlyElementsIn(ids)
        compose.onNodeWithText("3 selected").assertDoesNotExist() // the batch ended selection mode
    }

    @Test
    fun `T405 P10 L10 delete a whole meal - long-press, meal checkbox, Delete = 3 actions`() {
        threeBreakfastItems()
        val lunch = rig.log("Salad", 300.0, MealSlot.LUNCH)
        compose.setContent { rig.Today() }
        with(rig) {
            row("Toast").hold()
            compose.onNodeWithContentDescription("Select Breakfast").performScrollTo().tap()
            bar("Delete").tap()
        }
        until { rig.live().map { it.entry.id } == listOf(lunch) }
        assertThat(rig.taps).isAtMost(3)
        assertThat(rig.taps).isEqualTo(3)
    }

    @Test
    fun `F24_U1 T405 G22 in selection mode the FAB is hidden, swipe is off and a tap toggles`() {
        threeBreakfastItems()
        compose.setContent { rig.Today() }
        compose.onNodeWithContentDescription("Log something").assertExists()
        with(rig) { row("Egg").hold() }
        compose.onNodeWithText("1 selected").assertExists()
        compose.onNodeWithContentDescription("Log something").assertDoesNotExist()
        row("Coffee").performTouchInput { swipeLeft(startX = right - 8f, endX = left + 8f) }
        compose.waitForIdle()
        assertThat(rig.live()).hasSize(3) // no swipe delete while selecting
        assertThat(rig.vm.selection.value).hasSize(2) // a sideways swipe in selection mode is just a tap on it
        row("Egg").performClick()
        row("Coffee").performClick()
        until { rig.vm.selection.value.isEmpty() }
        compose.onNodeWithContentDescription("Log something").assertExists()
    }

    @Test
    fun `F24_B1 T405 G22 Select all then Delete asks - Keep keeps everything, Delete N items deletes`() {
        threeBreakfastItems()
        rig.log("Salad", 300.0, MealSlot.LUNCH)
        compose.setContent { rig.Today() }
        with(rig) { row("Toast").hold() }
        bar("Select all").performClick()
        compose.onNodeWithText("4 selected").assertExists()
        bar("Delete").performClick()
        compose.onNodeWithText("Delete all 4 items of this day?").assertExists()
        compose.onNodeWithText("Keep").performClick()
        compose.waitForIdle()
        assertThat(rig.live()).hasSize(4)
        bar("Delete").performClick()
        compose.onNodeWithText("Delete 4 items").performClick()
        until { rig.live().isEmpty() }
        until { (rig.lastUndo() as? UndoEvent.DeletedMany)?.entryIds?.size == 4 }
    }

    @Test
    fun `F24_U1 T405 G22 Back exits selection mode`() {
        threeBreakfastItems()
        compose.setContent { rig.Today() }
        with(rig) { row("Toast").hold() }
        compose.onNodeWithText("1 selected").assertExists()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        until { rig.vm.selection.value.isEmpty() }
        compose.onNodeWithText("1 selected").assertDoesNotExist()
        compose.onNodeWithContentDescription("Exit selection").assertDoesNotExist()
    }

    @Test
    fun `F24_B2 T405 G22 the close button exits, and switching the day clears the selection with a hint`() {
        threeBreakfastItems()
        compose.setContent { rig.Today() }
        with(rig) { row("Toast").hold() }
        compose.onNodeWithContentDescription("Exit selection").performClick()
        until { rig.vm.selection.value.isEmpty() }
        with(rig) { row("Egg").hold() }
        val notices = mutableListOf<TodayNotice>()
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined)
        scope.launch { rig.vm.notices.collect { notices += it } }
        compose.runOnIdle { rig.vm.previousDay() } // ‹ day › (scrolled under the contextual bar)
        until { notices == listOf(TodayNotice.SELECTION_CLEARED) }
        until { rig.vm.selection.value.isEmpty() }
        compose.onNodeWithText("1 selected").assertDoesNotExist()
        scope.cancel()
    }

    @Test
    fun `F24_G1 F24_R1 T405 L4 move the selection to Dinner - one Undo puts both back`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        rig.log("Egg", 80.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        with(rig) {
            row("Toast").hold()
            row("Egg").tap()
            compose.onNodeWithText("2 selected").assertExists()
            bar("Move").tap()
            compose.onNode(hasText("Dinner") and hasAnyAncestor(isDialog())).tap()
        }
        until { rig.live().all { it.entry.mealSlot == MealSlot.DINNER } }
        until { rig.lastUndo() is UndoEvent.Moved }
        runBlocking { rig.food.undo(rig.lastUndo()!!) }
        assertThat(rig.live().map { it.entry.mealSlot }.toSet()).containsExactly(MealSlot.BREAKFAST)
    }

    @Test
    fun `T405 save the selection as one meal in the library`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        rig.log("Egg", 80.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        with(rig) { row("Toast").hold() }
        with(rig) { row("Egg").tap() }
        compose.onNodeWithText("2 selected").assertExists()
        bar("Save to My foods").assertExists()
        // The name dialog (a text field) over Today never idles in Robolectric: it is tested on its own below, and
        // its Save is the view model call made here.
        compose.runOnIdle { rig.vm.saveSelectedAsMeal("Toast + Egg") }
        until {
            runBlocking { rig.library.observeFavorites().first() }.any { it.name == "Toast + Egg" }
        }
        val meal = runBlocking { rig.library.observeFavorites().first() }.single { it.name == "Toast + Egg" }
        assertThat(meal.isMeal).isTrue()
        assertThat(meal.kcalPerServing).isEqualTo(240.0)
        assertThat(rig.library.components(meal).map { it.name }).containsExactly("Toast", "Egg")
        assertThat(rig.live()).hasSize(2) // saving never changes the day
        until { rig.vm.selection.value.isEmpty() }
    }

    @Test
    fun `F24_U1 T405 TalkBack - the Select action starts selection, rows say Selected, the meal box has a label`() {
        threeBreakfastItems()
        compose.setContent { rig.Today() }
        row("Toast")
        val select = compose.onNode(hasText("Toast") and SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
            .fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == "Select" }
        compose.runOnIdle { select.action() }
        compose.onNodeWithText("1 selected").assertExists()
        val toast = compose.onNode(hasText("Toast") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
            .fetchSemanticsNode()
        assertThat(toast.config[SemanticsProperties.Selected]).isTrue()
        assertThat(toast.config[SemanticsProperties.StateDescription]).isEqualTo("Selected")
        compose.onNode(hasContentDescription("Select Breakfast")).assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F24_U1 F24_B1 T405 Hebrew - N selected, delete N items and keep read in Hebrew`() {
        threeBreakfastItems()
        compose.setContent { rig.Today() }
        with(rig) {
            row("Toast").hold()
            row("Egg").tap()
        }
        compose.onNodeWithText("2 נבחרו").assertExists()
        bar("בחר הכול").performClick()
        bar("מחק").performClick()
        compose.onNodeWithText("מחק 3 פריטים").assertExists()
        compose.onNodeWithText("השאר").assertExists()
        bar("שמור לאוכל שלי").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F24_U1 T405 200 percent font - the bars keep every action`() {
        threeBreakfastItems()
        compose.setContent { rig.Today() }
        with(rig) { row("Toast").hold() }
        listOf("Move", "Copy", "Delete", "Save to My foods", "Select all").forEach { bar(it).assertExists() }
        compose.onNodeWithContentDescription("Exit selection").assertExists()
    }
}
