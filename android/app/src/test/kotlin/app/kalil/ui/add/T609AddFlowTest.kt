package app.kalil.ui.add

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.journal.Kind
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvents
import app.kalil.qa.journalGroups
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 011 T609 (FR-H30…H33, ux §9 / §13, A-28): Add food stays open after each item — the meal tray collects them, ✕ is a
 * journaled delete with Undo on line 2, „סיום“ / Back leave with everything already saved, and the tray rebuilds
 * from the database after a process death.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T609AddFlowTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()

    @After fun close() = t.close()

    private var taps = 0
    private var done = 0

    private fun SemanticsNodeInteraction.tap() = also {
        taps++
        performClick()
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun saveFoods(vararg names: Pair<String, Double>) = runBlocking {
        names.forEach { (n, kcal) ->
            library.saveFood(MyFoodDraft(FoodDefinition(n, FoodBasis.PER_100G, 100.0, Nutrients(kcal, 1.0, 1.0, 1.0))))
        }
    }

    private fun live() = runBlocking { t.db.foodEntryDao().all().filter { it.deletedAt == null } }

    private fun vm(handle: SavedStateHandle) =
        app.kalil.data.testAddFood(handle, library, undo, food, t, bank = emptyList())

    private fun show(vm: AddFoodViewModel) = compose.setContent {
        KalilTheme {
            AddFoodRoute(onBack = { done++ }, onLogged = {}, onMethod = {
                _,
                _,
                ->
            }, viewModel = vm, onDone = { done++ })
        }
    }

    private fun search(text: String) = compose.onNode(hasSetTextAction()).performTextInput(text)

    private fun addBySearch(name: String) {
        search(name)
        compose.waitUntilAtLeastOneExists(hasTestTag("pick-add-$name"), 10_000)
        compose.onNodeWithContentDescription("Log $name, the usual amount").tap()
        until { fieldText().isEmpty() } // ux §13.2: the search clears for the next item
    }

    private fun fieldText() = compose.onNode(hasSetTextAction()).fetchSemanticsNode().config
        .getOrElse(androidx.compose.ui.semantics.SemanticsProperties.EditableText) {
            androidx.compose.ui.text.AnnotatedString("")
        }.text

    @Test
    fun `F63_G1 four items via search and plus stay here, the tray counts them, Done leaves all saved`() {
        saveFoods("Apple" to 52.0, "Rice" to 130.0, "Yogurt" to 60.0, "Bread" to 250.0)
        val handle = SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))
        show(vm(handle))
        listOf("Apple", "Rice", "Yogurt", "Bread").forEachIndexed { i, name ->
            addBySearch(name)
            until { live().size == i + 1 } // saved at its "+"; the screen stays (FR-H30)
        }
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 4 added · 492 kcal"), 10_000)
        assertThat(done).isEqualTo(0)
        compose.onNodeWithText("Done").tap()
        assertThat(done).isEqualTo(1)
        assertThat(live().map { it.mealSlot }.toSet()).containsExactly(MealSlot.LUNCH)
        assertThat(live()).hasSize(4)
        // SC-H3: 4 items ≤ 9 taps (one "+" each, then „סיום“)
        assertThat(taps).isAtMost(9)
    }

    /** T687 F80 G1: two „+“ → two items saved, two journal entries, the tray shows both; „סיום“ writes nothing. */
    @Test
    fun `F80_G1 two plus taps - two items saved, two journal groups, the tray shows both, Done writes nothing`() {
        saveFoods("Apple" to 52.0, "Rice" to 130.0)
        show(vm(SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))))
        val before = t.db.journalGroups().size
        addBySearch("Apple")
        until { live().size == 1 }
        addBySearch("Rice")
        until { live().size == 2 }
        val groups = t.db.journalGroups().drop(before)
        assertThat(groups).hasSize(2)
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 2 added", substring = true), 10_000)
        val rows = live()
        compose.onNodeWithText("Done").tap()
        assertThat(done).isEqualTo(1)
        compose.waitForIdle()
        assertThat(t.db.journalGroups().drop(before)).hasSize(2)
        assertThat(live()).isEqualTo(rows)
    }

    /** T687 F80 B1: no search result → the manual entry and quick calories rows are there. */
    @Test
    fun `F80_B1 no search results - the manual entry and the quick calories rows`() {
        show(vm(SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))))
        "Zqxj".forEach { search(it.toString()) } // nothing in the bank or his foods: the manual entry row
        compose.waitUntilAtLeastOneExists(hasTestTag("add-not-found"), 10_000)
        compose.onNode(hasTestTag("add-not-found")).assert(hasText("Zqxj", substring = true)) // with the name he typed
        compose.onAllNodes(hasTestTag("add-quick")).assertCountEquals(0)
        compose.onNode(hasSetTextAction()).performTextClearance()
        "250".forEach { search(it.toString()) } // a number finds no food either: the quick calories row
        compose.waitUntilAtLeastOneExists(hasTestTag("add-quick"), 10_000)
        compose.onAllNodes(hasTestTag("add-quick")).assertCountEquals(1)
        compose.onNodeWithText("Log 250 kcal", substring = true).assertExists()
        compose.onNode(hasTestTag("add-not-found")).assertExists() // the manual row stays as the last way out
        assertThat(live()).isEmpty()
    }

    @Test
    fun `F63_I1 F63_B1 Back halfway - what was added is already saved, nothing is lost`() {
        saveFoods("Apple" to 52.0, "Rice" to 130.0)
        show(vm(SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))))
        addBySearch("Apple")
        until { live().size == 1 }
        addBySearch("Rice")
        until { live().size == 2 }
        compose.onNodeWithContentDescription("Done").tap() // the top bar's ✕ „סיום“
        assertThat(done).isEqualTo(1)
        assertThat(live()).hasSize(2)
    }

    @Test
    fun `F63_G2 a second plus on the same row adds another portion and shows x2`() {
        saveFoods("Apple" to 52.0)
        show(vm(SavedStateHandle(mapOf("slot" to MealSlot.SNACK.name))))
        search("Apple")
        compose.waitUntilAtLeastOneExists(hasTestTag("pick-add-Apple"), 10_000)
        compose.onNodeWithContentDescription("Log Apple, the usual amount").tap()
        until { live().size == 1 }
        search("Apple")
        compose.waitUntilAtLeastOneExists(hasTestTag("pick-add-Apple"), 10_000)
        compose.onNodeWithContentDescription("Log Apple, the usual amount").tap()
        until { live().size == 2 }
        search("Apple")
        compose.waitUntilAtLeastOneExists(hasText("×2"), 10_000)
    }

    @Test
    fun `F63_R1 tray remove is a journaled delete - line 2 says so and its Undo brings it back`() {
        saveFoods("Apple" to 52.0, "Rice" to 130.0)
        show(vm(SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))))
        addBySearch("Apple")
        until { live().size == 1 }
        addBySearch("Rice")
        until { live().size == 2 }
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 2 added · 182 kcal"), 10_000)
        compose.onNodeWithText("Lunch: 2 added · 182 kcal").tap() // expands
        compose.onNodeWithContentDescription("Remove Apple").tap()
        until { live().size == 1 }
        compose.waitUntilAtLeastOneExists(hasText("Removed: ⁨Apple⁩"), 10_000)
        compose.onNodeWithText("Undo").tap()
        until { live().size == 2 }
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 2 added · 182 kcal"), 10_000)
    }

    @Test
    fun `F63_I2 F63_R2 F80_I1 process death mid-flow - the items are saved and the tray rebuilds from the database`() {
        saveFoods("Apple" to 52.0, "Rice" to 130.0)
        val handle = SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))
        val first = vm(handle)
        var current by mutableStateOf(first)
        compose.setContent {
            KalilTheme {
                AddFoodRoute(onBack = {}, onLogged = {}, onMethod = { _, _ -> }, viewModel = current, onDone = {})
            }
        }
        addBySearch("Apple")
        until { live().size == 1 }
        addBySearch("Rice")
        until { live().size == 2 }
        // a new view model over the same saved state = the process came back (A-17)
        compose.runOnIdle { current = vm(SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })) }
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 2 added · 182 kcal"), 10_000)
        assertThat(live()).hasSize(2)
    }

    /**
     * J20 (tray half): a process death mid-flow loses nothing and journals nothing; the rebuilt tray goes on — one more
     * "+" is one more group — and „סיום“ on it writes nothing new.
     */
    @Test
    fun `J20 F63_I2 process death mid-tray - rebuilt from the database, one more item, Done writes nothing twice`() {
        saveFoods("Apple" to 52.0, "Rice" to 130.0, "Bread" to 250.0)
        val handle = SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))
        var current by mutableStateOf(vm(handle))
        compose.setContent {
            KalilTheme {
                AddFoodRoute(onBack = {}, onLogged = {}, onMethod = { _, _ -> }, viewModel = current, onDone = {
                    done++
                })
            }
        }
        addBySearch("Apple")
        until { live().size == 1 }
        addBySearch("Rice")
        until { live().size == 2 }
        val groups = t.db.journalGroups()
        compose.runOnIdle { current = vm(SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })) }
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 2 added · 182 kcal"), 10_000)
        assertThat(t.db.journalGroups()).isEqualTo(groups) // the restore wrote nothing
        addBySearch("Bread")
        until { live().size == 3 }
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 3 added · 432 kcal"), 10_000)
        val after = t.db.journalGroups()
        assertThat(after.drop(groups.size).map { it.kind }).containsExactly(Kind.ADD)
        compose.onNodeWithText("Done").tap()
        assertThat(done).isEqualTo(1)
        compose.waitForIdle()
        assertThat(live()).hasSize(3)
        assertThat(live().map { it.mealSlot }.toSet()).containsExactly(MealSlot.LUNCH)
        assertThat(t.db.journalGroups()).isEqualTo(after)
    }

    @Test
    fun `F63_G3 quick calories - line 2 offers Undo and Save to My foods`() {
        show(vm(SavedStateHandle(mapOf("slot" to MealSlot.DINNER.name))))
        search("350")
        compose.waitUntilAtLeastOneExists(hasTestTag("add-quick"), 10_000)
        compose.onNode(hasTestTag("add-quick")).tap()
        until { live().size == 1 }
        compose.waitUntilAtLeastOneExists(hasText("Logged 350 kcal"), 10_000)
        compose.onNodeWithText("Save to My foods").assertExists()
        compose.onNodeWithText("Undo").tap()
        until { live().isEmpty() }
        compose.waitUntilDoesNotExist(hasTestTag(TRAY_TAG), 10_000) // nothing left: the tray hides
    }
}
