package app.kalil.ui.add

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.NamedPortion
import app.kalil.core.food.Nutrients
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvents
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
 * T407 Re-log (US-L4, G23, L1, L5): the amount step opens on the last amount, "+" quick-logs it, quick calories in the
 * add sheet; counts and units are kept ("2 slices · 60 g"). P10: add a recent/favorite at its usual amount ≤ 2 (the
 * meal card's "+" is the first tap — T406 test — and the row's "+" the second).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T407RelogTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()

    @After fun close() = t.close()

    private var taps = 0

    private fun SemanticsNodeInteraction.tap() = also {
        taps++
        performClick()
    }

    private fun until(check: () -> Unit) = compose.eventually { runCatching(check).isSuccess }

    private val bread = FoodDefinition(
        "Bread",
        FoodBasis.PER_100G,
        100.0,
        Nutrients(250.0, 9.0, 47.0, 3.0),
        portions = listOf(NamedPortion("slice", 30.0)),
    )

    /** Bread, starred, last logged as 2 slices. */
    private fun breadLoggedTwice(): String = runBlocking {
        val b = library.saveFood(MyFoodDraft(bread, favorite = true))!!
        library.logMyFood(b.id, FoodAmount.Portion("slice", 2.0))
        b.id
    }

    private fun show(slot: MealSlot? = MealSlot.LUNCH, day: String? = null, onLogged: () -> Unit = {}) {
        before = runBlocking { t.db.foodEntryDao().all().map { it.id }.toSet() }
        val vm = app.kalil.data.testAddFood(
            SavedStateHandle(mapOf("slot" to slot?.name, "day" to day)),
            library,
            undo,
            food,
            t,
            bank = emptyList(),
        )
        compose.setContent {
            KalilTheme { AddFoodRoute(onBack = {}, onLogged = onLogged, onMethod = { _, _ -> }, viewModel = vm) }
        }
    }

    private var before = emptySet<String>()

    /** The entry the sheet logged (the clock is fixed: told apart by id, not time). */
    private fun newest() = runBlocking {
        food.get(t.db.foodEntryDao().all().single { it.deletedAt == null && it.id !in before }.id)!!
    }

    private fun count() = runBlocking { t.db.foodEntryDao().all().count { it.deletedAt == null } }

    @Test
    fun `F24_G4 T407 L1 P10 G23 the row + logs the usual 2 slices in one tap - meal +, row + = 2 taps`() {
        breadLoggedTwice()
        var logged = false
        show { logged = true }
        taps++ // the meal card's "+" that opened this sheet for Lunch (T406)
        until { compose.onAllNodesOf("Log Bread, the usual amount").assertExists() }
        compose.onAllNodesOf("Log Bread, the usual amount").tap()
        until { assertThat(logged).isTrue() }
        val e = newest()
        assertThat(e.entry.mealSlot).isEqualTo(MealSlot.LUNCH)
        assertThat(e.items.single().qty).isEqualTo(2.0)
        assertThat(e.items.single().unit).isEqualTo("slice")
        assertThat(e.items.single().grams).isEqualTo(60.0)
        assertThat(taps).isAtMost(2)
    }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesOf(cd: String) =
        onAllNodes(androidx.compose.ui.test.hasContentDescription(cd)).let { it[0] }

    @Test
    fun `F24_G4 T407 L1 a tap opens the amount step on 2 slices, x2 makes 4, Log logs 120 g`() {
        breadLoggedTwice()
        var logged = false
        show { logged = true }
        until { compose.onAllNodes(hasText("Bread"))[0].assertExists() }
        compose.onAllNodes(hasText("Bread"))[0].tap()
        until { compose.onNodeWithText("Log · 150 kcal").assertExists() } // 2 slices = 60 g pre-filled (G23)
        compose.onNodeWithContentDescription("Twice the usual amount").tap()
        compose.onNodeWithText("Log · 300 kcal").tap()
        until { assertThat(logged).isTrue() }
        val item = newest().items.single()
        assertThat(listOf(item.qty, item.unit, item.grams)).containsExactly(4.0, "slice", 120.0).inOrder()
        assertThat(taps).isEqualTo(3)
    }

    @Test
    fun `F24_U1 F37_G2 quick calories - 250 typed one by one in the search, its row logs kcal only (2 taps)`() {
        var logged = false
        show { logged = true }
        taps++ // the meal card's "+" that opened this sheet for Lunch (T406)
        val field = compose.onNode(hasSetTextAction())
        "250".forEach { field.performTextInput(it.toString()) } // typing is not counted (A-15)
        until { compose.onNodeWithText("Log 250 kcal").assertExists() }
        compose.onNodeWithText("Log 250 kcal").tap()
        assertThat(taps).isEqualTo(2)
        until { assertThat(logged).isTrue() }
        val e = newest()
        assertThat(e.entry.source).isEqualTo(FoodSource.MANUAL)
        assertThat(e.kcal).isEqualTo(250.0)
        assertThat(e.items.single().name).isEqualTo("Quick calories")
        assertThat(runBlocking { t.db.libraryFoodDao().all() }).isEmpty()
    }

    @Test
    fun `V2-01 after process death the typed search comes back - its quick row logs the 250 he sees`() {
        // Before: he typed 250 in the search (007: calories are typed there), Android killed Kalil meanwhile.
        val handle = SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))
        app.kalil.data.testAddFood(handle, library, undo, food, t, bank = emptyList()).apply {
            onQuery("250")
        }
        // After: a new view model from what the system saved; the screen is drawn fresh from it.
        val restored = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })
        before = runBlocking { t.db.foodEntryDao().all().map { it.id }.toSet() }
        var logged = false
        val vm = app.kalil.data.testAddFood(restored, library, undo, food, t, bank = emptyList())
        compose.setContent {
            KalilTheme {
                AddFoodRoute(onBack = {}, onLogged = { logged = true }, onMethod = { _, _ -> }, viewModel = vm)
            }
        }
        until { compose.onNode(hasSetTextAction() and hasText("250")).assertExists() }
        until { compose.onNodeWithText("Log 250 kcal").assertExists() }
        compose.onNodeWithText("Log 250 kcal").performClick()
        until { assertThat(logged).isTrue() }
        assertThat(newest().kcal).isEqualTo(250.0)
    }

    @Test
    fun `T408 L9 on an earlier day the add sheet logs onto that day`() {
        breadLoggedTwice()
        var logged = false
        show(day = "2026-11-05") { logged = true }
        until { compose.onAllNodesOf("Log Bread, the usual amount").assertExists() }
        compose.onAllNodesOf("Log Bread, the usual amount").performClick()
        until { assertThat(logged).isTrue() }
        assertThat(newest().entry.logicalDay).isEqualTo("2026-11-05")
        assertThat(count()).isEqualTo(2)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F24_U1 T407 Hebrew - quick calories and the quick-log label read in Hebrew`() {
        breadLoggedTwice()
        show()
        // 007 FR-M10: calories are typed in the search — its placeholder says so
        compose.onNode(hasSetTextAction() and hasText("חפש מזון או הקלד קלוריות")).assertExists()
        until { compose.onAllNodesOf("רשום Bread, בכמות הרגילה").assertExists() }
    }
}
