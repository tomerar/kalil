package app.kalil.ui.today

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Phase 5 review (P5-01…P5-03): at 200 % text, words keep whole lines instead of breaking mid-word. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
class P5LargeTextLayoutTest {
    @get:Rule val compose = createComposeRule()

    private fun SemanticsNodeInteraction.lines(): Int {
        val out = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(out)
        return out.single().lineCount
    }

    @Test
    fun `BUG-079 P5-01 home's greeting keeps one line at 200 percent`() {
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime, {}) } }
        // Beside ‹ › rings ⚙ avatar it took three lines: „Good / afternoo / n“.
        assertThat(compose.onNodeWithText("Good afternoon").lines()).isEqualTo(1)
    }
}
