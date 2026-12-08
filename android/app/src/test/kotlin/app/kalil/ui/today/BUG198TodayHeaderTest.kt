package app.kalil.ui.today

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.screenshot.MovementSamples
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * BUG-198 (acceptance #24; mockups / ux-flows Today header): two rows at 100 % — the greeting, then ‹ date › 📅 ⚙ on
 * one row — the ⚙ never alone on a third row. Every control keeps its 48 dp touch target (and one tap) at 200 %.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // real text widths, as in the goldens
class BUG198TodayHeaderTest {
    @get:Rule val compose = createComposeRule()

    private fun node(cd: String) =
        compose.onNode(hasContentDescription(cd) and hasClickAction()).fetchSemanticsNode().touchBoundsInRoot

    private fun show() = compose.setContent {
        KalilTheme { TodayScreen(TodaySamples.lunchtime, {}, movement = MovementSamples.week) }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `BUG-198 en 100 percent - the gear sits on the date row`() {
        show()
        assertThat(node("Settings").center.y).isWithin(1f).of(node("Previous day").center.y)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `BUG-198 he 100 percent - the gear sits on the date row`() {
        show()
        assertThat(node("הגדרות").center.y).isWithin(1f).of(node("יום קודם").center.y)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi", fontScale = 2f)
    fun `BUG-198 200 percent - every header control stays 48 dp`() {
        show()
        val min = with(compose.density) { 48.dp.toPx() } - 1f
        listOf("Previous day", "Next day", "Settings").forEach {
            val r = node(it)
            assertThat(r.width).isAtLeast(min)
            assertThat(r.height).isAtLeast(min)
        }
    }
}
