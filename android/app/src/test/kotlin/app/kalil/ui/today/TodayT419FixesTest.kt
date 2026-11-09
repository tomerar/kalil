package app.kalil.ui.today

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.DrinkRequest
import app.kalil.food.UndoEvent
import app.kalil.ui.components.SpotlightTile
import app.kalil.ui.components.ltrRun
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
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
import java.time.LocalDate

/**
 * T419 fixes B on Today (first-time re-audit FT-01/03/06/07/09/11/13, code review CR-02/07/12/13, drift D4-06): the
 * real [TodayViewModel] on the test database (2026-11-07 13:00 Bangkok), wired as [TodayRoute] wires it.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class TodayT419FixesTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun drinks(day: String = "2026-11-07") =
        runBlocking { rig.t.db.waterEntryDao().observeDay(day).first() }

    private fun res() = ApplicationProvider.getApplicationContext<android.content.Context>().resources

    /** Today, its "+" menu and the drinks sheet, wired as [TodayRoute] wires them. */
    @Composable
    private fun TodayWithDrinks() {
        val vm = rig.vm
        val state by vm.state.collectAsStateWithLifecycle()
        var sheet by remember { mutableStateOf(false) }
        KalilTheme {
            Box {
                TodayScreen(
                    state,
                    {},
                    onAddWater = vm::addWater,
                    onAddDrink = { d, ml, n -> vm.addDrink(d, ml, n) },
                    onOpenWater = { sheet = true },
                    onToday = { vm.toToday() },
                    onNextDay = { vm.nextDay() },
                    onPreviousDay = { vm.previousDay() },
                )
            }
            if (sheet) {
                WaterSheet(
                    state,
                    DrinksActions(
                        onAdd = { d, ml, n -> vm.addDrink(d, ml, n) },
                        onRemove = vm::removeWater,
                        onEdit = vm::editDrink,
                    ),
                ) { sheet = false }
            }
        }
    }

    // ---- FT-01 (S2): a visible way to log a coffee with milk ----------------------------------------------------

    @Test
    fun `FT-01 plus then Drinks opens the drinks sheet - a coffee with milk in 3 taps, no water logged by surprise`() {
        compose.setContent { TodayWithDrinks() }
        with(rig) {
            compose.onNodeWithContentDescription("Log something").tap()
            compose.onAllNodes(hasText("Drinks") and hasClickAction()).onLast().tap() // the menu's item
        }
        until { runCatching { compose.onNodeWithText("Edit cups").assertExists() }.isSuccess } // the sheet is open
        assertThat(drinks()).isEmpty() // "+" › Drinks no longer logs 250 ml of water at once
        with(rig) {
            compose.onNode(hasText("Other…") and hasClickAction()).performScrollTo().tap()
            compose.onNode(hasText("Coffee with milk") and hasClickAction()).performScrollTo().tap()
        }
        // The amount starts at the drink's usual cup; Save (its keypad ✓) logs it.
        compose.onNode(hasText("Save") and hasClickAction()).performScrollTo().performClick()
        until { drinks().map { it.drink } == listOf("coffee_milk") }
        assertThat(rig.taps).isAtMost(4) // P10: +, Drinks, Other…, the drink (+ Save)
    }

    @Test
    fun `FT-01 the Drinks tile has a visible More drinks button that opens the sheet`() {
        compose.setContent { TodayWithDrinks() }
        compose.scrollTo("More drinks")
        with(rig) { compose.onNode(hasText("More drinks") and hasClickAction()).tap() }
        until { runCatching { compose.onNodeWithText("Edit cups").assertExists() }.isSuccess }
        assertThat(drinks()).isEmpty()
        assertThat(rig.taps).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FT-01 FT-14 Hebrew at 200 percent - the menu says שתייה and the tile says עוד משקאות`() {
        compose.setContent { TodayWithDrinks() }
        compose.scrollTo("עוד משקאות")
        compose.onNode(hasText("עוד משקאות") and hasClickAction()).assertExists()
        assertThat(res().getString(R.string.capture_water)).isEqualTo("שתייה")
        assertThat(res().getString(R.string.reminder_type_water)).isEqualTo("שתייה")
    }

    // ---- FT-06 (P9): a repeat drink is logged with Undo, never asked about ----------------------------------------

    @Test
    fun `FT-06 the same drink twice in a minute is logged twice, each with its own Undo - no question`() {
        rig.vm.addDrink("coffee", 200, "Coffee")
        until { drinks().size == 1 }
        rig.vm.addDrink("coffee", 200, "Coffee")
        until { drinks().size == 2 }
        until { rig.lastUndo() is UndoEvent.WaterLogged }
        runBlocking { rig.food.undo(rig.lastUndo()!!) }
        until { drinks().size == 1 }
    }

    // ---- CR-09: a caloric drink isn't a meal on Today -------------------------------------------------------------

    @Test
    fun `CR-09 a coffee with milk counts its calories but never marks lunch logged, the ring or the next action`() {
        val vm = rig.vm
        compose.setContent { rig.Today() } // Today collects its state, as on the phone
        val job = kotlinx.coroutines.CoroutineScope(Dispatchers.Default).launch { vm.state.collect {} }
        try {
            until { !vm.state.value.loading }
            val ringBefore = vm.state.value.logRing
            val nextBefore = vm.state.value.nextAction
            val lunch = { vm.state.value.meals.single { it.slot == MealSlot.LUNCH } }
            assertThat(lunch().state).isNotEqualTo(app.kalil.core.today.SlotState.LOGGED)
            runBlocking { rig.food.logDrink(DrinkRequest("coffee_milk", 250, "Coffee with milk")) }
            until { vm.state.value.energy.eatenKcal == 100 } // its calories count
            val withDrink = vm.state.value
            assertThat(withDrink.logRing).isEqualTo(ringBefore)
            assertThat(lunch().state).isNotEqualTo(app.kalil.core.today.SlotState.LOGGED)
            assertThat(withDrink.nextAction).isEqualTo(nextBefore) // still asks for his meal
            rig.log("Rice", 260.0, MealSlot.LUNCH)
            until { lunch().state == app.kalil.core.today.SlotState.LOGGED } // a real meal does
        } finally {
            job.cancel()
        }
    }

    // ---- FT-07: only the number is LTR in the drinks list and its chips ------------------------------------------

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `FT-07 Hebrew - 750 מ״ל reads number then unit - the LTR isolate holds the number only`() {
        runBlocking { rig.food.logDrink(DrinkRequest("water", 750, "מים")) }
        compose.setContent { TodayWithDrinks() }
        compose.scrollTo("עוד משקאות")
        compose.onNode(hasText("עוד משקאות") and hasClickAction()).performClick()
        val amount = "${ltrRun("750")} מ״ל"
        until { compose.onAllNodes(hasText(amount)).fetchSemanticsNodes().isNotEmpty() } // the timeline row
        compose.onAllNodes(hasText(ltrRun("750 מ״ל"), substring = true)).fetchSemanticsNodes().let {
            assertThat(it).isEmpty() // the unit is never inside the LTR run
        }
        // The "+ last" chip: "מים · ⁦750⁩ מ״ל".
        assertThat(
            compose.onAllNodes(hasContentDescription("מים · $amount", substring = true) and hasClickAction())
                .fetchSemanticsNodes(),
        ).isNotEmpty()
    }

    // ---- CR-02 (S2): "כמו אתמול" and ⋮ Duplicate are idempotent ---------------------------------------------------

    @Test
    fun `CR-02 a double tap on Same as yesterday gives one copy - after Undo it copies again`() {
        rig.log("Oats", 300.0, MealSlot.BREAKFAST, day = "2026-11-06")
        compose.setContent { rig.Today() }
        compose.scrollTo("Same as yesterday")
        val chip = compose.onNode(hasText("Same as yesterday") and hasClickAction())
        compose.runOnIdle {
            // Two taps before Today shows the copy (the second lands while the first is writing).
            chip.fetchSemanticsNode().config[SemanticsActions.OnClick].action?.invoke()
            chip.fetchSemanticsNode().config[SemanticsActions.OnClick].action?.invoke()
        }
        until { rig.live().count { it.entry.copiedFromId != null } == 1 }
        Thread.sleep(SETTLE_MS)
        assertThat(rig.live().filter { it.entry.mealSlot == MealSlot.BREAKFAST }).hasSize(1)
        until { rig.lastUndo() is UndoEvent.Copied }
        runBlocking { rig.food.undo(rig.lastUndo()!!) }
        until { rig.live().isEmpty() }
        // A new showing of the chip copies again (the action id is per showing, not per day).
        compose.scrollTo("Same as yesterday")
        compose.onNode(hasText("Same as yesterday") and hasClickAction()).performClick()
        until { rig.live().size == 1 }
    }

    @Test
    fun `CR-02 a double Duplicate gives one copy - a later Duplicate after Undo works again`() {
        val id = rig.log("Rice", 260.0, MealSlot.LUNCH)
        compose.setContent { rig.Today() }
        until { rig.vm.state.value.meals.any { m -> m.entries.any { it.id == id } } }
        compose.runOnIdle {
            rig.vm.duplicate(id)
            rig.vm.duplicate(id)
        }
        until { rig.live().size == 2 }
        Thread.sleep(SETTLE_MS)
        assertThat(rig.live()).hasSize(2)
        until { rig.lastUndo() is UndoEvent.Copied }
        runBlocking { rig.food.undo(rig.lastUndo()!!) }
        until { rig.live().size == 1 && rig.vm.state.value.meals.sumOf { it.entries.size } == 1 }
        compose.runOnIdle { rig.vm.duplicate(id) }
        until { rig.live().size == 2 }
    }

    // ---- CR-07: planned meals (up to +7) can be seen, edited and deleted ------------------------------------------

    @Test
    fun `CR-07 Today next day reaches a planned meal tomorrow - it shows, opens and deletes, and stops at +7`() {
        val planned = rig.log("Planned soup", 200.0, MealSlot.LUNCH, day = "2026-11-08")
        var opened: String? = null
        compose.setContent { rig.Today(onOpenEntry = { opened = it.id }) }
        with(rig) { compose.onNodeWithContentDescription("Next day").tap() }
        until { rig.vm.state.value.day == "2026-11-08" && rig.vm.state.value.dayOffset == -1 }
        compose.scrollTo("Planned soup")
        compose.onNode(hasText("Planned soup", substring = true) and hasClickAction()).performClick()
        until { opened == planned } // the edit sheet opens on it
        compose.scrollTo("Back to today") // a day ahead says so, one tap home
        rig.vm.deleteEntry(planned)
        until { rig.live("2026-11-08").isEmpty() }
        repeat(10) { rig.vm.nextDay() }
        until { rig.vm.state.value.day == "2026-11-14" } // clamped at today + 7
        assertThat(rig.vm.state.value.dayOffset).isEqualTo(-7)
    }

    @Test
    fun `CR-07 History opens a day up to a week ahead on Today`() {
        compose.setContent { rig.TodayWithCalendar() }
        val job = kotlinx.coroutines.CoroutineScope(Dispatchers.Default).launch { rig.history.state.collect {} }
        try {
            until { rig.history.state.value.today != null }
            compose.runOnIdle { rig.history.open(LocalDate.parse("2026-11-12")) }
            until { rig.vm.state.value.day == "2026-11-12" }
            compose.runOnIdle { rig.history.open(LocalDate.parse("2026-11-20")) } // past the week: the last day
            until { rig.vm.state.value.day == "2026-11-14" }
        } finally {
            job.cancel()
        }
    }

    // ---- CR-12: Move/Copy can target a few earlier days -----------------------------------------------------------

    @Test
    fun `CR-12 a meal logged today moves to yesterday from the dialog in 3 taps`() {
        val id = rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        compose.scrollTo("Toast")
        with(rig) {
            compose.onNodeWithContentDescription("More options: Toast").tap()
            until { compose.onAllNodesWithText("Move").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Move").tap()
            compose.onNode(hasText("Yesterday · 6.11") and hasAnyAncestor(isDialog())).tap()
            compose.onNode(hasText("Same meal") and hasAnyAncestor(isDialog())).tap()
        }
        until { runBlocking { rig.food.get(id)!!.entry.logicalDay } == "2026-11-06" }
        assertThat(rig.taps).isAtMost(4)
    }

    // ---- FT-03 / FT-13 / CR-13 / D4-06: delete copy counts items ------------------------------------------------

    @Test
    fun `FT-03 CR-13 D4-06 delete copy counts items - one item, a meal of 3 items, several meals`() {
        val r = res()
        assertThat(r.getString(R.string.snack_deleted)).isEqualTo("Item deleted")
        assertThat(r.getQuantityString(R.plurals.snack_deleted_meal, 3, 3)).isEqualTo("Meal deleted · 3 items")
        assertThat(r.getQuantityString(R.plurals.snack_deleted_many, 4, 4)).isEqualTo("4 items deleted")
        assertThat(r.getQuantityString(R.plurals.select_delete_n, 1, 1)).isEqualTo("Delete one item")
        val meal = runBlocking {
            rig.food.log(
                app.kalil.data.repo.LogRequest(
                    app.kalil.core.model.FoodSource.MANUAL,
                    listOf("Rice", "Chicken", "Salad").map {
                        app.kalil.data.repo.NewItem(
                            it,
                            100.0,
                            100.0,
                            5.0,
                            5.0,
                            5.0,
                            app.kalil.core.model.ItemOrigin.MANUAL,
                        )
                    },
                    MealSlot.LUNCH,
                ),
            ).entryId
        }
        val single = rig.log("Apple", 80.0, MealSlot.SNACK)
        runBlocking {
            rig.food.softDelete(meal)
            rig.food.softDelete(single)
            assertThat(rig.vm.deletedItemCount(listOf(meal))).isEqualTo(3) // "Meal deleted · 3 items"
            assertThat(rig.vm.deletedItemCount(listOf(single))).isEqualTo(1) // "Item deleted"
            assertThat(rig.vm.deletedItemCount(listOf(meal, single))).isEqualTo(4) // "4 items deleted"
        }
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `FT-03 FT-13 Hebrew - הפריט נמחק, נמחקה ארוחה · 3 פריטים, נמחקו N פריטים, מחק פריט אחד`() {
        val r = res()
        assertThat(r.getString(R.string.snack_deleted)).isEqualTo("הפריט נמחק")
        assertThat(r.getQuantityString(R.plurals.snack_deleted_meal, 3, 3)).isEqualTo("נמחקה ארוחה · 3 פריטים")
        assertThat(r.getQuantityString(R.plurals.snack_deleted_many, 2, 2)).isEqualTo("נמחקו 2 פריטים")
        assertThat(r.getQuantityString(R.plurals.select_delete_n, 1, 1)).isEqualTo("מחק פריט אחד")
    }

    @Test
    fun `D4-06 Select all then Delete asks about the items of the day, not the meals`() {
        runBlocking {
            rig.food.log(
                app.kalil.data.repo.LogRequest(
                    app.kalil.core.model.FoodSource.MANUAL,
                    listOf("Rice", "Chicken").map {
                        app.kalil.data.repo.NewItem(
                            it,
                            100.0,
                            100.0,
                            5.0,
                            5.0,
                            5.0,
                            app.kalil.core.model.ItemOrigin.MANUAL,
                        )
                    },
                    MealSlot.LUNCH,
                ),
            )
        }
        rig.log("Apple", 80.0, MealSlot.SNACK)
        compose.setContent { rig.Today() }
        compose.scrollTo("Apple")
        compose.runOnIdle { rig.vm.selectAll() }
        until { rig.vm.selection.value.size == 2 }
        compose.onNode(hasText("Delete") and hasClickAction()).performClick()
        until { runCatching { compose.onNodeWithText("Delete all 3 items of this day?").assertExists() }.isSuccess }
    }

    // ---- FT-09: the meal-move card in plain words, and its Undo ---------------------------------------------------

    @Test
    fun `FT-09 Move on the you-usually-eat card offers Undo, and Undo puts the window back`() {
        rig.withMealMoves = true
        runBlocking { lunchesAt14() }
        val vm = rig.vm
        compose.setContent { rig.Today() }

        fun lunch() = runBlocking { rig.t.db.mealWindowDao().all().single { it.mealSlot == MealSlot.LUNCH } }
        var offered: app.kalil.data.entity.MealWindowEntity? = null
        val bg = kotlinx.coroutines.CoroutineScope(Dispatchers.Default)
        bg.launch { vm.mealMove.collect {} }
        bg.launch { offered = vm.mealMoveUndo.first() }
        try {
            until { vm.mealMove.value != null }
            val before = lunch()
            vm.answerMealMove(true)
            until { offered != null }
            val undoTo = checkNotNull(offered)
            assertThat(undoTo.startMin).isEqualTo(before.startMin)
            val moved = lunch()
            assertThat(moved.startMin).isEqualTo(14 * 60)
            vm.undoMealMove(undoTo)
            until { lunch().startMin == before.startMin }
            val back = lunch()
            assertThat(back.startMin to back.endMin).isEqualTo(before.startMin to before.endMin)
            assertThat(back.updatedAt).isGreaterThan(moved.updatedAt)
        } finally {
            bg.cancel()
        }
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `FT-09 FT2-05 Hebrew - the card says what moves, and the snackbar says שעת הארוחה הוזזה`() {
        val lunch = app.kalil.core.reminders.MealWindow(MealSlot.LUNCH, 12 * 60 + 30, 14 * 60)
        val s = app.kalil.core.reminders.MoveSuggestion(
            MealSlot.LUNCH,
            14 * 60,
            lunch,
            lunch.copy(startMin = 14 * 60, endMin = 15 * 60 + 30),
            9,
        )
        compose.setContent { KalilTheme { MealMoveCard(s) {} } }
        // FT2-05: his usual time for that meal moves — never read as the meal he just logged.
        compose.onNodeWithText("להזיז את שעת", substring = true).assertExists()
        compose.onNodeWithText("הקבועה ל-", substring = true).assertExists()
        compose.onNodeWithText("גם התזכורת תזוז.", substring = true).assertExists()
        compose.onNodeWithText("להשאיר את השעה").assertExists()
        assertThat(res().getString(R.string.snack_meal_time_moved)).isEqualTo("שעת הארוחה הוזזה")
    }

    // ---- FT-11: the spotlight at large text -----------------------------------------------------------------------

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FT-11 at 200 percent the spotlight button sits under its text and Claude stays on one line`() {
        compose.setContent {
            KalilTheme {
                SpotlightTile(
                    Icons.Rounded.Star,
                    "הודעה מ-Claude",
                    "החלבון במסלול. כל הכבוד על ארוחת הבוקר.",
                    KalilTheme.data.calories,
                    actionLabel = "פתח את Claude",
                    onAction = {},
                )
            }
        }
        val title = compose.onNodeWithText("הודעה מ-Claude").fetchSemanticsNode()
        val button = compose.onNode(hasText("פתח את Claude") and hasClickAction()).fetchSemanticsNode()
        assertThat(button.boundsInRoot.top).isAtLeast(title.boundsInRoot.bottom) // stacked, not squeezed beside
        val label = compose.onNodeWithText("פתח את Claude", useUnmergedTree = true).fetchSemanticsNode()
        val layout = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        label.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layout)
        assertThat(layout.single().lineCount).isEqualTo(1) // "Claude" never breaks mid-word
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FT-11 at 200 percent the next-action card button sits under its text, Claude on one line`() {
        compose.setContent {
            KalilTheme {
                app.kalil.ui.components.NextActionCard("ארוחת צהריים — צלם עכשיו ב-Claude", "צלם ב-Claude", {})
            }
        }
        val text = compose.onNodeWithText("ארוחת צהריים — צלם עכשיו ב-Claude").fetchSemanticsNode()
        val button = compose.onNode(hasText("צלם ב-Claude") and hasClickAction()).fetchSemanticsNode()
        assertThat(button.boundsInRoot.top).isAtLeast(text.boundsInRoot.bottom)
        val layout = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        text.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layout)
        val words = layout.single()
        val claude = words.layoutInput.text.text.indexOf("Claude")
        assertThat(words.getLineForOffset(claude)).isEqualTo(words.getLineForOffset(claude + "Claude".length - 1))
    }

    @Test
    fun `FT-11 at normal text the spotlight button stays beside its text`() {
        compose.setContent {
            KalilTheme {
                SpotlightTile(Icons.Rounded.Star, "Claude", "Protein is on track.", KalilTheme.data.calories, "Open", {
                })
            }
        }
        val title = compose.onNodeWithText("Claude").fetchSemanticsNode()
        val button = compose.onNode(hasText("Open") and hasClickAction()).fetchSemanticsNode()
        assertThat(button.boundsInRoot.top).isLessThan(title.boundsInRoot.bottom)
    }

    // ---- helpers --------------------------------------------------------------------------------------------------

    /** Seven lunches logged while eating, at 14:00, Oct 31 – Nov 6; now = Nov 7 15:00 (as T418's). */
    private suspend fun lunchesAt14() {
        val zone = java.time.ZoneId.of("Asia/Bangkok")

        fun at(month: Int, day: Int, h: Int) =
            java.time.LocalDateTime.of(2026, month, day, h, 0).atZone(zone).toInstant().toEpochMilli()

        fun clockTo(millis: Long) = rig.t.advance(millis - rig.t.clock.millis())
        val days = listOf(10 to 31) + (1..6).map { 11 to it }
        days.forEach { (m, d) ->
            clockTo(at(m, d, 14))
            rig.log("Lunch", 500.0, MealSlot.LUNCH)
        }
        clockTo(at(11, 7, 15))
    }

    private companion object {
        const val SETTLE_MS = 300L
    }
}
