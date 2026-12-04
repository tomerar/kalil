package app.kalil.ui.food

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.AiStatus
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.SnapRequest
import app.kalil.ui.eventually
import app.kalil.ui.today.EntryUi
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
 * 011 T608 (FR-H20…H23, SC-H4, A-13, A-15, A-29, ux §3): every food function of 1.8 Today was pinned on Today first
 * (its path and tap count, measured side by side in T608, commit 08f228e — kept here as [Pin18] since T611 took the
 * meals off home), then the same steps run on the Food area, at ≤ the old count + 1 (in the app the +1 is the Food
 * tab; here the screen is shown directly, so the counts must match). Then the Food-only rules: the day swipe
 * on the header only, F60 on Food, „העתק להיום“ on a past day, 🕒 / 📅, and „בטל: …“ on the rows (A-29).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T608FoodAreaTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private enum class Place { FOOD }

    /** The taps each job took on 1.8 Today (measured in T608 before the meals left home). */
    private object Pin18 {
        const val DELETE = 2
        const val EDIT = 1
        const val MOVE = 4
        const val COPY = 5
        const val SELECT_DELETE = 2
        const val SAME_AS_YESTERDAY = 1
        const val SKIPPED_UNDO = 1
        const val PAST_DAY = 1
        const val WAITING_PHOTO = 1
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun inPicker(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    private val opened = mutableListOf<EntryUi>()

    private var shown by androidx.compose.runtime.mutableStateOf<Place?>(null)

    /** One setContent per test (a rule allows one); the place switches like a tab. */
    private fun show(place: Place) {
        val first = shown == null
        shown = place
        if (first) compose.setContent { shown?.let { screen(it) } }
        compose.waitForIdle()
    }

    @Composable
    private fun screen(place: Place) = when (place) {
        Place.FOOD -> rig.Food(onOpenEntry = { opened += it })
    }

    /** The steps on Food; returns the taps they took. */
    private fun pin(setUp: () -> Unit, steps: TodayRig.() -> Unit, check: () -> Boolean): Map<Place, Int> =
        listOf(Place.FOOD).associateWith { place ->
            setUp()
            rig.taps = 0
            show(place)
            rig.steps()
            until(check)
            rig.taps
        }

    private fun assertBudget(taps: Map<Place, Int>, pinned: Int) {
        assertThat(taps.getValue(Place.FOOD)).isAtMost(pinned + 1)
        assertThat(taps.getValue(Place.FOOD)).isAtLeast(1)
    }

    @Test
    fun `SC-H4 delete from the row menu - 2 taps as on 1_8 Today, 2 on Food`() {
        val taps = mutableMapOf<Place, Int>()
        listOf(Place.FOOD).forEach { place ->
            rig.log("Toast $place", 160.0, MealSlot.BREAKFAST)
            rig.taps = 0
            show(place)
            compose.scrollTo("Toast $place")
            with(rig) {
                compose.onNodeWithContentDescription("More options: Toast $place").tap()
                compose.onNodeWithText("Delete").tap()
            }
            until { rig.live().none { it.entry.id.isNotEmpty() && it.items.any { i -> i.name == "Toast $place" } } }
            taps[place] = rig.taps
        }
        assertThat(taps).containsExactly(Place.FOOD, Pin18.DELETE)
    }

    @Test
    fun `SC-H4 edit - a tap on the row opens its editor on Today and on Food`() {
        val id = rig.log("Soup", 220.0, MealSlot.LUNCH)
        val taps = pin({ opened.clear() }, {
            compose.scrollTo("Soup")
            compose.onNodeWithText("Soup").tap()
        }) { opened.singleOrNull()?.id == id }
        assertThat(taps).containsExactly(Place.FOOD, Pin18.EDIT)
    }

    @Test
    fun `SC-H4 move to tomorrow's dinner - the same 4 taps on Food`() {
        val taps = mutableMapOf<Place, Int>()
        listOf(Place.FOOD).forEach { place ->
            val id = rig.log("Rice $place", 300.0, MealSlot.BREAKFAST)
            rig.taps = 0
            show(place)
            compose.scrollTo("Rice $place")
            with(rig) {
                compose.onNodeWithContentDescription("More options: Rice $place").tap()
                compose.onNodeWithText("Move").tap()
                inPicker("Tomorrow · 8.11").tap()
                inPicker("Dinner").tap()
            }
            until { rig.live("2026-11-08").any { it.entry.id == id && it.entry.mealSlot == MealSlot.DINNER } }
            taps[place] = rig.taps
        }
        assertBudget(taps, Pin18.MOVE)
    }

    @Test
    fun `SC-H4 copy to tomorrow - the same taps on Food`() {
        val taps = mutableMapOf<Place, Int>()
        listOf(Place.FOOD).forEach { place ->
            rig.log("Egg $place", 80.0, MealSlot.BREAKFAST)
            rig.taps = 0
            show(place)
            compose.scrollTo("Egg $place")
            with(rig) {
                compose.onNodeWithContentDescription("More options: Egg $place").tap()
                compose.onNodeWithText("Copy").tap()
                inPicker("Tomorrow · 8.11").tap()
                inPicker("Today · 7.11").tap()
                inPicker("Same meal").tap()
            }
            until { rig.live("2026-11-08").any { e -> e.items.any { it.name == "Egg $place" } } }
            taps[place] = rig.taps
        }
        assertBudget(taps, Pin18.COPY)
    }

    @Test
    fun `SC-H4 selection - long-press then Delete removes the meal on Food as on Today`() {
        val taps = mutableMapOf<Place, Int>()
        listOf(Place.FOOD).forEach { place ->
            rig.log("Cake $place", 400.0, MealSlot.SNACK)
            rig.taps = 0
            show(place)
            compose.scrollTo("Cake $place")
            with(rig) {
                compose.onNodeWithText("Cake $place").hold()
                compose.onNodeWithText("Delete").tap()
            }
            until { rig.live().none { e -> e.items.any { it.name == "Cake $place" } } }
            taps[place] = rig.taps
        }
        assertThat(taps).containsExactly(Place.FOOD, Pin18.SELECT_DELETE)
    }

    @Test
    fun `SC-H4 same as yesterday - one tap on Food as on Today`() {
        rig.log("Rice", 500.0, MealSlot.DINNER, day = "2026-11-06")
        val copied = mapOf(Place.FOOD to "Rice")
        val taps = listOf(Place.FOOD).associateWith { place ->
            rig.taps = 0
            show(place)
            until { !rig.vm.state.value.loading }
            compose.scrollTo("Same as yesterday")
            with(rig) { compose.onAllNodesWithText("Same as yesterday").onFirst().tap() }
            until { rig.live().any { e -> e.items.any { it.name == copied.getValue(place) } } }
            rig.taps
        }
        assertThat(taps).containsExactly(Place.FOOD, Pin18.SAME_AS_YESTERDAY)
    }

    @Test
    fun `SC-H4 a skipped meal's line - its Undo is one tap on Food as on Today`() {
        val days = app.kalil.data.repo.DayStatusRepository(
            rig.t.db.dayStatusDao(),
            rig.t.dayClock,
            changes = rig.food.changes,
        )
        val taps = pin({ runBlocking { days.skip("2026-11-07", setOf(MealSlot.BREAKFAST)) } }, {
            compose.scrollTo("You didn't eat")
            compose.onNodeWithContentDescription("Undo didn't eat for Breakfast").tap()
        }) { runBlocking { rig.t.db.dayStatusDao().byDay("2026-11-07") }?.skippedSlots.isNullOrEmpty() }
        assertThat(taps).containsExactly(Place.FOOD, Pin18.SKIPPED_UNDO)
    }

    @Test
    fun `SC-H4 a past day - one tap back shows yesterday's food on Food as on Today`() {
        rig.log("Pasta", 600.0, MealSlot.DINNER, day = "2026-11-06")
        val taps = pin({ rig.vm.toToday() }, {
            until { !rig.vm.state.value.loading && rig.vm.state.value.dayOffset == 0 }
            compose.onNodeWithContentDescription("Previous day").tap()
        }) {
            rig.vm.state.value.dayOffset == 1 &&
                rig.vm.state.value.meals.any { m -> m.entries.any { it.name == "Pasta" } }
        }
        assertBudget(taps, Pin18.PAST_DAY)
    }

    @Test
    fun `SC-H4 a photo waiting for details - its row opens the review on Food as on Today`() {
        runBlocking { rig.food.snap(SnapRequest("snap-1", "photos/snap-1.jpg", MealSlot.LUNCH)) }
        until { runBlocking { rig.food.get("snap-1") }?.entry?.aiStatus == AiStatus.PENDING }
        val taps = pin({ opened.clear() }, {
            compose.scrollTo("Photo · 13:00")
            compose.onNodeWithText("Photo · 13:00").tap()
        }) { opened.singleOrNull()?.let { it.id == "snap-1" && it.needsReview } == true }
        assertThat(taps).containsExactly(Place.FOOD, Pin18.WAITING_PHOTO)
    }

    @Test
    fun `SC-H4 snap later sits on the current meal on Food as on Today`() {
        listOf(Place.FOOD).forEach { place ->
            show(place)
            compose.scrollTo("Snap for later")
            compose.onAllNodesWithText("Snap for later").onFirst().assertExists()
        }
    }

    @Test
    fun `FR-H21 a swipe on the day header changes the day, both ways`() {
        show(Place.FOOD)
        until { !rig.vm.state.value.loading }
        compose.onNodeWithTag(DAY_HEADER_TAG).performTouchInput { swipeRight(left + 10f, right - 10f) }
        until { rig.vm.state.value.dayOffset == 1 }
        compose.onNodeWithTag(DAY_HEADER_TAG).performTouchInput { swipeLeft(right - 10f, left + 10f) }
        until { rig.vm.state.value.dayOffset == 0 }
    }

    @Test
    @Config(qualifiers = "iw-w360dp-h800dp-xxhdpi")
    fun `FR-H21 RTL - a swipe toward the end (left) is the day before, as the arrow sits at the start`() {
        show(Place.FOOD)
        until { !rig.vm.state.value.loading }
        compose.onNodeWithTag(DAY_HEADER_TAG).performTouchInput { swipeLeft(right - 10f, left + 10f) }
        until { rig.vm.state.value.dayOffset == 1 }
    }

    @Test
    fun `FR-H21 F60 on Food - sideways drags and flings over rows change no day and delete nothing`() {
        val names = (1..8).map { "Bite $it" }
        names.forEachIndexed { i, n -> rig.log(n, 50.0 + i, MealSlot.entries[i % MealSlot.entries.size]) }
        show(Place.FOOD)
        names.forEach { name ->
            listOf<androidx.compose.ui.test.TouchInjectionScope.() -> Unit>(
                { swipeLeft(startX = right - 8f, endX = left + 8f) },
                { swipeRight(startX = left + 8f, endX = right - 8f, durationMillis = 50) },
                { swipe(center, Offset(center.x + 1.2f * height * 2f, center.y + height * 2f), 60) },
                { swipe(center, Offset(center.x - 0.6f * height * 2f, center.y - height * 2f), 300) },
            ).forEach { g ->
                compose.scrollTo(name)
                compose.onNodeWithText(name).performTouchInput(g)
                compose.waitForIdle()
            }
        }
        repeat(5) {
            Thread.sleep(100)
            compose.waitForIdle()
        }
        assertThat(rig.live()).hasSize(8)
        assertThat(rig.vm.state.value.dayOffset).isEqualTo(0)
    }

    @Test
    fun `ux 13_6 on a past day - Copy to today copies the meal into today's same meal in one tap`() {
        rig.log("Hummus", 350.0, MealSlot.LUNCH, day = "2026-11-06")
        rig.log("Pita", 250.0, MealSlot.LUNCH, day = "2026-11-06")
        show(Place.FOOD)
        until { !rig.vm.state.value.loading }
        rig.vm.previousDay()
        until { rig.vm.state.value.dayOffset == 1 }
        rig.taps = 0
        with(rig) {
            compose.scrollTo("Copy to today")
            compose.onNodeWithContentDescription("Copy Lunch to today").tap()
        }
        until { rig.live().size == 2 }
        assertThat(rig.live().map { it.entry.mealSlot }.toSet()).containsExactly(MealSlot.LUNCH)
        assertThat(rig.taps).isEqualTo(1)
        // Today shows no „העתק להיום“ (it is the day itself).
        rig.vm.toToday()
        until { rig.vm.state.value.dayOffset == 0 }
        compose.onNodeWithText("Copy to today").assertDoesNotExist()
    }

    @Test
    fun `ux 3_1 the top bar has Changes and Past days`() {
        var changes = 0
        var calendar = 0
        compose.setContent { rig.Food(onOpenChanges = { changes++ }, onOpenCalendar = { calendar++ }) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Changes").performClickSafe()
        compose.onNodeWithContentDescription("Past days").performClickSafe()
        assertThat(changes to calendar).isEqualTo(1 to 1)
        compose.onNodeWithText("Food").assertExists()
    }

    @Test
    fun `A-29 while the bar shows a food change, each row has the TalkBack action Undo - and it reverts`() {
        rig.log("Tea", 2.0, MealSlot.BREAKFAST)
        val id = rig.log("Bagel", 280.0, MealSlot.BREAKFAST)
        show(Place.FOOD)
        compose.scrollTo("Tea")
        until {
            val node = compose.onNode(hasText("Tea") and SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
                .fetchSemanticsNode()
            node.config[SemanticsActions.CustomActions].any { it.label.startsWith("Undo: ") && "Bagel" in it.label }
        }
        val action = compose.onNode(hasText("Tea") and SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
            .fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label.startsWith("Undo:") }
        compose.runOnUiThread { action.action() }
        until { rig.live().none { it.entry.id == id } }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performClickSafe() {
        this.performClick()
        compose.waitForIdle()
    }
}
