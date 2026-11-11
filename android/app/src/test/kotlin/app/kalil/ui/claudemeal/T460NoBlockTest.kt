package app.kalil.ui.claudemeal

import android.content.ClipboardManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** T460d (Goldfish #6, regression-first): an answer without a block (Share / Paste) says how to resend the rules. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T460NoBlockTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val bundled = ctx.assets.open("kalil-instructions.txt").bufferedReader().use { it.readText() }

    private fun show() = compose.setContent {
        KalilTheme {
            ClaudeMealScreen(
                ClaudeMealUiState(loading = false, problem = ClaudeMealProblem.NO_BLOCK),
                ClaudeMealActions(),
            )
        }
    }

    @Test
    fun `T460d F29_B2 F29_E2 the NoBlock screen keeps the question line and shows the copy button`() {
        show()
        compose.onNodeWithText("If Claude asked a question", substring = true).assertIsDisplayed()
        compose.onNodeWithText("If Claude didn’t get the instructions", substring = true).assertIsDisplayed()
        compose.onNodeWithText("skill", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Copy instructions").performScrollTo().performTouchInput { click() }
        val clip = ctx.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString()
        assertThat(clip).isEqualTo(bundled)
        compose.onNodeWithText("Instructions copied.").assertExists() // said in words, not a toast (F29 R1)
    }

    @Test
    fun `F29_R1 NoBlock - Copy instructions copies the asset, says Copied in words, Open Claude beside it`() {
        var openedClaude = 0
        compose.setContent {
            KalilTheme {
                ClaudeMealScreen(
                    ClaudeMealUiState(loading = false, problem = ClaudeMealProblem.NO_BLOCK),
                    ClaudeMealActions(onOpenClaude = { openedClaude++ }),
                )
            }
        }
        val clipboard = ctx.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("other", "something else"))
        compose.onNodeWithText("Instructions copied.").assertDoesNotExist()
        compose.onNodeWithText("Copy instructions").performScrollTo().performTouchInput { click() }
        assertThat(clipboard.primaryClip?.getItemAt(0)?.text?.toString()).isEqualTo(bundled)
        compose.onNodeWithText("Instructions copied.").assertExists() // in words; no own toast (API 33+)
        compose.onNodeWithText("Open Claude").performScrollTo().assertIsDisplayed().performTouchInput { click() }
        assertThat(openedClaude).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `T460d Hebrew at 200 percent - the copy line and button read in Hebrew`() {
        show()
        compose.onNodeWithText("אם Claude לא קיבל את ההוראות", substring = true).assertExists()
        compose.onNodeWithText("העתק הוראות").performScrollTo().assertIsDisplayed()
    }
}
