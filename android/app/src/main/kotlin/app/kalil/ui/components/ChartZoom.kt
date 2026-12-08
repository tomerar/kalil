package app.kalil.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import app.kalil.ui.haptics.KalilHaptic
import app.kalil.ui.haptics.KalilHaptics
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Where the plot's slots are on the canvas, written by a decoration while Vico draws (so the gestures use Vico's own
 * geometry): the centre of slot 0 at [x0], one slot every [spacing] px. Not state — read only inside gestures.
 */
internal class PlotGeometry {
    var x0 = 0f
    var spacing = 1f

    /** The slot (0 … [count] − 1) under [x]. */
    fun slotAt(x: Float, count: Int): Int = ((x - x0) / spacing).roundToInt().coerceIn(0, count - 1)

    /** Where [x] falls along [count] slots: 0 = the first slot's left edge, 1 = the last slot's right edge. */
    fun fraction(x: Float, count: Int): Float = (((x - x0) / spacing + HALF) / count).coerceIn(0f, 1f)
}

/** What the window and the selection are now, and how to change them; read fresh by every gesture. */
internal class ZoomTarget(
    val n: Int,
    val minCount: Int,
    val window: State<ChartWindow?>,
    val onWindowChange: State<(ChartWindow?) -> Unit>,
    val selected: State<Int?>,
    val select: State<(Int?) -> Unit>,
    val geometry: PlotGeometry,
    val haptics: KalilHaptics,
) {
    /** The window as this gesture left it: several moves can arrive before the next frame recomposes [window]. */
    var current: ChartWindow? = null
}

private enum class Mode { UNDECIDED, PINCH, PAN, SCRUB, PAGE }

/**
 * 015 FR-D10 (A-22, A-7, A-56): the full view's own gestures, ahead of Vico (Initial pass); Vico's scroll and zoom stay
 * off. Two fingers pinch the window around the day under them (fit … 7 days / 4 buckets, one SEGMENT_TICK at either
 * limit). At fit one finger is left to Vico (1.9.4's tap and scrub). Zoomed: a sideways drag pans by whole slots with a
 * SEGMENT_FREQUENT_TICK each (finger to the right = older), a long-press then drag scrubs, a tap selects (a tap on the
 * selected day clears it), and a drag that goes up or down first is the page's scroll. No double-tap (A-56). One state
 * machine (pinch, pan, scrub, tap, page) reads best as one loop, so its length is suppressed.
 */
@Suppress("LongMethod", "CyclomaticComplexMethod", "LoopWithTooManyJumpStatements")
internal fun Modifier.chartZoom(target: ZoomTarget): Modifier = pointerInput(target) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        target.current = target.window.value
        val zoomed = target.current != null
        val slop = viewConfiguration.touchSlop
        val longPressAt = down.uptimeMillis + viewConfiguration.longPressTimeoutMillis
        var mode = Mode.UNDECIDED
        var pinchBase = ChartWindow.fit(target.n)
        var pinchFraction = 0f
        var pinchScale = 1f
        var panRest = 0f
        var position = down.position
        while (true) {
            val wait = (longPressAt - currentEvent.changes.first().uptimeMillis).coerceAtLeast(0)
            val event = if (zoomed && mode == Mode.UNDECIDED) {
                withTimeoutOrNull(wait) { awaitPointerEvent(PointerEventPass.Initial) }
            } else {
                awaitPointerEvent(PointerEventPass.Initial)
            }
            if (event == null) { // the long-press: scrub from here
                mode = Mode.SCRUB
                target.scrubTo(position)
                continue
            }
            val pressed = event.changes.filter { it.pressed }
            if (pressed.isEmpty()) {
                if (zoomed && mode == Mode.UNDECIDED) target.tap(position)
                break
            }
            if (pressed.size >= 2 && mode != Mode.PAGE) {
                if (mode != Mode.PINCH) {
                    mode = Mode.PINCH
                    pinchBase = target.windowNow()
                    val centroid = event.calculateCentroid(useCurrent = false).x
                    pinchFraction = target.geometry.fraction(centroid, pinchBase.count)
                    pinchScale = 1f
                }
                pinchScale *= event.calculateZoom()
                target.pinch(pinchBase, pinchScale, pinchFraction)
                event.changes.forEach(PointerInputChange::consume)
                continue
            }
            val change = pressed.first()
            if (!zoomed || mode == Mode.PINCH || mode == Mode.PAGE) continue
            val moved = change.position - down.position
            if (mode == Mode.UNDECIDED && (abs(moved.x) > slop || abs(moved.y) > slop)) {
                mode = if (abs(moved.x) >= abs(moved.y)) Mode.PAN else Mode.PAGE
                if (mode == Mode.PAGE) continue
            }
            panRest += change.position.x - position.x
            position = change.position
            when (mode) {
                Mode.PAN -> {
                    panRest = target.pan(panRest)
                    change.consume()
                }
                Mode.SCRUB -> {
                    target.scrubTo(position)
                    change.consume()
                }
                else -> Unit
            }
        }
    }
}

private fun ZoomTarget.windowNow(): ChartWindow = current ?: ChartWindow.fit(n)

/** The full-series day under [at]. */
private fun ZoomTarget.dayAt(at: Offset): Int = windowNow().let { w -> w.start + geometry.slotAt(at.x, w.count) }

private fun ZoomTarget.tap(at: Offset) {
    val day = dayAt(at)
    select.value(if (day == selected.value) null else day)
}

private fun ZoomTarget.scrubTo(at: Offset) = select.value(dayAt(at))

private fun ZoomTarget.pinch(base: ChartWindow, scale: Float, fraction: Float) {
    val now = windowNow()
    val next = base.zoomed(scale, fraction, n, minCount)
    if (next == now) return
    if (next.isFit(n) || next.count == minCount) haptics.perform(KalilHaptic.SEGMENT_TICK)
    current = next.takeUnless { it.isFit(n) }
    onWindowChange.value(current)
}

/** Pans by the whole slots in [travel] px (finger right = older); returns the travel left over. */
private fun ZoomTarget.pan(travel: Float): Float {
    val slots = (travel / geometry.spacing).toInt()
    if (slots == 0) return travel
    val now = windowNow()
    val next = now.panned(-slots, n)
    if (next != now) {
        haptics.perform(KalilHaptic.SEGMENT_FREQUENT_TICK)
        current = next
        onWindowChange.value(next)
    }
    return travel - slots * geometry.spacing
}

private const val HALF = 0.5f
