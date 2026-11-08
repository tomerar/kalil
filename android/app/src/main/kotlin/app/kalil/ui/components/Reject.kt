package app.kalil.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import app.kalil.ui.haptics.KalilHaptic
import app.kalil.ui.haptics.rememberKalilHaptics
import app.kalil.ui.theme.rememberReduceMotion

/** 002 US-D1 #4: invalid input → one REJECT haptic (the inline message is the caller's). */
@Composable
fun RejectOnInvalid(invalid: Boolean) = RejectOnInvalid(if (invalid) 1 else 0)

/** One REJECT per refused attempt: [attempts] counts them (0 = none yet). */
@Composable
fun RejectOnInvalid(attempts: Int) {
    val haptics = rememberKalilHaptics()
    LaunchedEffect(attempts) { if (attempts > 0) haptics.perform(KalilHaptic.REJECT) }
}

/** One short horizontal shake when [trigger] becomes non-empty/true; none with reduce motion. */
@Suppress("MagicNumber") // keyframe fractions of the shake
fun Modifier.shakeOn(trigger: Any?): Modifier = composed {
    val reduced = rememberReduceMotion()
    val offset = remember { Animatable(0f) }
    val px = with(LocalDensity.current) { SHAKE_DP * density }
    val active = when (trigger) {
        is Boolean -> trigger
        is Collection<*> -> trigger.isNotEmpty()
        is Int -> trigger > 0
        else -> trigger != null
    }
    LaunchedEffect(trigger) {
        if (active && !reduced) {
            offset.animateTo(
                0f,
                keyframes {
                    durationMillis = SHAKE_MS
                    px at SHAKE_MS / 6
                    -px at SHAKE_MS / 2
                    px / 2 at SHAKE_MS * 5 / 6
                },
            )
        }
    }
    graphicsLayer { translationX = offset.value }
}

private const val SHAKE_MS = 300
private const val SHAKE_DP = 8f
