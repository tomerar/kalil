package app.kalil.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.theme.KalilTheme

/**
 * Large fasting ring with phase label, elapsed of planned, start/end times and actions (§8, ux-flows §7).
 * Times arrive pre-formatted by the caller (locale formatters); the ring reuses [KalilRing].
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Text(stringResource(R.string.fasting_started, ltr(startTime)), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.fasting_ends, ltr(endTime)), style = MaterialTheme.typography.bodyMedium)
        }
        actions()
    }
}

@KalilPreviews
@Composable
private fun FastingTimerPreview() = KalilTheme {
    FastingTimer(0.83f, "Fasting", "13:20", "16:00", "20:00", "12:00")
}
