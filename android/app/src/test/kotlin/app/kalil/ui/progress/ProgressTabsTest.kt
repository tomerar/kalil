package app.kalil.ui.progress

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * DR-35 / ux-flows §5, 014 D-107 (T675, on purpose): the 1.9.3 tabs Weight · Target · Workouts · Insights became the
 * topics Calories · Weight · Steps · Protein. Weight is still first on screen, the others one tap away; the target and
 * the workouts moved to the Calories full view and Movement (D-110, checked in T675ProgressTest).
 */
@RunWith(AndroidJUnit4::class)
class ProgressTabsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `DR-35 weight first, the other topics each one tap away`() {
        compose.setContent {
            KalilTheme { ProgressScreen(ProgressSamples.sample, {}, {}, topicData = ProgressSamples.calories) }
        }
        compose.onNodeWithText("Weight").assertIsSelected()
        compose.onNodeWithText("3 months").assertExists()
        compose.onNodeWithText("Trend today").assertExists()
        compose.onNodeWithText("Calories").performClick()
        compose.onNodeWithText("Calories").assertIsSelected()
        compose.onNodeWithText("Daily average", substring = true).assertExists()
        compose.onNodeWithText("Steps").performClick()
        compose.onNodeWithText("Steps").assertIsSelected()
        compose.onNodeWithText("Protein").performClick()
        compose.onNodeWithText("Protein").assertIsSelected()
    }
}
