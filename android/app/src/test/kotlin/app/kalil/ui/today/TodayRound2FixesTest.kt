package app.kalil.ui.today

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.today.SlotState
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.repo.DrinkOutcome
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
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
 * T419 round 2 on Today: a day ahead says it is ahead (FT2-02, FT2-09), the meal-move card at 200 % and its copy
 * (FT2-04, FT2-05), "More" vs "More options" (FT2-06), the earlier-day copy (FT2-08), the calendar's days ahead
 * (FT2-14), the moved-to date (FT2-15) and which drinks make a meal (CR2-01, CR2-02). Clock: Sat 2026-11-07 13:00
 * Bangkok, the default meal windows.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class TodayRound2FixesTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun res() = ApplicationProvider.getApplicationContext<android.content.Context>().resources

    /** Today on tomorrow, with a planned lunch on it. */
    private fun tomorrow(soup: Boolean = true, food: Boolean = false) {
        if (soup) rig.log("Planned soup", 200.0, MealSlot.LUNCH, day = "2026-11-08")
        // 011 T611: the meals and their "+" live in Food; home shows the summary.
        compose.setContent { if (food) rig.Food() else rig.Today() }
        compose.runOnIdle { rig.vm.nextDay() } // the › button (its label is in his language)
        until { rig.vm.state.value.day == "2026-11-08" }
    }

    // ---- FT2-02 / FT2-09: a day ahead --------------------------------------------------------------------------

    @Test
    fun `FT2-02 on a day ahead there is no per-meal plus, and the card says adds go to today`() {
        tomorrow(food = true)
        compose.scrollTo("Planned soup")
        compose.onNode(hasContentDescription("Add to Lunch")).assertDoesNotExist()
        // 011 T611: the "adds go to today" card is home's (FT2-09 below); Food shows the planned meals.
        // Back on today the "+" is there again.
        rig.vm.toToday()
        until { rig.vm.state.value.dayOffset == 0 }
        compose.scrollTo("Lunch")
        compose.onNode(hasContentDescription("Add to Lunch")).assertExists()
    }

    @Test
    fun `FT2-09 a day ahead says Tomorrow, its ring says left as planned, and it can't be marked complete`() {
        tomorrow(soup = false) // no target in this rig: a planned meal would read as "over"
        compose.onNodeWithText("Tomorrow · planned").assertIsDisplayed()
        compose.scrollTo("anything else you add goes to today.", substring = true) // FT2-02 / FT3-02 copy, on home
        // The ring (a drawing) speaks its numbers: on a day ahead they are what is left as planned.
        compose.onNode(hasContentDescription("as planned", substring = true)).assertExists()
        assertThat(res().getString(R.string.today_planned_caption)).isEqualTo("left as planned")
        compose.onNodeWithText(res().getString(R.string.close_day_open_footer)).assertDoesNotExist()
        compose.onNodeWithContentDescription("Next day").performClick()
        until { rig.vm.state.value.day == "2026-11-09" }
        compose.onNodeWithText("Planned").assertIsDisplayed() // two days ahead: just "Planned"
        rig.vm.toToday()
        until { rig.vm.state.value.dayOffset == 0 }
        compose.onNodeWithText("Planned").assertDoesNotExist()
        compose.scrollTo(res().getString(R.string.close_day_open_footer)) // today keeps its door (008 FR-E09)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FT2-02 FT2-09 Hebrew at 200 percent - מחר · מתוכנן, נשארו לפי התכנון, adds go to today`() {
        tomorrow(soup = false)
        compose.onNodeWithText("מחר · מתוכנן").assertExists()
        compose.onNode(hasContentDescription("לפי התכנון", substring = true)).assertExists()
        assertThat(res().getString(R.string.today_planned_caption)).isEqualTo("נשארו לפי התכנון")
        compose.scrollTo("כל דבר אחר שתוסיף יירשם להיום.", substring = true) // FT3-02 copy
        compose.onNode(hasContentDescription("הוסף ל" + res().getString(R.string.slot_lunch), substring = true))
            .assertDoesNotExist()
    }

    // ---- FT2-08: an earlier day ------------------------------------------------------------------------------------

    @Test
    fun `FT2-08 an earlier day's card says what he adds there is logged to that day`() {
        compose.setContent { rig.Today() }
        compose.onNodeWithContentDescription("Previous day").performClick()
        until { rig.vm.state.value.dayOffset == 1 }
        compose.scrollTo("Add it from here — it's logged to this day.", substring = true)
        compose.onNodeWithText("always log to now", substring = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `FT2-08 Hebrew - הוסף אותה מכאן, היא תירשם ליום הזה`() {
        assertThat(res().getString(R.string.past_day_text))
            .isEqualTo("זה יום קודם. שכחת ארוחה? הוסף אותה מכאן — היא תירשם ליום הזה.")
    }

    // ---- FT2-04 / FT2-05: the meal-move card -------------------------------------------------------------------

    private val suggestion = app.kalil.core.reminders.MealWindow(MealSlot.LUNCH, 12 * 60 + 30, 14 * 60).let {
        app.kalil.core.reminders.MoveSuggestion(MealSlot.LUNCH, 14 * 60, it, it.copy(startMin = 14 * 60), 9)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FT2-04 at 200 percent the meal-move answers stack full width and never break`() {
        compose.setContent { KalilTheme { MealMoveCard(suggestion) {} } }
        val yes = compose.onNode(hasText("להזיז ל-", substring = true) and hasClickAction()).fetchSemanticsNode()
        val no = compose.onNode(hasText("להשאיר את השעה") and hasClickAction()).fetchSemanticsNode()
        assertThat(no.boundsInRoot.top).isAtLeast(yes.boundsInRoot.bottom) // one under the other
        assertThat(yes.boundsInRoot.width).isWithin(1f).of(no.boundsInRoot.width) // both full width
        listOf("להשאיר את השעה").forEach { label ->
            val node = compose.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
            val layout = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            node.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(layout)
            assertThat(layout.single().lineCount).isEqualTo(1)
        }
    }

    @Test
    fun `FT2-04 at normal text the answers stay side by side`() {
        compose.setContent { KalilTheme { MealMoveCard(suggestion) {} } }
        val yes = compose.onNode(hasText("Move to", substring = true) and hasClickAction()).fetchSemanticsNode()
        val no = compose.onNode(hasText("Keep the time", substring = true) and hasClickAction()).fetchSemanticsNode()
        assertThat(no.boundsInRoot.top).isLessThan(yes.boundsInRoot.bottom)
    }

    @Test
    fun `FT2-05 the card says his usual lunch time moves - not this meal's`() {
        compose.setContent { KalilTheme { MealMoveCard(suggestion) {} } }
        compose.onNodeWithText("Move your usual lunch time to", substring = true).assertExists()
        compose.onNodeWithText("this meal", substring = true).assertDoesNotExist()
    }

    // ---- FT2-06: More vs More options ----------------------------------------------------------------------------

    @Test
    fun `FT2-06 the steppers' plus says More and the meal's three dots say More options`() {
        assertThat(res().getString(R.string.cd_more, "3 min")).isEqualTo("More: 3 min")
        assertThat(res().getString(R.string.cd_more_options, "Toast")).isEqualTo("More options: Toast")
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Food() } // 011 T611: the meal rows live in Food
        compose.scrollTo("Toast")
        compose.onNodeWithContentDescription("More options: Toast").assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `FT2-06 Hebrew - יותר for the steppers, עוד אפשרויות for the menu`() {
        assertThat(res().getString(R.string.cd_more, "3")).isEqualTo("יותר: 3")
        assertThat(res().getString(R.string.cd_more_options, "טוסט")).isEqualTo("עוד אפשרויות: טוסט")
    }

    // ---- FT2-14: days ahead in the calendar ----------------------------------------------------------------------

    @Test
    fun `FT2-14 a day ahead in the calendar reads as planned, a past day doesn't`() {
        compose.setContent { rig.TodayWithCalendar() }
        compose.onNodeWithContentDescription("Calendar: go to any day").performClick()
        until {
            compose.onAllNodes(hasContentDescription("November 9, 2026", substring = true))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasContentDescription("November 9, 2026, nothing logged, planned", substring = true))
            .assertExists()
        compose.onNode(hasContentDescription("November 5, 2026, nothing logged", substring = true))
            .assertExists()
        compose.onNode(hasContentDescription("November 5, 2026, nothing logged, planned", substring = true))
            .assertDoesNotExist()
        compose.onNodeWithText("Planned").assertExists() // the legend says what the slanted days are
    }

    // ---- CR2-02 / CR2-01: which drinks make a meal ---------------------------------------------------------------

    private fun lunch() = rig.vm.state.value.meals.single { it.slot == MealSlot.LUNCH }

    @Test
    fun `CR2-02 a latte with a sandwich he added marks lunch logged on Today - the latte alone doesn't`() {
        val vm = rig.vm
        compose.setContent { rig.Today() }
        val job = kotlinx.coroutines.CoroutineScope(Dispatchers.Default).launch { vm.state.collect {} }
        try {
            until { !vm.state.value.loading }
            val latte = runBlocking {
                rig.food.logDrink(DrinkRequest("coffee_milk", 250, "Latte"))
            } as DrinkOutcome.Logged
            until { vm.state.value.energy.eatenKcal == 100 }
            assertThat(lunch().state).isNotEqualTo(SlotState.LOGGED)
            val meal = runBlocking { rig.food.get(latte.foodEntryId!!)!! }
            val sandwich = FoodItemEntity(
                "sandwich",
                rig.t.clock.millis() + 1,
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
            runBlocking { rig.food.save(meal.entry, meal.items + sandwich) }
            until { vm.state.value.energy.eatenKcal == 450 }
            until { lunch().state == SlotState.LOGGED } // a sandwich makes it a meal (same as the reminders)
        } finally {
            job.cancel()
        }
    }

    @Test
    fun `CR2-01 a Claude sandwich with a glass of water is lunch - the glass shows 0 kcal in the drinks list`() {
        val vm = rig.vm
        compose.setContent { rig.Today() }
        val job = kotlinx.coroutines.CoroutineScope(Dispatchers.Default).launch { vm.state.collect {} }
        try {
            until { !vm.state.value.loading }
            runBlocking {
                rig.food.log(
                    LogRequest(
                        FoodSource.CLAUDE,
                        listOf(
                            NewItem("Sandwich", 150.0, 350.0, 15.0, 40.0, 12.0, ItemOrigin.AI),
                            NewItem("Water", null, 0.0, 0.0, 0.0, 0.0, ItemOrigin.AI, drink = "water", ml = 300.0),
                        ),
                        MealSlot.LUNCH,
                        aiStatus = AiStatus.CONFIRMED,
                    ),
                )
            }
            until { vm.state.value.waterMl == 300 }
            until { lunch().state == SlotState.LOGGED }
            assertThat(vm.state.value.waterEntries.single().kcal).isEqualTo(0) // never the sandwich's 350
        } finally {
            job.cancel()
        }
    }

    @Test
    fun `day steps - two quick taps on next day land two days on, never one (SelectedDay is atomic)`() {
        val today = LocalDate.parse("2026-11-07")
        repeat(STEP_ROUNDS) {
            val day = SelectedDay(rig.t.dayClock)
            val gate = java.util.concurrent.CyclicBarrier(2)
            val threads = List(2) {
                Thread {
                    gate.await()
                    day.next(today)
                }
            }
            threads.forEach { it.start() }
            threads.forEach { it.join() }
            assertThat(day.shown(today)).isEqualTo(today.plusDays(2))
        }
    }

    // ---- FT2-07 / FT2-10 / FT2-11 ---------------------------------------------------------------------------------

    // 014 T686 (copy.md § What's new): the notes now describe 1.9.4 — three lines, no medication line; the gating and
    // the scrolling list are unchanged (the 1.9.3 line these tests pinned is gone with the release it described).
    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FT2-07 What's new lists the release's items - the module's only while it is on - and its list scrolls`() {
        assertThat(res().getStringArray(R.array.whats_new_items))
            .asList().containsExactly(
                "ה־+ תמיד רושם להיום, מכל לשונית.",
                "הגרפים מראים ממוצע אחרי השבוע הראשון, גם כשחסר יום.",
                "קל יותר לקרוא בטקסט גדול, ושחזור והתחלה מחדש בטוחים יותר.",
            ).inOrder()
        assertThat(res().getStringArray(R.array.whats_new_items_med)).isEmpty()
        compose.setContent { KalilTheme { app.kalil.ui.settings.WhatsNewDialog(onDismiss = {}, moduleOn = true) } }
        compose.onNode(androidx.compose.ui.test.hasScrollAction()).assertExists()
        val last = res().getStringArray(R.array.whats_new_items).last()
        compose.onNode(androidx.compose.ui.test.hasScrollAction())
            .performScrollToNode(hasText("• $last"))
        compose.onNodeWithText("• $last").assertIsDisplayed()
    }

    @Test
    fun `FT2-07 English has the same items, and nothing about the module while it is off (P13)`() {
        assertThat(res().getStringArray(R.array.whats_new_items))
            .asList().containsExactly(
                "The + button always logs for today, from any tab.",
                "Charts show your average after the first week, even with a missing day.",
                "Easier to read at large text, and a safer restore and start over.",
            ).inOrder()
        assertThat(res().getStringArray(R.array.whats_new_items_med)).isEmpty()
        assertThat(res().getString(R.string.whats_new_version)).isEqualTo("1.9.5")
        compose.setContent { KalilTheme { app.kalil.ui.settings.WhatsNewDialog(onDismiss = {}) } }
        compose.onNodeWithText("always logs for today", substring = true).assertExists()
        compose.onNodeWithText("Medication", substring = true).assertDoesNotExist()
        compose.onNodeWithText("visit", substring = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `FT2-10 no string says תזכורות המים - drinks reminders everywhere`() {
        val ids = listOf(
            R.string.reminder_intensity_calm_note,
            R.string.reminder_intensity_normal_note,
            R.string.handoff_notif_why,
            R.string.day_reminders_moved,
        )
        ids.forEach { id ->
            val text = res().getString(id)
            assertThat(text).doesNotContain("תזכורות המים")
            assertThat(text).doesNotContain("והמים")
            assertThat(text).contains("השתייה")
        }
    }

    @Test
    fun `FT2-11 the meal being updated is named once - the diff doesn't repeat its day`() {
        val update = app.kalil.ui.claudemeal.ClaudeUpdateUi(
            entryId = "e1",
            expectedUpdatedAt = 1,
            kcalBefore = 380,
            time = "13:10",
            otherDay = "2026-11-06",
            default = app.kalil.core.claude.ClaudeUpdate.Action.REPLACE,
            slot = MealSlot.LUNCH,
            day = "2026-11-06",
        )
        compose.setContent {
            KalilTheme {
                app.kalil.ui.claudemeal.ClaudeMealScreen(
                    app.kalil.ui.claudemeal.ClaudeMealUiState(loading = false, update = update),
                    app.kalil.ui.claudemeal.ClaudeMealActions(),
                )
            }
        }
        compose.onNodeWithText("Meal being updated: Lunch · Nov 6, 2026", substring = true).assertExists()
        compose.onNodeWithText("Was 380 → now", substring = true).assertExists()
        compose.onNodeWithText("On Nov 6", substring = true).assertDoesNotExist() // the day once, not twice
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `FT2-11 Hebrew - הארוחה שמתעדכנת`() {
        assertThat(res().getString(R.string.claude_update_which, "א", "ב", "ג")).isEqualTo("הארוחה שמתעדכנת: א · ב · ג")
    }

    private companion object {
        const val STEP_ROUNDS = 200
    }
}
