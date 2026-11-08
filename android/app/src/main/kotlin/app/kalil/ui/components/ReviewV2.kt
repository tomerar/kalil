package app.kalil.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.food.Confidence

/** FR-D01 wrapper mirroring material3 1.5's LoadingIndicator, with plain status text (US-D4 #3). */
@Composable
fun KalilLoadingIndicator(status: String, modifier: Modifier = Modifier) {
    Column(
        modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CircularProgressIndicator(Modifier.size(48.dp))
        Text(status, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Confidence = shape **and** text, never color alone (US-D4 #3): high → nothing; medium → soft-burst +
 * "Check portion"; low → outline + "Not sure — please edit".
 */
@Composable
fun ConfidenceBadge(level: Confidence, modifier: Modifier = Modifier) {
    if (level == Confidence.HIGH) return
    val medium = level == Confidence.MEDIUM
    val text = stringResource(if (medium) R.string.confidence_medium else R.string.confidence_low)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val shapeMod = if (medium) {
            Modifier.size(14.dp)
        } else {
            Modifier.size(14.dp).border(2.dp, MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
        }
        Surface(
            shape = if (medium) SoftBurst else CircleShape,
            color = if (medium) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surface,
            modifier = shapeMod,
        ) {}
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

/** FR-D01 wrapper mirroring material3 1.5's floating toolbar; stays above the keyboard (US-D4 #4). */
@Composable
fun KalilFloatingToolbar(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 3.dp,
        shadowElevation = 3.dp,
        modifier = modifier.imePadding().padding(16.dp).fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) { content() }
    }
}

/** An 8-point soft burst — the "check this" shape (a path; graphics-shapes isn't needed for one badge). */
private val SoftBurst: Shape = androidx.compose.foundation.shape.GenericShape { size, _ ->
    val cx = size.width / 2
    val cy = size.height / 2
    val outer = minOf(cx, cy)
    val inner = outer * BURST_INNER
    val points = BURST_POINTS * 2
    for (k in 0 until points) {
        val r = if (k % 2 == 0) outer else inner
        val a = Math.PI * 2 * k / points - Math.PI / 2
        val x = cx + (r * kotlin.math.cos(a)).toFloat()
        val y = cy + (r * kotlin.math.sin(a)).toFloat()
        if (k == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private const val BURST_POINTS = 8
private const val BURST_INNER = 0.75f
