package app.kalil.ui.today

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.NamedPortion
import app.kalil.core.food.Nutrients
import app.kalil.food.FoodAmount
import app.kalil.food.MyFoodDraft
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T464 (Goldfish #9) on Today: a meal logged as a named portion reads "2 × thin slice · 40 g"; once the portion was
 * renamed in My foods, the same row reads "2 servings · 40 g" — the grams never change.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T464TodayFoodPortionTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private val bread = FoodDefinition(
        "Bread",
        FoodBasis.PER_100G,
        100.0,
        Nutrients(250.0, 9.0, 47.0, 3.0),
        portions = listOf(NamedPortion("thin slice", 20.0)),
    )

    @Test
    fun `T464 Today shows the portion name while it is the food's, serving once it was renamed`() {
        val b = runBlocking { rig.library.saveFood(MyFoodDraft(bread))!! }
        runBlocking { rig.library.logMyFood(b.id, FoodAmount.Portion("thin slice", 2.0)) }
        compose.setContent { rig.Today() }
        compose.scrollTo("thin slice", substring = true)
        compose.onNodeWithText("40 g", substring = true).assertExists()

        runBlocking {
            rig.library.saveFood(MyFoodDraft(bread.copy(portions = listOf(NamedPortion("toast", 20.0))), id = b.id))
        }
        compose.scrollTo("2 servings · 40 g", substring = true)
        compose.onNodeWithText("thin slice", substring = true).assertDoesNotExist()
    }
}
