package app.kalil.qa

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.food.UndoEvent
import app.kalil.ui.edit.EditEntrySheet
import app.kalil.ui.edit.EditEntryViewModel
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.scrollTo
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T409 F23 Edit & delete on screen (004 US-L1, US-L2): Today's real view model with the real edit sheet on the test
 * database (Sat 2026-11-07 13:00 Bangkok). Real touches, numbers typed one character at a time; P10 budgets counted as
 * performed actions ([TodayRig.taps]). Cases already proven elsewhere are named with their case ID in place
 * (EditEntryViewModelTest, T404DeleteAnyWayTest, G20UndoSnackbarTest, FoodUndoTest).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F23EditDeleteFlowTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    /** Today with the edit sheet a row tap opens (what TodayRoute wires). */
    @Composable
    private fun TodayWithSheet() {
        var open by remember { mutableStateOf<String?>(null) }
        rig.Food(onOpenEntry = { open = it.id })
        open?.let { id ->
            val vm = remember(id) {
                EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), rig.food, rig.undo, rig.t.dayClock)
            }
            sheet = vm
            KalilTheme { EditEntrySheet(vm, onClose = { open = null }) }
        }
    }

    private var sheet: EditEntryViewModel? = null

    /**
     * B41: the sheet reads its entry off the main thread; its fields and buttons exist once the form is loaded (a slow
     * read in a full run left performScrollTo() / assertExists() one step ahead of the sheet).
     */
    private fun sheetLoaded() = until { sheet?.state?.value?.form != null }

    private fun eaten() = rig.vm.state.value.energy.eatenKcal

    private fun lunch(): String = runBlocking {
        rig.food.log(
            LogRequest(
                FoodSource.MANUAL,
                listOf(
                    NewItem("Rice", 200.0, 260.0, 6.0, 56.0, 2.0, ItemOrigin.MANUAL),
                    NewItem("Chicken", 150.0, 250.0, 46.0, 0.0, 6.0, ItemOrigin.MANUAL),
                ),
                MealSlot.LUNCH,
            ),
        ).entryId
    }

    @Test
    fun `F23_G1 P10 tap a row, type the amount, live rescale, Save - Today shows the new total in 3 actions`() {
        rig.log("Shakshuka", 400.0, MealSlot.LUNCH, grams = 300.0)
        compose.setContent { TodayWithSheet() }
        until { eaten() == 400 }
        with(rig) {
            compose.scrollTo("Shakshuka")
            sheet = null // the sheet this tap opens, not one opened before
            compose.onNodeWithText("Shakshuka").tap()
            sheetLoaded()
            val amount = compose.onNode(hasSetTextAction() and hasText("Amount of Shakshuka"))
            until { runCatching { amount.assertIsFocused() }.isSuccess } // the keypad opens on the amount
            amount.type("150") // replaces the selected 300
            compose.onNodeWithText("200 kcal · protein 5 g · carbs 5 g · fat 2.5 g").assertExists() // live
            compose.onNodeWithText("Save").assertIsDisplayed().tap()
        }
        until { eaten() == 200 }
        compose.onNodeWithText("Edit meal", substring = true).assertDoesNotExist() // the sheet closed
        assertThat(rig.taps).isAtMost(3)
        assertThat(rig.taps).isEqualTo(3)
    }

    @Test
    fun `F23_G2 half and double scale every item of the meal - one Undo puts the old values back`() {
        val id = lunch()
        compose.setContent { TodayWithSheet() }
        until { eaten() == 510 }
        with(rig) {
            // 012 FR-W50: a meal of two items shows one row per item; the rig's item tap opens the meal's sheet.
            compose.scrollTo("Rice")
            sheet = null // the sheet this tap opens, not one opened before
            compose.onNodeWithText("Rice").tap()
            sheetLoaded()
            compose.onNodeWithContentDescription("Half of everything in this meal").performScrollTo().tap()
            compose.onNodeWithText("Save").assertIsDisplayed().tap()
        }
        until { eaten() == 255 }
        val half = runBlocking { rig.food.get(id)!!.items.associate { it.name to it.grams } }
        assertThat(half).containsExactly("Rice", 100.0, "Chicken", 75.0)
        until { rig.lastUndo() is UndoEvent.Edited } // one snackbar for the whole edit
        runBlocking { rig.food.undo(rig.lastUndo()!!) }
        until { eaten() == 510 }
        val back = runBlocking { rig.food.get(id)!!.items.associate { it.name to it.kcal } }
        assertThat(back).containsExactly("Rice", 260.0, "Chicken", 250.0)

        with(rig) {
            // 012 FR-W50: a meal of two items shows one row per item; the rig's item tap opens the meal's sheet.
            compose.scrollTo("Rice")
            sheet = null // the sheet this tap opens, not one opened before
            compose.onNodeWithText("Rice").tap()
            sheetLoaded()
            compose.onNodeWithContentDescription("Double everything in this meal").performScrollTo().tap()
            compose.onNodeWithText("Save").assertIsDisplayed().tap()
        }
        until { eaten() == 1020 }
        assertThat(runBlocking { rig.food.get(id)!!.items.sumOf { it.proteinG } }).isEqualTo(104.0)
    }

    @Test
    fun `F23_M1 delete one by TalkBack, one from its menu - the latest Undo is offered, each restores its own`() {
        val toast = rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        val egg = rig.log("Egg", 80.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Food() }
        compose.scrollTo("Toast")
        // 011 FR-H50: no swipe delete — the TalkBack action is the gesture-free twin.
        val node = compose.onNode(hasText("Toast") and SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
            .fetchSemanticsNode()
        compose.runOnIdle { node.config[SemanticsActions.CustomActions].single { it.label == "Delete" }.action() }
        until { rig.live().map { it.entry.id } == listOf(egg) }
        until { rig.lastUndo() == UndoEvent.Deleted(toast) }
        compose.scrollTo("Egg")
        // The deleted row leaves with an animation and the rows below slide up: a tap aimed at the ⋮ while it still
        // moves can land beside it (the menu never opens — the gate's F23_M1 flake). Tap it once it stands still.
        until { compose.onAllNodesWithText("Toast").fetchSemanticsNodes().isEmpty() }
        val more = compose.onNodeWithContentDescription("More options: Egg").performScrollTo()
        until {
            val a = more.fetchSemanticsNode().boundsInRoot
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            a == more.fetchSemanticsNode().boundsInRoot
        }
        with(rig) { more.tap() }
        until { compose.onAllNodesWithText("Delete").fetchSemanticsNodes().isNotEmpty() } // the menu is a popup
        compose.onNodeWithText("Delete").let { with(rig) { it.tap() } }
        until { rig.live().isEmpty() }
        // The second snackbar replaces the first (G20UndoSnackbarTest.F23_M1 …): the newest Undo is the egg's.
        until { rig.lastUndo() == UndoEvent.Deleted(egg) }
        runBlocking { rig.food.undo(UndoEvent.Deleted(egg)) }
        until { rig.live().map { it.entry.id } == listOf(egg) } // only the egg came back
        runBlocking { rig.food.undo(UndoEvent.Deleted(toast)) }
        until { rig.live().map { it.entry.id }.toSet() == setOf(toast, egg) }
    }

    @Test
    fun `F23_G4 F05_R1 an empty waiting photo - the sheet opens on Add item, typed and saved, it counts`() {
        val id = runBlocking { rig.food.log(FoodSource.PHOTO, emptyList(), aiStatus = AiStatus.PENDING) }
        var open by mutableStateOf<String?>(null)
        compose.setContent {
            KalilTheme {
                open?.let { entry ->
                    val vm = remember(entry) {
                        EditEntryViewModel(
                            SavedStateHandle(mapOf("entryId" to entry)),
                            rig.food,
                            rig.undo,
                            rig.t.dayClock,
                        )
                    }
                    sheet = vm
                    EditEntrySheet(vm, onClose = { open = null })
                }
            }
        }
        open = id // Review › "Enter manually"
        sheetLoaded()
        compose.onNodeWithText("Nothing in this meal yet. Write what you ate and save.").assertExists()
        listOf("Food" to "Omelette", "Calories" to "310", "Amount" to "150", "Protein" to "21").forEach { (f, v) ->
            val field = compose.onNode(hasSetTextAction() and hasText(f))
            field.performScrollTo()
            v.forEach { field.performTextInput(it.toString()) }
        }
        compose.onNodeWithText("Save").assertIsDisplayed().performTouchInput { click() }
        until { open == null }
        val saved = runBlocking { rig.food.get(id)!! }
        assertThat(saved.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        assertThat(saved.items.single().proteinG).isEqualTo(21.0)
        assertThat(saved.items.single().carbsG).isEqualTo(0.0) // optional macros left empty = 0
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F23_U1 Hebrew at 200 percent - the empty meal says what to do, Add item and its fields are named`() {
        val id = runBlocking { rig.food.log(FoodSource.PHOTO, emptyList(), aiStatus = AiStatus.PENDING) }
        compose.setContent {
            KalilTheme {
                val vm = remember {
                    EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), rig.food, rig.undo, rig.t.dayClock)
                }
                EditEntrySheet(vm, onClose = {})
            }
        }
        // The entry loads from Room: wait until its empty line is laid out (a full run's load was one frame early).
        compose.waitUntil(10_000) {
            runCatching {
                compose.onNodeWithText("אין עדיין כלום בארוחה הזו. כתוב מה אכלת ושמור.").performScrollTo()
            }.isSuccess
        }
        listOf("מזון", "קלוריות").forEach {
            compose.onNode(hasSetTextAction() and hasText(it)).performScrollTo().assertExists()
        }
        compose.onNodeWithText("+ הוסף פריט").performScrollTo().assertExists()
        compose.onNodeWithText("שמור").assertIsDisplayed().assertExists()
    }
}
