package app.kalil.ui.onboarding

import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.components.BubbleKind
import app.kalil.ui.components.BubbleKindKey
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 013 T650 F71 E3 (FR-B05, FR-B07, A-4): the welcome at the largest font in Hebrew. The WELCOME bubble, the wordmark
 * „קליל“ and the tagline „קליל. ושבע.“ are there, the screen reads right to left, and every button can be scrolled to
 * and is at least 48 dp tall.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F71WelcomeLargeTextTest {
    @get:Rule val compose = createComposeRule()

    @After fun reset() = RuntimeEnvironment.setFontScale(1f)

    @Test
    fun `F71_E3 the welcome at 200 percent in Hebrew - bubble, wordmark, tagline, RTL, every button 48 dp`() {
        RuntimeEnvironment.setQualifiers("+iw")
        RuntimeEnvironment.setFontScale(2f)
        var direction: LayoutDirection? = null
        compose.setContent {
            direction = LocalLayoutDirection.current
            KalilTheme { RestoreScreen(RestoreUiState(), {}, {}, {}) }
        }
        compose.waitForIdle()
        assertThat(direction).isEqualTo(LayoutDirection.Rtl)
        val bubbles = compose.onAllNodes(SemanticsMatcher.keyIsDefined(BubbleKindKey), true).fetchSemanticsNodes()
        assertThat(bubbles.map { it.config[BubbleKindKey] }).containsExactly(BubbleKind.WELCOME)
        assertThat(compose.onAllNodesWithText("קליל").fetchSemanticsNodes()).isNotEmpty()
        compose.onNodeWithText("קליל. ושבע.").performScrollTo()
        compose.onNodeWithText("ברוך הבא לקליל").performScrollTo()
        val min = with(compose.density) { 48.dp.toPx() } - 0.5f
        val buttons = compose.onAllNodes(hasClickAction())
        val count = buttons.fetchSemanticsNodes().size
        assertThat(count).isAtLeast(3) // the language chips, the folder, GitHub and start fresh
        for (i in 0 until count) {
            val node = buttons[i].performScrollTo().fetchSemanticsNode()
            assertWithMessage("button $i ${node.config}").that(node.touchBoundsInRoot.height).isAtLeast(min)
        }
    }
}
