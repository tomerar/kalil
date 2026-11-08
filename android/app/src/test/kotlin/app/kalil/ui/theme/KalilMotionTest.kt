package app.kalil.ui.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** T205: motion tokens v2 match design-system v2 §C; numbers never overshoot; reduce motion fades. */
class KalilMotionTest {
    @Test
    fun `value spring is critically damped - rings and numbers never overshoot`() {
        val v = KalilMotion.value<Float>() as SpringSpec<Float>
        assertThat(v.dampingRatio).isAtLeast(1f)
        assertThat(v.stiffness).isEqualTo(380f)
    }

    @Test
    fun `F14_E2 spatial tokens and their reduce-motion replacement - 150 ms fade`() {
        assertThat((KalilMotion.Spatial.fast<Float>() as SpringSpec<Float>).stiffness).isEqualTo(800f)
        assertThat((KalilMotion.Spatial.default<Float>() as SpringSpec<Float>).dampingRatio).isEqualTo(0.8f)
        assertThat((KalilMotion.Spatial.slow<Float>() as SpringSpec<Float>).stiffness).isEqualTo(200f)
        assertThat((KalilMotion.spatial<Float>(reduced = true) as TweenSpec<Float>).durationMillis).isEqualTo(150)
        assertThat(KalilMotion.Tween.reveal<Float>()).isInstanceOf(TweenSpec::class.java)
    }

    @Test
    fun `stagger is 40 ms and caps at 6 items`() {
        assertThat(KalilMotion.staggerDelay(0)).isEqualTo(0)
        assertThat(KalilMotion.staggerDelay(2)).isEqualTo(80)
        assertThat(KalilMotion.staggerDelay(20)).isEqualTo(200)
    }
}
