package app.kalil.screenshot

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.Nutrients
import app.kalil.ui.library.AmountDraft
import app.kalil.ui.library.AmountStep
import app.kalil.ui.library.AmountStepContent
import app.kalil.ui.library.AmountUnit
import app.kalil.ui.library.MyFoodEditActions
import app.kalil.ui.library.MyFoodEditScreen
import app.kalil.ui.library.MyFoodsSamples
import app.kalil.ui.library.MyFoodsScreen
import app.kalil.ui.library.MyFoodsUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** T412 / T413 / T415 screens across the matrix (light/dark × en/he × 100/200 %). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MyFoodsScreenshotTest {
    @Test
    fun list() = captureMatrix("my_foods_list") {
        MyFoodsScreen(MyFoodsUiState(foods = MyFoodsSamples.foods), {}) {}
    }

    @Test
    fun foodForm() = captureMatrix("my_foods_form") {
        MyFoodEditScreen(MyFoodsSamples.foodForm, MyFoodEditActions())
    }

    /** 006 T507/T509 (A-24): a promoted bank food's form shows where its values come from. */
    @Test
    fun bankFoodForm() = captureMatrix("my_foods_form_bank") {
        MyFoodEditScreen(
            MyFoodsSamples.foodForm.copy(source = app.kalil.ui.library.FoodValuesSource.MOH, editing = true),
            MyFoodEditActions(),
        )
    }

    /** 006 T507 (A-10): Settings › מתקדם — the foods he asked not to suggest. */
    @Test
    fun dismissedFoods() = captureMatrix("settings_dismissed_foods") {
        app.kalil.ui.settings.DismissedFoodsList(
            listOf(
                app.kalil.ui.settings.DismissedFood("a", "Chocolate spread"),
                app.kalil.ui.settings.DismissedFood("b", "Milk chocolate"),
            ),
        ) {}
    }

    /** 006 T509: Settings › מתקדם › About — the food data credit. */
    @Test
    fun foodDataCredits() = captureMatrix("about_food_data") {
        // inside About's padded column, as in Settings
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.padding(16.dp)) {
            app.kalil.ui.settings.DataCredits()
        }
    }

    @Test
    fun labelForm() = captureMatrix("my_foods_label_form", MATRIX.filter { it.fontScale == 1f && !it.dark }) {
        MyFoodEditScreen(MyFoodsSamples.labelForm, MyFoodEditActions())
    }

    @Test
    fun recipeForm() = captureMatrix("my_foods_recipe_form") {
        MyFoodEditScreen(MyFoodsSamples.recipeForm, MyFoodEditActions())
    }

    @Test
    fun amountStep() = captureMatrix("my_foods_amount", MATRIX.filter { !it.dark }) {
        val bread = MyFoodsSamples.foods[1]
        AmountStepContent(
            AmountStep(
                bread,
                AmountDraft(AmountUnit.Portion("Slice"), "2"),
                listOf(AmountUnit.Grams, AmountUnit.Portion("Slice")),
                Nutrients(150.0, 5.4, 28.2, 1.8),
                60.0,
            ),
            slot = null,
        ) {}
    }
}
