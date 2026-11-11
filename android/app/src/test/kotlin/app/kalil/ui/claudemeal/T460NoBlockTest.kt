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
    fun `T460d the NoBlock screen keeps the question line and shows the copy button`() {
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
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `T460d Hebrew at 200 percent - the copy line and button read in Hebrew`() {
        show()
        compose.onNodeWithText("אם Claude לא קיבל את ההוראות", substring = true).assertExists()
        compose.onNodeWithText("העתק הוראות").performScrollTo().assertIsDisplayed()
    }
}
