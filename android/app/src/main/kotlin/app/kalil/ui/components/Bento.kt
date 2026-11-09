package app.kalil.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.HeroShape

/**
 * Bento anchor row (002 US-D3, design-system v2 §E): [start] spans the full height at the start (water), [end]
 * holds the stacked tiles (weight + steps). One column (start above end) when [columns] is 1 (font ≥ 1.5).
 */
@Composable
fun BentoGrid(
    columns: Int,
    modifier: Modifier = Modifier,
    start: @Composable (Modifier) -> Unit,
    end: @Composable (Modifier) -> Unit,
) {
    if (columns <= 1) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GAP)) {
            start(Modifier.fillMaxWidth())
            end(Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            start(Modifier.weight(1f).fillMaxHeight())
            end(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/** The water anchor (always at the start): amount, goal, fill, and the +250 action — never moves. */
@Composable
fun WaterAnchorTile(
    icon: ImageVector,
    label: String,
    value: String,
    goal: String,
    progress: Float,
    color: Color,
    actionLabel: String,
    onAction: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** T414a: what the action logs, spoken in full ("Log again: Coffee · 200 ml"); null = the label. */
    actionDescription: String? = null,
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.clickable(
            onClickLabel = androidx.compose.ui.res.stringResource(app.kalil.R.string.cd_open_water),
            onClick = onClick,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = color)
                Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 8.dp))
            }
            Column(Modifier.semantics(mergeDescendants = true) { contentDescription = "$label $value / $goal" }) {
                Text(value, style = MaterialTheme.typography.headlineSmall)
                Text(
                    goal,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // DR-30: the fill moves on the value spring (never overshoots); reduce motion → it just updates.
            val reduced = app.kalil.ui.theme.rememberReduceMotion()
            val fill by androidx.compose.animation.core.animateFloatAsState(
                progress.coerceIn(0f, 1f),
                app.kalil.ui.theme.KalilMotion.ringFill(reduced),
                label = "water",
            )
            LinearProgressIndicator(
                progress = { fill },
                color = color,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth(),
                drawStopIndicator = {},
            )
            FilledTonalButton(
                onClick = onAction,
                modifier = Modifier.heightIn(min = 48.dp).semantics {
                    actionDescription?.let { contentDescription = it }
                },
            ) { Text(actionLabel) }
        }
    }
}

/** The single spotlight (workout / micro-workout / meal window / Claude note): the only slot that changes. */
@Composable
fun SpotlightTile(
    icon: ImageVector,
    title: String,
    body: String,
    accent: Color,
    actionLabel: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    /** The whole tile opens the same place as its button (DR-28: the Claude note → the feed). */
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    bodyMaxLines: Int = Int.MAX_VALUE,
) {
    Surface(
        shape = HeroShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier.fillMaxWidth().then(
            if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick) else Modifier,
        ),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = accent)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = bodyMaxLines,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
            if (actionLabel != null) {
                FilledTonalButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(actionLabel) }
            }
        }
    }
}

private val GAP = 12.dp // design-system v2 §E: 12 dp gaps (DR-B07)
