package app.kalil.ui.today

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.FoodItemEntity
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
 * T419 round 3 on Today: a day ahead's chip is "Same as today" (FT3-02), an earlier day's tile logs onto that day
 * (FT3-03) and its ring says "left that day" (FT3-04), no FAB on a day ahead (FT3-05), a planned day over target
 * (FT3-09), the Hebrew move answer (FT3-10) and an orphan drink's calories (CR3-08). Clock: Sat 2026-11-07 13:00
 * Bangkok, the default meal windows.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class TodayRound3FixesTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun res() = ApplicationProvider.getApplicationContext<android.content.Context>().resources

    private fun drinks(day: String) = runBlocking { rig.t.db.waterEntryDao().observeDay(day).first() }

    /** Today wired as [TodayRoute] wires it: its drinks, ‹ day ›, back to today. */
    @Composable
    private fun TodayWired() {
        val vm = rig.vm
        val state by vm.state.collectAsStateWithLifecycle()
        KalilTheme {
            Box {
                TodayScreen(
                    state,
                    {},
                    onAddWater = vm::addWater,
                    onAddDrink = { d, ml, n -> vm.addDrink(d, ml, n) },
                    onAddDrinkOnDay = { d, ml, n, day -> vm.addDrink(d, ml, n, day) },
                    onToday = { vm.toToday() },
                    onNextDay = { vm.nextDay() },
                    onPreviousDay = { vm.previousDay() },
                )
            }
        }
    }

    /** 011 T608: the meals (and their „כמו היום“ / „כמו אתמול“) live in Food. */
    @Composable
    private fun FoodWired() {
        val vm = rig.vm
        val state by vm.state.collectAsStateWithLifecycle()
        val selection by vm.selection.collectAsStateWithLifecycle()
        KalilTheme {
            app.kalil.ui.FabFrame {
                // 014 T664 (D-109): the frame's „+“
                app.kalil.ui.food.FoodDayScreen(
                    state,
                    onToday = { vm.toToday() },
                    onNextDay = { vm.nextDay() },
                    onPreviousDay = { vm.previousDay() },
                    selection = selection,
                    entryActions = remember { vm.entryActions() },
                )
            }
        }
    }

    /** 011 T611: where the job lives now — Food for the meals, the Water area for the drinks. */
    private enum class Where { HOME, FOOD, WATER }

    @Composable
    private fun Wired(where: Where) = when (where) {
        Where.HOME -> TodayWired()
        Where.FOOD -> FoodWired()
        Where.WATER -> KalilTheme {
            app.kalil.ui.areas.WaterAreaRoute(onBack = {}, onOpenChanges = {}, viewModel = rig.vm, medVm = rig.medVm)
        }
    }

    private fun tomorrow(where: Where = Where.FOOD) {
        compose.setContent { Wired(where) }
        compose.runOnIdle { rig.vm.nextDay() }
        until { rig.vm.state.value.day == "2026-11-08" }
    }

    private fun yesterday(where: Where = Where.HOME) {
        compose.setContent { Wired(where) }
        compose.runOnIdle { rig.vm.previousDay() }
        until { rig.vm.state.value.day == "2026-11-06" }
    }

    // ---- FT3-02 (S3) ----------------------------------------------------------------------------------------------

    @Test
    fun `FT3-02 on tomorrow the chip says Same as today and copies today's lunch there, with Undo`() {
        rig.log("Chicken salad", 450.0, MealSlot.LUNCH) // today
        tomorrow()
        compose.scrollTo("Same as today")
        compose.onNode(hasText("Same as yesterday")).assertDoesNotExist()
        with(rig) { compose.onNode(hasText("Same as today") and hasClickAction()).tap() }
        until { rig.live("2026-11-08").map { it.items.single().name } == listOf("Chicken salad") }
        until { rig.lastUndo() is UndoEvent.Copied }
        assertThat(rig.live().map { it.items.single().name }).containsExactly("Chicken salad") // today's stays
        // home's planned-day card says what the chip copies (011 T611: the chip is in Food, the card on home)
        assertThat(res().getString(R.string.ahead_day_text)).contains("“Same as today” copies today's meal here")
    }

    @Test
    fun `FT3-02 two days ahead it still copies today's meal - what the chip says`() {
        rig.log("Chicken salad", 450.0, MealSlot.LUNCH)
        rig.log("Planned soup", 200.0, MealSlot.LUNCH, day = "2026-11-08") // tomorrow's lunch, a different one
        tomorrow()
        compose.runOnIdle { rig.vm.nextDay() }
        until { rig.vm.state.value.day == "2026-11-09" }
        until { rig.vm.state.value.meals.first { it.slot == MealSlot.LUNCH }.yesterdayIds.isNotEmpty() }
        val today = rig.live().single().entry.id
        assertThat(rig.vm.state.value.meals.first { it.slot == MealSlot.LUNCH }.yesterdayIds).containsExactly(today)
    }

    @Test
    fun `FT3-02 today and earlier days keep Same as yesterday`() {
        rig.log("Toast", 200.0, MealSlot.BREAKFAST, day = "2026-11-06")
        compose.setContent { FoodWired() }
        compose.scrollTo("Same as yesterday")
        compose.onNode(hasText("Same as today")).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FT3-02 Hebrew at 200 percent - כמו היום, and the card says what it copies`() {
        rig.log("Chicken salad", 450.0, MealSlot.LUNCH)
        tomorrow()
        compose.scrollTo("כמו היום")
        compose.onNode(hasText(res().getString(R.string.same_as_yesterday))).assertDoesNotExist()
        assertThat(res().getString(R.string.ahead_day_text)).contains("„כמו היום“ מעתיק לכאן את הארוחה של היום")
    }

    // ---- FT3-03 (S3) ----------------------------------------------------------------------------------------------

    @Test
    fun `FT3-03 on an earlier day the Water area's +250 logs onto that day, with Undo`() {
        yesterday(Where.WATER) // 011 T611: home's pills are hidden on an earlier day; the area logs onto it
        compose.scrollTo("Edit cups") // 014 FR-V23: the header names the area
        val again = compose.onNode(hasContentDescription("Log again: Water", substring = true) and hasClickAction())
        with(rig) { again.tap() }
        until { drinks("2026-11-06").map { it.ml } == listOf(250) }
        assertThat(drinks("2026-11-07")).isEmpty() // not today
        assertThat(rig.vm.state.value.day).isEqualTo("2026-11-06") // he stays on that day
        until { rig.lastUndo() is UndoEvent.WaterLogged }
        runBlocking { rig.food.undo(rig.lastUndo()!!) }
        until { drinks("2026-11-06").isEmpty() }
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FT3-03 Hebrew at 200 percent - רשום שוב logs onto the earlier day`() {
        yesterday(Where.WATER)
        compose.scrollTo(res().getString(R.string.drinks_edit_cups))
        compose.onNode(hasContentDescription("רשום שוב", substring = true) and hasClickAction()).performClick()
        until { drinks("2026-11-06").size == 1 }
        assertThat(drinks("2026-11-07")).isEmpty()
    }

    @Test
    fun `FT3-03 a day ahead's Water area still logs to today`() {
        tomorrow(Where.WATER)
        compose.scrollTo("Edit cups") // 014 FR-V23: the header names the area
        compose.onNode(hasContentDescription("Log again: Water", substring = true) and hasClickAction()).performClick()
        until { drinks("2026-11-07").size == 1 }
        assertThat(drinks("2026-11-08")).isEmpty()
    }

    // ---- FT3-04 (S3) ----------------------------------------------------------------------------------------------

    @Test
    fun `FT3-04 an earlier day's ring says left that day - TalkBack too`() {
        yesterday()
        compose.onNode(hasContentDescription("that day", substring = true)).assertExists()
        assertThat(res().getString(R.string.past_left_caption)).isEqualTo("left that day")
        assertThat(leftCaption(rig.vm.state.value, over = false)).isEqualTo(R.string.past_left_caption)
        compose.runOnIdle { rig.vm.toToday() }
        until { rig.vm.state.value.dayOffset == 0 }
        assertThat(leftCaption(rig.vm.state.value, over = false)).isEqualTo(R.string.today_left_caption)
        compose.onNode(hasContentDescription("that day", substring = true)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FT3-04 Hebrew at 200 percent - נשארו ביום הזה`() {
        yesterday()
        assertThat(res().getString(R.string.past_left_caption)).isEqualTo("נשארו ביום הזה")
        compose.onNode(hasContentDescription("ביום הזה", substring = true)).assertExists()
    }

    // ---- FT3-05 / FT3-09 / FT3-10 ---------------------------------------------------------------------------------

    @Test
    fun `FT3-05 a day ahead has no FAB - Back to today is never covered`() {
        compose.setContent { FoodWired() } // 014 T664: Food's day rules for the frame's „+“ (D-109)
        compose.onNodeWithContentDescription("Log something").assertExists()
        compose.runOnIdle { rig.vm.nextDay() }
        until { rig.vm.state.value.dayOffset == -1 }
        compose.onNodeWithContentDescription("Log something").assertDoesNotExist()
    }

    @Test
    fun `FT3-09 a planned day over target says over target as planned - never tomorrow we keep going`() {
        val planned = TodaySamples.tomorrow
        assertThat(leftCaption(planned, over = true)).isEqualTo(R.string.today_planned_over_caption)
        assertThat(leftCaption(planned.copy(dayOffset = 0), over = true)).isEqualTo(R.string.today_over_caption)
        assertThat(res().getString(R.string.today_planned_over_caption)).isEqualTo("over target as planned")
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `FT3-09 FT3-10 Hebrew - מעל היעד לפי התכנון, להזיז ל`() {
        assertThat(res().getString(R.string.today_planned_over_caption)).isEqualTo("מעל היעד לפי התכנון")
        assertThat(res().getString(R.string.meal_move_yes, "14:00")).isEqualTo("להזיז ל-14:00")
    }

    // ---- CR3-08 ---------------------------------------------------------------------------------------------------

    @Test
    fun `CR3-08 a drink whose own item he removed shows no calories - never his sandwich's`() {
        val latte = runBlocking {
            rig.food.logDrink(DrinkRequest("coffee_milk", 250, "Latte")) as DrinkOutcome.Logged
        }
        val meal = runBlocking { rig.food.get(latte.foodEntryId!!)!! }
        val sandwich = FoodItemEntity(
            "sandwich",
            rig.t.clock.millis(),
            0,
            null,
            meal.entry.id,
            "Sandwich",
            150.0,
            350.0,
            15.0,
            40.0,
            12.0,
            ItemOrigin.MANUAL,
        )
        runBlocking { rig.food.save(meal.entry, listOf(sandwich)) } // the latte item is gone, a sandwich instead
        compose.setContent { TodayWired() }
        until { rig.vm.state.value.waterEntries.size == 1 }
        assertThat(rig.vm.state.value.waterEntries.single().kcal).isEqualTo(0)
    }

    @Test
    fun `CR3-08 a latte with its own item still shows the latte's calories`() {
        runBlocking { rig.food.logDrink(DrinkRequest("coffee_milk", 250, "Latte")) }
        compose.setContent { TodayWired() }
        until { rig.vm.state.value.waterEntries.size == 1 }
        assertThat(rig.vm.state.value.waterEntries.single().kcal).isGreaterThan(0)
    }
}
