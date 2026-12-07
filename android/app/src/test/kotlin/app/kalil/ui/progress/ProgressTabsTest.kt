package app.kalil.ui.progress

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** DR-35 / ux-flows §5: Progress has segmented tabs; Weight first, the others one tap away. */
@RunWith(AndroidJUnit4::class)
class ProgressTabsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `DR-35 weight first, Target and Workouts each one tap away`() {
        compose.setContent { KalilTheme { ProgressScreen(ProgressSamples.sample, {}, {}) } }
        compose.onNodeWithText("3 months").assertExists()
        compose.onNodeWithText("Target").performClick()
        compose.onNodeWithText("3 months").assertDoesNotExist()
        compose.onNodeWithText("Workouts").performClick()
        compose.onNodeWithText("Your workouts, steps and quick exercises", substring = true).assertIsDisplayed()
    }
}
