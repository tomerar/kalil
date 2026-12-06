package app.kalil.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.WeekSparkline
import app.kalil.ui.components.formatCompact
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.isolate
import app.kalil.ui.movement.MovementUi
import app.kalil.ui.theme.KalilTheme

/**
 * T461 (DR-31) → 011 T611: the steps "today + 7 days" body, shown at the top of the Movement area — today's steps
 * against the goal, the 7-day sparkline and the walking bar. The 1.8 tile sheets (weight, workouts, quick exercises)
 * left with the tiles; their weeks live in their areas now.
 */
@Composable
fun StepsWeekContent(movement: MovementUi) {
    val accent = KalilTheme.data.movement
    val value = movement.summary?.steps?.let { formatNumber(it) } ?: "—"
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.DirectionsRun, null, tint = accent)
            Text(
                stringResource(R.string.tile_steps),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 8.dp).semantics { heading() },
            )
        }
        val goalText = stringResource(R.string.metric_of_goal, formatCompact(movement.stepGoal))
        val spokenNow = listOf(stringResource(R.string.tile_sheet_now), value, goalText).joinToString(", ")
        Column(Modifier.semantics(mergeDescendants = true) { contentDescription = spokenNow }) {
            Text(isolate(value), style = MaterialTheme.typography.headlineSmall)
            Text(
                goalText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Not loaded yet / nothing at all → 7 empty days ("none" × 7), never a missing chart.
        val empty = List(app.kalil.core.today.WeekSeries.DAYS) { null }
        WeekSparkline(
            movement.stepsWeek.map { it?.toDouble() }.ifEmpty { empty },
            movement.stepsWeek.map { s -> s?.let { formatNumber(it) } }.ifEmpty { empty },
            accent,
            R.string.steps_week_cd,
            height = 96.dp,
        )
        app.kalil.ui.movement.WalkingBar(movement.walk, movement.stepsOn)
    }
}

/** T461 sample data for previews and screenshots: a week with gaps (steps not counted one day). */
object TileSheetSamples {
    val movement = MovementUi(
        summary = app.kalil.movement.MovementSummary(
            week = app.kalil.core.habits.Adherence(2, 3),
            streakWeeks = 2,
            plannedToday = null,
            doneToday = false,
            microDone = 1,
            steps = 6240,
        ),
        stepGoal = 8000,
        stepsOn = true,
        microTarget = 3,
        stepsWeek = listOf(7400, 9100, null, 8300, 6600, 10200, 6240),
        workoutsWeek = listOf(1, 0, 0, 1, 0, 0, 0),
        microWeek = listOf(1, 2, 0, 3, 1, 2, 1),
        walk = app.kalil.movement.WalkWeek(minutes = 70, goal = 90, target = 150),
    )
}

@KalilPreviews
@Composable
private fun TileSheetPreview() = KalilTheme {
    Surface { StepsWeekContent(TileSheetSamples.movement) }
}
