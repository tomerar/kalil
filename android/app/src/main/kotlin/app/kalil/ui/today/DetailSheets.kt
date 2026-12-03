package app.kalil.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import app.kalil.ui.components.ltr
import app.kalil.ui.movement.MovementUi
import app.kalil.ui.theme.KalilTheme

/** T461 (DR-31, US-D3 #4): the Today tiles with a "today + 7 days" sheet (drinks has its own, [WaterSheet]). */
enum class TileSheet { WEIGHT, STEPS, WORKOUTS, MICRO }

/**
 * What the sheets' actions do — the same as the tile's tap in 1.4.0 (Goldfish #7): weight opens the chart on Progress
 * (shared element, US-D5 #1), workouts logs a workout, quick exercises "+1". The sheet closes first.
 */
class TileSheetActions(
    val onOpenProgress: () -> Unit = {},
    val onLogWeight: () -> Unit = {},
    val onLogWorkout: () -> Unit = {},
    val onMicroDone: () -> Unit = {},
)

/** A tile's detail sheet: [TileSheetContent] in a bottom sheet that opens fully (like the drinks sheet). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TileDetailSheet(
    sheet: TileSheet,
    state: TodayUiState,
    movement: MovementUi,
    actions: TileSheetActions,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            TileSheetContent(sheet, state, movement, actions, onDismiss)
        }
    }
}

/** The sheet's body: the tile's own numbers, the 7-day sparkline, then its action (P1: one obvious next step). */
@Composable
fun TileSheetContent(
    sheet: TileSheet,
    state: TodayUiState,
    movement: MovementUi,
    actions: TileSheetActions = TileSheetActions(),
    onDismiss: () -> Unit = {},
) {
    fun then(action: () -> Unit): () -> Unit = {
        onDismiss()
        action()
    }
    val sum = movement.summary
    when (sheet) {
        TileSheet.WEIGHT -> {
            val kg = stringResource(R.string.unit_kg)
            SheetBody(
                icon = Icons.Rounded.MonitorWeight,
                title = stringResource(R.string.capture_weight),
                value = state.weightKg?.let { "${formatKg(it)} $kg" } ?: "—",
                goal = null,
                accent = KalilTheme.data.weightTrend,
                week = state.weightWeek,
                spoken = state.weightWeek.map { w -> w?.let { formatKg(it) } },
                cdRes = R.string.weight_week_cd,
                fromZero = false,
                primary = stringResource(R.string.weight_open_chart) to then(actions.onOpenProgress),
                secondary = stringResource(R.string.progress_log_weight) to then(actions.onLogWeight),
            )
        }
        TileSheet.STEPS -> SheetBody(
            icon = Icons.AutoMirrored.Rounded.DirectionsRun,
            title = stringResource(R.string.tile_steps),
            value = sum?.steps?.let { formatNumber(it) } ?: "—",
            goal = formatCompact(movement.stepGoal),
            accent = KalilTheme.data.movement,
            week = movement.stepsWeek.map { it?.toDouble() },
            spoken = movement.stepsWeek.map { s -> s?.let { formatNumber(it) } },
            cdRes = R.string.steps_week_cd,
            primary = null, // the steps tile had no tap: the sheet only shows (closes with back / swipe)
            extra = { app.kalil.ui.movement.WalkingBar(movement.walk, movement.stepsOn) },
        )
        TileSheet.WORKOUTS -> SheetBody(
            icon = Icons.Rounded.FitnessCenter,
            title = stringResource(R.string.tile_workouts),
            value = sum?.let { formatNumber(it.week.done) } ?: "—",
            goal = sum?.let { formatNumber(it.week.planned) },
            accent = KalilTheme.data.movement,
            week = movement.workoutsWeek.map { it.toDouble() },
            spoken = movement.workoutsWeek.map { formatNumber(it) },
            cdRes = R.string.workouts_week_cd,
            primary = stringResource(R.string.workout_log_title) to then(actions.onLogWorkout),
        )
        TileSheet.MICRO -> SheetBody(
            icon = Icons.Rounded.SelfImprovement,
            title = stringResource(R.string.tile_micro),
            value = formatNumber(sum?.microDone ?: 0),
            goal = formatNumber(movement.microTarget),
            accent = KalilTheme.data.movement,
            week = movement.microWeek.map { it.toDouble() },
            spoken = movement.microWeek.map { formatNumber(it) },
            cdRes = R.string.micro_week_cd,
            primary = ltr("+1") to then(actions.onMicroDone),
        )
    }
}

@Composable
private fun SheetBody(
    icon: ImageVector,
    title: String,
    value: String,
    goal: String?,
    accent: Color,
    week: List<Double?>,
    spoken: List<String?>,
    cdRes: Int,
    primary: Pair<String, () -> Unit>?,
    fromZero: Boolean = true,
    secondary: Pair<String, () -> Unit>? = null,
    /** 009 FR-RX43: a line under the week (the steps detail's walking bar). */
    extra: (@Composable () -> Unit)? = null,
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = accent)
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 8.dp).semantics { heading() },
            )
        }
        val goalText = goal?.let { stringResource(R.string.metric_of_goal, it) }
        val spokenNow = listOfNotNull(stringResource(R.string.tile_sheet_now), value, goalText).joinToString(", ")
        Column(Modifier.semantics(mergeDescendants = true) { contentDescription = spokenNow }) {
            Text(isolate(value), style = MaterialTheme.typography.headlineSmall)
            goalText?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // Not loaded yet / nothing at all → 7 empty days ("none" × 7), never a missing chart.
        val empty = List(app.kalil.core.today.WeekSeries.DAYS) { null }
        WeekSparkline(
            week.ifEmpty { empty },
            spoken.ifEmpty { empty },
            accent,
            cdRes,
            fromZero = fromZero,
            height = 96.dp,
        )
        extra?.invoke()
        primary?.let { (label, onClick) ->
            Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(label) }
        }
        secondary?.let { (label, onClick) ->
            OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(label)
            }
        }
    }
}

/** T461 sample data for previews and screenshots: a week with gaps (no weigh-in, steps not counted). */
object TileSheetSamples {
    val today = TodaySamples.lunchtime.copy(weightWeek = listOf(93.0, null, 92.8, 92.9, null, 92.5, 92.4))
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
    Surface { TileSheetContent(TileSheet.WEIGHT, TileSheetSamples.today, TileSheetSamples.movement) }
}
