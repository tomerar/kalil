package app.kalil.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.WeekBar
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * BUG-186 (acceptance #12): Progress' „ימים עם רישום“ bars run oldest → newest left to right in both languages (R-02,
 * as the chart above them), and at 200 % every week label stays on one line („25/10“, never „25/1“ / „0“).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xxhdpi")
class BUG186ConsistencyBarsTest {
    @get:Rule val compose = createComposeRule()

    private val start = LocalDate.of(2026, 10, 11)

    /** Eight weeks, the newest the tallest: 0, 1, … 7 logged days. */
    private val bars = List(8) { i -> WeekBar(start.plusWeeks(i.toLong()), i, 0, 7, i == 7) }

    /** The composition's own density (with the font scale). */
    private lateinit var density: androidx.compose.ui.unit.Density

    private fun show() {
        compose.setContent {
            density = androidx.compose.ui.platform.LocalDensity.current
            KalilTheme { ConsistencyBars(bars, Modifier.width(328.dp).testTag(TAG)) }
        }
        compose.waitForIdle()
    }

    @Test
    fun `BUG-186 en - the newest week is on the right`() = newestRight()

    @Test
    @Config(qualifiers = "iw-w360dp-h800dp-xxhdpi")
    fun `BUG-186 he - the newest week is on the right too (R-02)`() = newestRight()

    private fun newestRight() {
        show()
        val img = compose.onNodeWithTag(TAG).captureToImage().toPixelMap()
        val bg = img[1, img.height / 2]

        // Ink per half: taller bars hold more filled pixels.
        fun ink(xs: IntRange) = xs.sumOf { x ->
            (0 until img.height).count { y ->
                val c = img[x, y]
                kotlin.math.abs(c.red - bg.red) + kotlin.math.abs(c.green - bg.green) +
                    kotlin.math.abs(c.blue - bg.blue) > 0.6f
            }
        }
        assertThat(ink(img.width / 2 until img.width)).isGreaterThan(ink(0 until img.width / 2) * 2)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 2f)
    fun `BUG-186 en 200 percent - each label stays on one line`() = oneLine()

    @Test
    @Config(qualifiers = "iw-w360dp-h800dp-xxhdpi", fontScale = 2f)
    fun `BUG-186 he 200 percent - each label stays on one line`() = oneLine()

    /** The bars are a number line, a fixed 96 dp area and one label line: a wrapped label adds a line. */
    private fun oneLine() {
        show()
        val height = compose.onNodeWithTag(TAG).fetchSemanticsNode().size.height
        // labelMedium / labelSmall lines are 16 sp: at 200 % at most 32 dp each (less with non-linear scaling), and a
        // wrapped label adds a whole line — so two lines and a half is the bound.
        val line = with(density) { 32.dp.toPx() }
        assertThat(height.toFloat()).isAtMost(with(density) { 96.dp.toPx() } + 2.5f * line)
    }

    private companion object {
        const val TAG = "consistency_bars"
    }
}
