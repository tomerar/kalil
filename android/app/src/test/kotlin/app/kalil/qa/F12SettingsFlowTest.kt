package app.kalil.qa

import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.screenshot.MovementSamples
import app.kalil.ui.claude.ClaudeFeedScreen
import app.kalil.ui.claude.FeedActions
import app.kalil.ui.claude.FeedSamples
import app.kalil.ui.progress.ProgressSamples
import app.kalil.ui.progress.ProgressScreen
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * QA F12 (settings, language, appearance, qa-flows.md) — E1: at 200 % font every number on the main
 * screens (Today, Progress, Claude; Journal has no numbers yet) is laid out without clipping, and a
 * bare number never breaks over two lines. A very tall window composes every lazy item at once;
 * the width is the OnePlus 10T's. Screenshots of the same screens: screenshot/ShellScreenshotTest.
 * F12 B1 (secrets) lives in F12SecretsTest and SyncServiceTest.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // real text measurement, as in the screenshot tests
@Config(qualifiers = "w411dp-h4000dp-xxhdpi")
class F12SettingsFlowTest {
    @get:Rule val compose = createComposeRule()

    private fun at200(content: @Composable () -> Unit) = compose.setContent {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
            KalilTheme { content() }
        }
    }

    private val hasDigits = SemanticsMatcher("text with a digit") { node ->
        node.config.getOrNull(SemanticsProperties.Text)?.any { s -> s.text.any(Char::isDigit) } == true
    }

    /** Every text node holding a number: no visual overflow; a bare number stays on one line. */
    private fun assertNumbersFit(atLeast: Int) {
        val nodes = compose.onAllNodes(hasDigits, useUnmergedTree = true).fetchSemanticsNodes()
        assertThat(nodes.size).isAtLeast(atLeast)
        nodes.forEach { node ->
            val text = node.config[SemanticsProperties.Text].joinToString { it.text }
            val layouts = mutableListOf<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
            val layout = layouts.singleOrNull() ?: return@forEach
            // Not hasVisualOverflow: its width check compares with the paragraph's layout width (the
            // constraint), not the glyphs, so it flags short numbers that fit. A wrapping text can only
            // be cut off at the bottom or by an ellipsis; a single line must fit its natural width.
            val clipped = layout.didOverflowHeight ||
                (0 until layout.lineCount).any { layout.isLineEllipsized(it) } ||
                (
                    layout.lineCount == 1 &&
                        layout.multiParagraph.intrinsics.maxIntrinsicWidth > layout.size.width + TOLERANCE_PX
                )
            assertWithMessage("\"$text\" is clipped at 200 %").that(clipped).isFalse()
            if (BARE_NUMBER.matches(visible(text).trim())) {
                assertWithMessage("\"$text\" breaks over lines at 200 %").that(layout.lineCount).isEqualTo(1)
            }
        }
    }

    /** Without the bidi controls ltr() puts around numbers in Hebrew. */
    private fun visible(text: String) = text.filter { Character.getType(it) != Character.FORMAT.toInt() }

    private fun today() {
        at200 { TodayScreen(TodaySamples.lunchtime, {}, movement = MovementSamples.week) }
        // The hero number: kcal left (1950 − 1130).
        compose.onNodeWithText("820", substring = true, useUnmergedTree = true).assertIsDisplayed()
        assertNumbersFit(atLeast = 5)
    }

    private fun progress() {
        at200 { ProgressScreen(ProgressSamples.sample, {}, {}, movement = MovementSamples.week) }
        assertNumbersFit(atLeast = 4)
    }

    private fun claude() {
        at200 { ClaudeFeedScreen(FeedSamples.full, FeedActions()) }
        assertNumbersFit(atLeast = 3)
    }

    @Test
    fun `the clip check catches a number cut off by its box`() {
        at200 {
            Text("1,950", softWrap = false, modifier = Modifier.width(30.dp))
        }
        val failure = runCatching { assertNumbersFit(atLeast = 1) }.exceptionOrNull()
        assertThat(failure).hasMessageThat().contains("is clipped")
    }

    @Test fun `F12_E1 Today at 200 percent font - no clipped numbers`() = today()

    @Test fun `F12_E1 Progress at 200 percent font - no clipped numbers`() = progress()

    @Test fun `F12_E1 Claude feed at 200 percent font - no clipped numbers`() = claude()

    @Test
    @Config(qualifiers = "+iw")
    fun `F12_E1 Hebrew Today at 200 percent font - no clipped numbers`() = today()

    @Test
    @Config(qualifiers = "+iw")
    fun `F12_E1 Hebrew Progress at 200 percent font - no clipped numbers`() = progress()

    @Test
    @Config(qualifiers = "+iw")
    fun `F12_E1 Hebrew Claude feed at 200 percent font - no clipped numbers`() = claude()

    private companion object {
        const val TOLERANCE_PX = 1f
        val BARE_NUMBER = Regex("""[+\-−]?[\d.,]+""")
    }
}
