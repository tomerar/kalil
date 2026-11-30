package app.kalil.qa

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvents
import app.kalil.ui.eventually
import app.kalil.ui.library.FormProblem
import app.kalil.ui.library.MyFoodEditRoute
import app.kalil.ui.library.MyFoodEditViewModel
import app.kalil.ui.library.MyFoodsRoute
import app.kalil.ui.library.MyFoodsViewModel
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T417 QA F25 My foods & recipes (US-L5, US-L6, FR-L08, G23) — the cases the T412/T413/T415 tests did not prove on
 * their own. Real touches, numbers typed one character at a time, Hebrew RTL; the tap budget "create a custom food
 * from a label" (≤ 8 fields + save) is counted as performed actions.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F25MyFoodsQaTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()

    @After fun close() = t.close()

    private var taps = 0
    private var fields = 0

    private fun until(check: () -> Unit) = compose.eventually { runCatching(check).isSuccess }

    private fun SemanticsNodeInteraction.tap() = also {
        taps++
        assertExists().performClick()
    }

    private fun SemanticsNodeInteraction.type(text: String) = also {
        fields++
        performScrollTo()
        text.forEach { performTextInput(it.toString()) }
    }

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    private fun entries() = runBlocking { t.db.foodEntryDao().all().filter { it.deletedAt == null } }

    private val rice = FoodDefinition("Rice", FoodBasis.PER_100G, 100.0, Nutrients(130.0, 2.7, 28.0, 0.3))

    @Test
    fun `F25_G1 create from the label in 5 fields + Save, find it under Mine, log 250 g typed one by one`() {
        val list = MyFoodsViewModel(SavedStateHandle(), library, undo)
        val form = MyFoodEditViewModel(SavedStateHandle(mapOf("kind" to "FOOD")), library, undo)
        var saved by mutableStateOf(false)
        var logged = false
        compose.setContent {
            KalilTheme {
                if (!saved) {
                    MyFoodEditRoute(onBack = {}, onSaved = { saved = true }, viewModel = form)
                } else {
                    MyFoodsRoute(onBack = {}, onLogged = { logged = true }, onEdit = { _, _, _ -> }, viewModel = list)
                }
            }
        }
        field("Name").type("Cottage 5%")
        field("Calories").type("95")
        field("Protein").type("11")
        field("Carbs").type("1.3")
        field("Fat").type("5")
        compose.onNode(hasText("Save") and hasClickAction()).tap()
        assertThat(fields).isAtMost(8) // P10: ≤ 8 fields + save
        assertThat(taps).isEqualTo(1)

        until { compose.onNode(hasText("Mine") and hasClickAction()).assertExists() }
        compose.onNode(hasText("Mine") and hasClickAction()).tap()
        until { compose.onNode(hasText("Cottage 5%") and hasClickAction()).assertIsDisplayed() }
        compose.onNode(hasText("Cottage 5%") and hasClickAction()).tap()
        val amount = field("Amount of Cottage 5%")
        until { amount.assertIsDisplayed() }
        amount.performTextClearance()
        amount.type("250")
        compose.onNode(hasText("Log · ", substring = true) and hasClickAction()).tap()
        until { assertThat(logged).isTrue() }
        val e = runBlocking { food.get(entries().single().id)!! }
        assertThat(e.items.single().grams).isEqualTo(250.0)
        assertThat(e.kcal).isWithin(1e-9).of(237.5) // 95 per 100 g × 2.5
    }

    @Test
    fun `F25_G2 a recipe of 3 ingredients cooked to 900 g - 300 g logs one third of every value`() = runBlocking<Unit> {
        val parts = listOf(
            LibraryComponent("Lentils", 250.0, 870.0, 60.0, 150.0, 4.0),
            LibraryComponent("Carrots", 300.0, 123.0, 3.0, 29.0, 0.6),
            LibraryComponent("Olive oil", 30.0, 270.0, 0.0, 0.0, 30.0),
        )
        val recipe = library.saveRecipe(null, "Lentil stew", parts, 900.0)!!
        val e = food.get(library.logMyFood(recipe.id, FoodAmount.Grams(300.0))!!.entryId)!!
        val item = e.items.single()
        assertThat(item.grams).isEqualTo(300.0)
        assertThat(item.kcal).isWithin(1e-9).of((870.0 + 123.0 + 270.0) / 3)
        assertThat(item.proteinG).isWithin(1e-9).of(63.0 / 3)
        assertThat(item.carbsG).isWithin(1e-9).of(179.0 / 3)
        assertThat(item.fatG).isWithin(1e-9).of(34.6 / 3)
    }

    @Test
    fun `F25_B1 a broken macro is marked on its own field and nothing is saved, a minus cannot be typed`() {
        val vm = MyFoodEditViewModel(SavedStateHandle(mapOf("kind" to "FOOD")), library, undo)
        compose.setContent { KalilTheme { MyFoodEditRoute(onBack = {}, onSaved = {}, viewModel = vm) } }
        field("Name").type("Bar")
        field("Calories").type("-200") // the keypad has no minus: only the digits arrive
        until { assertThat(vm.state.value.form.kcal).isEqualTo("200") }
        field("Protein").type("1..2") // a typo
        compose.onNode(hasText("Save") and hasClickAction()).tap()
        until { assertThat(vm.state.value.problem).isEqualTo(FormProblem.MACROS) }
        val error = SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)
        compose.onNode(hasSetTextAction() and hasText("Protein") and error).assertExists()
        compose.onNodeWithText("Protein, carbs and fat: a number of grams, or leave empty").assertExists()
        assertThat(runBlocking { t.db.libraryFoodDao().all() }).isEmpty()
    }

    @Test
    fun `F25_B1 a negative value is refused, calories far from the macros only warn and save`() {
        val vm = MyFoodEditViewModel(SavedStateHandle(mapOf("kind" to "FOOD")), library, undo)
        compose.setContent { KalilTheme { MyFoodEditRoute(onBack = {}, onSaved = {}, viewModel = vm) } }
        // A negative (from a pasted or restored form) blocks saving and is marked.
        vm.edit { copy(name = "Bar", kcal = "-5") }
        vm.save()
        until { assertThat(vm.state.value.problem).isEqualTo(FormProblem.KCAL) }
        vm.edit { copy(kcal = "500", fat = "-1") }
        vm.save()
        until { assertThat(vm.state.value.problem).isEqualTo(FormProblem.MACROS) }
        assertThat(runBlocking { t.db.libraryFoodDao().all() }).isEmpty()

        // 500 kcal with 1 g of each macro: a gentle note, saving still allowed.
        vm.edit { copy(fat = "1", protein = "1", carbs = "1") }
        until { compose.onNodeWithText("don't quite match", substring = true).assertExists() }
        compose.onNode(hasText("Save") and hasClickAction()).tap()
        until { assertThat(runBlocking { library.observeMyFoods().first() }.map { it.name }).containsExactly("Bar") }
    }

    @Test
    fun `F25_E1 rename and Duplicate & edit - the copy is a new food, past entries keep their name and values`() =
        runBlocking<Unit> {
            val r = library.saveFood(MyFoodDraft(rice))!!
            val past = food.get(library.logMyFood(r.id, FoodAmount.Grams(200.0))!!.entryId)!!
            assertThat(library.rename(r.id, "White rice")).isTrue()
            // Duplicate & edit = the form opened as a copy and saved: a new row.
            val copyDef = rice.copy(name = "White rice (copy)", values = Nutrients(120.0, 2.5, 26.0, 0.2))
            val copy = library.saveFood(MyFoodDraft(copyDef))!!
            assertThat(copy.id).isNotEqualTo(r.id)
            val after = food.get(past.entry.id)!!.items.single()
            assertThat(after.name).isEqualTo("Rice") // what he ate then, as he named it then
            assertThat(after.kcal).isEqualTo(260.0)
            assertThat(after.libraryFoodId).isEqualTo(r.id)
            assertThat(library.observeMyFoods().first().map { it.name })
                .containsExactly("White rice", "White rice (copy)")
        }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F25_U1 Hebrew - each filter shows its list, and an empty one says how to add to it`() {
        runBlocking<Unit> {
            library.saveFood(MyFoodDraft(rice)) // his own, not a favorite
            library.learn(NewItem("חומוס", 100.0, 250.0, 8.0, 14.0, 18.0, ItemOrigin.AI)) // learned, not his
        }
        var direction: LayoutDirection? = null
        val vm = MyFoodsViewModel(SavedStateHandle(), library, undo)
        compose.setContent {
            direction = LocalLayoutDirection.current
            KalilTheme { MyFoodsRoute(onBack = {}, onLogged = {}, onEdit = { _, _, _ -> }, viewModel = vm) }
        }
        until { assertThat(vm.state.value.foods.map { it.name }).containsExactly("Rice", "חומוס") }
        assertThat(direction).isEqualTo(LayoutDirection.Rtl)

        fun pick(chip: String, vararg names: String) {
            compose.onNode(hasText(chip) and hasClickAction()).performClick()
            until { assertThat(vm.state.value.foods.map { it.name }).containsExactlyElementsIn(names.toList()) }
        }
        pick("שלי", "Rice")
        pick("מועדפים")
        compose.onNodeWithText("הכוכב", substring = true).assertExists()
        pick("ארוחות")
        compose.onNodeWithText("שמור לאוכל שלי", substring = true).assertExists()
        pick("מתכונים")
        compose.onNodeWithText("חדש ← מתכון", substring = true).assertExists()
        pick("בארכיון")
        compose.onNodeWithText("מהתפריט ⋮", substring = true).assertExists()
        pick("הכל", "Rice", "חומוס")
    }
}
