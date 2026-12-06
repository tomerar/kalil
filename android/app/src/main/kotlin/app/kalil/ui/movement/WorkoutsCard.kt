package app.kalil.ui.movement

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Watch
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.habits.WorkoutStats
import app.kalil.core.model.MeasureSource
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
fun WorkoutsCard(
    m: MovementUi,
    onDelete: (String) -> Unit = {},
    onEdit: WorkoutEdit = WorkoutEdit { _, _, _, _, _ -> },
) {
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
            m.recent.take(RECENT).forEach { WorkoutRow(it, m.zone, onDelete, onEdit) }
        }
    }
}

@Composable
private fun WorkoutRow(w: WorkoutLogEntity, zone: java.time.ZoneId, onDelete: (String) -> Unit, onEdit: WorkoutEdit) {
    // 011 FR-H50, A-27 (round 5 Q4): no one-tap trash; the row opens the workout, whose „מחק“ deletes.
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var editing by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    val locale = LocalConfiguration.current.locales[0]
    val fromWatch = w.source == MeasureSource.HEALTH_CONNECT
    val day = LocalDate.parse(
        w.logicalDay,
    ).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    // 012 A-18: a watch workout also shows when it started (its createdAt = the session's start, A-8).
    val date = if (fromWatch) {
        val time = java.time.Instant.ofEpochMilli(w.createdAt).atZone(zone)
            .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
        "$day ${ltr(time)}"
    } else {
        day
    }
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
    // 012 FR-W12: TalkBack reads a watch workout as one sentence: „ריצה, 32 דקות, 5.1 ק״מ, מהשעון“.
    val watchSentence = if (fromWatch) watchA11y(name, w, locale) else null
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
                if (watchSentence != null) contentDescription = watchSentence
            },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val quiet = if (fromWatch) Modifier.clearAndSetSemantics {} else Modifier
        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = quiet)
        Text(detail, style = MaterialTheme.typography.bodyMedium, modifier = quiet)
        if (fromWatch) WatchMark(quiet)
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
                androidx.compose.foundation.layout.Row {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            open = false
                            onDelete(w.id)
                        },
                        modifier = Modifier.testTag("workout_delete"),
                    ) { Text(deleteLabel) }
                    // 012 A-6: one editor for typed and watch workouts.
                    androidx.compose.material3.TextButton(
                        onClick = {
                            open = false
                            editing = true
                        },
                        modifier = Modifier.testTag("workout_edit"),
                    ) { Text(stringResource(R.string.workout_edit)) }
                }
            },
        )
    }
    if (editing) {
        WorkoutDialog(
            initialType = w.type,
            initialMinutes = w.durationMin,
            onDismiss = { editing = false },
            initialDistanceM = w.distanceM,
            initialNote = w.note,
            title = name,
        ) { type, min, distance, note ->
            onEdit.save(w.id, type, min, distance, note)
            editing = false
        }
    }
    Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** 012 FR-W12: a small watch mark and „מהשעון“ after the duration (read as part of the row's sentence). */
@Composable
private fun WatchMark(modifier: Modifier) {
    androidx.compose.foundation.layout.Row(
        modifier,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        androidx.compose.material3.Icon(
            Icons.Outlined.Watch,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.workout_from_watch),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun watchA11y(name: String, w: WorkoutLogEntity, locale: java.util.Locale): String {
    val res = androidx.compose.ui.platform.LocalContext.current.resources
    return w.distanceM?.let {
        res.getQuantityString(
            R.plurals.workout_watch_a11y,
            w.durationMin,
            name,
            w.durationMin,
            stringResource(R.string.workout_km, "%.1f".format(locale, it / M_PER_KM)),
        )
    } ?: res.getQuantityString(R.plurals.workout_watch_a11y_plain, w.durationMin, name, w.durationMin)
}

private const val RECENT = 5
private const val M_PER_KM = 1000.0
