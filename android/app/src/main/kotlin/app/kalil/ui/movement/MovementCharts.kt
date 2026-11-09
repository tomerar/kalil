package app.kalil.ui.movement

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.habits.DayMovement
import app.kalil.ui.components.formatNumber
import app.kalil.ui.theme.KalilTheme
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.ColumnCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.decoration.HorizontalLine
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import java.time.format.DateTimeFormatter

/**
 * DR-B03 (ux-flows §5 Workouts): steps per day and quick exercises per day, 7 or 30 days. Every empty chart
 * says in words why it is empty and what fills it (003 P2).
 */
@Composable
internal fun MovementHistory(m: MovementUi) {
    var range by rememberSaveable { mutableIntStateOf(WEEK) }
    val days = m.history.takeLast(range)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(WEEK to R.string.progress_days_7, MONTH to R.string.progress_days_30).forEach { (n, label) ->
            FilterChip(selected = range == n, onClick = { range = n }, label = { Text(stringResource(label)) })
        }
    }
    ChartTitle(R.string.progress_steps_title)
    val known = days.mapNotNull { it.steps }.filter { it > 0 }
    when {
        known.isEmpty() && !m.stepsOn -> Hint(R.string.progress_steps_off)
        known.isEmpty() -> Hint(R.string.progress_steps_none)
        else -> DayBars(
            days = days,
            values = days.map { it.steps ?: 0 },
            color = KalilTheme.data.movement,
            goal = m.stepGoal,
            description = stringResource(
                R.string.progress_steps_cd,
                formatNumber(days.size),
                formatNumber(known.sum() / known.size),
                formatNumber(m.stepGoal),
            ),
            tag = TAG_STEPS,
        )
    }
    ChartTitle(R.string.progress_micro_days_title)
    val micro = days.sumOf { it.microDone }
    if (micro == 0) {
        Hint(R.string.progress_micro_days_none)
    } else {
        DayBars(
            days = days,
            values = days.map { it.microDone },
            color = KalilTheme.data.movementStrong,
            goal = null,
            description = stringResource(
                R.string.progress_micro_days_cd,
                formatNumber(days.size),
                formatNumber(micro),
            ),
            tag = TAG_MICRO,
        )
    }
}

@Composable
private fun ChartTitle(text: Int) =
    Text(stringResource(text), style = MaterialTheme.typography.titleSmall, modifier = Modifier.heightIn(min = 24.dp))

@Composable
private fun Hint(text: Int) = Text(
    stringResource(text),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** One bar per day, oldest on the left; an optional goal line (steps). */
@Composable
private fun DayBars(
    days: List<DayMovement>,
    values: List<Int>,
    color: Color,
    goal: Int?,
    description: String,
    tag: String,
) {
    val model = remember(values) {
        CartesianChartModel(ColumnCartesianLayerModel.build { series(values.indices.toList(), values) })
    }
    val bar = rememberLineComponent(
        fill = Fill(color),
        thickness = if (days.size <= WEEK) WIDE_BAR else NARROW_BAR,
        shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
    )
    val top = maxOf(values.max(), goal ?: 0).toDouble()
    val yRange = remember(top) { CartesianLayerRangeProvider.fixed(minY = 0.0, maxY = top) }
    val locale = LocalConfiguration.current.locales[0]
    val first = days.first().day
    val dates = remember(first, locale) {
        val f = DateTimeFormatter.ofPattern("d/M", locale)
        CartesianValueFormatter { _, x, _ -> first.plusDays(x.toLong()).format(f) }
    }
    val spacing = if (days.size <= WEEK) 1 else WEEK
    val placer = remember(spacing) { HorizontalAxis.ItemPlacer.aligned(spacing = { spacing }) }
    // Counts are whole numbers: no "0.5 exercises" ticks.
    val wholeSteps = remember { VerticalAxis.ItemPlacer.step({ if (goal == null) 1.0 else null }) }
    val goalLine = goal?.let { g ->
        val line = rememberLineComponent(fill = Fill(MaterialTheme.colorScheme.outline), thickness = 1.dp)
        val label = rememberTextComponent(
            style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
        )
        val goalLabel = stringResource(R.string.chart_goal)
        remember(g, line, label, goalLabel) {
            HorizontalLine(y = { g.toDouble() }, line = line, labelComponent = label, label = { goalLabel })
        }
    }
    // Re-audit R-02: time runs left → right in Hebrew too, as in the weight chart.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberColumnCartesianLayer(ColumnCartesianLayer.ColumnProvider.series(bar), rangeProvider = yRange),
                startAxis = VerticalAxis.rememberStart(itemPlacer = wholeSteps),
                bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = dates, itemPlacer = placer),
                decorations = listOfNotNull(goalLine),
            ),
            model = model,
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
            modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp).testTag(tag)
                .semantics { contentDescription = description },
        )
    }
}

internal const val TAG_STEPS = "steps_chart"
internal const val TAG_MICRO = "micro_chart"
private const val WEEK = 7
private const val MONTH = 30
private val WIDE_BAR = 16.dp
private val NARROW_BAR = 5.dp
