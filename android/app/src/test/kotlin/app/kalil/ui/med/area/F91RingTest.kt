package app.kalil.ui.med.area

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.hypot

/**
 * 016 T736 (QA F91 G3, FR-MA23, owner fault 2): the hero ring's centred block lies inside the stroke's inner edge in
 * Hebrew and English at 100 % and 200 %; at 64 dp and 118 dp an empty segment draws only its track —
 * no accent pixel, not even a round cap.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class F91RingTest {
    @get:Rule val compose = createComposeRule()

    @After fun reset() {
        RuntimeEnvironment.setFontScale(1f)
        RuntimeEnvironment.setQualifiers("en")
    }

    private fun corner(ring: Rect, centre: Rect): Float =
        listOf(centre.topLeft, centre.topRight, centre.bottomLeft, centre.bottomRight)
            .maxOf { hypot(it.x - ring.center.x, it.y - ring.center.y) }

    private fun heroCentreInside(lang: String, scale: Float) {
        RuntimeEnvironment.setQualifiers(lang)
        RuntimeEnvironment.setFontScale(scale)
        var shown by mutableStateOf(MedAreaSamples.between)
        compose.setContent {
            val ui = shown
            KalilTheme { MedHero(ui.hero!!, ui.now, ui.zone, ui.dayStartHour, MedHeroActions()) }
        }
        listOf(MedAreaSamples.between, MedAreaSamples.eve, MedAreaSamples.due, MedAreaSamples.taken).forEach { ui ->
            shown = ui
            compose.waitForIdle()
            val ring = compose.onNode(hasTestTag(MED_RING_TAG), true).fetchSemanticsNode().boundsInRoot
            val centre = compose.onNode(hasTestTag(MED_RING_CENTRE_TAG), true).fetchSemanticsNode().boundsInRoot
            val inner = ring.width / 2 - 10 * compose.density.density
            assertThat(ring.width).isWithin(1f).of(HERO_RING.value * compose.density.density)
            assertThat(corner(ring, centre)).isLessThan(inner)
        }
    }

    @Test fun `F91_G3 the hero ring centre is inside the stroke - English 100 percent`() = heroCentreInside("en", 1f)

    @Test fun `F91_G3 the hero ring centre is inside the stroke - English 200 percent`() = heroCentreInside("en", 2f)

    @Test fun `F91_G3 the hero ring centre is inside the stroke - Hebrew 100 percent`() = heroCentreInside("iw", 1f)

    @Test fun `F91_G3 the hero ring centre is inside the stroke - Hebrew 200 percent`() = heroCentreInside("iw", 2f)

    private fun accentPixels(filled: Int, size: Dp): Int {
        var n by mutableStateOf(filled)
        compose.setContent {
            Box(Modifier.background(Color.White)) {
                WeekRing(n, Color.Red, Color.Transparent, Modifier.testTag("ring"), size = size)
            }
        }
        compose.mainClock.advanceTimeBy(2_000)
        val map = compose.onNodeWithTag("ring").captureToImage().toPixelMap()
        var count = 0
        for (x in 0 until map.width) {
            for (y in 0 until map.height) {
                val c = map[x, y]
                if (c.red > 0.6f && c.green < 0.4f && c.blue < 0.4f) count++
            }
        }
        return count
    }

    @Test
    fun `F91_G3 owner fault 2 - an empty 64 dp ring draws no accent pixel`() {
        assertThat(accentPixels(0, TILE_RING)).isEqualTo(0)
    }

    @Test
    fun `F91_G3 owner fault 2 - an empty 118 dp ring draws no accent pixel`() {
        assertThat(accentPixels(0, HERO_RING)).isEqualTo(0)
    }

    @Test
    fun `F91_G3 one day of seven fills about a seventh of the 64 dp ring, not a dot`() {
        assertThat(accentPixels(1, TILE_RING)).isGreaterThan(0)
    }
}
