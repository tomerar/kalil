package app.kalil.ui.movement

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.habits.WorkoutStats
import app.kalil.core.model.WorkoutType
import app.kalil.data.entity.WorkoutLogEntity
import app.kalil.movement.workoutTypeName
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.CardShape
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Progress › Workouts (FR-051): this week vs plan, week streak, micro-workouts, recent workouts. */
@Composable
fun WorkoutsCard(m: MovementUi) {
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
            if (m.recent.isEmpty()) {
                Text(
                    stringResource(R.string.progress_workouts_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            m.recent.take(RECENT).forEach { WorkoutRow(it) }
        }
    }
}

@Composable
private fun WorkoutRow(w: WorkoutLogEntity) {
    val locale = LocalConfiguration.current.locales[0]
    val date = LocalDate.parse(
        w.logicalDay,
    ).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    val pace = WorkoutStats.paceSecPerKm(w.durationMin, w.distanceM)
    val detail = if ((w.type == WorkoutType.RUN || w.type == WorkoutType.WALK) && w.distanceM != null && pace != null) {
        stringResource(
            R.string.progress_run_line,
            ltr("%.1f".format(locale, w.distanceM / M_PER_KM)),
            ltr(paceText(pace)),
            formatNumber(w.durationMin),
        )
    } else {
        stringResource(R.string.progress_workout_line, formatNumber(w.durationMin))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(workoutTypeName(w.type)),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Text(detail, style = MaterialTheme.typography.bodyMedium)
    }
    Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private const val RECENT = 5
private const val M_PER_KM = 1000.0
