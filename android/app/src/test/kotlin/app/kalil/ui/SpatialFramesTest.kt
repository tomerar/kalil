package app.kalil.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.components.BubbleKind
import app.kalil.ui.components.BubbleSize
import app.kalil.ui.components.KalilBubble
import app.kalil.ui.components.KalilRing
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.rememberReduceMotion
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 014 T662 (SC-V3, plan §1.3): the [SpatialFrames] helper itself. It catches a spatial move, lets a fade through,
 * and counts the bubble's float; with reduce-motion on, a move written the Kalil way (snap) and the bubble draw
 * nothing.
 */
@RunWith(AndroidJUnit4::class)
class SpatialFramesTest {
    @get:Rule val compose = createComposeRule()

    private val frames = SpatialFrames(compose)
    private var go by mutableStateOf(false)

    @Composable
    private fun Mover() {
        val reduced = rememberReduceMotion()
        val x by animateDpAsState(
            if (go) 120.dp else 0.dp,
            if (reduced) androidx.compose.animation.core.snap() else KalilMotion.Spatial.default(),
            label = "x",
        )
        val alpha by animateFloatAsState(if (go) 0.3f else 1f, KalilMotion.fade(reduced), label = "a")
        Box(Modifier.offset(x = x).size(24.dp).testTag("mover").background(Color.Black))
        Box(Modifier.offset(y = 40.dp).size(24.dp).testTag("fader").graphicsLayer { this.alpha = alpha })
    }

    @Test
    fun `SC-V3 the helper catches a spatial move when motion is on`() {
        frames.show(reduce = false) { Mover() }
        val r = frames.record { go = true }
        assertThat(r.moved).contains("mover")
        assertThat(r.moved).doesNotContain("fader")
    }

    @Test
    fun `SC-V3 reduce-motion - the move snaps and the fade is not a move`() {
        frames.show { Mover() }
        frames.assertNoSpatialFrames { go = true }
    }

    @Test
    fun `SC-V3 the bubble seam - frames while motion is on, none under reduce-motion`() {
        frames.show(reduce = false) { KalilBubble(BubbleKind.WATER, BubbleSize.SMALL) }
        assertThat(frames.record {}.bubbleFrames).isGreaterThan(10)
    }

    @Test
    fun `SC-V3 reduce-motion - a ring and the bubble draw no spatial frame`() {
        var progress by mutableStateOf(0.2f)
        frames.show {
            KalilBubble(BubbleKind.WATER, BubbleSize.SMALL)
            KalilRing(progress, "820", "kcal", "", "ring", Modifier.testTag("ring"), size = 120.dp)
        }
        frames.assertNoSpatialFrames { progress = 0.9f }
    }
}
