package app.kalil.ui.med.area

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.kalil.ui.theme.rememberReduceMotion

/** FR-MA23: 7 segments, one per day of the weekly cycle. */
const val WEEK_SEGMENTS = 7

/** A-21: the ring's own stagger — 40 ms × the segment's index (0–6), not `staggerDelay` (capped at 6). */
const val RING_STAGGER_MS = 40

private const val FILL_MS = 220
private const val FULL_TURN = 360f
private const val TOP = -90f

/** The gap between two segments, in degrees (with round caps it reads as a clear break at 64 and 118 dp). */
private const val GAP_DEGREES = 16f

/**
 * 016 FR-MA23 (A-21): the week ring — [filled] of 7 segments from the top, clockwise in LTR and mirrored in RTL. Each
 * segment fills with its own 40 ms stagger (reduce motion → at once); data never overshoots (D-105: a tween, no
 * spring). An empty segment draws only its track — no round cap on a zero-length arc. [content] is the centre (the
 * hero's one centred block, T730b); the 64 dp More tile has none.
 */
@Composable
fun WeekRing(
    filled: Int,
    accent: Color,
    track: Color,
    modifier: Modifier = Modifier,
    size: Dp = HERO_RING,
    stroke: Dp = if (size < HERO_RING) TILE_STROKE else HERO_STROKE,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val reduced = rememberReduceMotion()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val fills = (0 until WEEK_SEGMENTS).map { i ->
        val target = if (i < filled.coerceIn(0, WEEK_SEGMENTS)) 1f else 0f
        val value by animateFloatAsState(
            target,
            animationSpec = if (reduced) snap() else tween(FILL_MS, delayMillis = RING_STAGGER_MS * i),
            label = "weekRing$i",
        )
        value
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val width = stroke.toPx()
            val inset = width / 2
            val arcSize = Size(this.size.width - width, this.size.height - width)
            val step = FULL_TURN / WEEK_SEGMENTS
            val sweep = step - GAP_DEGREES
            val direction = if (rtl) -1f else 1f
            for (i in 0 until WEEK_SEGMENTS) {
                // The segment starts half a gap after its slot; in RTL the slots run counter-clockwise from the top.
                val start = TOP + direction * (i * step + GAP_DEGREES / 2)
                val style = Stroke(width, cap = StrokeCap.Round)
                drawArc(track, start, direction * sweep, false, Offset(inset, inset), arcSize, style = style)
                val part = fills[i]
                if (part > 0f) {
                    val fill = direction * sweep * part
                    drawArc(accent, start, fill, false, Offset(inset, inset), arcSize, style = style)
                }
            }
        }
        content()
    }
}

/** FR-MA23 sizes: 118 dp in the hero, 64 dp on the More tile. */
val HERO_RING = 118.dp
val TILE_RING = 64.dp
private val HERO_STROKE = 10.dp
private val TILE_STROKE = 6.dp
