package app.kalil.ui.library

import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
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
import app.kalil.core.model.FoodOrigin
import app.kalil.core.model.FoodSource
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvents
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * T412 / T413 / T415 on screen. P10 tap budgets (spec › Tap budgets, counted as performed actions in the first-time
 * shape): "log a My food at its usual amount" ≤ 2 (= "add a recent/favorite food at its usual amount") and "create a
 * custom food from a label" ≤ 8 fields + save. Typing is one character at a time (1.0.1 lesson).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MyFoodsFlowTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()

    @After fun close() {
        RuntimeEnvironment.setFontScale(1f)
        t.close()
    }

    private var taps = 0
    private var fields = 0

    private fun until(check: () -> Unit) = compose.eventually { runCatching(check).isSuccess }

    private fun SemanticsNodeInteraction.tap() = also {
        taps++
        assertExists().performClick()
    }

    /** One field filled: typed one character at a time. */
    private fun SemanticsNodeInteraction.type(text: String) = also {
        fields++
        performScrollTo()
        text.forEach { performTextInput(it.toString()) }
    }

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    private fun saveRice(lastGrams: Double? = null) = runBlocking {
        val rice = FoodDefinition("Rice", FoodBasis.PER_100G, 100.0, Nutrients(130.0, 2.7, 28.0, 0.3))
        val id = library.saveFood(MyFoodDraft(rice))!!.id
        if (lastGrams != null) library.logMyFood(id, app.kalil.food.FoodAmount.Grams(lastGrams))
        id
    }

    private fun showList(onLogged: () -> Unit = {}): MyFoodsViewModel {
        val vm = MyFoodsViewModel(SavedStateHandle(), library, undo)
        compose.setContent {
            KalilTheme { MyFoodsRoute(onBack = {}, onLogged = onLogged, onEdit = { _, _, _ -> }, viewModel = vm) }
        }
        until { assertThat(vm.state.value.foods).isNotEmpty() }
        return vm
    }

    private fun showForm(args: Map<String, Any?>, onSaved: (Boolean) -> Unit = {}): MyFoodEditViewModel {
        val vm = MyFoodEditViewModel(SavedStateHandle(args), library, undo)
        compose.setContent { KalilTheme { MyFoodEditRoute(onBack = {}, onSaved = onSaved, viewModel = vm) } }
        return vm
    }

    private fun entries() = runBlocking { t.db.foodEntryDao().all().filter { it.deletedAt == null } }

    @Test
    fun `F25_G1 T412 P10 L6 log a My food at its usual amount - food, Log = 2 taps`() {
        val id = saveRice(lastGrams = 150.0)
        val before = entries().map { it.id }
        var logged = false
        showList { logged = true }
        compose.onNodeWithText("Rice").tap()
        // G23: the last amount (150 g) is pre-filled; Log shows what it adds.
        compose.onNodeWithText("Log · 195 kcal").tap()
        until { assertThat(logged).isTrue() }
        val e = runBlocking { food.get(entries().single { it.id !in before }.id)!! }
        assertThat(e.entry.source).isEqualTo(FoodSource.LIBRARY)
        assertThat(e.items.single().libraryFoodId).isEqualTo(id)
        assertThat(e.kcal).isWithin(1e-9).of(195.0)
        assertThat(taps).isAtMost(2)
    }

    @Test
    fun `T412 L6 log another amount - grams typed one by one replace the usual amount`() {
        saveRice()
        var logged = false
        showList { logged = true }
        compose.onNodeWithText("Rice").tap()
        val amount = field("Amount of Rice")
        until { amount.assertIsDisplayed() }
        amount.performTextClearance()
        amount.type("250")
        compose.onNodeWithText("Log · 325 kcal").tap()
        until { assertThat(logged).isTrue() }
        assertThat(runBlocking { food.get(entries().single().id)!!.items.single().grams }).isEqualTo(250.0)
    }

    @Test
    fun `F25_G1 T412 P10 L6 create a food - at most 8 fields + save, per 100 g by default`() {
        var saved: Boolean? = null
        showForm(mapOf("kind" to "FOOD")) { saved = it }
        field("Name").type("Cottage 5%")
        field("Calories").type("95")
        field("Protein").type("11")
        field("Carbs").type("1.3")
        field("Fat").type("5")
        compose.onNode(hasText("Save") and hasClickAction()).tap()
        until { assertThat(saved).isFalse() } // saved, not logged
        val row = runBlocking { library.observeMyFoods().first().single() }
        assertThat(row.name).isEqualTo("Cottage 5%")
        assertThat(row.basis).isEqualTo("per100g")
        assertThat(row.kcalPerServing).isEqualTo(95.0)
        assertThat(row.carbsG).isEqualTo(1.3)
        assertThat(row.origin).isEqualTo(FoodOrigin.OWNER)
        assertThat(fields).isAtMost(8)
        assertThat(taps).isEqualTo(1)
    }

    @Test
    fun `F25_G3 T413 P10 L6 G30 the label form - barcode only, 5 fields + Save and log, then it logs`() {
        var saved: Boolean? = null
        val vm = showForm(mapOf("barcode" to "7290001234567")) { saved = it }
        until { assertThat(vm.state.value.form.barcode).isEqualTo("7290001234567") }
        // G30: only the barcode is known — nothing else is pre-filled.
        assertThat(vm.state.value.form.name).isEmpty()
        assertThat(vm.state.value.form.kcal).isEmpty()
        field("Name").type("Crackers")
        field("Calories").type("420")
        field("Protein").type("10")
        field("Carbs").type("70")
        field("Fat").type("11")
        compose.onNode(hasText("Save and log") and hasClickAction()).tap()
        until { assertThat(saved).isTrue() }
        val product = runBlocking { library.byBarcode("7290001234567")!! }
        assertThat(product.origin).isEqualTo(FoodOrigin.OWNER)
        val e = runBlocking { food.get(entries().single().id)!! }
        assertThat(e.items.single().libraryFoodId).isEqualTo(product.id)
        assertThat(e.kcal).isWithin(1e-9).of(420.0) // 100 g, the pre-filled amount
        assertThat(fields).isAtMost(8)
        assertThat(taps).isEqualTo(1)
    }

    @Test
    fun `F25_G2 T415 L13 recipe on screen - log half of the pot from the share chips`() {
        runBlocking {
            library.saveRecipe(
                null,
                "Lentil soup",
                listOf(app.kalil.food.LibraryComponent("Lentils", 500.0, 1750.0, 125.0, 300.0, 5.0)),
                2000.0,
            )
        }
        var logged = false
        showList { logged = true }
        compose.onNodeWithText("Lentil soup").tap()
        compose.onNode(hasContentDescription("½ of the recipe")).tap()
        compose.onNodeWithText("Log · 875 kcal").tap()
        until { assertThat(logged).isTrue() }
        assertThat(runBlocking { food.get(entries().single().id)!!.items.single().grams }).isEqualTo(1000.0)
        assertThat(taps).isEqualTo(3)
    }

    @Test
    fun `F25_U1 T412 TalkBack - the star is a full sentence and each row offers Edit, Rename, Duplicate and Archive`() {
        saveRice()
        showList()
        compose.onNode(hasContentDescription("Add Rice to favorites")).assertExists()
        val row = compose.onNode(hasText("Rice") and hasClickAction())
        val actions = row.fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }
        assertThat(actions).containsExactly("Edit", "Rename", "Duplicate & edit", "Archive").inOrder()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F25_U1 T412 Hebrew RTL - the filters in Hebrew, right to left`() {
        saveRice()
        var direction: LayoutDirection? = null
        val vm = MyFoodsViewModel(SavedStateHandle(), library, undo)
        compose.setContent {
            direction = LocalLayoutDirection.current
            KalilTheme { MyFoodsRoute(onBack = {}, onLogged = {}, onEdit = { _, _, _ -> }, viewModel = vm) }
        }
        listOf("מועדפים", "שלי", "ארוחות", "מתכונים", "בארכיון").forEach { compose.onNodeWithText(it).assertExists() }
        assertThat(direction).isEqualTo(LayoutDirection.Rtl)
        compose.onNodeWithText("מתכונים").performClick()
        until { assertThat(vm.state.value.foods).isEmpty() }
    }

    @Test
    fun `F25_U1 T412 200 percent font - every field and Save stay reachable`() {
        RuntimeEnvironment.setFontScale(2f)
        var saved: Boolean? = null
        showForm(mapOf("kind" to "FOOD")) { saved = it }
        field("Name").type("Egg")
        field("Calories").type("140")
        field("Fat").type("10")
        compose.onNode(hasText("Save") and hasClickAction()).tap()
        until { assertThat(saved).isFalse() }
    }
}
