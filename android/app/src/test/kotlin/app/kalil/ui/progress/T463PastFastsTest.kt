package app.kalil.ui.progress

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** T463 (Goldfish #15) regression-first: Progress → "Past fasts" → the fast history = 2 taps. Fails on 1.4.0. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T463PastFastsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `T463 Progress has a Past fasts row that opens the fast history`() {
        compose.setContent { KalilTheme { ProgressScreen(ProgressSamples.sample, {}, {}) } }
        compose.onNodeWithText("Past fasts").performScrollTo().performClick()
        compose.onNodeWithText("Your fasts").assertIsDisplayed()
    }

    private val fast = app.kalil.ui.today.FastHistoryRow(
        java.time.LocalDate.parse("2026-11-06"),
        app.kalil.core.habits.FastHistoryItem(
            "f1",
            app.kalil.core.model.FastKind.PLANNED,
            startAt = 0,
            plannedMin = 16 * 60,
            actualMin = 16 * 60 + 20,
            outcome = app.kalil.core.habits.FastResult.COMPLETED,
            countsAsFailure = false,
        ),
    )

    @Test
    fun `T463 the row shows his past fasts, the same lines as Today's history`() {
        compose.setContent {
            KalilTheme { ProgressScreen(ProgressSamples.sample, {}, {}, fastHistory = listOf(fast)) }
        }
        compose.onNodeWithText("Past fasts").performScrollTo().performClick()
        compose.onNodeWithText("Completed", substring = true).assertIsDisplayed()
        compose.onNodeWithText("16:20", substring = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `T463 Hebrew RTL - the Past fasts row is in Hebrew and opens the history`() {
        compose.setContent { KalilTheme { ProgressScreen(ProgressSamples.sample, {}, {}) } }
        compose.onNodeWithText("צומות קודמים").performScrollTo().performClick()
        compose.onNodeWithText("הצומות שלך").assertIsDisplayed()
    }

    @Test
    fun `T463 at 200 percent text the row is still reachable`() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        try {
            compose.setContent { KalilTheme { ProgressScreen(ProgressSamples.sample, {}, {}) } }
            // T479: at 200 % the summary cards stack, so the row is below the lazily composed part — scroll the list.
            compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
                .performScrollToNode(androidx.compose.ui.test.hasText("Past fasts"))
            compose.onNodeWithText("Past fasts").assertIsDisplayed().performClick()
            compose.onNodeWithText("Your fasts").assertIsDisplayed()
        } finally {
            org.robolectric.RuntimeEnvironment.setFontScale(1f)
        }
    }
}
