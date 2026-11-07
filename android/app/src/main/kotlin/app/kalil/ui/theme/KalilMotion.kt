package app.kalil.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Motion per design-system §7: spring fills (~600 ms feel); reduced motion → short fades/snaps. */
object KalilMotion {
    /** Ring/progress fill after a log. */
    fun <T> ringFill(reduced: Boolean): AnimationSpec<T> =
        if (reduced) snap() else spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)

    fun <T> fade(reduced: Boolean): AnimationSpec<T> = tween(durationMillis = if (reduced) 120 else 250)

    const val HIGHLIGHT_MILLIS = 2000L
}

/** True when the system "Remove animations" setting is on (animator duration scale = 0). */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
