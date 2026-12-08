package app.kalil.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.theme.KalilTheme

/**
 * Large fasting ring with phase label, elapsed of planned, start/end times and actions (§8, ux-flows §7).
 * Times arrive pre-formatted by the caller (locale formatters); the ring reuses [KalilRing]. With [onEditStart] /
 * [onEditEnd] the times are buttons (DR-33: start and end times editable, ux-flows §7).
 */
@Composable
fun FastingTimer(
    progress: Float,
    phase: String,
    elapsed: String,
    planned: String,
    startTime: String,
    endTime: String,
    modifier: Modifier = Modifier,
    size: Dp = 240.dp,
    onEditStart: (() -> Unit)? = null,
    onEditEnd: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    val caption = stringResource(R.string.fasting_elapsed_of, ltr(elapsed), ltr(planned))
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        KalilRing(
            progress = progress,
            value = elapsed,
            unit = "",
            caption = phase,
            contentDescription = stringResource(R.string.a11y_pair, phase, caption),
            color = KalilTheme.data.fasting,
            overflowColor = KalilTheme.data.fasting,
            size = size,
            strokeWidth = 20.dp,
        )
        Text(caption, style = MaterialTheme.typography.bodyLarge)
        val started = stringResource(R.string.fasting_started, ltr(startTime))
        val ends = stringResource(R.string.fasting_ends, ltr(endTime))
        if (onEditStart == null && onEditEnd == null) {
            // T684 (BUG-147): the two times wrap as wholes at large text („Started –“ over „Ends –“), never „End / s“.
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Text(started, style = MaterialTheme.typography.bodyMedium)
                Text(ends, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TimeText(started, stringResource(R.string.fast_edit_start), onEditStart)
                TimeText(ends, stringResource(R.string.fast_edit_end), onEditEnd)
            }
        }
        actions()
    }
}

/**
 * A fast's start or end time: a 48 dp text button that says what it edits ([editLabel]), or plain text when it can't
 * be edited. The Fasting area's corners use it too, in their own [style] and [color] (014 review PT-05).
 */
@Composable
internal fun TimeText(
    text: String,
    editLabel: String,
    onEdit: (() -> Unit)?,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium,
    color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
    plainModifier: Modifier = Modifier,
) {
    if (onEdit == null) {
        Text(text, style = style, color = color, modifier = plainModifier)
    } else {
        TextButton(
            onClick = onEdit,
            modifier = Modifier.heightIn(min = 48.dp).semantics {
                onClick(label = editLabel) {
                    onEdit()
                    true
                }
            },
        ) { Text(text, style = style, color = color) }
    }
}

@KalilPreviews
@Composable
private fun FastingTimerPreview() = KalilTheme {
    FastingTimer(0.83f, "Fasting", "13:20", "16:00", "20:00", "12:00")
}
