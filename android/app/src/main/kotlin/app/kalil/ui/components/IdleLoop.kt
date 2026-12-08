package app.kalil.ui.components

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.kalil.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay

/**
 * One idle loop (013 FR-B04 SC-B2, 014 plan §6 "infinite transitions"): the bubble's float and the water wave. [phase]
 * runs 0…1 over one cycle only while the loop is seen — on screen ([trackOnScreen]), the app at least STARTED, motion
 * not reduced and not held still by the screenshot harness ([LocalBubbleMotion]). Otherwise it rests at 0 and no frame
 * is even requested. Read [phase] in a draw or graphics layer only, so a frame never recomposes.
 */
@Stable
internal class IdleLoop {
    var phase by mutableFloatStateOf(0f)
        internal set
    internal var onScreen by mutableStateOf(false)
}

@Composable
internal fun rememberIdleLoop(cycleMillis: Long, animate: Boolean = true): IdleLoop {
    val loop = remember { IdleLoop() }
    val reduced = rememberReduceMotion()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val visible = loop.onScreen && lifecycle.isAtLeast(Lifecycle.State.STARTED)
    val active = animate && LocalBubbleMotion.current && !reduced && visible
    val observer = LocalBubbleFrameObserver.current
    LaunchedEffect(active, cycleMillis) {
        if (!active) {
            loop.phase = 0f
            return@LaunchedEffect
        }
        var start = -1L
        val frame: (Long) -> Unit = { now ->
            if (start < 0) start = now
            loop.phase = ((now - start) % cycleMillis) / cycleMillis.toFloat()
            observer?.invoke()
        }
        while (true) {
            // An infinite animation: UI tests' policy cancels it, so `waitForIdle` never waits on the loop. Only the
            // frame-clock tests (which set the observer) run it on the plain frame clock to count frames.
            if (observer == null) withInfiniteAnimationFrameMillis(frame) else withFrameMillis(frame)
            // A 1 ms yield between frames: on a device the next vsync follows anyway; a paused test looper
            // (Robolectric, screenshots) runs only what is due now, so its idle() ends instead of looping on frames.
            delay(1)
        }
    }
    return loop
}

/** Marks the loop on screen while any part of this element is inside the window (fully clipped = off-screen). */
internal fun Modifier.trackOnScreen(loop: IdleLoop): Modifier = onGloballyPositioned {
    val b = it.boundsInWindow()
    loop.onScreen = b.width > 0f && b.height > 0f
}
