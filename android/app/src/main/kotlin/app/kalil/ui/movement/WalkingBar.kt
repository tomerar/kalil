package app.kalil.ui.movement

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.movement.WalkWeek
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.KalilTheme

/**
 * 009 FR-RX42/RX43 (NC-2 (a)): „הליכה השבוע: 70 / 90 דק׳“ and its bar — Progress › Workouts, the steps detail and
 * (module on) the medication screen. Steps off → how to turn them on, never a number (T564).
 */
@Composable
fun WalkingBar(walk: WalkWeek?, stepsOn: Boolean, modifier: Modifier = Modifier) {
    if (!stepsOn || walk == null) {
        Text(
            stringResource(R.string.walk_steps_off),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.testTag(TAG_WALK_OFF),
        )
        return
    }
    val cd = stringResource(R.string.walk_week_cd, formatNumber(walk.minutes), formatNumber(walk.goal))
    Column(modifier.testTag(TAG_WALK).semantics(mergeDescendants = true) { contentDescription = cd }) {
        Text(
            stringResource(R.string.walk_week, ltr("${formatNumber(walk.minutes)} / ${formatNumber(walk.goal)}")),
            style = MaterialTheme.typography.bodyLarge,
        )
        LinearProgressIndicator(
            progress = { if (walk.goal > 0) (walk.minutes.toFloat() / walk.goal).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            color = KalilTheme.data.movement,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {},
        )
    }
}

const val TAG_WALK = "walk_bar"
const val TAG_WALK_OFF = "walk_steps_off"
