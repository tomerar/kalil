package app.kalil.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.rememberReducedMotion
import kotlin.math.roundToInt

/** Compact Log / Water / Move daily rings for the Today header (design-system §2, §8). */
@Composable
fun TripleRings(log: Float, water: Float, move: Float, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val reduced = rememberReducedMotion()
    val l by animateFloatAsState(log.coerceIn(0f, 1f), KalilMotion.ringFill(reduced), label = "log")
    val w by animateFloatAsState(water.coerceIn(0f, 1f), KalilMotion.ringFill(reduced), label = "water")
    val m by animateFloatAsState(move.coerceIn(0f, 1f), KalilMotion.ringFill(reduced), label = "move")
    val colors = KalilTheme.data
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val pct = { v: Float -> (v.coerceIn(0f, 1f) * 100).roundToInt() }
    val cd = stringResource(R.string.triple_rings_cd, pct(log), pct(water), pct(move))
    Canvas(modifier.size(size).semantics { contentDescription = cd }) {
        val stroke = this.size.minDimension / 9f
        val gap = stroke * 1.35f
        drawProgressRing(l, colors.calories, colors.calories, track, stroke, rtl, inset = 0f)
        drawProgressRing(w, colors.water, colors.water, track, stroke, rtl, inset = gap)
        drawProgressRing(m, colors.movement, colors.movement, track, stroke, rtl, inset = gap * 2)
    }
}

@KalilPreviews
@Composable
private fun TripleRingsPreview() = KalilTheme { TripleRings(0.66f, 0.5f, 0.2f, size = 64.dp) }
