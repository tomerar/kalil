package app.kalil.ui.today

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.Cup
import app.kalil.data.repo.DrinkOutcome
import app.kalil.data.repo.DrinkRequest
import app.kalil.food.UndoEvent
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T414a–c on screen (US-L7, G13, G14, DR-31, L7, L11): the Drinks tile and sheet on the real [TodayViewModel]. P10 tap
 * budgets from Today: add a usual cup = 1, edit a drink ≤ 3 (a typed number = one keypad action, its ✓ included).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T414DrinksTodayTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun drinks(day: String = "2026-11-07") =
        runBlocking { rig.t.db.waterEntryDao().observeDay(day).first() }

    private fun kcal(day: String = "2026-11-07") = runBlocking { rig.food.observeDay(day).first().sumOf { it.kcal } }

    private fun logDrink(drink: String, ml: Int, name: String) = runBlocking {
        rig.food.logDrink(DrinkRequest(drink, ml, name)) as DrinkOutcome.Logged
    }

    /**
     * 011 T611: home's Water card opens the Water area, which holds the 1.8 drinks sheet's card (cups, + last, minus,
     * Other…, the timeline). [home] = home first, its Water card opens the area (wired as `KalilApp` wires them).
     */
    @Composable
    private fun Drinks(home: Boolean = false) {
        val vm = rig.vm
        val state by vm.state.collectAsStateWithLifecycle()
        var area by remember { mutableStateOf(!home) }
        KalilTheme {
            if (area) {
                app.kalil.ui.areas.WaterAreaRoute(onBack = { area = false }, onOpenChanges = {}, vm, rig.medVm)
            } else {
                TodayScreen(
                    state,
                    {},
                    onAddWater = vm::addWater,
                    onAddDrink = { d, ml, n -> vm.addDrink(d, ml, n) },
                    onOpenWater = { area = true },
                    onPreviousDay = { vm.previousDay() },
                    onToday = { vm.toToday() },
                )
            }
        }
    }

    /** Waits until Today's state (what the drinks sheet shows) lists exactly these drinks, oldest first. */
    private fun shown(vararg drink: String) = until {
        rig.vm.state.value.waterEntries.map { it.drink } == drink.toList()
    }

    private fun cd(text: String) = compose.onNode(hasContentDescription(text, substring = true) and hasClickAction())

    /** A drinks-timeline row: its texts, tap = edit (TalkBack: "Edit … at HH:mm"). */
    private fun row(name: String): androidx.compose.ui.test.SemanticsNodeInteraction {
        val matcher = hasText(name) and hasClickAction()
        until { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() } // data arrives from Room
        return compose.onNode(matcher).performScrollTo()
    }

    /** The Water area is open: its „ערוך כוסות“ shows (014 FR-V23: the header names the area, the card has no title). */
    private fun openSheet(title: String = "Edit cups") {
        until { compose.onAllNodes(hasText(title)).fetchSemanticsNodes().isNotEmpty() }
        until { !rig.vm.state.value.loading } // tap once the day is in: the area's list is final
        compose.waitForIdle()
    }

    @Test
    fun `F26_G1 T414a L7 P10 FT-06 tile logs his cup in 1 tap - the same drink again logs at once with Undo`() {
        compose.setContent { Drinks(home = true) }
        // home's Water card: its pill is „+<last drink>“ (011 round 5 Q2)
        val pill = hasContentDescription("Log again: Water", substring = true)
        until { compose.onAllNodes(pill).fetchSemanticsNodes().isNotEmpty() }
        until { rig.screenLoaded() } // B41: tap once the screen is in
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
            .performScrollToNode(pill)
        with(rig) { cd("Log again: Water").tap() }
        until { drinks().map { it.ml } == listOf(250) }
        assertThat(rig.taps).isEqualTo(1)
        until { rig.lastUndo() is UndoEvent.WaterLogged }
        val first = rig.lastUndo()
        // B41: …and once Today shows the first cup — the card redraws with it, and a tap made while it moved was lost
        // (full run: the second cup never came, 10 s).
        until { rig.vm.state.value.waterEntries.size == 1 }

        // FT-06 (P9, P10): a moment later, the same drink is logged at once — no "log again?" question — and its
        // Undo takes back exactly that one, so a mistaken double tap costs one tap to fix.
        cd("Log again: Water").let { with(rig) { it.tap() } }
        until { drinks().size == 2 }
        assertThat(rig.taps).isEqualTo(2)
        compose.onNodeWithText("Already in your drinks").assertDoesNotExist()
        until { rig.lastUndo() is UndoEvent.WaterLogged && rig.lastUndo() != first }
        runBlocking { rig.food.undo(rig.lastUndo()!!) }
        until { drinks().size == 1 } // never silently doubled: one tap undoes it
    }

    @Test
    fun `F26_G1 T414a cups - a coffee cup, + last and the minus each take 1 tap in the sheet, minus has Undo`() {
        compose.setContent { Drinks() }
        openSheet()
        with(rig) { cd("Log Coffee · 200 ml").tap() }
        until { drinks().map { it.drink to it.ml } == listOf("coffee" to 200) }
        rig.t.advance(5 * 60_000L) // later than "a moment ago": no prompt
        until {
            // the area's card offers it now (011 T611: home's pill is the same „+<last drink>“)
            compose.onAllNodes(hasContentDescription("Log again: Coffee · 200 ml")).fetchSemanticsNodes().isNotEmpty()
        }
        with(rig) { compose.onNode(hasText("+ last", substring = true) and hasClickAction()).performScrollTo().tap() }
        until { drinks().size == 2 }
        with(rig) { cd("Remove the last drink").performScrollTo().tap() }
        until { drinks().size == 1 }
        until { rig.lastUndo() is UndoEvent.WaterDeleted }
        runBlocking { rig.food.undo(rig.lastUndo()!!) }
        until { drinks().size == 2 }
    }

    @Test
    fun `T414b L7 other - juice typed one character at a time logs 200 ml and its calories in food`() {
        compose.setContent { Drinks() }
        openSheet()
        with(rig) {
            // 014 FR-V23 (ux §6): the area's „עוד“ opens the amount and drink sheet (1.9.3: Other…).
            compose.onNode(hasText("More") and hasClickAction()).performScrollTo().tap()
            val amount = hasSetTextAction() and hasText("Amount (ml)")
            until { compose.onAllNodes(amount).fetchSemanticsNodes().isNotEmpty() } // the editor opens a frame later
            compose.onNode(amount).type("200")
            compose.onNode(hasText("Juice") and hasClickAction()).tap()
            compose.onNode(hasText("Save") and hasClickAction()).tap()
        }
        until { drinks().map { it.drink to it.ml } == listOf("juice" to 200) }
        until { kcal() == 90.0 } // G12: 45 kcal / 100 ml — also in food
        assertThat(rig.live().single().items.single().name).isEqualTo("Juice")
    }

    @Test
    fun `F26_M1 T414c P10 edit a drink in 3 actions - open, row, amount with its check - kcal follow, Undo restores`() {
        logDrink("coffee_milk", 250, "Coffee with milk")
        compose.setContent { Drinks() }
        openSheet()
        with(rig) {
            row("Coffee with milk").tap()
            val amount = compose.onNode(hasSetTextAction() and hasText("Amount (ml)", substring = true))
            amount.performTextClearance()
            amount.type("400")
            amount.performImeAction() // the keypad's ✓ saves (part of the keypad action)
        }
        until { drinks().single().ml == 400 }
        until { kcal() == 160.0 }
        assertThat(rig.taps).isAtMost(3)
        until { rig.lastUndo() is UndoEvent.DrinkEdited }
        runBlocking { rig.food.undo(rig.lastUndo()!!) }
        until { drinks().single().ml == 250 && kcal() == 100.0 }
    }

    @Test
    fun `T414c 011 FR-H50 TalkBack Delete removes a drink and its calories - Undo brings both back`() {
        logDrink("coffee_milk", 250, "Coffee with milk")
        compose.setContent { Drinks() }
        openSheet()
        // The drinks-timeline row (its only custom action is Delete); the swipe is covered by the RTL test below.
        val rowMatcher = hasText("Coffee with milk") and SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)
        until { compose.onAllNodes(rowMatcher).fetchSemanticsNodes().isNotEmpty() }
        val node = compose.onAllNodes(rowMatcher).fetchSemanticsNodes()
            .first { n -> n.config[SemanticsActions.CustomActions].map { it.label } == listOf("Delete") }
        compose.runOnIdle { node.config[SemanticsActions.CustomActions].single { it.label == "Delete" }.action() }
        until { drinks().isEmpty() && kcal() == 0.0 }
        until { rig.lastUndo() is UndoEvent.WaterDeleted }
        runBlocking { rig.food.undo(rig.lastUndo()!!) }
        until { drinks().size == 1 && kcal() == 100.0 }
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F26_U1 T414c 011 FR-H50 RTL Hebrew - no drink swipe deletes, either way`() {
        logDrink("tea", 250, "תה")
        compose.setContent { Drinks() }
        openSheet("שתייה")
        val tea = row("תה")
        tea.performTouchInput { swipeLeft(startX = right - 8f, endX = left + 8f) }
        tea.performTouchInput { swipeRight(startX = left + 8f, endX = right - 8f) }
        compose.waitForIdle()
        assertThat(drinks()).hasSize(1)
    }

    @Test
    fun `F26_U1 T414c TalkBack - each drink row says what it edits and has a Delete action`() {
        logDrink("water", 500, "Water")
        compose.setContent { Drinks() }
        openSheet()
        val config = row("Water").fetchSemanticsNode().config
        assertThat(config[SemanticsActions.OnClick].label).isEqualTo("Edit Water · 500 ml at 13:00")
        val delete = config[SemanticsActions.CustomActions].single { it.label == "Delete" }
        compose.runOnIdle { delete.action() }
        until { drinks().isEmpty() }
        val rowGone = SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions) and hasText("Water")
        until { compose.onAllNodes(rowGone).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `F26_R1 T414c past days - on yesterday the sheet logs onto yesterday and lists that day`() {
        logDrink("water", 250, "Water")
        compose.setContent { Drinks() }
        rig.vm.previousDay()
        until { rig.vm.state.value.dayOffset == 1 }
        openSheet()
        compose.onNodeWithText("On 2026-11-06", substring = true).assertExists()
        with(rig) { cd("Log Water · 500 ml").performScrollTo().tap() }
        until { drinks("2026-11-06").map { it.ml } == listOf(500) }
        assertThat(drinks()).hasSize(1) // today untouched
    }

    @Test
    fun `F26_U1 T414a G14 his cups - a hidden cup leaves the card, a renamed one shows its name`() {
        compose.setContent { Drinks() }
        openSheet()
        compose.onNode(hasText("Edit cups") and hasClickAction()).performScrollTo().performClick()
        cd("Edit the cup Coffee · 200 ml").performScrollTo().performClick()
        compose.onNode(hasText("Show on the card") and hasClickAction()).performScrollTo().performClick()
        compose.onNode(hasText("Save") and hasClickAction()).performScrollTo().performClick()
        until { runBlocking { rig.settings.cups() }.single { it.drink == "coffee" }.hidden }
        until { runCatching { cd("Log Coffee · 200 ml").assertDoesNotExist() }.isSuccess }

        cd("Edit the cup Tea · 250 ml").performScrollTo().performClick()
        val name = compose.onNode(hasSetTextAction() and hasText("Name (optional)"))
        "Mint".forEach { name.performTextInput("$it") } // one character at a time
        compose.onNode(hasText("Save") and hasClickAction()).performScrollTo().performClick()
        until { runCatching { cd("Log Mint · 250 ml").assertExists() }.isSuccess }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F26_U1 T414a 200 percent font - every cup, + last, other and minus stay reachable`() {
        compose.setContent {
            KalilTheme {
                Box(Modifier.verticalScroll(rememberScrollState())) {
                    DrinksCard(TodaySamples.drinks.copy(cups = TodaySamples.drinks.cups + extra), DrinksActions())
                }
            }
        }
        listOf(
            "Log Water · 250 ml",
            "Log Water · 500 ml",
            "Log Coffee · 200 ml",
            "Log Tea · 250 ml",
            "Log Juice · 330 ml",
            "Log again: Water · 750 ml",
            "Remove the last drink",
        ).forEach { cd(it).performScrollTo().assertHasClickAction() }
        compose.onNode(hasText("Other…") and hasClickAction()).performScrollTo().assertHasClickAction()
    }

    @Test
    fun `F26_E1 minus removes the newest drink - after midnight too - with its calories, and is off on an empty day`() {
        rig.t.advance(10 * 3_600_000L) // 23:00
        logDrink("water", 250, "Water")
        rig.t.advance(90 * 60_000L) // 00:30 — still the same logical day (it ends at 04:00)
        logDrink("coffee_milk", 250, "Coffee with milk")
        compose.setContent { Drinks() }
        openSheet()
        until { drinks().size == 2 && kcal() == 100.0 }
        // T481 (flake fix): "−" removes the newest drink *the screen shows* (the view model's state), and the screen
        // follows the database a moment later. Tap only once the screen shows what the database holds — tapping on a
        // stale screen (still loading, or still showing the drink just removed) was a no-op and flaked this test.
        shown("water", "coffee_milk")
        with(rig) { cd("Remove the last drink").performScrollTo().tap() }
        until { drinks().map { it.drink } == listOf("water") } // the 00:30 coffee, the top of the timeline
        until { kcal() == 0.0 } // and its calories
        shown("water")
        with(rig) { cd("Remove the last drink").performScrollTo().tap() }
        until { drinks().isEmpty() }
        until { runCatching { cd("Remove the last drink").performScrollTo().assertIsNotEnabled() }.isSuccess }
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F26_U1 Hebrew - the cups editor - name, size, drink, order and hide, each in plain Hebrew`() {
        compose.setContent { Drinks() }
        openSheet("שתייה")
        compose.onNode(hasText("ערוך כוסות") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("הכוסות שלך").performScrollTo().assertExists()
        // Order: the coffee moves up one place.
        cd("הזז את קפה למעלה").performScrollTo().performClick()
        until { runBlocking { rig.settings.cups() }.map { it.drink } == listOf("water", "coffee", "water", "tea") }

        cd("ערוך את הכוס תה").performScrollTo().performClick()
        val name = compose.onNode(hasSetTextAction() and hasText("שם (לא חובה)"))
        "נענע".forEach { name.performTextInput("$it") }
        val size = compose.onNode(hasSetTextAction() and hasText("כמות (מ״ל)"))
        size.performTextClearance()
        "300".forEach { size.performTextInput("$it") }
        listOf("מים", "קפה עם חלב", "מיץ", "בירה").forEach {
            compose.onNode(hasText(it) and hasClickAction()).performScrollTo().assertExists()
        }
        compose.onNode(hasText("הצג בכרטיס") and hasClickAction()).performScrollTo().performClick() // hide
        compose.onNode(hasText("שמור") and hasClickAction()).performScrollTo().performClick()
        until {
            runBlocking { rig.settings.cups() }.single { it.drink == "tea" }.let {
                it.name == "נענע" && it.ml == 300 && it.hidden
            }
        }
        // 010 FR-L56 (K-40): the store is saved before the list recomposes — wait for the UI, not only DataStore
        // (under a full run's load the assert ran one frame too early).
        until { runCatching { compose.onNodeWithText("מוסתרת", substring = true).performScrollTo() }.isSuccess }
        compose.onNodeWithText("מוסתרת", substring = true).assertExists()
    }

    private val extra = listOf(Cup("j", "", "juice", 330, order = 9))
}
