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
import app.kalil.core.model.MealSlot
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.food.MyFoodDraft
import app.kalil.ui.add.AddFoodRoute
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.changes.ChangesContent
import app.kalil.ui.changes.ChangesViewModel
import app.kalil.ui.components.WeightDialog
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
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
