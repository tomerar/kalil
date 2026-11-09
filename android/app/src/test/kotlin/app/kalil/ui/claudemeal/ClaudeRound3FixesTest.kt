package app.kalil.ui.claudemeal

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.ui.theme.KalilTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** T419 round 3 on the Claude meal screen: "Already added" never promises an Open button it doesn't show (FT3-08). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ClaudeRound3FixesTest {
    @get:Rule val compose = createComposeRule()

    private fun res() = ApplicationProvider.getApplicationContext<android.content.Context>().resources

    private fun alreadyAdded(open: (() -> Unit)?) = compose.setContent {
        KalilTheme {
            ClaudeMealScreen(
                ClaudeMealUiState(loading = false, problem = ClaudeMealProblem.ALREADY_ADDED),
                ClaudeMealActions(onOpenExisting = open),
            )
        }
    }

    @Test
    fun `FT3-08 with no meal to open the body says only what he can do - add it again or close`() {
        alreadyAdded(open = null)
        compose.onNodeWithText("This exact meal is already saved. Ate it again? You can add it once more.")
            .assertExists()
        compose.onNodeWithText("open the meal you saved", substring = true).assertDoesNotExist()
        compose.onNode(hasText(res().getString(R.string.claude_meal_open_it)) and hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun `FT3-08 with the meal to open the body points to its button`() {
        alreadyAdded(open = {})
        compose.onNodeWithText("open the meal you saved", substring = true).assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FT3-08 Hebrew at 200 percent - no פתח promise without the button`() {
        alreadyAdded(open = null)
        compose.onNodeWithText("הארוחה הזו בדיוק כבר נשמרה. אכלת אותה שוב? אפשר להוסיף אותה עוד פעם.").assertExists()
        compose.onNodeWithText("פתח את הארוחה ששמרת", substring = true).assertDoesNotExist()
    }
}
