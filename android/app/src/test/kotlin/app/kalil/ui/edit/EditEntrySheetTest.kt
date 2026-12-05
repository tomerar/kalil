package app.kalil.ui.edit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.food.UndoEvents
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T403 on screen: a tap on a Today row opens the sheet with the keypad on the first amount; P10 tap budget "change an
 * item's amount" (row → item → keypad) ≤ 3, counted as performed actions (a typed number = one keypad action, its ✓
 * included). Typing is one character at a time.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class EditEntrySheetTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)

    @After fun close() = t.close()

    private var actions = 0

    private fun amountOf(name: String) = compose.onNode(hasSetTextAction() and hasText("Amount of $name"))

    private fun until(check: () -> Unit) = compose.eventually { runCatching(check).isSuccess }

    private fun SemanticsNodeInteraction.tap() = also {
        actions++
        performClick()
    }

    /** One keypad action: the digits typed one by one, then the keypad's ✓. */
    private fun SemanticsNodeInteraction.keypad(text: String, clear: Boolean = false) = also {
        actions++
        if (clear) performTextClearance()
        text.forEach { performTextInput(it.toString()) }
        performImeAction()
    }

    private fun logLunch() = runBlocking {
        food.log(
            LogRequest(
                FoodSource.MANUAL,
                listOf(
                    NewItem("Shakshuka", 300.0, 400.0, 20.0, 20.0, 26.0, ItemOrigin.MANUAL),
                    NewItem("Bread", 60.0, 120.0, 4.0, 22.0, 2.0, ItemOrigin.MANUAL),
                ),
                entryId = "e1", // TodaySamples.lunchtime's row
            ),
        )
    }

    private fun open() {
        compose.setContent {
            KalilTheme {
                var open by remember { mutableStateOf<String?>(null) }
                app.kalil.ui.food.FoodDayScreen(TodaySamples.lunchtime, onOpenEntry = { open = it.id })
                open?.let { id ->
                    val vm = remember(id) {
                        EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), food, UndoEvents(), t.dayClock)
                    }
                    sheet = vm
                    EditEntrySheet(vm, onClose = { open = null })
                }
            }
        }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Shakshuka + 2 slices bread"))
        compose.onNodeWithText("Shakshuka + 2 slices bread").tap()
        // B41: the sheet reads the entry off the main thread — its fields exist once the form is loaded (a slow read
        // in a full run left performScrollTo() with no node to find).
        compose.eventually { sheet?.state?.value?.form != null }
    }

    private var sheet: EditEntryViewModel? = null

    private fun item(name: String) = runBlocking { food.get("e1")!!.items.single { it.name == name } }

    @Test
    fun `F23_G1 T403 P10 change the first item's amount - row, keypad = 2 actions, the keypad is pre-selected`() {
        logLunch()
        open()
        val amount = amountOf("Shakshuka")
        until { amount.assertIsFocused() }
        amount.keypad("150") // the selected digits are replaced; ✓ saves
        until { assertThat(item("Shakshuka").kcal).isEqualTo(200.0) }
        assertThat(actions).isAtMost(3)
        assertThat(actions).isEqualTo(2)
    }

    @Test
    fun `T403 P10 G11 change another item's amount - row, item, keypad = 3 actions`() {
        logLunch()
        open()
        amountOf("Bread").performScrollTo()
        amountOf("Bread").tap().keypad("90", clear = true)
        until { assertThat(item("Bread").kcal).isEqualTo(180.0) }
        assertThat(actions).isAtMost(3)
        assertThat(actions).isEqualTo(3)
    }

    @Test
    fun `F23_G1 T403 the Save button - row, keypad, Save = 3 actions, and the live rescale shows before saving`() {
        logLunch()
        open()
        val amount = amountOf("Shakshuka")
        until { amount.assertIsFocused() }
        actions++
        "75".forEach { amount.performTextInput(it.toString()) }
        compose.onNodeWithText("100 kcal · protein 5 g · carbs 5 g · fat 6.5 g").assertExists()
        compose.onNodeWithText("Save").assertIsDisplayed().tap()
        until { assertThat(item("Shakshuka").kcal).isEqualTo(100.0) }
        assertThat(actions).isEqualTo(3)
    }

    @Test
    fun `T403 L14 the meal chips include Other, the item menu offers Move this item`() {
        logLunch()
        open()
        compose.onNodeWithText("Other").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("More options: Bread").performScrollTo().performClick()
        compose.onNodeWithText("Move this item").performClick()
        // T406: the shared Move picker (a dialog): Dinner on the same day.
        compose.onAllNodes(hasText("Dinner") and hasAnyAncestor(isDialog())).onLast().performClick()
        until { assertThat(runBlocking { food.get("e1")!!.items.map { it.name } }).containsExactly("Shakshuka") }
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F23_U1 T403 RTL Hebrew - the sheet, Other and move this item read in Hebrew`() {
        logLunch()
        open()
        compose.onNodeWithText("אחר").performScrollTo().assertExists()
        compose.onNodeWithText("שכפל").assertIsDisplayed().assertExists()
        compose.onNodeWithContentDescription("עוד אפשרויות: Bread").performScrollTo().performClick()
        compose.onNodeWithText("העבר את הפריט").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F23_U1 T403 200 percent font - every control is still reachable`() {
        compose.setContent { KalilTheme { EditEntryContent(EditEntrySamples.lunch, EditEntryActions()) } }
        compose.onNodeWithText("Other").performScrollTo().assertExists()
        // FT-05: the actions are pinned under the fields — on screen without scrolling, even at 200 %.
        listOf("Duplicate", "Delete", "Save").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNode(hasSetTextAction() and hasText("Note (optional)")).performScrollTo().assertExists()
    }
}
