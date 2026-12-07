package app.kalil.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * T643 / F72 SC-B2 (013 FR-B04): a frame-clock test of the bubble's float. The test clock does not advance on its own;
 * [LocalBubbleFrameObserver] counts each animation frame over virtual time: frames while the bubble is seen, none under
 * reduce-motion, off-screen, in the background, or when the caller asks it to stay still.
 */
@RunWith(AndroidJUnit4::class)
class F72BubbleFramesTest {
    @get:Rule val compose = createComposeRule()

    private val owner = TestOwner()
    private var frames = 0

    @Test
    fun `F72 SC-B2 the bubble draws frames while it is seen`() {
        show { KalilBubble(BubbleKind.WATER, BubbleSize.SMALL) }
        assertThat(advance(1_000)).isGreaterThan(10)
    }

    @Test
    fun `F72 SC-B2 GLOW pulses on the same frames`() {
        show { KalilBubble(BubbleKind.GLOW, BubbleSize.LARGE) }
        assertThat(advance(1_000)).isGreaterThan(10)
    }

    @Test
    fun `F72_E2 SC-B2 reduce-motion means no frames`() {
        show(reduce = true) { KalilBubble(BubbleKind.WATER, BubbleSize.SMALL) }
        assertThat(advance(1_000)).isEqualTo(0)
    }

    @Test
    fun `F72_E2 SC-B2 off-screen means no frames`() {
        show {
            Column(Modifier.height(100.dp).verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(1_000.dp))
                KalilBubble(BubbleKind.WATER, BubbleSize.MEDIUM)
            }
        }
        assertThat(advance(1_000)).isEqualTo(0)
    }

    @Test
    fun `F72_E2 SC-B2 the app in the background means no frames`() {
        owner.registry.currentState = Lifecycle.State.CREATED
        show { KalilBubble(BubbleKind.WATER, BubbleSize.SMALL) }
        assertThat(advance(1_000)).isEqualTo(0)
    }

    @Test
    fun `F72 SC-B2 the float stops in the background and resumes when the app is back`() {
        show { KalilBubble(BubbleKind.WATER, BubbleSize.SMALL) }
        assertThat(advance(500)).isGreaterThan(5)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        advance(100)
        assertThat(advance(2_000)).isEqualTo(0)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        advance(100)
        assertThat(advance(500)).isGreaterThan(5)
    }

    @Test
    fun `F72 SC-B2 a bubble that must not move (animate false) draws no frames`() {
        show { KalilBubble(BubbleKind.NUDGE, BubbleSize.MEDIUM, animate = false) }
        assertThat(advance(1_000)).isEqualTo(0)
    }

    @Test
    fun `F72 the screenshot harness holds the rest pose - no frames`() {
        show(motion = false) { KalilBubble(BubbleKind.WATER, BubbleSize.SMALL) }
        assertThat(advance(1_000)).isEqualTo(0)
    }

    private fun show(reduce: Boolean = false, motion: Boolean = true, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(
                LocalLifecycleOwner provides owner,
                LocalReduceMotion provides reduce,
                LocalBubbleMotion provides motion,
                LocalBubbleFrameObserver provides { frames++ },
            ) { KalilTheme { content() } }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    /** Frames drawn while the test clock moves [ms] forward. */
    private fun advance(ms: Long): Int {
        val before = frames
        compose.mainClock.advanceTimeBy(ms)
        return frames - before
    }

    private class TestOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
    }
}
