package app.kalil.ui.areas

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.habits.FastState
import app.kalil.screenshot.MovementSamples
import app.kalil.ui.fasting.FastingAreaActions
import app.kalil.ui.fasting.FastingAreaScreen
import app.kalil.ui.fasting.FastingSamples
import app.kalil.ui.food.FoodDayScreen
import app.kalil.ui.movement.MovementUi
import app.kalil.ui.progress.ProgressSamples
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.DrinksActions
import app.kalil.ui.today.HomeAreaActions
import app.kalil.ui.today.HomeAreaCards
import app.kalil.ui.today.TodaySamples
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * BUG-187 (acceptance #13, 014 SC-V6): every area container says its name in text — each area screen's heading
 * (Food, Water, Weight, Movement, Fasting, My medication) and each home tile's TalkBack sentence, which starts with the
 * area's name (the tile reads as one node, T667). In English and in Hebrew.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class BUG187AreaNamesTest {
    @get:Rule val compose = createComposeRule()

    private fun str(id: Int) = RuntimeEnvironment.getApplication().getString(id)

    private fun heading(name: String) = hasText(name) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun assertHeading(area: String, name: String) =
        assertWithMessage("$area's heading „$name“")
            .that(compose.onAllNodes(heading(name), useUnmergedTree = true).fetchSemanticsNodes()).isNotEmpty()

    /** The screens, one composition (the rule allows one `setContent`): each area, then its expected heading. */
    private val screens: List<Triple<String, Int, @Composable () -> Unit>> = listOf(
        Triple("Food", R.string.food_title, @Composable { FoodDayScreen(TodaySamples.lunchtime) }),
        Triple("Water", R.string.area_water, @Composable { WaterAreaScreen(TodaySamples.drinks, DrinksActions()) }),
        Triple(
            "Weight",
            R.string.area_weight,
            @Composable {
                WeightAreaScreen(ProgressSamples.sample, emptyList(), {}, {}, {}, { _, _ -> }, {})
            },
        ),
        Triple(
            "Movement",
            R.string.area_movement,
            @Composable { MovementAreaScreen(MovementSamples.area, {}, {}, {}) { _, _, _, _ -> } },
        ),
        Triple(
            "Fasting",
            R.string.more_fasting,
            @Composable { FastingAreaScreen(FastingSamples.eating, FastingAreaActions()) },
        ),
        Triple("Medication", R.string.area_med, @Composable { AreaScaffold(R.string.area_med, {}, {}) {} }),
    )

    private fun eachScreenSaysItsName() {
        var shown by mutableStateOf(0)
        compose.setContent { KalilTheme { screens[shown].third() } }
        screens.forEachIndexed { i, (area, name, _) ->
            compose.runOnIdle { shown = i }
            compose.waitForIdle()
            assertHeading(area, str(name))
        }
    }

    private fun eachTileSaysItsName() {
        val state = TodaySamples.lunchtime.copy(fasting = FastState.Eating(closesInMin = 450))
        compose.setContent {
            KalilTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    HomeAreaCards(state, MovementUi(), HomeAreaActions(), columns = 2)
                }
            }
        }
        listOf(R.string.area_water, R.string.area_weight, R.string.area_movement, R.string.more_fasting).forEach {
            val name = str(it)
            assertWithMessage("the $name tile")
                .that(compose.onAllNodes(hasContentDescription("$name, ", substring = true)).fetchSemanticsNodes())
                .hasSize(1)
        }
    }

    @Test fun `BUG-187 SC-V6 en - every area screen's heading names its area`() = eachScreenSaysItsName()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `BUG-187 SC-V6 he - every area screen's heading names its area`() = eachScreenSaysItsName()

    @Test fun `BUG-187 SC-V6 en - every home tile's sentence starts with its area`() = eachTileSaysItsName()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `BUG-187 SC-V6 he - every home tile's sentence starts with its area`() = eachTileSaysItsName()
}
