package app.kalil.ui.food

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import app.kalil.core.model.AiStatus
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.SnapRequest
import app.kalil.qa.journalGroups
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

    private enum class Place { HOME, FOOD, CHANGES }

    /** J15: „שינויים“ from Food's top bar. */
    private val changes by lazy {
        app.kalil.ui.changes.ChangesViewModel(
            app.kalil.data.journal.ChangeJournalRepository(rig.t.db, rig.food.changes),
            rig.t.dayClock,
        ).also { it.tapWindowMs = 0 } // scripted taps (R11's window has its own tests)
    }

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
    private val captured = mutableListOf<app.kalil.ui.add.CaptureMethod>()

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
        Place.HOME -> rig.Today(onOpenFood = { shown = Place.FOOD })
        Place.FOOD -> rig.Food(
            onOpenEntry = { opened += it },
            onCapture = { m, _ -> captured += m },
            onOpenChanges = { shown = Place.CHANGES },
        )
        Place.CHANGES -> app.kalil.ui.theme.KalilTheme {
            val ui by changes.state.collectAsState()
            ui?.let { app.kalil.ui.changes.ChangesContent(it, changes, onOpenRecentlyDeleted = {}) }
        }
    }

    /** SC-H4 on the 1.9 path: home's Food card (one counted tap, as the Food tab) opens Food. */
    private fun fromHome() {
        show(Place.HOME)
        until { !rig.vm.state.value.loading }
        with(rig) { compose.onNode(hasContentDescription("Opens Food", substring = true)).tap() }
        until { shown == Place.FOOD }
        compose.waitForIdle()
    }

    /** The steps on Food; returns the taps they took. */
    private fun pin(setUp: () -> Unit, steps: TodayRig.() -> Unit, check: () -> Boolean): Map<Place, Int> =
        listOf(Place.FOOD).associateWith { place ->
            setUp()
            rig.taps = 0
            fromHome()
            rig.steps()
            until(check)
            rig.taps
        }

    private fun assertBudget(taps: Map<Place, Int>, pinned: Int) {
        assertThat(taps.getValue(Place.FOOD)).isAtMost(pinned + 1)
        assertThat(taps.getValue(Place.FOOD)).isAtLeast(2) // the Food card, then the job
    }

    @Test
    fun `F65_G4 SC-H4 delete from home - Food card, more, Delete = 3 taps (1_8 Today 2)`() {
        val taps = mutableMapOf<Place, Int>()
        listOf(Place.FOOD).forEach { place ->
            rig.log("Toast $place", 160.0, MealSlot.BREAKFAST)
            rig.taps = 0
            fromHome()
            compose.scrollTo("Toast $place")
            with(rig) {
                compose.onNodeWithContentDescription("More options: Toast $place").tap()
                compose.onNodeWithText("Delete").tap()
            }
            until { rig.live().none { it.entry.id.isNotEmpty() && it.items.any { i -> i.name == "Toast $place" } } }
            taps[place] = rig.taps
        }
        assertThat(taps).containsExactly(Place.FOOD, Pin18.DELETE + 1)
    }

    @Test
    fun `F65_G4 SC-H4 edit from home - Food card, the row = 2 taps to its editor (1_8 Today 1)`() {
        val id = rig.log("Soup", 220.0, MealSlot.LUNCH)
        val taps = pin({ opened.clear() }, {
            compose.scrollTo("Soup")
            compose.onNodeWithText("Soup").tap()
        }) { opened.singleOrNull()?.id == id }
        assertThat(taps).containsExactly(Place.FOOD, Pin18.EDIT + 1)
    }

    @Test
    fun `F65_G4 SC-H4 move to tomorrow's dinner from home - at most 5 taps (1_8 Today 4)`() {
        val taps = mutableMapOf<Place, Int>()
        listOf(Place.FOOD).forEach { place ->
            val id = rig.log("Rice $place", 300.0, MealSlot.BREAKFAST)
            rig.taps = 0
            fromHome()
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
    fun `F65_G4 SC-H4 copy to tomorrow from home - at most 6 taps (1_8 Today 5)`() {
        val taps = mutableMapOf<Place, Int>()
        listOf(Place.FOOD).forEach { place ->
            rig.log("Egg $place", 80.0, MealSlot.BREAKFAST)
            rig.taps = 0
            fromHome()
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
    fun `F65_G4 SC-H4 selection from home - Food card, long-press, Delete = 3 (1_8 Today 2)`() {
        val taps = mutableMapOf<Place, Int>()
        listOf(Place.FOOD).forEach { place ->
            rig.log("Cake $place", 400.0, MealSlot.SNACK)
            rig.taps = 0
            fromHome()
            compose.scrollTo("Cake $place")
            with(rig) {
                compose.onNodeWithText("Cake $place").hold()
                compose.onNodeWithText("Delete").tap()
            }
            until { rig.live().none { e -> e.items.any { it.name == "Cake $place" } } }
            taps[place] = rig.taps
        }
        assertThat(taps).containsExactly(Place.FOOD, Pin18.SELECT_DELETE + 1)
    }

    @Test
    fun `F65_G4 SC-H4 same as yesterday from home - Food card, the chip = 2 taps (1_8 Today 1)`() {
        rig.log("Rice", 500.0, MealSlot.DINNER, day = "2026-11-06")
        val copied = mapOf(Place.FOOD to "Rice")
        val taps = listOf(Place.FOOD).associateWith { place ->
            rig.taps = 0
            fromHome()
            until { !rig.vm.state.value.loading }
            compose.scrollTo("Same as yesterday")
            with(rig) { compose.onAllNodesWithText("Same as yesterday").onFirst().tap() }
            until { rig.live().any { e -> e.items.any { it.name == copied.getValue(place) } } }
            rig.taps
        }
        assertThat(taps).containsExactly(Place.FOOD, Pin18.SAME_AS_YESTERDAY + 1)
    }

    @Test
    fun `F65_G4 SC-H4 a skipped meal's Undo from home - 2 taps (1_8 Today 1)`() {
        val days = app.kalil.data.repo.DayStatusRepository(
            rig.t.db.dayStatusDao(),
            rig.t.dayClock,
            changes = rig.food.changes,
        )
        val taps = pin({ runBlocking { days.skip("2026-11-07", setOf(MealSlot.BREAKFAST)) } }, {
            compose.scrollTo("You didn't eat")
            compose.onNodeWithContentDescription("Undo didn't eat for Breakfast").tap()
        }) { runBlocking { rig.t.db.dayStatusDao().byDay("2026-11-07") }?.skippedSlots.isNullOrEmpty() }
        assertThat(taps).containsExactly(Place.FOOD, Pin18.SKIPPED_UNDO + 1)
    }

    @Test
    fun `F65_G4 SC-H4 yesterday's food from home - Food card, previous day = 2 taps (1_8 Today 1)`() {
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
    fun `F65_G4 SC-H4 a photo waiting for details from home - 2 taps to its review (1_8 Today 1)`() {
        runBlocking { rig.food.snap(SnapRequest("snap-1", "photos/snap-1.jpg", MealSlot.LUNCH)) }
        until { runBlocking { rig.food.get("snap-1") }?.entry?.aiStatus == AiStatus.PENDING }
        val taps = pin({ opened.clear() }, {
            compose.scrollTo("Photo · 13:00")
            compose.onNodeWithText("Photo · 13:00").tap()
        }) { opened.singleOrNull()?.let { it.id == "snap-1" && it.needsReview } == true }
        assertThat(taps).containsExactly(Place.FOOD, Pin18.WAITING_PHOTO + 1)
    }

    @Test
    fun `F65_G4 SC-H4 snap later from home - one tap reaches the chip on the current meal (1_8 Today 0 to reach)`() {
        listOf(Place.FOOD).forEach { place ->
            rig.taps = 0
            fromHome()
            compose.scrollTo("Snap for later")
            compose.onAllNodesWithText("Snap for later").onFirst().assertExists()
            assertThat(rig.taps).isEqualTo(1) // the chip's own tap makes 2 (1_8 Today: 1)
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
    fun `F60_E3 FR-H21 F60 on Food - sideways drags and flings over rows change no day and delete nothing`() {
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
    fun `F65_G4 SC-H4 copy a past meal from home - Food card, previous day, Copy to today = 3 taps (1_8 about 5)`() {
        rig.log("Hummus", 350.0, MealSlot.LUNCH, day = "2026-11-06")
        rig.taps = 0
        fromHome()
        until { !rig.vm.state.value.loading && rig.vm.state.value.dayOffset == 0 }
        with(rig) {
            compose.onNodeWithContentDescription("Previous day").tap()
            until { rig.vm.state.value.dayOffset == 1 }
            compose.scrollTo("Copy to today")
            compose.onNodeWithContentDescription("Copy Lunch to today").tap()
        }
        until { rig.live().any { e -> e.items.any { it.name == "Hummus" } } }
        assertThat(rig.taps).isEqualTo(3)
    }

    @Test
    fun `F61_M1 three deleted in selection mode - one group, one sentence, one Undo brings all three back`() {
        listOf("Kiwi", "Plum", "Pear").forEach { rig.log(it, 50.0, MealSlot.SNACK) }
        show(Place.FOOD)
        val before = runBlocking { rig.t.db.changeJournalDao().all() }.map { it.groupId }.toSet()
        with(rig) {
            compose.scrollTo("Kiwi")
            compose.onNodeWithText("Kiwi").hold()
            compose.onNodeWithText("Plum").tap()
            compose.onNodeWithText("Pear").tap()
            compose.onNodeWithText("Delete").tap()
        }
        until { rig.live().isEmpty() }
        val groups = runBlocking { rig.t.db.changeJournalDao().all() }.filter { it.groupId !in before }
            .groupBy { it.groupId }
        assertThat(groups).hasSize(1)
        assertThat(groups.values.single().first().kind).isEqualTo(app.kalil.core.journal.Kind.DELETE)
        compose.waitUntilAtLeastOneExists(hasText("Deleted 3 items", substring = true), 10_000)
        compose.onNodeWithText("Undo").performClick()
        until { rig.live().size == 3 }
    }

    /** The selection bar's own button (not the picker's). */
    private fun bar(label: String) = compose.onNode(hasText(label) and !hasAnyAncestor(isDialog()))

    /**
     * A change row's verb in „שינויים“: the button level with its sentence. [reverts] = the Undos already in the
     * sheet: each adds a row on top, so the rows are measured only once the sheet shows them all (B41).
     */
    private fun verbOf(sentence: String, verb: String, reverts: Int) {
        until { changes.state.value?.rows?.count { it.row.group.kind == Kind.REVERT } == reverts }
        compose.waitForIdle()
        compose.waitUntilAtLeastOneExists(hasText(sentence, substring = true), 10_000)
        val y = compose.onNode(hasText(sentence, substring = true)).fetchSemanticsNode().boundsInRoot.center.y
        val button = compose.onAllNodesWithText(verb).fetchSemanticsNodes()
            .minBy { kotlin.math.abs(it.boundsInRoot.center.y - y) }
        with(rig) { compose.onNode(SemanticsMatcher("$verb of $sentence") { it.id == button.id }).tap() }
    }

    /**
     * J15: selection mode — move two, copy two, delete one: one journal group each (MOVE, COPY, DELETE, source APP);
     * then each undone from „שינויים“, newest first, and the day is as it was.
     */
    @Test
    fun `J15 F24_G1 F61_M1 selection - move 2, copy 2, delete 1 - one group each, each undone from Changes`() {
        val apple = rig.log("Apple", 52.0, MealSlot.LUNCH)
        val bread = rig.log("Bread", 250.0, MealSlot.LUNCH)
        val cake = rig.log("Cake", 400.0, MealSlot.DINNER)
        show(Place.FOOD)
        until { rig.screenLoaded() }
        val before = rig.t.db.journalGroups().size
        with(rig) {
            compose.scrollTo("Apple")
            compose.onNodeWithText("Apple").hold()
            compose.onNodeWithText("Bread").tap()
            compose.onNodeWithText("2 selected").assertExists()
            bar("Move").tap()
            inPicker("Dinner").tap()
        }
        until { rig.live().filter { it.entry.id in setOf(apple, bread) }.all { it.entry.mealSlot == MealSlot.DINNER } }
        until { rig.vm.selection.value.isEmpty() }
        // QA-21 (B41 shape): the move reaches the screen in several emissions — the rows regroup under Dinner and the
        // change bar takes the move. A hold aimed at a row that is still moving selected nothing (no „Copy“, full
        // run under lint): the next selection starts once the screen shows the move.
        until {
            val dinner = rig.vm.state.value.meals.single { it.slot == MealSlot.DINNER }.entries.map { it.id }
            dinner.containsAll(listOf(apple, bread)) && rig.barOnNewest()
        }
        compose.waitForIdle()
        with(rig) {
            compose.scrollTo("Apple")
            compose.onNodeWithText("Apple").hold()
            compose.onNodeWithText("Bread").tap()
            compose.onNodeWithText("2 selected").assertExists()
            bar("Copy").tap()
        }
        compose.waitUntilAtLeastOneExists(hasText("Tomorrow · 8.11") and hasAnyAncestor(isDialog()), 10_000)
        // A copy takes several days, the shown one picked first: tomorrow on, today off, then the same meal
        with(rig) {
            inPicker("Tomorrow · 8.11").tap()
            inPicker("Today · 7.11").tap()
            inPicker("Same meal").tap()
        }
        until { rig.live("2026-11-08").size == 2 }
        assertThat(rig.live().map { it.entry.id }).containsExactly(apple, bread, cake) // nothing copied into today
        until { rig.vm.selection.value.isEmpty() }
        with(rig) {
            compose.scrollTo("Cake")
            compose.onNodeWithText("Cake").hold()
            bar("Delete").tap()
        }
        until { rig.live().none { it.entry.id == cake } }
        val g = rig.t.db.journalGroups().drop(before)
        assertThat(g.map { it.kind }).containsExactly(Kind.MOVE, Kind.COPY, Kind.DELETE).inOrder()
        assertThat(g.map { it.source }.toSet()).containsExactly(Source.APP)
        assertThat(g[0].rowIds).containsAtLeast(apple, bread)
        val copies = rig.live("2026-11-08").map { it.entry.id }
        assertThat(g[1].rowIds).containsAtLeastElementsIn(copies)
        assertThat(g[2].rowIds).contains(cake)
        // „שינויים“ from Food's top bar (the list's first item: scrolled back up to it); each one undone, newest first
        compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst()
            .performScrollToNode(androidx.compose.ui.test.hasContentDescription("Changes"))
        with(rig) { compose.onNodeWithContentDescription("Changes").tap() }
        until { shown == Place.CHANGES }
        verbOf("Deleted: \u2068Cake\u2069", "Restore", reverts = 0)
        until { rig.live().any { it.entry.id == cake } }
        verbOf("Copied 2 items", "Remove", reverts = 1)
        until { rig.live("2026-11-08").isEmpty() }
        verbOf("Moved 2 items to Dinner", "Undo", reverts = 2)
        until { rig.live().filter { it.entry.id in setOf(apple, bread) }.all { it.entry.mealSlot == MealSlot.LUNCH } }
        val reverts = rig.t.db.journalGroups().drop(before + 3)
        assertThat(reverts.map { it.kind }).containsExactly(Kind.REVERT, Kind.REVERT, Kind.REVERT)
        assertThat(reverts.map { it.revertsGroupId }).containsExactly(g[2].groupId, g[1].groupId, g[0].groupId)
            .inOrder()
        assertThat(rig.live().map { it.entry.id to it.entry.mealSlot }).containsExactly(
            apple to MealSlot.LUNCH,
            bread to MealSlot.LUNCH,
            cake to MealSlot.DINNER,
        )
    }

    @Test
    fun `F65_G4 SC-H4 a craving before 14_00 from home - Food card, +, I want a snack = 3 taps (1_8 2)`() {
        rig.taps = 0
        fromHome()
        with(rig) {
            compose.onNodeWithContentDescription("Log something").tap()
            compose.onNodeWithText("I want a snack").tap()
        }
        until { captured.lastOrNull() == app.kalil.ui.add.CaptureMethod.SNACK }
        assertThat(rig.taps).isEqualTo(3) // the craving sheet opens on SNACK (TodayRoute / FoodDayRoute)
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
