package app.kalil.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme

/** Icon + value + goal + one-tap action, e.g. Water "1,250 of 2,500 ml  [+250]" (§8). */
@Composable
fun MetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    goal: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    /** What a tap on the body does, as TalkBack says it ("Show the last 7 days", T461); null = "activate". */
    onClickLabel: String? = null,
) {
    val tileCd = listOfNotNull(
        label,
        value,
        goal?.let {
            stringResource(R.string.metric_of_goal, it)
        },
    ).joinToString(", ")
    val content: @Composable () -> Unit = {
        Column(
            Modifier.padding(12.dp).widthIn(min = 120.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                Modifier.semantics(mergeDescendants = true) {
                    contentDescription = tileCd
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
            }
            Text(isolate(value), style = MaterialTheme.typography.titleMedium) // number + unit, one run
            if (goal != null) {
                Text(
                    stringResource(R.string.metric_of_goal, goal),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (actionLabel != null && onAction != null) {
                FilledTonalButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(actionLabel) }
            }
        }
    }
    val tap = onClick?.let { Modifier.clip(CardShape).clickable(onClickLabel = onClickLabel, onClick = it) } ?: Modifier
    Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.then(tap)) {
        content()
    }
}

@KalilPreviews
@Composable
private fun MetricTilePreview() = KalilTheme {
    MetricTile(
        Icons.Rounded.WaterDrop,
        "Water",
        "1,250 ml",
        KalilTheme.data.water,
        goal = "2,500 ml",
        actionLabel = "+250",
        onAction = {},
    )
}
