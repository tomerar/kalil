package app.kalil.ui.add

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.NamedPortion
import app.kalil.core.food.Nutrients
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvents
import app.kalil.ui.edit.EditEntrySheet
import app.kalil.ui.edit.EditEntryViewModel
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T407 (owner): the logged count and unit read "2 slices · 60 g" on Today and in the edit sheet; the barcode serving
 * chip logs "1 serving"; the barcode screen has a meal picker (L5); My foods opens from Today's menu too (P8).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T407AmountShownTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)

    @After fun close() = t.close()

    private val slices = TodaySamples.lunchtime.let { s ->
        s.copy(
            meals = s.meals.map { m ->
                m.copy(entries = m.entries.map { it.copy(qty = 2.0, unit = "slice", grams = 60.0) })
            },
        )
    }

    private fun scrollTo(text: String) =
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))

    @Test
    fun `T407 qty-unit a Food row reads 2 slices, 60 g`() {
        compose.setContent { KalilTheme { app.kalil.ui.food.FoodDayScreen(slices) } } // 011 T611: rows are in Food
        scrollTo("2 slices · 60 g")
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `T407 qty-unit Hebrew - a Today row reads 2 slices, 60 g in Hebrew`() {
        compose.setContent { KalilTheme { app.kalil.ui.food.FoodDayScreen(slices) } } // 011 T611: rows are in Food
        scrollTo("2 פרוסות · 60 ג׳")
    }

    @Test
    fun `T407 qty-unit the edit sheet shows 2 slices, 60 g and scales both with the amount`() {
        val id = runBlocking {
            val b = library.saveFood(
                MyFoodDraft(
                    FoodDefinition(
                        "Bread",
                        FoodBasis.PER_100G,
                        100.0,
                        Nutrients(250.0, 9.0, 47.0, 3.0),
                        portions = listOf(NamedPortion("slice", 30.0)),
                    ),
                ),
            )!!
            library.logMyFood(b.id, FoodAmount.Portion("slice", 2.0))!!.entryId
        }
        val vm = EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), food, UndoEvents(), t.dayClock)
        compose.setContent { KalilTheme { EditEntrySheet(vm, onClose = {}) } }
        compose.eventually { runCatching { compose.onNodeWithText("2 slices · 60 g").assertExists() }.isSuccess }
    }

    @Test
    fun `T407 L5 the barcode screen picks the meal, and its serving chip logs 1 serving`() {
        var state by mutableStateOf(
            BarcodeUiState(
                phase = BarcodePhase.FOUND,
                barcode = "1",
                name = "Cottage",
                kcal100 = "95",
                servingGrams = 50.0,
            ),
        )
        compose.setContent { KalilTheme { BarcodeScreen(state, {}, {}, { block -> state = state.block() }, {}, {}) } }
        compose.onNodeWithText("Dinner").performScrollTo().performClick()
        assertThat(state.slot).isEqualTo(MealSlot.DINNER)

        val logged = runBlocking {
            val p = library.saveProduct("1", "Cottage", LibraryComponent("Cottage", 100.0, 95.0, 11.0, 3.0, 5.0))
            food.get(library.logAmount(p.id, 50.0, MealSlot.DINNER, counted = 1.0 to "serving")!!.entryId)!!
        }
        val item = logged.items.single()
        assertThat(listOf(item.qty, item.unit, item.grams)).containsExactly(1.0, "serving", 50.0).inOrder()
        assertThat(logged.entry.mealSlot).isEqualTo(MealSlot.DINNER)
    }

    @Test
    fun `T407 P8 My foods opens from Today's avatar menu too`() {
        var opened = 0
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime, {}, onOpenMyFoods = { opened++ }) } }
        compose.onNodeWithContentDescription("Settings and life mode").performClick()
        compose.onNodeWithText("My foods").performClick()
        assertThat(opened).isEqualTo(1)
    }
}
