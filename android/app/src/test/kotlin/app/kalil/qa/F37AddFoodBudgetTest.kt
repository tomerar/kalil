package app.kalil.qa

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvents
import app.kalil.ui.add.AddFoodRoute
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.add.ManualEntryRoute
import app.kalil.ui.add.ManualEntryViewModel
import app.kalil.ui.components.ITEM_NAME_TAG
import app.kalil.ui.components.SUGGESTION_ROW_TAG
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
 * 007 SC-M2 / A-15 tap budgets, counted from Today the way `T407RelogTest` counts (the meal card's "+" is tap 1; typing
 * is not counted), at 100 % and 200 %, in English and Hebrew:
 * - quick calories 2 (F37 G2); not found → manual form with the name 2 (F37 G3; Log is the 3rd);
 * - a recipe from Add food 2 (filter optional: 3); a manual item from a known food 4, values filled (F37 G1).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F37AddFoodBudgetTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()
    private var taps = 0

    /** The screens' view models: their library flows stop before the database closes (no late read, no leak). */
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    @After fun close() {
        compose.waitForIdle()
        app.kalil.ui.today.stopViewModels(made)
        t.close()
    }

    /** One counted tap on the node [tag] — scrolled into view first (a lazy row, a 200 % screen), never counted. */
    private fun tap(tag: String) {
        taps++
        // a lazy row may be recycled while the lists settle: scroll and click again until the click lands (once)
        until {
            runCatching { compose.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasTestTag(tag)) }
            runCatching { compose.onNodeWithTag(tag).performScrollTo() }
            compose.waitForIdle()
            compose.onNodeWithTag(tag).performClick()
        }
    }

    private fun until(check: () -> Unit) = compose.eventually { runCatching(check).isSuccess }

    private fun seed() = runBlocking {
        val bread = library.saveFood(
            MyFoodDraft(FoodDefinition("Bread", FoodBasis.PER_100G, 100.0, Nutrients(250.0, 9.0, 47.0, 3.0))),
        )!!
        library.logMyFood(bread.id, FoodAmount.Grams(60.0))
        library.saveRecipe(
            null,
            "Lentil soup",
            listOf(LibraryComponent("Lentils", 200.0, 230.0, 18.0, 40.0, 1.0)),
            800.0,
        )
    }

    private fun entries() = runBlocking { t.db.foodEntryDao().all().filter { it.deletedAt == null } }

    private var manualArgs: Triple<MealSlot?, String?, String?>? = null
    private var screen by mutableStateOf("add")

    private fun show() {
        seed()
        val add = app.kalil.data.testAddFood(
            SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name)),
            library,
            undo,
            food,
            t,
        ).also { made += it }
        // made only when the screen opens (its suggestion index follows the library until the test ends)
        val manual by lazy {
            ManualEntryViewModel(SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name)), food, library, undo)
                .also { made += it }
        }
        compose.setContent {
            KalilTheme {
                when (screen) {
                    "add" -> AddFoodRoute(
                        onBack = {},
                        onLogged = { screen = "today" },
                        onMethod = { m, _ -> if (m == CaptureMethod.MANUAL) screen = "manual" },
                        viewModel = add,
                        onManual = { s, n, k -> manualArgs = Triple(s, n, k) },
                    )
                    "manual" -> ManualEntryRoute(onDone = { screen = "today" }, onBack = {}, viewModel = manual)
                    else -> androidx.compose.foundation.layout.Box {}
                }
            }
        }
        taps++ // the meal card's "+" on Today (T406)
    }

    private fun typeInSearch(text: String) {
        val field = compose.onNode(hasSetTextAction())
        text.forEach { field.performTextInput(it.toString()) } // one character at a time (1.0.1)
    }

    private fun quickCalories() {
        show()
        typeInSearch("350")
        until { compose.onNodeWithTag("add-quick").assertExists() }
        tap("add-quick")
        until { assertThat(entries().size).isEqualTo(2) } // bread's earlier log + this one
        val e = runBlocking { food.get(entries().single { it.source == FoodSource.MANUAL }.id)!! }
        assertThat(e.kcal).isEqualTo(350.0)
        assertThat(e.entry.mealSlot).isEqualTo(MealSlot.LUNCH)
        assertThat(e.entry.source).isEqualTo(FoodSource.MANUAL)
        assertThat(taps).isEqualTo(2)
    }

    private fun notFound() {
        show()
        typeInSearch("Mom soup")
        until { compose.onNodeWithTag("add-not-found").assertExists() }
        tap("add-not-found")
        assertThat(manualArgs).isEqualTo(Triple(MealSlot.LUNCH, "Mom soup", null))
        assertThat(taps).isEqualTo(2)
    }

    private fun recipe(withFilter: Boolean) {
        show()
        typeInSearch("Lentil")
        if (withFilter) {
            until { compose.onNodeWithTag("add-filter-MEALS").assertExists() }
            tap("add-filter-MEALS")
        }
        until { compose.onNodeWithTag("pick-add-Lentil soup").assertExists() }
        tap("pick-add-Lentil soup")
        until { assertThat(entries().size).isEqualTo(2) }
        assertThat(taps).isEqualTo(if (withFilter) 3 else 2)
    }

    private fun manualFromKnownFood() {
        show()
        tap("method-manual")
        until { compose.onNodeWithTag(ITEM_NAME_TAG).assertExists() }
        val name = compose.onNodeWithTag(ITEM_NAME_TAG)
        "Bre".forEach { name.performTextInput(it.toString()) }
        until { compose.onNode(hasTestTag(SUGGESTION_ROW_TAG)).assertExists() }
        compose.onAllNodes(hasTestTag(SUGGESTION_ROW_TAG))[0].also { taps++ }.performClick()
        until { compose.onNodeWithTag("manual-log").assertExists() }
        tap("manual-log")
        until { assertThat(entries().size).isEqualTo(2) }
        val item = runBlocking { food.get(entries().single { it.source == FoodSource.MANUAL }.id)!! }.items.single()
        assertThat(item.name).isEqualTo("Bread")
        assertThat(item.kcal).isEqualTo(150.0) // values filled: his usual 60 g
        assertThat(taps).isEqualTo(4)
    }

    @Test fun `F37_G2 budget quick calories 2 - en 100`() = quickCalories()

    @Test
    @Config(fontScale = 2f)
    fun `F37_G2 budget quick calories 2 - en 200`() = quickCalories()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F37_G2 budget quick calories 2 - he 100`() = quickCalories()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F37_G2 budget quick calories 2 - he 200`() = quickCalories()

    @Test fun `F37_G3 budget not found to manual with the name 2 - en 100`() = notFound()

    @Test
    @Config(fontScale = 2f)
    fun `F37_G3 budget not found to manual with the name 2 - en 200`() = notFound()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F37_G3 budget not found to manual with the name 2 - he 100`() = notFound()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F37_G3 budget not found to manual with the name 2 - he 200`() = notFound()

    @Test fun `F39_G4 budget recipe from Add food 2 - en 100`() = recipe(withFilter = false)

    @Test
    @Config(fontScale = 2f)
    fun `F39_G4 budget recipe from Add food with the filter 3 - en 200`() = recipe(withFilter = true)

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F39_G4 budget recipe from Add food with the filter 3 - he 100`() = recipe(withFilter = true)

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F39_G4 budget recipe from Add food 2 - he 200`() = recipe(withFilter = false)

    @Test fun `F37_G1 budget manual item from a known food 4 - en 100`() = manualFromKnownFood()

    @Test
    @Config(fontScale = 2f)
    fun `F37_G1 budget manual item from a known food 4 - en 200`() = manualFromKnownFood()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F37_G1 budget manual item from a known food 4 - he 100`() = manualFromKnownFood()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F37_G1 budget manual item from a known food 4 - he 200`() = manualFromKnownFood()

    private fun bigNumber() {
        show()
        typeInSearch("3000")
        until { compose.onNodeWithTag("add-not-found").assertExists() }
        assertThat(compose.onAllNodes(hasTestTag("add-quick")).fetchSemanticsNodes()).isEmpty() // above 2500 (A-4)
        tap("add-not-found")
        // D7-04: a number is never a food's name, and kcal above one item's bound isn't carried either
        assertThat(manualArgs).isEqualTo(Triple(MealSlot.LUNCH, null, null))
    }

    @Test fun `F37_B3 a number above 2500 - no quick row, not-found opens manual entry, no name - en`() = bigNumber()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F37_B3 a number above 2500 - no quick row, not-found opens manual entry with no name - he`() = bigNumber()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F38_U2 the typed name in the not-found row is bidi-isolated - he`() {
        show()
        typeInSearch("Mom soup")
        until { compose.onNodeWithTag("add-not-found").assertExists() }
        compose.onNode(androidx.compose.ui.test.hasText("\u2068Mom soup\u2069", substring = true)).assertExists()
    }

    /** SC-M2 / A-15: barcode not found → manual entry, 1 tap after the scan. */
    private fun barcodeNotFound() {
        var manual: String? = null
        compose.setContent {
            KalilTheme {
                app.kalil.ui.add.BarcodeScreen(
                    app.kalil.ui.add.BarcodeUiState(phase = app.kalil.ui.add.BarcodePhase.NOT_FOUND, barcode = "729"),
                    {},
                    {},
                    {},
                    {},
                    {},
                    onManual = { manual = it },
                )
            }
        }
        tap("barcode-manual")
        assertThat(manual).isEqualTo("729")
        assertThat(taps).isEqualTo(1)
    }

    @Test fun `F40_B1 budget barcode not found to manual 1 - en 100`() = barcodeNotFound()

    @Test
    @Config(fontScale = 2f)
    fun `F40_B1 budget barcode not found to manual 1 - en 200`() = barcodeNotFound()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F40_B1 budget barcode not found to manual 1 - he 100`() = barcodeNotFound()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F40_B1 budget barcode not found to manual 1 - he 200`() = barcodeNotFound()
}
