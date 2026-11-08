package app.kalil.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.hypot

/**
 * Theme change "circular reveal" (002 US-D2 #3): a circle in the new theme's background grows from the tapped
 * swatch (tween.reveal, 400 ms), the theme switches under it, then the circle fades (tween.fade). Reduce motion:
 * the switch happens under a short fade only. One overlay at the app root — the app is composed once.
 */
@Stable
open class ThemeRevealState {
    var center by mutableStateOf(Offset.Zero)
        private set
    var color by mutableStateOf(Color.Transparent)
        private set
    val radius = Animatable(0f)
    val alpha = Animatable(0f)

    open suspend fun play(from: Offset, newBackground: Color, reduced: Boolean, apply: suspend () -> Unit) {
        center = from
        color = newBackground
        try {
            if (reduced) {
                radius.snapTo(Float.MAX_VALUE)
                alpha.animateTo(1f, KalilMotion.Tween.fade())
            } else {
                alpha.snapTo(1f)
                radius.snapTo(0f)
                radius.animateTo(1f, KalilMotion.Tween.reveal())
            }
            apply()
            alpha.animateTo(0f, KalilMotion.Tween.fade())
        } finally {
            // Cancelled (Back during the reveal): never leave the circle over the app (review HIGH).
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                alpha.snapTo(0f)
                radius.snapTo(0f)
            }
        }
    }
}

val LocalThemeReveal = staticCompositionLocalOf { ThemeRevealState() }

@Composable
fun ThemeRevealOverlay(state: ThemeRevealState) {
    if (state.alpha.value == 0f) return
    Canvas(Modifier.fillMaxSize()) {
        val far = listOf(Offset.Zero, Offset(size.width, 0f), Offset(0f, size.height), Offset(size.width, size.height))
            .maxOf { hypot(it.x - state.center.x, it.y - state.center.y) }
        val r = if (state.radius.value > 1f) far else far * state.radius.value
        drawCircle(state.color.copy(alpha = state.alpha.value), radius = r, center = state.center)
    }
}
