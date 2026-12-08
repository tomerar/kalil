package app.kalil.qa

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartSeries
import app.kalil.core.chart.ChartTopic
import app.kalil.ui.components.KalilChart
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import app.kalil.ui.today.GLASS_TAG
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * 014 T684 (SC-V2, WCAG 1.4.3 / 1.4.11), measured on the drawn pixels, light and dark:
 * - BUG-149: the water glass's words over the wave — „L of 2.5“ was 2.0:1 in dark (white on the light accent) and
 *   3.3:1 in light (ink on the accent); text needs 4.5:1, the 60 sp litres 3:1.
 * - BUG-150: the chart's selected range („Month“) differed from the others by a 1.1:1 tint only; a state needs 3:1.
 * And BUG-152: the quick exercise's button read only „+1“ to TalkBack (WCAG 4.1.2).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T684AccessibilityTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `BUG-149 the water glass words read on the wave - light`() = glass(dark = false)

    @Test fun `BUG-149 the water glass words read on the wave - dark`() = glass(dark = true)

    @Test fun `BUG-150 the selected range stands out from the others - light`() = range(dark = false)

    @Test fun `BUG-150 the selected range stands out from the others - dark`() = range(dark = true)

    @Test fun `BUG-152 the quick exercise's +1 tells TalkBack what it does`() {
        compose.setContent {
            KalilTheme {
                app.kalil.ui.today.TodayScreen(
                    app.kalil.ui.today.TodaySamples.lunchtime,
                    {},
                    movement = app.kalil.screenshot.MovementSamples.week,
                )
            }
        }
        compose.onNode(hasText("+1") and hasClickAction())
            .assert(hasContentDescription("Quick exercise, Done"))
    }

    private fun glass(dark: Boolean) {
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme(darkTheme = dark) {
                    app.kalil.ui.areas.WaterAreaScreen(
                        app.kalil.ui.today.TodaySamples.drinks,
                        app.kalil.ui.today.DrinksActions(),
                    )
                }
            }
        }
        compose.waitForIdle()
        val glass = compose.onNodeWithTag(GLASS_TAG)
        val origin = glass.fetchSemanticsNode().boundsInRoot
        val pixels = glass.captureToImage().toPixelMap()

        fun region(text: String): Rect =
            // The words are drawn twice (the copy on the wave is clipped to it); both copies share these bounds.
            compose.onAllNodesWithText(text, useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot
                .translate(-origin.left, -origin.top)
        val caption = region("L of 2.5")
        val number = region("1.3")
        assertWithMessage("the caption „L of 2.5“ on the glass (dark=$dark)")
            .that(textContrast(pixels, caption)).isAtLeast(TEXT)
        // The litres straddle the wave's edge: each half is measured against what is behind it.
        val wave = pixels[pixels.width / 2, pixels.height - 4]
        val lower = Rect(number.left, number.center.y, number.right, number.bottom)
        assertWithMessage("the litres' lower half, over the wave (dark=$dark)")
            .that(textContrast(pixels, lower, wave)).isAtLeast(LARGE)
    }

    private fun range(dark: Boolean) {
        val today = LocalDate.of(2026, 12, 7)
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme(darkTheme = dark) {
                    // The chart sits in Progress's card; its unselected ranges show the card through them.
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        KalilChart(
                            topic = ChartTopic.WEIGHT,
                            range = ChartRange.MONTH,
                            points = ChartSeries.weight(
                                mapOf(today to 91.0),
                                mapOf(today to 91.0),
                                today,
                                ChartRange.MONTH,
                            ),
                            firstWeek = false,
                            goal = 88.0,
                            onRangeChange = {},
                        )
                    }
                }
            }
        }
        compose.waitForIdle()

        fun fill(label: String): Color {
            val image = compose.onNode(hasText(label) and hasClickAction()).captureToImage().toPixelMap()
            // Inside the segment, clear of its outline (2 dp) and of the centred label.
            return image[image.width - EDGE, image.height / 2]
        }
        val selected = fill("Month")
        val other = fill("3 months")
        assertWithMessage("selected #%s vs not selected #%s (dark=$dark)", hex(selected), hex(other))
            .that(contrast(selected, other)).isAtLeast(LARGE)
    }

    /** The region's background (its most common colour, or [behind]) against its most contrasting frequent colour. */
    private fun textContrast(pixels: PixelMap, r: Rect, behind: Color? = null): Double {
        val counts = HashMap<Color, Int>()
        for (x in r.left.toInt().coerceAtLeast(0) until r.right.toInt().coerceAtMost(pixels.width)) {
            for (y in r.top.toInt().coerceAtLeast(0) until r.bottom.toInt().coerceAtMost(pixels.height)) {
                val c = pixels[x, y]
                counts[c] = (counts[c] ?: 0) + 1
            }
        }
        val total = counts.values.sum()
        val bg = behind ?: counts.maxBy { it.value }.key
        return counts.filter { it.value >= total * SHARE }.keys.maxOf { contrast(it, bg) }
    }

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun hex(c: Color) = "%08X".format(c.value.toLong() ushr 32)

    private companion object {
        const val TEXT = 4.5
        const val LARGE = 3.0
        const val SHARE = 0.003
        const val EDGE = 12
    }
}
