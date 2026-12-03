package app.kalil.ui.movement

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.habits.WorkoutStats
import app.kalil.data.entity.WorkoutLogEntity
import app.kalil.movement.workoutTypeName
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.CardShape
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Progress › Workouts (FR-051, ux-flows §5): this week vs plan, week streak, micro-workouts, steps and
 * micro-workouts per day (DR-B03), recent workouts.
 */
@Composable
fun WorkoutsCard(m: MovementUi, onDelete: (String) -> Unit = {}) {
    val sum = m.summary ?: return
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.progress_workouts),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(
                    R.string.progress_workouts_week,
                    formatNumber(sum.week.done),
                    formatNumber(sum.week.planned),
                ),
                style = MaterialTheme.typography.bodyLarge,
            )
            if (sum.streakWeeks > 0) {
                Text(
                    pluralStringResource(R.plurals.streak_weeks, sum.streakWeeks, sum.streakWeeks),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                stringResource(R.string.progress_micro_week, formatNumber(m.microThisWeek)),
                style = MaterialTheme.typography.bodyMedium,
            )
            WalkingBar(m.walk, m.stepsOn)
            MovementHistory(m)
            if (m.recent.isEmpty()) {
                Text(
                    stringResource(R.string.progress_workouts_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            m.recent.take(RECENT).forEach { WorkoutRow(it, onDelete) }
        }
    }
}

@Composable
private fun WorkoutRow(w: WorkoutLogEntity, onDelete: (String) -> Unit) {
    var confirm by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val date = LocalDate.parse(
        w.logicalDay,
    ).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    val pace = WorkoutStats.paceSecPerKm(w.durationMin, w.distanceM)
    // Distance is stored only for runs and walks.
    val detail = if (w.distanceM != null && pace != null) {
        stringResource(
            R.string.progress_run_line,
            ltr("%.1f".format(locale, w.distanceM / M_PER_KM)),
            ltr(paceText(pace)),
            formatNumber(w.durationMin),
        )
    } else {
        stringResource(R.string.progress_workout_line, formatNumber(w.durationMin))
    }
    // Name and numbers share one weighted column: at 200% font the numbers wrap below, never squeeze the name.
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.foundation.layout.FlowRow(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(workoutTypeName(w.type)), style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
        // A workout logged by mistake can be removed (review M4).
        androidx.compose.material3.IconButton(onClick = { confirm = true }) {
            androidx.compose.material3.Icon(
                androidx.compose.material.icons.Icons.Rounded.Delete,
                stringResource(R.string.cd_delete_workout, stringResource(workoutTypeName(w.type)), date),
            )
        }
    }
    if (confirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.workout_delete_title)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    confirm = false
                    onDelete(w.id)
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = {
                    confirm = false
                }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private const val RECENT = 5
private const val M_PER_KM = 1000.0
