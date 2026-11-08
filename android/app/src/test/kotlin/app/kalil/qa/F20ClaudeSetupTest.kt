package app.kalil.qa

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.claude.ClaudeFeedScreen
import app.kalil.ui.claude.ClaudeFeedUiState
import app.kalil.ui.claude.FeedActions
import app.kalil.ui.coach.CoachScreen
import app.kalil.ui.coach.CoachUiState
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** F20 (003 FR-E10, P6): nothing half-set-up looks "working" — a setup card with a button instead. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F20ClaudeSetupTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `F20_U3 Claude not connected - a setup card with a button, no 'next review' time, no developer paths`() {
        var setUp = 0
        compose.setContent {
            KalilTheme { ClaudeFeedScreen(ClaudeFeedUiState(nextRun = "15:00"), FeedActions(onSetUp = { setUp++ })) }
        }
        compose.onNodeWithText("Claude isn't connected yet.").assertIsDisplayed()
        compose.onNodeWithText("15:00", substring = true).assertDoesNotExist()
        compose.onNodeWithText("ops/", substring = true).assertDoesNotExist()
        compose.onNodeWithText("How to connect").performTouchInput { click() }
        assertThat(setUp).isEqualTo(1)
    }

    @Test
    fun `F20_U4 coach without a key - says so before he types, offers the fix, send stays off`() {
        var setUp = 0
        compose.setContent {
            KalilTheme { CoachScreen(CoachUiState(), {}, needsSetup = true, onSetUp = { setUp++ }, onSend = {}) }
        }
        compose.onNodeWithText("To talk to the coach", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Send").assertIsNotEnabled()
        compose.onNodeWithText("Set up now").performTouchInput { click() }
        assertThat(setUp).isEqualTo(1)
    }
}
