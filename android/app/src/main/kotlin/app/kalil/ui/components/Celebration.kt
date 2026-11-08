package app.kalil.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.celebrate.Milestone
import app.kalil.ui.haptics.KalilHaptic
import app.kalil.ui.haptics.rememberKalilHaptics
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * An earned moment (002 US-D8 #3): a subtle particle burst (≤ 1 s) + success haptic + a short line that
 * TalkBack announces. Reduce motion: no particles — the line and haptic only. Never blocks touches.
 */
@Composable
fun Celebration(milestone: Milestone, reduceMotion: Boolean, onDone: () -> Unit) {
    val haptics = rememberKalilHaptics()
    val progress = remember(milestone) { Animatable(0f) }
    LaunchedEffect(milestone) {
        haptics.perform(KalilHaptic.CONFIRM)
        // Particles ≤ 0.9 s; the line stays long enough to read (also at 200 % font and with TalkBack).
        if (!reduceMotion) progress.animateTo(1f, tween(DURATION_MS, easing = LinearEasing))
        delay(LINE_MS - if (reduceMotion) 0L else DURATION_MS.toLong())
        onDone()
    }
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
    )
    Box(Modifier.fillMaxSize()) {
        if (!reduceMotion) {
            Canvas(Modifier.fillMaxSize()) {
                val t = progress.value
                val origin = Offset(size.width / 2, size.height * ORIGIN_Y)
                val reach = size.minDimension * REACH * t
                repeat(PARTICLES) { i ->
                    val angle = Math.toRadians(i * FULL_TURN / PARTICLES).toFloat()
                    drawCircle(
                        color = colors[i % colors.size].copy(alpha = 1f - t),
                        radius = DOT * (1f - t / 2),
                        center = origin + Offset(cos(angle) * reach, sin(angle) * reach),
                    )
                }
            }
        }
        // A plain Box, not a Surface: a Surface would swallow touches underneath (§K: never blocks touches).
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 96.dp)
                .background(MaterialTheme.colorScheme.inverseSurface, MaterialTheme.shapes.large)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(
                stringResource(celebrationText(milestone)),
                color = MaterialTheme.colorScheme.inverseOnSurface,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

fun celebrationText(m: Milestone): Int = when (m) {
    Milestone.RING_CLOSED -> R.string.celebrate_ring
    Milestone.FAST_COMPLETED -> R.string.celebrate_fast
    Milestone.WEEK_PLAN_MET -> R.string.celebrate_week
    Milestone.NEW_LOW -> R.string.celebrate_low
}

private const val DURATION_MS = 900
private const val LINE_MS = 2_500L
private const val PARTICLES = 18
private const val FULL_TURN = 360.0
private const val REACH = 0.35f
private const val ORIGIN_Y = 0.3f
private const val DOT = 10f
