package app.kalil.qa

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.ai.ApiKeyFormat
import app.kalil.ui.settings.AiSettingsUiState
import app.kalil.ui.settings.AiTest
import app.kalil.ui.settings.PhotoKeyWizard
import app.kalil.ui.settings.PhotoSetupDialog
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** F20 (003 US-E1/E4, FR-E08): photo logging works on day 1 — or says how to make it work, never a spinner. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F20PhotoSetupTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val key = "AIzaSyD" + "a".repeat(32)

    private fun tap(text: String) = compose.onNodeWithText(text, substring = true).performTouchInput { click() }

    @Test
    fun `F20_B1 camera without a key - set it up (2 min) or log without a photo, one real tap each`() {
        var setup = 0
        var without = 0
        compose.setContent { KalilTheme { PhotoSetupDialog({ setup++ }, { without++ }, {}) } }
        compose.onNodeWithText("Photo food recognition isn't on yet").assertIsDisplayed()
        tap("Log without a photo")
        assertThat(without).isEqualTo(1)
        tap("Turn it on – 2 min")
        assertThat(setup).isEqualTo(1)
    }

    @Test
    fun `F20_G2 key wizard - Google's page, then 'paste' takes the copied key straight from the clipboard`() {
        val clip = ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSystemService(ClipboardManager::class.java)
        clip.setPrimaryClip(ClipData.newPlainText("key", key))
        var pasted: String? = null
        compose.setContent { KalilTheme { PhotoKeyWizard(AiSettingsUiState(), null, { pasted = it }, {}) } }
        compose.onNodeWithText("Open Google's page").assertIsDisplayed()
        tap("Paste the key")
        assertThat(pasted).isEqualTo(key)
    }

    @Test
    fun `F20_B2 not a Google key - says so in plain words, field marked`() {
        compose.setContent { KalilTheme { PhotoKeyWizard(AiSettingsUiState(), ApiKeyFormat.Result.NotGoogle, {}, {}) } }
        compose.onNodeWithText("That doesn't look like a Google key", substring = true).assertIsDisplayed()
    }

    @Test
    fun `F20_G3 after the automatic test - a plain 'works, snap a meal' and no more steps`() {
        compose.setContent {
            KalilTheme { PhotoKeyWizard(AiSettingsUiState(keySet = true, test = AiTest.OK), null, {}, {}) }
        }
        compose.onNodeWithText("Photo food recognition is on", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Paste the key").assertDoesNotExist()
    }

    @Test
    fun `F20_U2 first-time, Hebrew - the wizard says what to do on Google's page, step by step`() {
        RuntimeEnvironment.setQualifiers("+iw")
        compose.setContent { KalilTheme { PhotoKeyWizard(AiSettingsUiState(), null, {}, {}) } }
        compose.onNodeWithText("1. פתח את הדף של גוגל").assertIsDisplayed()
        compose.onNodeWithText("Create API key", substring = true).assertIsDisplayed()
        compose.onNodeWithText("הדבק את המפתח").assertIsDisplayed()
    }

    @Test
    fun `F20_R2 key saved but recognition switched off - says it's off and turns it on in one tap (never 'on')`() {
        var enabled = 0
        compose.setContent {
            KalilTheme {
                PhotoKeyWizard(AiSettingsUiState(enabled = false, keySet = true), null, {
                }, {}, onEnable = { enabled++ })
            }
        }
        compose.onNodeWithText("Photo food recognition is off right now.").assertIsDisplayed()
        compose.onNodeWithText("is on", substring = true).assertDoesNotExist()
        tap("Turn on photo food recognition")
        assertThat(enabled).isEqualTo(1)
    }
}
