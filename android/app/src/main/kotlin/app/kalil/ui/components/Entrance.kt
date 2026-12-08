package app.kalil.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sign

/**
 * 014 T683 (ux §1 "Cards enter", ux §2 "Opening"; design-system `stagger`): which screens already made their entrance
 * in this session — memory only (saved with the app's instance state, never written to storage). The app root provides
 * one ([LocalEntrance]); with none (previews, screenshots, screen tests) nothing enters.
 */
class EntranceLedger(played: Collection<String> = emptyList()) {
    private val played = played.toMutableSet()

    /** True the first time [screen] asks in this session. */
    fun firstOpen(screen: String): Boolean = played.add(screen)

    companion object {
        val Saver = listSaver<EntranceLedger, String>({ it.played.toList() }, { EntranceLedger(it) })
    }
}

val LocalEntrance = staticCompositionLocalOf<EntranceLedger?> { null }

/** One screen's entrance: open during the first frame, so only what is on screen then rises in. */
@Stable
class Entrance internal constructor() {
    internal var open = true
}

/**
 * The entrance of [screen] on its first open in the session; null = nothing enters (an open before, reduce motion, the
 * golden harness's rest pose, the launch blink, or no [LocalEntrance]).
 */
@Composable
fun rememberEntrance(screen: String): Entrance? {
    val ledger = LocalEntrance.current
    val still = rememberReduceMotion() || !LocalBubbleMotion.current
    // A launcher cold start opens with the blink over Today (013 A-14): that is the opening, so Today's cards are
    // simply there under it (the entrance would play unseen), and the open is spent.
    val blinking = app.kalil.ui.LocalColdStartBlinking.current
    val entrance = remember(screen) {
        Entrance().takeIf { ledger != null && !still && ledger.firstOpen(screen) && !blinking }
    }
    LaunchedEffect(entrance) {
        if (entrance != null) {
            withFrameNanos { }
            entrance.open = false
        }
    }
    return entrance
}

/**
 * ux §1: a card rises 14 dp and fades in, [index] × 40 ms after the first (`KalilMotion.staggerDelay`: the delay stops
 * growing after 6), on the spatial default spring. A card composed after the first frame (scrolled in later) is simply
 * there: nothing animates off-screen.
 */
@Composable
fun Modifier.staggerIn(entrance: Entrance?, index: Int): Modifier {
    if (entrance == null) return this
    val shown = remember { Animatable(if (entrance.open) 0f else 1f) }
    LaunchedEffect(shown) {
        if (shown.value < 1f) {
            delay(KalilMotion.staggerDelay(index).toLong())
            shown.animateTo(1f, KalilMotion.Spatial.default())
        }
    }
    val rise = with(LocalDensity.current) { RISE.toPx() }
    return graphicsLayer {
        alpha = shown.value.coerceIn(0f, 1f)
        translationY = (1f - shown.value) * rise
    }
}

/** ux §2 "Changing the day": the day's content comes in 24 dp from the side the swipe came from. */
@Stable
class DayShift internal constructor(internal val x: Animatable<Float, AnimationVector1D>, internal val px: Float)

/**
 * The Food day's slide: when [dayOffset] grows (an earlier day, the swipe toward the end, like ‹) the content comes in
 * from the start side, and from the end side for a later day — 24 dp in 300 ms, fading in as it lands. Under reduce
 * motion: null, the day just changes (nothing spatial moves).
 */
@Composable
fun rememberDayShift(dayOffset: Int): DayShift? {
    if (rememberReduceMotion()) return null
    val px = with(LocalDensity.current) { SHIFT.toPx() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shift = remember(px) { DayShift(Animatable(0f), px) }
    var last by remember { mutableIntStateOf(dayOffset) }
    LaunchedEffect(dayOffset) {
        val dir = sign((dayOffset - last).toFloat())
        last = dayOffset
        if (dir != 0f) {
            val endSign = if (rtl) -1f else 1f
            shift.x.snapTo(-dir * endSign * px)
            shift.x.animateTo(0f, tween(SHIFT_MILLIS, easing = DECELERATE))
        }
    }
    return shift
}

/** Applies [shift] (a graphics layer only: layout and taps are where they always are once it lands). */
fun Modifier.dayShift(shift: DayShift?): Modifier = if (shift == null) {
    this
} else {
    graphicsLayer {
        translationX = shift.x.value
        alpha = 1f - (abs(shift.x.value) / shift.px).coerceIn(0f, 1f)
    }
}

private val RISE = 14.dp
private val SHIFT = 24.dp
const val SHIFT_MILLIS = 300
private val DECELERATE = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
