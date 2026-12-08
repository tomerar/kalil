package app.kalil.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import app.kalil.ui.components.LocalBubbleFrameObserver
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertWithMessage

/**
 * 014 SC-V3 (FR-V03, plan §1.3): the frame-clock helper for "with reduce-motion on, nothing spatial moves". It
 * generalises the 1.9.3 bubble seam ([LocalBubbleFrameObserver], F72BubbleFramesTest): the test clock does not advance
 * on its own, so after an action the helper steps it frame by frame and records
 * - every semantics node's bounds (a slide, a grow, a bounce or a scroll-into-place moves them; a fade does not), and
 * - every bubble float frame (the float is drawn in a graphics layer, so it is counted through the bubble seam).
 * A node that appears or goes away, or jumps once (a snap), is not a move; a move changes its bounds on two or more
 * frames.
 *
 * Use: `val frames = SpatialFrames(compose); frames.show { Screen() }; frames.assertNoSpatialFrames { click() }`.
 */
class SpatialFrames(private val compose: ComposeContentTestRule) {
    private var bubbleFrames = 0

    /** Shows [content] in the Kalil theme with reduce-motion on (or off, for the helper's own self-test). */
    fun show(reduce: Boolean = true, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(
                LocalReduceMotion provides reduce,
                LocalBubbleFrameObserver provides { bubbleFrames++ },
            ) { KalilTheme { content() } }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    /**
     * Runs [action], lets one frame apply it (a snap lands there), then steps [durationMillis] frame by frame. Returns
     * the nodes that moved (test tag, text or id) and the bubble frames drawn.
     */
    fun record(durationMillis: Long = DEFAULT_MILLIS, action: () -> Unit): Recording {
        compose.runOnUiThread(action)
        compose.mainClock.advanceTimeByFrame()
        val bubbleBefore = bubbleFrames
        var previous = bounds()
        // A snap is one jump (one frame with a change); a move changes the bounds on two or more frames.
        val changes = HashMap<Int, Int>()
        val names = HashMap<Int, String>()
        var elapsed = 0L
        while (elapsed < durationMillis) {
            compose.mainClock.advanceTimeByFrame()
            elapsed += FRAME_MILLIS
            val now = bounds()
            now.forEach { (id, rect) ->
                val before = previous[id] ?: return@forEach
                if (!before.second.same(rect.second)) {
                    changes[id] = (changes[id] ?: 0) + 1
                    names[id] = rect.first
                }
            }
            previous = now
        }
        val moved = changes.filterValues { it > 1 }.keys.map { names.getValue(it) }.distinct()
        return Recording(moved, bubbleFrames - bubbleBefore)
    }

    /** SC-V3: with reduce-motion on, [action] moves nothing spatially and the bubble draws no frame. */
    fun assertNoSpatialFrames(durationMillis: Long = DEFAULT_MILLIS, action: () -> Unit) {
        val r = record(durationMillis, action)
        assertWithMessage("nodes that moved under reduce-motion (SC-V3)").that(r.moved).isEmpty()
        assertWithMessage("bubble frames under reduce-motion (SC-V3)").that(r.bubbleFrames).isEqualTo(0)
    }

    data class Recording(val moved: List<String>, val bubbleFrames: Int)

    private fun bounds(): Map<Int, Pair<String, Rect>> {
        val out = HashMap<Int, Pair<String, Rect>>()

        fun walk(node: SemanticsNode) {
            out[node.id] = node.label() to node.boundsInRoot
            node.children.forEach(::walk)
        }
        walk(compose.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        return out
    }

    private fun SemanticsNode.label(): String {
        val c = config
        val tag = c.getOrElseNullable(SemanticsProperties.TestTag) { null }
        val text = c.getOrElseNullable(SemanticsProperties.Text) { null }?.joinToString()
        val cd = c.getOrElseNullable(SemanticsProperties.ContentDescription) { null }?.joinToString()
        return tag ?: text ?: cd ?: "node#$id"
    }

    private fun Rect.same(other: Rect) =
        kotlin.math.abs(left - other.left) < EPSILON &&
            kotlin.math.abs(top - other.top) < EPSILON &&
            kotlin.math.abs(right - other.right) < EPSILON &&
            kotlin.math.abs(bottom - other.bottom) < EPSILON

    private companion object {
        const val DEFAULT_MILLIS = 1_000L
        const val FRAME_MILLIS = 16L
        const val EPSILON = 0.5f
    }
}
