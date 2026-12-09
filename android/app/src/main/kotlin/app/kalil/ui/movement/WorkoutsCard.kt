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
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartSeries
import app.kalil.core.chart.ChartTopic
import app.kalil.core.habits.WorkoutStats
import app.kalil.core.model.MeasureSource
import app.kalil.data.entity.WorkoutLogEntity
import app.kalil.movement.workoutTypeName
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.components.mediumDate
import app.kalil.ui.components.startTimeText
import app.kalil.ui.theme.CardShape
import java.time.LocalDate

/**
 * Progress › Workouts (FR-051, ux-flows §5): this week vs plan, week streak, micro-workouts, the
 * micro-workouts chart (015 FR-D40), recent workouts.
 */
@Composable
fun WorkoutsCard(
    m: MovementUi,
    onDelete: (String) -> Unit = {},
    onEdit: WorkoutEdit = { _, _, _, _, _ -> },
    /** 015 T715 (FR-D40): done micro-workouts per day for every range; null (a rig) = [MovementUi.history]. */
    microChart: app.kalil.ui.progress.ChartFullData? = null,
    onOpenChart: ((app.kalil.ui.navigation.ChartFullDest) -> Unit)? = null,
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
            MicroChart(m, microChart, onOpenChart)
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
    val day = mediumDate(LocalDate.parse(w.logicalDay))
    // 012 A-18: a watch workout also shows when it started (its createdAt = the session's start, A-8); the order of
    // day and time comes from the strings file (T634 R-11).
    val date = if (fromWatch) stringResource(R.string.day_and_time, day, startTimeText(w.createdAt, zone)) else day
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
            onEdit(w.id, type, min, distance, note)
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

/**
 * 015 T715 (FR-D40, A-11): micro-workouts as `KalilChart(MICRO)` — done ones per day, no goal, the four ranges, ⤢ and
 * the table like any topic. Replaces the 7/30-day bars (`MovementHistory`). With none done yet, one line says what
 * fills it (003 P2).
 */
@Composable
private fun MicroChart(
    m: MovementUi,
    chart: app.kalil.ui.progress.ChartFullData?,
    onOpenChart: ((app.kalil.ui.navigation.ChartFullDest) -> Unit)?,
) {
    var range by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(ChartRange.WEEK)
    }
    val data = chart ?: microOf(m)
    val today = data.today ?: return
    Text(
        stringResource(R.string.progress_micro_days_title),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
    if (data.days.values.none { (it.value ?: 0.0) > 0.0 }) {
        Text(
            stringResource(R.string.progress_micro_days_none),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    fun open(section: String?): (() -> Unit)? = onOpenChart?.let { go ->
        { go(app.kalil.ui.navigation.ChartFullDest(ChartTopic.MICRO.name, range.name, section)) }
    }
    app.kalil.ui.components.KalilChart(
        topic = ChartTopic.MICRO,
        range = range,
        points = ChartSeries.series(data.days, today, range),
        goal = null,
        firstWeek = ChartSeries.firstWeek(data.days, today),
        onRangeChange = { range = it },
        modifier = Modifier.testTag(MICRO_CHART_TAG),
        onOpenFull = open(null),
        onOpenTable = open(app.kalil.ui.navigation.ChartFullDest.TABLE),
    )
}

/**
 * A rig without the chart's view model: the days [MovementUi.history] carries, through the same
 * [ChartSeries.micro] as production (R-3, A-43) — days before the first done one are unknown, never a 0.
 * shortcut: the history knows done ones only, so its first done day stands in for the first log of any status.
 */
internal fun microOf(m: MovementUi): app.kalil.ui.progress.ChartFullData {
    val today = m.today ?: m.history.lastOrNull()?.day ?: return app.kalil.ui.progress.ChartFullData(loading = false)
    val done = m.history.flatMap { d -> List(d.microDone) { d.day } }
    return app.kalil.ui.progress.ChartFullData(
        loading = false,
        today = today,
        days = ChartSeries.micro(done, done.minOrNull(), today, m.history.firstOrNull()?.day ?: today),
        topic = ChartTopic.MICRO,
    )
}

internal const val MICRO_CHART_TAG = "micro_chart"
