package app.kalil.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import app.kalil.ui.haptics.KalilHaptic
import app.kalil.ui.haptics.rememberKalilHaptics
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.rememberReduceMotion

/**
 * The log confirmation (002 US-D1 #2, FR-D01 wrapper mirroring material3 Expressive): the press commits; when
 * [confirmed] turns true the CONFIRM haptic plays at once, the pill morphs into a circle (spatial.default),
 * a check draws (tween.check) and then [onFinished] returns to Today. Reduce motion: the check shows at once.
 * Invalid input never confirms — the caller plays REJECT instead.
 */
@Composable
fun ConfirmMorphButton(
    text: String,
    confirmed: Boolean,
    onClick: () -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 56.dp,
    /** 016 FR-MA45: an area's button roles; null = the theme's primary (the add flow, unchanged). */
    colors: Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color>? = null,
    morphSpec: androidx.compose.animation.core.FiniteAnimationSpec<Float> = KalilMotion.Spatial.default(),
    textStyle: androidx.compose.ui.text.TextStyle? = null,
) {
    val haptics = rememberKalilHaptics()
    val reduced = rememberReduceMotion()
    val morph = remember { Animatable(0f) }
    val check = remember { Animatable(0f) }
    val finished by rememberUpdatedState(onFinished)
    val doneText = androidx.compose.ui.res.stringResource(app.kalil.R.string.cd_saved)
    LaunchedEffect(confirmed) {
        if (!confirmed) {
            // 016: a pill that stays on screen comes back as a pill for the next job.
            morph.snapTo(0f)
            check.snapTo(0f)
            return@LaunchedEffect
        }
        haptics.perform(KalilHaptic.CONFIRM) // on commit, before any animation
        if (reduced) {
            morph.snapTo(1f)
            check.snapTo(1f)
        } else {
            morph.animateTo(1f, morphSpec)
            check.animateTo(1f, KalilMotion.Tween.check())
        }
        finished()
    }
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val width = lerp(maxWidth, height, morph.value.coerceIn(0f, 1f))
        Button(
            onClick = { if (!confirmed) onClick() },
            enabled = enabled,
            colors = colors?.let { (container, content) ->
                androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = container,
                    contentColor = content,
                )
            } ?: androidx.compose.material3.ButtonDefaults.buttonColors(),
            modifier = Modifier.width(width).heightIn(min = height).semantics {
                if (confirmed) {
                    stateDescription = doneText
                    liveRegion = LiveRegionMode.Polite
                }
            },
        ) {
            if (morph.value < HIDE_TEXT_AT) {
                Text(
                    text,
                    style = textStyle ?: androidx.compose.material3.LocalTextStyle.current,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.graphicsLayer {
                        alpha =
                            1f - morph.value / HIDE_TEXT_AT
                    },
                )
            } else {
                val color = colors?.second ?: MaterialTheme.colorScheme.onPrimary
                Canvas(Modifier.size(CHECK_SIZE)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.15f, size.height * 0.55f)
                        lineTo(size.width * 0.42f, size.height * 0.8f)
                        lineTo(size.width * 0.88f, size.height * 0.25f)
                    }
                    val measure = PathMeasure().apply { setPath(path, false) }
                    val partial = Path()
                    measure.getSegment(0f, measure.length * check.value, partial, true)
                    drawPath(partial, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }
    }
}

private const val HIDE_TEXT_AT = 0.4f
private val CHECK_SIZE = 24.dp
