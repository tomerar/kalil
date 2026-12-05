package app.kalil.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.journal.Area
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import app.kalil.core.model.MealSlot
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.repo.DrinkRequest
import app.kalil.food.MyFoodDraft
import app.kalil.qa.journalGroups
import app.kalil.ui.add.AddFoodRoute
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.changes.ChangesContent
import app.kalil.ui.changes.ChangesViewModel
import app.kalil.ui.components.WeightDialog
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import android.os.Looper
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * 011 QA F65 / SC-H3 (spec › Tap budgets, P10): each budgeted job, driven from home on the 1.9 path with real taps,
 * written to the database and counted. Typing a search is not a tap (004 P10). The host switches places the way the
 * app's navigation does: the Food card opens Food, its „+ הוסף“ opens Add food, „שינויים“ on the bar opens the
 * changes list, „שקילה“ opens the weigh-in dialog (as `TodayRoute` does). Sat 2026-11-07 13:00: lunch is due.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F65HomeBudgetTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private enum class At { HOME, FOOD, ADD, CHANGES, WEIGH, WORKOUT, DELETED }

    private var at by mutableStateOf(At.HOME)
    private var addSlot: MealSlot? = null
    private val changes by lazy {
        ChangesViewModel(ChangeJournalRepository(rig.t.db, rig.food.changes), rig.t.dayClock)
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun app() {
        compose.setContent { Place() }
        until { !rig.vm.state.value.loading }
        rig.taps = 0
    }

    @Composable
    private fun Place() {
        when (at) {
            At.HOME -> {
                rig.Today(
                    onCapture = { method, slot ->
                        if (method == CaptureMethod.WEIGHT) {
                            at = At.WEIGH
                        } else if (method == CaptureMethod.WORKOUT) {
                            at = At.WORKOUT // `TodayRoute` opens the workout dialog
                        } else {
                            addSlot = slot
                            at = At.ADD
                        }
                    },
                    onOpenFood = { at = At.FOOD },
                    onOpenChanges = { at = At.CHANGES },
                )
            }
            At.FOOD -> rig.Food()
            // As `TodayRoute` answers CaptureMethod.WEIGHT: the weight dialog over home.
            At.WEIGH -> {
                rig.Today()
                KalilTheme {
                    WeightDialog(initial = null, referenceKg = null, onDismiss = { at = At.HOME }) {
                        rig.vm.logWeight(it)
                        at = At.HOME
                    }
                }
            }
            At.ADD -> {
                val vm = remember {
                    app.kalil.data.testAddFood(
                        SavedStateHandle(mapOf("slot" to (addSlot ?: MealSlot.LUNCH).name)),
                        rig.library,
                        rig.undo,
                        rig.food,
                        rig.t,
                        bank = emptyList(),
                    )
                }
                KalilTheme {
                    AddFoodRoute(onBack = { at = At.HOME }, onLogged = {}, onMethod = { _, _ -> }, viewModel = vm) {
                        at = At.HOME
                    }
                }
            }
            At.CHANGES -> KalilTheme {
                val ui by changes.state.collectAsState()
                ui?.let { ChangesContent(it, changes, onOpenRecentlyDeleted = { at = At.DELETED }) }
            }
            At.WORKOUT, At.DELETED -> {}
        }
    }

    private fun saveFoods(vararg names: Pair<String, Double>) = runBlocking {
        names.forEach { (n, kcal) ->
            rig.library.saveFood(
                MyFoodDraft(FoodDefinition(n, FoodBasis.PER_100G, 100.0, Nutrients(kcal, 1.0, 1.0, 1.0))),
            )
        }
    }

    private fun named(name: String) = rig.live().filter { e -> e.items.any { it.name == name } }

    /** Search typed one character at a time (not a tap), then the row's "+" (one tap). */
    private fun addBySearch(name: String) {
        compose.onNode(hasSetTextAction()).let { field -> name.forEach { field.performTextInput(it.toString()) } }
        compose.waitUntilAtLeastOneExists(hasTestTag("pick-add-$name"), 10_000)
        with(rig) { compose.onNodeWithContentDescription("Log $name, the usual amount").tap() }
        until { named(name).isNotEmpty() }
    }

    private fun foodCard() = compose.onNode(hasContentDescription("Opens Food", substring = true))

    @Test
    fun `F65_G3 SC-H3 usual food for the current meal from home - 1 tap on the next-step card`() {
        rig.withUsualNow = true
        app()
        rig.vm.refreshUsualChips()
        compose.waitUntilAtLeastOneExists(hasText("Usual:", substring = true), 10_000)
        with(rig) { compose.onNode(hasContentDescription("Log ", substring = true) and hasText("Usual:", true)).tap() }
        until { rig.live().isNotEmpty() }
        assertThat(rig.live().single().entry.mealSlot).isEqualTo(MealSlot.LUNCH)
        assertThat(rig.taps).isEqualTo(1)
    }

    @Test
    fun `F65_G3 SC-H3 a known food by search from home - Food card + Add, then its plus = 2 taps`() {
        saveFoods("Rice" to 130.0)
        app()
        with(rig) { compose.onNodeWithContentDescription("Add food").tap() }
        addBySearch("Rice")
        assertThat(named("Rice").single().entry.mealSlot).isEqualTo(MealSlot.LUNCH)
        assertThat(rig.taps).isEqualTo(2)
    }

    @Test
    fun `F63_U1 F65_G3 SC-H3 a 4-item meal from home - + Add, four plus, Done = 6 taps (budget 9), back home`() {
        saveFoods("Apple" to 52.0, "Rice" to 130.0, "Yogurt" to 60.0, "Bread" to 250.0)
        app()
        with(rig) { compose.onNodeWithContentDescription("Add food").tap() }
        listOf("Apple", "Rice", "Yogurt", "Bread").forEach { addBySearch(it) }
        with(rig) { compose.onNodeWithText("Done").tap() }
        until { at == At.HOME }
        assertThat(rig.live()).hasSize(4)
        assertThat(rig.live().map { it.entry.mealSlot }.toSet()).containsExactly(MealSlot.LUNCH)
        assertThat(rig.taps).isAtMost(9)
        assertThat(rig.taps).isEqualTo(6)
    }

    @Test
    fun `F65_G3 SC-H3 a cup of water from home - 1 tap on the Water card pill`() {
        app()
        val before = runBlocking { rig.t.db.waterEntryDao().all().count { it.deletedAt == null } }
        with(rig) { compose.onNode(hasContentDescription("Log again", substring = true)).tap() }
        until { runBlocking { rig.t.db.waterEntryDao().all().count { it.deletedAt == null } } == before + 1 }
        assertThat(rig.taps).isEqualTo(1)
    }

    /**
     * Robolectric's own limit: this AlertDialog never settles on a 411 dp xxhdpi test screen (any composition, even
     * alone), so this one job runs on the default test screen; the phone check is in ops/manual-tests.md (F65 G3).
     */
    @Test
    @Config(qualifiers = "w320dp-h470dp-mdpi")
    fun `F65_G3 SC-H3 a weigh-in from home - Weigh in, type, Save = 2 taps`() {
        app()
        compose.scrollTo("Weigh in") // below the fold: scrolling is not a tap
        with(rig) { compose.onNodeWithText("Weigh in").tap() }
        compose.waitUntilAtLeastOneExists(hasText("Save"), 10_000)
        compose.onNodeWithText("Weight").let { f -> "81.4".forEach { f.performTextInput(it.toString()) } }
        with(rig) { compose.onNodeWithText("Save").tap() }
        until { runBlocking { rig.t.db.weightEntryDao().all() }.any { it.kg == 81.4 && it.deletedAt == null } }
        assertThat(rig.taps).isEqualTo(2)
    }

    /** J2: the morning weigh-in from the Weight card, its bar sentence, Undo, and the effect verb that redoes it. */
    @Test
    @Config(qualifiers = "w320dp-h470dp-mdpi") // the AlertDialog limit above
    fun `J2 weigh in from the Weight card - bar names it, Undo removes it, Add again brings it back`() {
        app()
        compose.scrollTo("Weigh in")
        with(rig) { compose.onNodeWithText("Weigh in").tap() }
        compose.waitUntilAtLeastOneExists(hasText("Save"), 10_000)
        compose.onNodeWithText("Weight").let { f -> "81.4".forEach { f.performTextInput(it.toString()) } }
        with(rig) { compose.onNodeWithText("Save").tap() }
        fun weights() = runBlocking { rig.t.db.weightEntryDao().all() }.filter { it.kg == 81.4 }
        until { weights().any { it.deletedAt == null } }
        val id = weights().single().id
        compose.waitUntilAtLeastOneExists(hasText("Weight: \u206881.4 kg\u2069", substring = true), 10_000)
        until { rig.barOnNewest() }
        with(rig) { compose.onNodeWithText("Undo").tap() }
        until { weights().single().deletedAt != null }
        compose.waitUntilAtLeastOneExists(hasText("Add again"), 10_000)
        until { rig.barOnNewest() }
        with(rig) { compose.onNodeWithText("Add again").tap() }
        until { weights().single().deletedAt == null }
        assertThat(weights().single().id).isEqualTo(id) // the same row back, not a new one
        val g = rig.t.db.journalGroups()
        assertThat(g.map { it.kind }).containsExactly(Kind.ADD, Kind.REVERT, Kind.REVERT).inOrder()
        assertThat(g[0].area).isEqualTo(Area.WEIGHT)
        assertThat(g.map { it.source }.toSet()).containsExactly(Source.APP)
        assertThat(g[1].revertsGroupId).isEqualTo(g[0].groupId)
        assertThat(g[2].revertsGroupId).isEqualTo(g[1].groupId)
        assertThat(rig.taps).isEqualTo(4)
    }

    /** J3: breakfast time, his usual on the next-step card — one tap, the bar names what was logged, one group. */
    @Test
    fun `J3 breakfast usual from home at 08-30 - one tap, the bar names it, one journaled add`() {
        rig.t.advance(-(4 * 60 + 30) * 60_000L) // Sat 2026-11-07 08:30 Bangkok: breakfast is due
        rig.withUsualNow = true
        saveFoods("Oatmeal" to 150.0)
        listOf("2026-11-06", "2026-11-05", "2026-11-04").forEach { rig.log("Oatmeal", 150.0, MealSlot.BREAKFAST, it) }
        val before = rig.t.db.journalGroups().size
        app()
        rig.vm.refreshUsualChips()
        val usual = hasContentDescription("Log Oatmeal,", substring = true) and
            hasText("Usual: \u2068Oatmeal\u2069", substring = true)
        compose.waitUntilAtLeastOneExists(usual, 10_000)
        until { rig.screenLoaded() }
        with(rig) { compose.onNode(usual).tap() }
        until { rig.live().isNotEmpty() }
        assertThat(rig.live().single().entry.mealSlot).isEqualTo(MealSlot.BREAKFAST)
        assertThat(rig.live().single().items.single().name).isEqualTo("Oatmeal")
        compose.waitUntilAtLeastOneExists(hasText("Added: \u2068Oatmeal\u2069", substring = true), 10_000)
        val g = rig.t.db.journalGroups().drop(before)
        assertThat(g).hasSize(1)
        assertThat(g.single().kind).isEqualTo(Kind.ADD)
        assertThat(g.single().area).isEqualTo(Area.FOOD)
        assertThat(g.single().source).isEqualTo(Source.APP)
        assertThat(rig.taps).isAtMost(2)
        assertThat(rig.taps).isEqualTo(1)
    }

    /** J16 (home half): the Water card's pill repeats his last amount, journaled as an app change. */
    @Test
    fun `J16 the home Water pill repeats the last amount - +330 in 1 tap, journaled with source APP`() {
        runBlocking { rig.food.logDrink(DrinkRequest("water", 330, "Water")) }
        app()
        val pill = hasContentDescription("Log again: Water · 330 ml")
        compose.waitUntilAtLeastOneExists(pill, 10_000)
        until { rig.screenLoaded() }
        val before = rig.t.db.journalGroups().size
        with(rig) { compose.onNode(pill).tap() }
        fun cups() = runBlocking { rig.t.db.waterEntryDao().all() }.filter { it.deletedAt == null }
        until { cups().size == 2 }
        assertThat(cups().map { it.ml }).containsExactly(330, 330)
        val g = rig.t.db.journalGroups().drop(before)
        assertThat(g).hasSize(1)
        assertThat(g.single().kind).isEqualTo(Kind.ADD)
        assertThat(g.single().area).isEqualTo(Area.WATER)
        assertThat(g.single().source).isEqualTo(Source.APP)
        assertThat(rig.taps).isEqualTo(1)
    }

    /** The view model's minute tick (Today's one ticker) — Robolectric's main looper runs its `delay`. */
    private fun minuteTick() {
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(61))
        compose.waitForIdle()
    }

    /** J11: the craving chip comes with the 14:00 minute tick on home and opens the craving sheet; nothing written. */
    @Test
    fun `J11 F65_G4 the craving chip appears at 14-00 on home and opens the craving sheet - nothing written`() {
        rig.t.advance(59 * 60_000L) // 13:59
        rig.log("Eggs", 300.0, MealSlot.BREAKFAST)
        rig.log("Soup", 400.0, MealSlot.LUNCH) // breakfast and lunch logged: no meal is due
        var sheet by mutableStateOf(false)
        compose.setContent {
            rig.Today(onCraving = { sheet = true })
            if (sheet) {
                KalilTheme {
                    app.kalil.ui.food.CravingSheet(rig.vm, 1200, emptyList(), { sheet = false }, {}, {})
                }
            }
        }
        until { rig.screenLoaded() }
        compose.waitUntilAtLeastOneExists(hasText("Added: \u2068Soup\u2069", substring = true), 10_000)
        compose.onNodeWithText("I want a snack").assertDoesNotExist()
        val entries = rig.live().size
        val groups = rig.t.db.journalGroups().size
        rig.t.advance(60_000) // 14:00
        minuteTick()
        compose.waitUntilAtLeastOneExists(hasText("I want a snack"), 10_000)
        with(rig) { compose.onNodeWithText("I want a snack").tap() }
        compose.waitUntilAtLeastOneExists(hasText("Wait 10 min with water"), 10_000)
        assertThat(sheet).isTrue()
        assertThat(rig.live()).hasSize(entries)
        assertThat(rig.t.db.journalGroups()).hasSize(groups)
    }

    /** J19: home stays open across 04:00 — the bar leaves, the next step is the new day's, nothing is written twice. */
    @Test
    fun `J19 BUG-074 04-00 with home open - the bar leaves, the day and next step move on, nothing written twice`() {
        rig.t.advance((14 * 60 + 50) * 60_000L) // Sun 03:50: still Saturday's logical day
        rig.withUsualNow = true
        rig.log("Biscuit", 90.0, MealSlot.SNACK)
        rig.bar.dayTickMs = 50 // the bar's minute tick, shortened (BUG-074)
        app()
        rig.vm.refreshUsualChips()
        compose.waitUntilAtLeastOneExists(hasText("Added: \u2068Biscuit\u2069", substring = true), 10_000)
        compose.onNodeWithText("Nov 7, 2026").assertExists()
        val entries = runBlocking { rig.t.db.foodEntryDao().all() }.size
        val groups = rig.t.db.journalGroups().size
        rig.t.advance(15 * 60_000L) // 04:05: Sunday's logical day
        minuteTick()
        compose.waitUntilAtLeastOneExists(hasText("Nov 8, 2026"), 10_000)
        until { compose.onAllNodesWithText("Biscuit", substring = true).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Undo").assertDoesNotExist()
        compose.onNode(hasContentDescription("Food, Nothing logged yet", substring = true)).assertExists()
        minuteTick() // another minute: still nothing re-fires
        assertThat(runBlocking { rig.t.db.foodEntryDao().all() }).hasSize(entries)
        assertThat(rig.t.db.journalGroups()).hasSize(groups)
        assertThat(rig.live("2026-11-08")).isEmpty()
        assertThat(rig.live("2026-11-07")).hasSize(1)
    }

    @Test
    fun `F65_G3 SC-H3 see what I ate today - 1 tap from home, and the Food card says it at a glance`() {
        rig.log("Shakshuka", 520.0, MealSlot.BREAKFAST)
        app()
        foodCard().assert(hasContentDescription("Breakfast 520", substring = true))
        with(rig) { foodCard().tap() }
        compose.waitUntilAtLeastOneExists(hasText("Shakshuka"), 10_000)
        assertThat(rig.taps).isEqualTo(1)
    }

    @Test
    fun `F61_G3 F65_G3 SC-H3 undo the last change - 1 tap on the bar, a minute later too`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        app()
        compose.waitUntilAtLeastOneExists(hasText("Added:", substring = true), 10_000)
        rig.t.advance(60_000)
        with(rig) { compose.onNodeWithText("Undo").tap() }
        until { named("Toast").isEmpty() }
        assertThat(rig.taps).isEqualTo(1)
    }

    @Test
    fun `F62_G1 F61_U2 F65_G3 SC-H3 five changes - the 2nd is undone from the bar's Changes in 2 taps, only it`() {
        val names = listOf("Alpha", "Bravo", "Charlie", "Delta", "Echo")
        names.forEach { rig.log(it, 100.0, MealSlot.LUNCH) }
        app()
        with(rig) { compose.onNode(hasText("Changes (", substring = true)).tap() }
        compose.waitUntilAtLeastOneExists(hasText("Bravo", substring = true), 10_000)
        // The row of the 2nd change: its „הסר“ is the button level with its sentence.
        val sentence = compose.onNode(hasText("Bravo", substring = true)).fetchSemanticsNode().boundsInRoot.center.y
        val remove = compose.onAllNodesWithText("Remove").fetchSemanticsNodes()
            .minBy { kotlin.math.abs(it.boundsInRoot.center.y - sentence) }
        with(rig) { compose.onNode(androidx.compose.ui.test.SemanticsMatcher("that row") { it.id == remove.id }).tap() }
        until { named("Bravo").isEmpty() }
        assertThat(rig.live().flatMap { e -> e.items.map { it.name } }).containsExactlyElementsIn(names - "Bravo")
        assertThat(rig.taps).isEqualTo(2)
    }

    @Test
    fun `F61_U2 F65_G4 SC-H4 a deleted item back from home - the bar's Changes, its Restore = 2 taps (1_8 3)`() {
        val id = rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        runBlocking { rig.food.softDeleteMany(listOf(id)) }
        rig.log("Tea", 2.0, MealSlot.BREAKFAST) // a newer change: the bar no longer names the delete
        app()
        with(rig) { compose.onNode(hasText("Changes (", substring = true)).tap() }
        compose.waitUntilAtLeastOneExists(hasText("Restore"), 10_000)
        with(rig) { compose.onNodeWithText("Restore").tap() }
        until { named("Toast").isNotEmpty() }
        assertThat(rig.taps).isEqualTo(2) // 1.8: ⋮ › Recently deleted › Restore = 3
    }

    @Test
    fun `F65_G4 SC-H4 a workout from home - + Workout opens the workout log in 1 tap (1_8 2)`() {
        app()
        compose.scrollTo("+ Workout")
        with(rig) { compose.onNodeWithText("+ Workout").tap() }
        assertThat(at).isEqualTo(At.WORKOUT)
        assertThat(rig.taps).isEqualTo(1)
    }
}
