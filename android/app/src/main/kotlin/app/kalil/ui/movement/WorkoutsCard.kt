package app.kalil.ui.movement

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.customActions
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
    // 011 FR-H50, A-27 (round 5 Q4): no one-tap trash; the row opens the workout, whose „מחק“ deletes.
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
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
    val name = stringResource(workoutTypeName(w.type))
    val openLabel = stringResource(R.string.workout_open, name, date)
    val deleteLabel = stringResource(R.string.action_delete)
    // Name and numbers share one weighted column: at 200% font the numbers wrap below, never squeeze the name.
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(onClickLabel = openLabel) { open = true }
            .semantics {
                customActions = listOf(
                    androidx.compose.ui.semantics.CustomAccessibilityAction(deleteLabel) {
                        onDelete(w.id)
                        true
                    },
                )
            },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(name, style = MaterialTheme.typography.bodyLarge)
        Text(detail, style = MaterialTheme.typography.bodyMedium)
    }
    if (open) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(name) },
            text = { Text(stringResource(R.string.workout_open_detail, detail, date)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { open = false }) {
                    Text(stringResource(R.string.workout_close))
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        open = false
                        onDelete(w.id)
                    },
                    modifier = Modifier.testTag("workout_delete"),
                ) { Text(deleteLabel) }
            },
        )
    }
    Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private const val RECENT = 5
private const val M_PER_KM = 1000.0
