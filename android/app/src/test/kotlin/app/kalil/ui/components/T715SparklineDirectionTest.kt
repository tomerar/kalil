package app.kalil.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 015 T715 (FR-D41, R-02): the week sparkline draws today on the right in English and in Hebrew. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xxhdpi")
class T715SparklineDirectionTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var density: androidx.compose.ui.unit.Density

    @Test
    fun `T715 F85 E4 en - today on the right`() = todayRight()

    @Test
    @Config(qualifiers = "iw-w360dp-h800dp-xxhdpi")
    fun `T715 F85 E4 he - today on the right too`() = todayRight()

    private fun todayRight() {
        compose.setContent {
            density = androidx.compose.ui.platform.LocalDensity.current
            KalilTheme {
                // Six empty days, then today high: only today's end of the line reaches the top of the plot.
                WeekSparkline(
                    values = listOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 7.0),
                    spoken = List(7) { null },
                    color = Color.Red,
                    cdRes = R.string.drinks_week_cd,
                    modifier = Modifier.width(328.dp).testTag(TAG),
                    height = PLOT.dp,
                )
            }
        }
        compose.waitForIdle()
        val img = compose.onNodeWithTag(TAG).captureToImage().toPixelMap()
        val plotTop = img.height - with(density) { PLOT.dp.roundToPx() }
        val band = plotTop until plotTop + with(density) { BAND.dp.roundToPx() }

        fun red(xs: IntRange) = xs.sumOf { x -> band.count { y -> img[x, y].let { it.red > 0.8f && it.green < 0.3f } } }
        val right = red(img.width / 2 until img.width)
        assertThat(right).isGreaterThan(0)
        assertThat(red(0 until img.width / 2)).isEqualTo(0)
    }

    private companion object {
        const val TAG = "spark"
        const val PLOT = 64
        const val BAND = 20
    }
}
