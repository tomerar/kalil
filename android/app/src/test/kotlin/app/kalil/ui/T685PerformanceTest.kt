package app.kalil.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.components.BubbleKind
import app.kalil.ui.components.BubbleSize
import app.kalil.ui.components.KalilBubble
import app.kalil.ui.components.LocalBubbleFrameObserver
import app.kalil.ui.components.WaterWave
import app.kalil.ui.food.MealTimeline
import app.kalil.ui.food.TimelineKind
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 014 T685 (SC-V4, plan §6): the infinite transitions — Food's "now" pulse, the water wave and the bubble's float —
 * draw no frame while they are off-screen or under reduce motion, and run once they are scrolled into view. (Frame
 * times, Today's first render and log → UI are measured on the device: ops/manual-tests.md › "Performance 1.9.4".)
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T685PerformanceTest {
    @get:Rule val compose = createComposeRule()

    private var frames = 0
    private val scroll = ScrollState(0)
    private val owner = TestOwner()

    private fun show(reduce: Boolean = false, loop: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(
                LocalLifecycleOwner provides owner,
                LocalReduceMotion provides reduce,
                LocalBubbleFrameObserver provides { frames++ },
            ) {
                KalilTheme {
                    // The loop sits below two screens of content: off-screen until scrolled to.
                    Column(Modifier.verticalScroll(scroll)) {
                        Spacer(Modifier.height(2_000.dp))
                        Box(Modifier.testTag(LOOP)) { loop() }
                        Spacer(Modifier.height(400.dp))
                    }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun advance(ms: Long = 1_000): Int {
        val before = frames
        compose.mainClock.advanceTimeBy(ms)
        return frames - before
    }

    /** Scrolls to the end (the loop is on screen), one frame for the new position. */
    private fun scrollToLoop() {
        compose.runOnUiThread { scroll.dispatchRawDelta(LONG_PX) }
        repeat(3) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
    }

    private fun pausesOffScreen(name: String, loop: @Composable () -> Unit) {
        show(loop = loop)
        assertWithMessage("$name off-screen draws no frame").that(advance()).isEqualTo(0)
        scrollToLoop()
        assertWithMessage("$name on screen runs").that(advance()).isGreaterThan(0)
    }

    @Composable
    private fun NowMeal() = MealTimeline("12:30", TimelineKind.NOW) { Text("Lunch") }

    @Test
    fun `F84_E2 SC-V4 Food's now pulse pauses off-screen`() = pausesOffScreen("the now pulse") { NowMeal() }

    @Test
    fun `F84_E2 SC-V4 the water wave pauses off-screen`() =
        pausesOffScreen("the water wave") { Box(Modifier.size(120.dp)) { WaterWave(0.5f, Color.Blue) } }

    @Test
    fun `F84_E2 SC-V4 the bubble's float pauses off-screen`() =
        pausesOffScreen("the bubble") { KalilBubble(BubbleKind.FOOD, BubbleSize.MEDIUM) }

    @Test
    fun `SC-V3 under reduce motion the now pulse draws no frame on screen either`() {
        show(reduce = true) { NowMeal() }
        scrollToLoop()
        assertWithMessage("frames under reduce motion").that(advance()).isEqualTo(0)
    }

    /** A resumed owner (as T667's wave tests): the loops run only while the app is at least STARTED. */
    private class TestOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
    }

    /**
     * T687 F84 E1: the macrobenchmarks (device only, ops/manual-tests.md › "Performance 1.9.4") measure the frames of
     * Today's (`scrollToday`) and Food's scroll with FrameTimingMetric; the device run checks < 5 % janky frames and
     * no frozen frame against the 1.9.3 baseline. Here: both benchmarks exist and measure frames.
     */
    @Test
    fun `F84_E1 the Today and Food scroll macrobenchmarks exist and measure frame timing`() {
        val src = java.io.File("../benchmark/src/main/kotlin/app/kalil/benchmark/KalilBenchmarks.kt").readText()
        listOf("fun scrollToday()", "fun scrollFood()").forEach { name ->
            val body = src.substringAfter(name).substringBefore("@Test")
            com.google.common.truth.Truth.assertWithMessage(name).that(body).contains("FrameTimingMetric()")
            com.google.common.truth.Truth.assertWithMessage(name).that(body).contains("fling(")
        }
    }

    private companion object {
        const val LOOP = "loop"
        const val LONG_PX = 100_000f
    }
}
