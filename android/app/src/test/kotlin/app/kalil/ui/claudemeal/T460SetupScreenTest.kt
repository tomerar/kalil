package app.kalil.ui.claudemeal

import android.content.ClipboardManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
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

/** T460c/T460e (D-60): the one-time Claude Project setup — copy, steps, "I set up the Project", the way back. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T460SetupScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val bundled = ctx.assets.open("kalil-instructions.txt").bufferedReader().use { it.readText() }
    private val changes = mutableListOf<Boolean>()

    private fun show(initial: Boolean = false) {
        compose.setContent {
            var setUp by androidx.compose.runtime.remember { mutableStateOf(initial) }
            KalilTheme {
                ClaudeProjectSetup(setUp = setUp, onSetUp = {
                    changes += it
                    setUp = it
                }, onClose = {})
            }
        }
    }

    @Test
    fun `T460c the three steps, easier on a computer, Copy instructions, I set up the Project, the skills line`() {
        show()
        listOf(
            "Create a Claude Project named Kalil",
            "Paste the instructions into Project instructions",
            "Start meals from that Project",
            "Easier on a computer",
        ).forEach { compose.onNodeWithText(it, substring = true).assertExists() }
        compose.onNodeWithText("Copy instructions").performScrollTo().performTouchInput { click() }
        val clip = ctx.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString()
        assertThat(clip).isEqualTo(bundled)
        compose.onNodeWithText("Instructions copied.").assertExists()
        compose.onNodeWithText(
            "Already use Claude skills on a computer? The kalil-meal skill does the same.",
        ).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("I set up the Project").performScrollTo().performTouchInput { click() }
        assertThat(changes).containsExactly(true)
    }

    @Test
    fun `T460c F29_R2 set up - says so and offers the way back`() {
        show(initial = true)
        compose.onNodeWithText("Set up: Snap in Claude only opens Claude", substring = true).assertExists()
        compose.onNodeWithText("I set up the Project").assertDoesNotExist()
        compose.onNodeWithText("Copy the instructions on every Snap again").performScrollTo()
            .performTouchInput { click() }
        assertThat(changes).containsExactly(false)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `T460c F29_U2 Hebrew RTL at 200 percent - every line and button reachable, a heading for TalkBack`() {
        show()
        compose.onNode(hasText("הגדרה חד-פעמית (מומלץ)") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            .assertExists()
        listOf(
            "צור ב-Claude פרויקט בשם",
            "הדבק את ההוראות ב׳הוראות הפרויקט׳",
            "התחל ארוחות מתוך הפרויקט",
            "קל יותר במחשב",
            "כבר משתמש ב-skills של Claude במחשב? ה-skill kalil-meal עושה את אותו הדבר.",
        ).forEach { compose.onNodeWithText(it, substring = true).performScrollTo().assertIsDisplayed() }
        compose.onNode(hasText("העתק הוראות") and hasClickAction()).performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("הגדרתי את הפרויקט") and hasClickAction()).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("העתק הוראות").performTouchInput { click() }
        compose.onNode(
            hasText("ההוראות הועתקו.") and SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion),
        ).assertExists() // TalkBack announces it (no toast)
    }
}
