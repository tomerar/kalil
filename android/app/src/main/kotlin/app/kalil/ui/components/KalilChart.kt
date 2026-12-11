package app.kalil.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kalil.R
import app.kalil.core.chart.ChartDayKind
import app.kalil.core.chart.ChartPoint
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartSeries
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.LastTrend
import app.kalil.ui.haptics.KalilHaptic
import app.kalil.ui.haptics.rememberKalilHaptics
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.rememberReduceMotion
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.Axis
import com.patrykandpatrick.vico.compose.cartesian.axis.BaseAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.ColumnCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.decoration.Decoration
import com.patrykandpatrick.vico.compose.cartesian.decoration.HorizontalLine
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarkerController
import com.patrykandpatrick.vico.compose.cartesian.marker.Interaction
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Position
import com.patrykandpatrick.vico.compose.common.component.LineComponent
import com.patrykandpatrick.vico.compose.common.component.ShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** 014 FR-G03: how one index of a chart is drawn (the plot's whole vocabulary — tested by SC-G3). */
enum class ChartMark { BAR, BAR_SOFT, CAP, DOT, NONE }

/** 014 FR-G03: the mark of each point. Missing = a dot, never a 0 bar; FASTED = a real 0 (a cap). */
fun chartMarks(points: List<ChartPoint>, topic: ChartTopic): List<ChartMark> = points.map { p ->
    when {
        topic == ChartTopic.WEIGHT -> ChartMark.NONE // the line draws the weight
        p.kind == ChartDayKind.FASTED -> ChartMark.CAP
        p.value == null -> ChartMark.DOT
        p.kind == ChartDayKind.LOGGED -> ChartMark.BAR
        else -> ChartMark.BAR_SOFT // TODAY, PARTIAL, PENDING: 45 %, never in an average
    }
}

/** 014 FR-G03 alphas: soft marks 45 %, the others while a day is selected 30 %. */
internal const val SOFT_ALPHA = 0.45f
internal const val DIM_ALPHA = 0.3f

/** The value a point plots: weight = its trend (the weigh-in is a dot), everything else = its value. */
private fun ChartPoint.plotted(topic: ChartTopic): Double? = if (topic == ChartTopic.WEIGHT) trend else value

/** 014 FR-G02: the value axis — bars from 0, weight on a padded min–max (the goal only when near). */
internal fun chartTicks(
    points: List<ChartPoint>,
    topic: ChartTopic,
    goal: Double?,
    /** 015 FR-D02: the card 4, the full view 5. */
    maxTicks: Int = CARD_TICKS,
    /** 015 FR-D31: the burn line's values — the axis reaches them too. */
    extra: List<Double> = emptyList(),
): List<Double> {
    val values =
        points.mapNotNull { it.plotted(topic) } +
            points.mapNotNull { p -> p.value.takeIf { topic == ChartTopic.WEIGHT } }
    return if (topic == ChartTopic.WEIGHT) {
        val all =
            values +
                listOfNotNull(
                    goal?.takeIf { g ->
                        values.isEmpty() ||
                            g in values.min() - GOAL_NEAR..values.max() + GOAL_NEAR
                    },
                )
        if (all.isEmpty()) listOf(0.0, 1.0) else ChartSeries.ticks(all.min(), all.max(), false, maxTicks)
    } else {
        // A-6: on CALORIES the axis reaches the band's top (1.1 × the goal), so the band is never clipped.
        val top = goal?.let { if (topic == ChartTopic.CALORIES) it * BAND_HIGH else it }
        ChartSeries.ticks(0.0, (values + extra + listOfNotNull(top)).maxOrNull() ?: 0.0, true, maxTicks)
    }
}

private const val GOAL_NEAR = 5.0
private const val CARD_TICKS = 4
internal const val FULL_TICKS = 5

/**
 * 014 T669 `KalilChart` (FR-G01…G03, G05, G06, G08; plan §3.2; A-6, A-12, A-30, A-31): one chart for every topic.
 * The readout above the plot shows the range summary, or the selected day. Time runs left → right with today on the
 * right in both languages (R-02, D-106), the value axis is on the right, the goal line shows today's target.
 * Selection is this composable's own state (A-12): a tap selects, a drag follows the finger with a scrub tick, a tap
 * on the selected day or a range change clears it. ←/→ (older/newer), Home/End and Escape move it from the keyboard;
 * TalkBack reads the summary and offers previous/next day actions.
 */
@Suppress("LongMethod", "LongParameterList", "CyclomaticComplexMethod")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KalilChart(
    topic: ChartTopic,
    range: ChartRange,
    points: List<ChartPoint>,
    goal: Double?,
    /** FR-V41: [ChartSeries.firstWeek] over his stored history (BUG-176) — never decided from [points]. */
    firstWeek: Boolean,
    onRangeChange: (ChartRange) -> Unit,
    modifier: Modifier = Modifier,
    plotHeight: Dp = PLOT_HEIGHT,
    onOpenFull: (() -> Unit)? = null,
    /** Weight only (BUG-181): [ChartSeries.lastTrend] — the readout names it when the range has no trend. */
    lastTrend: LastTrend? = null,
    /** 015 FR-D02, A-28: the full view — up to 5 ticks and the legend row; the card names the band in its readout. */
    fullView: Boolean = false,
    /** 015 FR-D10 (A-22): the full view's zoom window, null = fit; zoom is on only with [onWindowChange]. */
    window: ChartWindow? = null,
    onWindowChange: ((ChartWindow?) -> Unit)? = null,
    /** 015 FR-D11: the landscape full view — the readout and the range chips share one row. */
    wide: Boolean = false,
    /** 015 FR-D14: the spoken summary when the topic has its own (weight: pace and date); null = the generic. */
    summary: String? = null,
    /** 015 FR-D31: the estimated burn per point (aligned with [points]); null = no line. Calories full view only. */
    energy: List<Double?>? = null,
    /** 015 FR-D14: the card's „פתח את הטבלה“ TalkBack action — the full view at „כל הנתונים“; null = none. */
    onOpenTable: (() -> Unit)? = null,
    /** 016 FR-MA77 (A-16, plan §6.1): dose periods behind the line; empty = the 1.9.6 plot, byte-identical. */
    bands: List<ChartBand> = emptyList(),
    /** 016 FR-MA77: ▲ on the time axis at each of these days; empty = none. */
    marks: List<LocalDate> = emptyList(),
    /** 016 A-16: the points start at this day of the caller's (no range chips, no zoom); null = the range chips. */
    customFrom: LocalDate? = null,
    /** 016 A-16: the readout while no day is selected (a selected day keeps the topic's); null = the topic readout. */
    readout: (@Composable () -> Unit)? = null,
) {
    // FR-G05: a new range, or a window that moved (a new day), clears the selection — never another date (BUG-168).
    var selected by rememberSaveable(range, points.size, points.firstOrNull()?.start?.toString()) {
        mutableStateOf<Int?>(null)
    }
    val haptics = rememberKalilHaptics()
    val select: (Int?) -> Unit = { i ->
        val clamped = i?.coerceIn(0, points.lastIndex)
        if (clamped != selected) {
            if (clamped != null) haptics.perform(KalilHaptic.SEGMENT_FREQUENT_TICK)
            selected = clamped
        }
    }
    // A-7, A-40: WEEK never zooms; the window changes the plot only — readout, tiles and table keep the whole range.
    val minCount = ChartWindow.minCount(daily = points.all { it.start == it.end })
    val zoomable =
        customFrom == null && onWindowChange != null && range != ChartRange.WEEK && points.size > minCount
    val zoom = window?.clampedTo(points.size)?.takeIf { zoomable && !it.isFit(points.size) }
    val rangeControls: @Composable (Modifier) -> Unit = { m ->
        Row(m, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { RangeRow(range, onRangeChange) }
            // FR-D10: „הכל“ at the end of the range row while zoomed.
            if (zoom != null && onWindowChange != null) {
                AssistChip(
                    onClick = { onWindowChange(null) },
                    label = { Text(stringResource(R.string.chart_all)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag(ALL_TAG),
                )
            }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(if (wide) 16.dp else 0.dp),
        ) {
            val bandLine = !fullView && topic == ChartTopic.CALORIES && goal != null
            if (readout != null && selected == null) {
                Box(Modifier.weight(1f).heightIn(min = 72.dp)) { readout() }
            } else {
                ChartReadout(topic, range, points, goal, selected, firstWeek, lastTrend, bandLine, Modifier.weight(1f))
            }
            if (wide) rangeControls(Modifier.weight(1f))
            if (onOpenFull != null) {
                FilledTonalIconButton(onClick = onOpenFull, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.OpenInFull, contentDescription = stringResource(R.string.chart_full_open))
                }
            }
        }
        if (!wide && customFrom == null) rangeControls(Modifier)
        if (points.any { it.plotted(topic) != null || it.kind == ChartDayKind.FASTED }) {
            val interaction = remember { MutableInteractionSource() }
            val focused by interaction.collectIsFocusedAsState()
            val last = points.lastIndex
            val older = { select(((selected ?: (last + 1)) - 1).coerceAtLeast(0)) }
            val newer = { select(((selected ?: -1) + 1).coerceAtMost(last)) }
            val readout = readoutText(topic, range, points, goal, null, firstWeek, lastTrend)
            val day = selected?.let { readoutText(topic, range, points, goal, it) }
            val locale = LocalConfiguration.current.locales[0]
            val a11y = summary ?: chartA11y(topic, range, points, goal, readout.number)
            val prev = stringResource(R.string.day_prev)
            val next = stringResource(R.string.day_next)
            val zoomWord = stringResource(R.string.chart_zoom_cd)
            val allWord = stringResource(R.string.chart_all)
            val tableWord = stringResource(R.string.chart_open_table)
            val ring = MaterialTheme.colorScheme.primary
            val geometry = remember { PlotGeometry() }
            val zoomTarget = if (zoomable && onWindowChange != null) {
                val windowState = rememberUpdatedState(zoom)
                val changeState = rememberUpdatedState(onWindowChange)
                val selectedState = rememberUpdatedState(selected)
                val selectState = rememberUpdatedState(select)
                remember(points.size, minCount, geometry, haptics) {
                    ZoomTarget(
                        points.size,
                        minCount,
                        windowState,
                        changeState,
                        selectedState,
                        selectState,
                        geometry,
                        haptics,
                    )
                }
            } else {
                null
            }
            // The burn over the window's slice: the plot draws it, the legend names it (DS-4).
            val burn = energy?.takeIf { it.size == points.size }
                ?.let { e -> zoom?.let { e.subList(it.start, it.end + 1) } ?: e }
            Box(
                Modifier
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.DirectionLeft -> older().let { true }
                            Key.DirectionRight -> newer().let { true }
                            Key.MoveHome -> select(0).let { true }
                            Key.MoveEnd -> select(last).let { true }
                            Key.Escape -> (selected != null).also { select(null) }
                            else -> false
                        }
                    }
                    .focusable(interactionSource = interaction)
                    .then(if (focused) Modifier.border(2.dp, ring, RoundedCornerShape(12.dp)) else Modifier)
                    .semantics {
                        contentDescription = a11y
                        // A-8: zoomed adds „בתצוגה מוגדלת“ and the „הכל“ action — never a gesture hint.
                        val state = listOfNotNull(
                            zoomWord.takeIf { zoom != null },
                            day?.let { d ->
                                listOfNotNull(
                                    d.label,
                                    d.number?.let { "${formatValue(it, topic, locale)} ${d.unit.orEmpty()}" },
                                    d.detail,
                                ).joinToString(". ")
                            },
                        )
                        if (state.isNotEmpty()) stateDescription = state.joinToString(". ")
                        customActions = listOfNotNull(
                            CustomAccessibilityAction(prev) { older().let { true } },
                            CustomAccessibilityAction(next) { newer().let { true } },
                            onWindowChange?.takeIf { zoom != null }?.let { reset ->
                                CustomAccessibilityAction(allWord) { reset(null).let { true } }
                            },
                            onOpenTable?.let { open -> CustomAccessibilityAction(tableWord) { open().let { true } } },
                        )
                    }
                    .then(zoomTarget?.let { Modifier.chartZoom(it) } ?: Modifier)
                    .testTag(CHART_TAG),
            ) {
                val maxTicks = if (fullView) FULL_TICKS else CARD_TICKS
                // The plot draws the window's slice; selection stays a full-series index (A-22).
                val offset = zoom?.start ?: 0
                val shown = zoom?.let { points.subList(it.start, it.end + 1) } ?: points
                ChartPlot(
                    topic,
                    range,
                    shown,
                    goal,
                    selected?.minus(offset)?.takeIf { it in shown.indices },
                    { i -> select(i?.plus(offset)) },
                    plotHeight,
                    maxTicks,
                    PlotZoom(zoomed = zoom != null, endsToday = zoom == null || zoom.end == points.lastIndex, geometry),
                    burn,
                    bands = bands,
                    doseMarks = marks,
                )
            }
            if (fullView && topic == ChartTopic.CALORIES && goal != null) {
                ChartLegend(burn = burn?.any { it != null } == true)
            }
        }
    }
}

/**
 * 015 FR-D14 (A-13): the spoken summary of a bar chart — topic, range, average, lowest, highest, the latest day's value
 * and the target (MICRO and a chart with no goal: without the target). [average] is the readout's (none in the first
 * week).
 */
@Composable
private fun chartA11y(
    topic: ChartTopic,
    range: ChartRange,
    points: List<ChartPoint>,
    goal: Double?,
    average: Double?,
): String {
    val locale = LocalConfiguration.current.locales[0]
    val unit = unitOf(topic)

    fun v(x: Double?) = x?.let { formatValue(it, topic, locale) + (unit?.let { u -> " $u" } ?: "") } ?: "—"
    val s = ChartSeries.summary(points, okRule(topic))
    val latest = points.flatMap { it.days.ifEmpty { listOf(it) } }.lastOrNull { it.value != null }?.value
    val name = stringResource(topicLabelRes(topic))
    val span = stringResource(rangeTextRes(range))
    return if (goal == null || topic == ChartTopic.MICRO) {
        stringResource(R.string.chart_a11y_nogoal, name, span, v(average), v(s.min), v(s.max), v(latest))
    } else {
        stringResource(R.string.chart_a11y_full, name, span, v(average), v(s.min), v(s.max), v(latest), v(goal))
    }
}

/**
 * 015 A-28: under the CALORIES full-view plot — the goal line, the ±10 % band and (DS-4, A-62) the estimated burn when
 * its line is drawn, each with its drawn swatch.
 */
@Composable
private fun ChartLegend(burn: Boolean) {
    val ink = MaterialTheme.colorScheme.onSurface
    val band = KalilTheme.area.food.container.copy(alpha = BAND_ALPHA)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val burnTone = KalilTheme.area.food.text
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LegendItem(stringResource(R.string.axis_goal), muted) {
            Box(Modifier.size(width = 16.dp, height = 1.5.dp).background(ink.copy(alpha = 0.55f)))
        }
        LegendItem(stringResource(R.string.chart_band), muted) {
            Box(Modifier.size(width = 16.dp, height = 10.dp).background(band, RoundedCornerShape(2.dp)))
        }
        if (burn) {
            LegendItem(stringResource(R.string.legend_burn), muted, Modifier.testTag(LEGEND_BURN_TAG)) {
                // The line's own dash: 1.5 dp, 4 on / 4 off.
                androidx.compose.foundation.Canvas(Modifier.size(width = 16.dp, height = 2.dp)) {
                    drawLine(
                        burnTone,
                        androidx.compose.ui.geometry.Offset(0f, size.height / 2),
                        androidx.compose.ui.geometry.Offset(size.width, size.height / 2),
                        strokeWidth = ENERGY_STROKE.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect
                            .dashPathEffect(floatArrayOf(ENERGY_DASH.toPx(), ENERGY_DASH.toPx())),
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendItem(text: String, color: Color, modifier: Modifier = Modifier, swatch: @Composable () -> Unit) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        swatch()
        Text(text, fontSize = 12.sp, color = color)
    }
}

@Suppress("LongMethod", "CyclomaticComplexMethod", "LongParameterList")
@Composable
internal fun ChartPlot(
    topic: ChartTopic,
    range: ChartRange,
    points: List<ChartPoint>,
    goal: Double?,
    selected: Int?,
    select: (Int?) -> Unit,
    plotHeight: Dp,
    maxTicks: Int,
    zoom: PlotZoom,
    energy: List<Double?>?,
    /** 015 FR-D33: the pair's upper plot has no time labels (the lower one carries them). */
    timeAxis: Boolean = true,
    /** 015 FR-D33: both plots of the pair reserve the same value-axis width, so their days line up. */
    axisSize: BaseAxis.Size = BaseAxis.Size.Auto(),
    /** 015 FR-D33: the pair's calories plot draws no band. */
    showBand: Boolean = true,
    /** 016 FR-MA77: dose periods behind the plot and ▲ dose days on its base (plan §6.1). */
    bands: List<ChartBand> = emptyList(),
    doseMarks: List<LocalDate> = emptyList(),
) {
    val reduced = rememberReduceMotion()
    val n = points.size
    val ticks = remember(points, topic, goal, maxTicks, energy) {
        chartTicks(points, topic, goal, maxTicks, energy.orEmpty().filterNotNull())
    }
    val marks = remember(points, topic) { chartMarks(points, topic) }
    // FR-G08 (A-12): bars grow from the base, staggered left → right; the line draws in. Value spring (A-30), never
    // overshoots; reduce motion → everything at once. Only entering or a new range / topic grows — a saved value (a
    // cup, a step sync) moves its own bar and leaves the others standing (BUG-162).
    val grow = remember(topic, range) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(grow, reduced) { if (reduced) grow.snapTo(1f) else grow.animateTo(1f, KalilMotion.value()) }
    val accent = topicColor(topic)
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val hairline = MaterialTheme.colorScheme.outlineVariant
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val locale = LocalConfiguration.current.locales[0]
    val todayWord = stringResource(R.string.nav_today)
    val goalWord = stringResource(R.string.axis_goal)
    val selectedState = rememberUpdatedState(selected)
    val selectState = rememberUpdatedState(select)
    // A-12: Vico shows the marker only while the finger is down; the selection is ours and stays after it lifts.
    val listener = remember { SelectListener(selectedState, selectState) }
    val dot = rememberShapeComponent(fill = Fill(muted.copy(alpha = 0.5f)), shape = CircleShape)
    val crosshair = rememberLineComponent(fill = Fill(ink.copy(alpha = 0.55f)), thickness = 1.dp)
    val cap = rememberShapeComponent(fill = Fill(accent), shape = androidx.compose.ui.graphics.RectangleShape)
    val plotMarks = remember(marks, dot, cap, crosshair, topic) {
        PlotMarks(marks, selectedState, dot, cap, crosshair, topic == ChartTopic.WEIGHT)
    }
    val goalLine = goal?.takeIf { g -> g in ticks.first()..ticks.last() }?.let { g ->
        val line = rememberLineComponent(fill = Fill(ink.copy(alpha = 0.55f)), thickness = 1.5.dp)
        val label = rememberTextComponent(
            style = KalilTheme.type.axis.copy(color = ink, fontWeight = FontWeight.Bold),
            margins = com.patrykandpatrick.vico.compose.common.Insets(end = 8.dp, top = 2.dp, bottom = 2.dp),
            padding = com.patrykandpatrick.vico.compose.common.Insets(start = 4.dp, end = 4.dp),
            // Readable where the label has to sit over a bar (the line near the top of the plot).
            background = rememberShapeComponent(
                fill = Fill(MaterialTheme.colorScheme.background),
                shape = RoundedCornerShape(4.dp),
            ),
        )
        val text = "$goalWord ${axisNumber(g, ticks, locale)}"
        remember(g, line, label, text) {
            HorizontalLine(
                y = { g },
                line = line,
                labelComponent = label,
                label = { text },
                horizontalLabelPosition = Position.Horizontal.End,
                verticalLabelPosition = Position.Vertical.Top,
                verticalAxisPosition = Axis.Position.Vertical.End,
            )
        }
    }
    // 015 FR-D31 (A-26, A-27): the estimated burn — a dashed step line over the bars, with a halo in the page colour so
    // it reads where it crosses a bar. DS-5 (A-53): its label beside today's end, under the line (the goal label sits
    // over its own line), with the last visible day's estimate in the tile's rounding.
    val energyTone = KalilTheme.area.food.text
    val energyLabel = rememberTextComponent(
        style = KalilTheme.type.axis.copy(color = energyTone, fontWeight = FontWeight.Bold),
        margins = com.patrykandpatrick.vico.compose.common.Insets(end = 4.dp, top = 2.dp),
        padding = com.patrykandpatrick.vico.compose.common.Insets(start = 4.dp, end = 4.dp),
        background = rememberShapeComponent(
            fill = Fill(MaterialTheme.colorScheme.background),
            shape = RoundedCornerShape(4.dp),
        ),
    )
    val energyText = energy?.lastOrNull { it != null }
        ?.let { stringResource(R.string.energy_line, ltr(String.format(locale, "%,d", Math.round(it)))) }
    val halo = MaterialTheme.colorScheme.background
    val energyLine = remember(energy, energyText, energyLabel, energyTone, halo) {
        energy?.takeIf { e -> e.any { it != null } }
            ?.let { EnergyDecoration(it, energyText.orEmpty(), energyLabel, energyTone, halo) }
    }
    val axisLabel = rememberTextComponent(style = KalilTheme.type.axis.copy(color = muted))
    // 015 FR-D02 (A-17): guidelines at 50 %; the time-axis line (the base) stays whole.
    val grid = rememberLineComponent(fill = Fill(hairline.copy(alpha = GRID_ALPHA)), thickness = 1.dp)
    val baseLine = rememberLineComponent(fill = Fill(hairline), thickness = 1.dp)
    // 015 FR-D04 (A-24): the calorie target band, under the grid and the bars.
    val bandBox = rememberShapeComponent(fill = Fill(KalilTheme.area.food.container.copy(alpha = BAND_ALPHA)))
    val band = remember(goal, topic, bandBox, showBand) {
        goal?.takeIf { topic == ChartTopic.CALORIES && showBand }
            ?.let { g -> BandDecoration(g * BAND_LOW, g * BAND_HIGH, bandBox) }
    }
    val goalOnAxis = goal?.takeIf { g -> g in ticks.first()..ticks.last() }
    val valueFormatter = remember(ticks, locale) {
        CartesianValueFormatter { _, v, _ -> axisNumber(v, ticks, locale) }
    }
    val step = ticks[1] - ticks[0]
    // BUG-200: the value labels keep a gap from the plot, so today's x label („היום“) never touches the lowest one.
    val valueLabel = rememberTextComponent(
        style = KalilTheme.type.axis.copy(color = muted),
        margins = com.patrykandpatrick.vico.compose.common.Insets(start = VALUE_LABEL_GAP),
    )
    // 015 FR-D03 (A-25): the unit above the axis, upright, in the axis label's muted 12 sp.
    val unit = axisUnitOf(topic)
    val unitTitle = rememberTextComponent(style = KalilTheme.type.axis.copy(color = muted))
    val endAxis = VerticalAxis.rememberEnd(
        line = null,
        label = valueLabel,
        valueFormatter = valueFormatter,
        tick = null,
        guideline = grid,
        itemPlacer = remember(step, goalOnAxis) {
            ClearOfGoal(VerticalAxis.ItemPlacer.step({ step }, false), goalOnAxis)
        },
        titleComponent = unitTitle,
        title = remember(unit) { { _: ExtraStore -> unit } },
        titlePosition = com.patrykandpatrick.vico.compose.cartesian.axis.BaseAxis.TitlePosition.End,
        size = axisSize,
    )
    // 015 FR-D13, A-32: zoomed, about 4 labels over the window (at least 3 in 7 slots); daily points by date.
    val spacing = if (zoom.zoomed) (n + ZOOM_LABELS - 1) / ZOOM_LABELS else labelSpacing(range)
    val dailyPoints = points.all { it.start == it.end }
    val labelRange = if (zoom.zoomed && dailyPoints && range == ChartRange.YEAR) ChartRange.MONTH else range
    val timeFormatter = remember(points, labelRange, locale, todayWord, zoom.endsToday) {
        CartesianValueFormatter { _, x, _ ->
            val i = x.plotIndex() ?: -1
            val today = i == points.lastIndex && zoom.endsToday
            points.getOrNull(i)?.let { timeLabel(it, today, labelRange, locale, todayWord) } ?: ""
        }
    }
    val bottomAxis = HorizontalAxis.rememberBottom(
        line = baseLine,
        label = axisLabel,
        valueFormatter = timeFormatter,
        tick = null,
        guideline = null,
        itemPlacer = remember(spacing, n, points, range, zoom.zoomed) {
            // Labels count back from today; one closer to the plot's start than half a step would be cut („10.…“),
            // so it is left out.
            val first = (n - 1) % spacing
            val aligned = HorizontalAxis.ItemPlacer.aligned(spacing = { spacing }, offset = { first })
            val skip = if (first < spacing / 2) first else -1
            val daily = dailyLabelIndices(points, range).takeUnless { zoom.zoomed }?.map { it.toDouble() }
            object : HorizontalAxis.ItemPlacer by aligned {
                // T684 (BUG-151): Vico thins the labels only when the widest is wider than their spacing, so at 200 %
                // a spacing just wider than „17.10“ drew the month's dates edge to edge („17.1024.10…“). Every label is
                // measured, and the thinning keeps a gap between neighbours.
                override fun getWidthMeasurementLabelValues(
                    context: com.patrykandpatrick.vico.compose.cartesian.CartesianMeasuringContext,
                    layerDimensions: com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerDimensions,
                    fullXRange: ClosedFloatingPointRange<Double>,
                ): List<Double> = (0 until n).map { it.toDouble() }

                override fun getLabelValues(
                    context: CartesianDrawingContext,
                    visibleXRange: ClosedFloatingPointRange<Double>,
                    fullXRange: ClosedFloatingPointRange<Double>,
                    maxLabelWidth: Float,
                ): List<Double> = daily ?: aligned.getLabelValues(
                    context,
                    visibleXRange,
                    fullXRange,
                    maxLabelWidth + with(context.density) { LABEL_GAP.toPx() },
                )
                    .filter { it.plotIndex() != skip }
            }
        },
    )
    val rangeProvider = remember(n, ticks) {
        CartesianLayerRangeProvider.fixed(
            minX = 0.0,
            maxX = (n - 1).toDouble(),
            minY = ticks.first(),
            maxY = ticks.last(),
        )
    }
    val noMarker = remember { object : CartesianMarker {} }
    // Spike (A-12): show-on-press selects and follows a sideways drag, but with consumeMoveEvents = true it also eats a
    // vertical drag (Vico reads the flag once). The scrub leaves the moves unconsumed and drops a drag that goes
    // vertical first, so the page scrolls and the selection stays where it was.
    val pressShow = CartesianMarkerController.rememberShowOnPress(consumeMoveEvents = true)
    val scrub = remember(pressShow) { ScrubController(pressShow) }
    scrub.zoomed = zoom.zoomed
    val density = LocalDensity.current
    val med = KalilTheme.area.med
    val bandLabel = rememberTextComponent(
        style = KalilTheme.type.axis.copy(color = med.text, fontWeight = FontWeight.Bold),
        margins = com.patrykandpatrick.vico.compose.common.Insets(start = 6.dp, top = 4.dp),
    )
    val doseBands = remember(bands, points, med.container, med.accent, bandLabel) {
        bands.takeIf { it.isNotEmpty() }?.let {
            DoseBandDecoration(bandSpans(points, it), med.container, bandLabel, med.accent)
        }
    }
    val doseTicks = remember(doseMarks, points, med.accent) {
        doseMarks.takeIf { it.isNotEmpty() }?.let { DoseTickDecoration(markIndices(points, it), med.accent) }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val slot = maxWidth / n.coerceAtLeast(1)
        val thickness = minOf(MAX_BAR, slot * BAR_SHARE)
        val layers = if (topic == ChartTopic.WEIGHT) {
            val trendLine = LineCartesianLayer.rememberLine(
                fill = remember(accent) { LineCartesianLayer.LineFill.single(Fill(accent)) },
                stroke = LineCartesianLayer.LineStroke.Continuous(thickness = 2.5.dp),
            )
            // O-2 (BUG-174): every weigh-in is data — a solid accent 6 dp dot in a card-coloured ring (was 35 %).
            val weighInDot = rememberShapeComponent(
                fill = Fill(accent),
                shape = CircleShape,
                strokeFill = Fill(card),
                strokeThickness = WEIGH_IN_RING,
            )
            val dots = LineCartesianLayer.rememberLine(
                fill = remember { LineCartesianLayer.LineFill.single(Fill(Color.Transparent)) },
                pointProvider = remember(weighInDot) {
                    EmptyHides(LineCartesianLayer.Point(weighInDot, size = WEIGH_IN_DOT + WEIGH_IN_RING * 2))
                }.also { it.empty = !hasWeighInDots(points, range) },
            )
            val ring = rememberShapeComponent(
                fill = Fill(accent),
                shape = CircleShape,
                strokeFill = Fill(card),
                strokeThickness = 2.dp,
            )
            val todayPoint = LineCartesianLayer.rememberLine(
                fill = remember { LineCartesianLayer.LineFill.single(Fill(Color.Transparent)) },
                pointProvider = remember(ring) { EmptyHides(LineCartesianLayer.Point(ring, size = 10.dp)) }
                    .also { it.empty = !hasTodayRing(points, zoom.endsToday) },
            )
            // Every day is a marker target (an invisible series at the axis minimum), so any day can be selected.
            val anchors = LineCartesianLayer.rememberLine(
                fill = remember { LineCartesianLayer.LineFill.single(Fill(Color.Transparent)) },
            )
            listOf(
                rememberLineCartesianLayer(
                    LineCartesianLayer.LineProvider.series(listOf(trendLine, dots, todayPoint, anchors)),
                    rangeProvider = rangeProvider,
                    verticalAxisPosition = Axis.Position.Vertical.End,
                ),
            )
        } else {
            val shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
            val full = rememberLineComponent(fill = Fill(accent), thickness = thickness, shape = shape)
            val provider = remember(full, marks) { BarProvider(full, marks, selectedState) }
            listOf(
                rememberColumnCartesianLayer(
                    columnProvider = provider,
                    rangeProvider = rangeProvider,
                    verticalAxisPosition = Axis.Position.Vertical.End,
                ),
            )
        }
        val model = remember(points, topic, grow.value, ticks, range, zoom.endsToday) {
            buildModel(points, topic, grow.value, ticks.first(), range, zoom.endsToday)
        }
        val capHeight = with(density) { CAP.toPx() }
        val dotSize = with(density) { DOT.toPx() }
        val barPx = with(density) { thickness.toPx() }
        val decorations = remember(
            band,
            goalLine,
            energyLine,
            plotMarks,
            capHeight,
            dotSize,
            barPx,
            zoom.geometry,
            doseBands,
            doseTicks,
        ) {
            // 015 FR-D05: the crosshair on every topic, last (over the bars).
            listOfNotNull(
                GeometryProbe(zoom.geometry),
                doseBands,
                band,
                goalLine,
                energyLine,
                plotMarks.decoration(capHeight, dotSize, barPx),
                doseTicks,
                plotMarks.crosshairDecoration,
            )
        }
        val xStep = remember { { _: CartesianChartModel -> 1.0 } }
        // R-02 (D-106): the chart is LTR inside RTL screens — time runs left → right, today on the right.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            CartesianChartHost(
                chart = rememberCartesianChart(
                    *layers.toTypedArray(),
                    endAxis = endAxis,
                    bottomAxis = bottomAxis.takeIf { timeAxis },
                    marker = noMarker,
                    markerVisibilityListener = listener,
                    decorations = decorations,
                    getXStep = xStep,
                    markerController = scrub,
                ),
                model = model,
                scrollState = rememberVicoScrollState(scrollEnabled = false),
                zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(plotHeight + if (timeAxis) LABEL_BAND else 0.dp)
                    .testTag(PLOT_TAG),
            )
        }
    }
}

/**
 * FR-G05: the press-and-drag scrub. A press shows the day under the finger; a drag that goes sideways keeps the
 * moves (the selection follows the finger); a drag that goes up or down first is left to the page's scroll.
 */
internal class ScrubController(private val inner: CartesianMarkerController) : CartesianMarkerController {
    private var startX = 0f
    private var startY = 0f
    private var direction = 0 // 0 = not decided, 1 = sideways, -1 = vertical

    /** 015 A-22: zoomed, the full view's own gestures select, scrub and pan ([chartZoom]); Vico takes none. */
    var zoomed = false

    /** Vico reads this once, at composition: the moves stay with the page, so a vertical drag can scroll it. */
    override val consumeMoveEvents: Boolean = false

    override fun shouldAcceptInteraction(interaction: Interaction, targets: List<CartesianMarker.Target>): Boolean {
        if (zoomed) return false
        when (interaction) {
            is Interaction.Press -> {
                startX = interaction.point.x
                startY = interaction.point.y
                direction = 0
            }
            is Interaction.Move -> if (direction == 0) direction = decide(interaction.point.x, interaction.point.y)
            else -> Unit
        }
        if (interaction is Interaction.Move && direction < 0) return false
        return inner.shouldAcceptInteraction(interaction, targets)
    }

    /** 0 until the finger moved past the slop; then sideways (1) or vertical (-1), by the larger move. */
    private fun decide(x: Float, y: Float): Int {
        val dx = kotlin.math.abs(x - startX)
        val dy = kotlin.math.abs(y - startY)
        return when {
            dx <= SLOP && dy <= SLOP -> 0
            dx >= dy -> 1
            else -> -1
        }
    }

    override fun shouldShowMarker(interaction: Interaction, targets: List<CartesianMarker.Target>): Boolean =
        inner.shouldShowMarker(interaction, targets)

    private companion object {
        const val SLOP = 8f
    }
}

/** A-12: per-column colour — soft marks at 45 %, every other column at 30 % while a day is selected. */
private class BarProvider(
    private val full: LineComponent,
    private val marks: List<ChartMark>,
    /** A-12: read while drawing, so a new selection redraws without a new chart or model (no re-animation). */
    private val selection: androidx.compose.runtime.State<Int?>,
) : ColumnCartesianLayer.ColumnProvider {
    private val cache = HashMap<Float, LineComponent>()

    private fun withAlpha(alpha: Float): LineComponent =
        if (alpha >= 1f) full else cache.getOrPut(alpha) { full.copy(fill = Fill(full.fill.color.copy(alpha = alpha))) }

    override fun getColumn(
        entry: ColumnCartesianLayerModel.Entry,
        seriesIndex: Int,
        extraStore: ExtraStore,
    ): LineComponent {
        val i = entry.x.plotIndex() ?: -1
        val soft = marks.getOrNull(i) == ChartMark.BAR_SOFT
        var alpha = if (soft) SOFT_ALPHA else 1f
        val selected = selection.value
        if (selected != null && selected != i) alpha *= DIM_ALPHA
        return withAlpha(alpha)
    }

    override fun getWidestSeriesColumn(seriesIndex: Int, extraStore: ExtraStore): LineComponent = full
}

/** The marks Vico has no layer for: the missing-day dot, the FASTED cap and the crosshair (A-12, FR-D05). */
private class PlotMarks(
    private val marks: List<ChartMark>,
    private val selection: androidx.compose.runtime.State<Int?>,
    private val dot: ShapeComponent,
    private val cap: ShapeComponent,
    crosshair: LineComponent,
    private val line: Boolean,
) {
    /**
     * 015 FR-D05: a decoration, not a Vico persistent marker — Vico updates `persistentMarkers` while measuring, and on
     * bar topics it drew no crosshair after a tap (T706 test). The selection is read here, while drawing.
     */
    val crosshairDecoration: Decoration = object : Decoration {
        override fun drawOverLayers(context: CartesianDrawingContext) {
            val i = selection.value ?: return
            val x = canvasX(context, i)
            crosshair.drawVertical(context, x, context.layerBounds.top, context.layerBounds.bottom)
        }
    }

    fun decoration(capHeight: Float, dotSize: Float, barWidth: Float): Decoration? {
        if (line || marks.none { it == ChartMark.DOT || it == ChartMark.CAP }) return null
        return object : Decoration {
            override fun drawOverLayers(context: CartesianDrawingContext) {
                val bottom = context.layerBounds.bottom
                val selected = selection.value
                marks.forEachIndexed { i, mark ->
                    val x = canvasX(context, i)
                    val alpha = if (selected != null && selected != i) DIM_ALPHA else 1f
                    when (mark) {
                        ChartMark.DOT -> dot.draw(context, x - dotSize / 2, bottom - dotSize, x + dotSize / 2, bottom)
                        ChartMark.CAP -> {
                            val c = if (alpha >= 1f) cap else cap.copy(fill = Fill(cap.fill.color.copy(alpha = alpha)))
                            c.draw(context, x - barWidth / 2, bottom - capHeight, x + barWidth / 2, bottom)
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}

/**
 * 015 FR-D04 (A-24): the calorie target band. Under the layers — Vico's `HorizontalBox` draws over them and would
 * tint the bars; underlays are drawn before the guidelines too.
 */
private class BandDecoration(
    private val low: Double,
    private val high: Double,
    private val box: ShapeComponent,
) : Decoration {
    override fun drawUnderLayers(context: CartesianDrawingContext) {
        val b = context.layerBounds
        val top = canvasY(context, high).coerceIn(b.top, b.bottom)
        val bottom = canvasY(context, low).coerceIn(b.top, b.bottom)
        if (bottom > top) box.draw(context, b.left, top, b.right, bottom)
    }
}

/** 015 FR-D10: how the plot's slice sits in the series, and where the gestures read the slot geometry. */
internal class PlotZoom(val zoomed: Boolean, val endsToday: Boolean, val geometry: PlotGeometry)

/**
 * 015 FR-D31 (A-26): the estimated burn as a dashed step line — each slot flat at its value, a vertical join where the
 * weekly estimate changes, no points; a gap where there is none. Drawn twice: a wide halo in [halo], then the dash.
 */
private class EnergyDecoration(
    private val values: List<Double?>,
    private val label: String,
    private val labelComponent: com.patrykandpatrick.vico.compose.common.component.TextComponent,
    private val tone: Color,
    private val halo: Color,
) : Decoration {
    override fun drawOverLayers(context: CartesianDrawingContext) {
        val half = context.layerDimensions.xSpacing / 2
        val b = context.layerBounds
        val path = androidx.compose.ui.graphics.Path()
        var open = false
        values.forEachIndexed { i, v ->
            if (v == null) {
                open = false
                return@forEachIndexed
            }
            val x = canvasX(context, i)
            val y = canvasY(context, v).coerceIn(b.top, b.bottom)
            val left = (x - half).coerceIn(b.left, b.right)
            if (open) path.lineTo(left, y) else path.moveTo(left, y)
            path.lineTo((x + half).coerceIn(b.left, b.right), y)
            open = true
        }
        val px = { d: androidx.compose.ui.unit.Dp -> with(context.density) { d.toPx() } }
        val dash = androidx.compose.ui.graphics.PathEffect
            .dashPathEffect(floatArrayOf(px(ENERGY_DASH), px(ENERGY_DASH)))

        fun stroke(color: Color, width: Float) = androidx.compose.ui.graphics.Paint().apply {
            this.color = color
            style = androidx.compose.ui.graphics.PaintingStyle.Stroke
            strokeWidth = width
            pathEffect = dash
        }
        context.canvas.drawPath(path, stroke(halo, px(ENERGY_HALO)))
        context.canvas.drawPath(path, stroke(tone, px(ENERGY_STROKE)))
        val last = values.lastOrNull { it != null } ?: return
        labelComponent.draw(
            context,
            label,
            b.right,
            canvasY(context, last).coerceIn(b.top, b.bottom),
            Position.Horizontal.Start,
            Position.Vertical.Bottom,
        )
    }

    override fun equals(other: Any?): Boolean =
        other is EnergyDecoration &&
            other.values == values &&
            other.label == label &&
            other.tone == tone &&
            other.halo == halo

    override fun hashCode(): Int = values.hashCode() * 31 + label.hashCode()
}

private val ENERGY_DASH = 4.dp
private val ENERGY_STROKE = 1.5.dp
private val ENERGY_HALO = 5.5.dp

/** 015 FR-D10: copies Vico's slot geometry into [geometry] on every draw, for the zoom gestures. */
private class GeometryProbe(private val geometry: PlotGeometry) : Decoration {
    override fun drawUnderLayers(context: CartesianDrawingContext) {
        geometry.x0 = canvasX(context, 0)
        geometry.spacing = context.layerDimensions.xSpacing.coerceAtLeast(1f)
    }

    // One probe per geometry: Vico compares decorations when the chart is rebuilt.
    override fun equals(other: Any?): Boolean = other is GeometryProbe && other.geometry === geometry

    override fun hashCode(): Int = System.identityHashCode(geometry)
}

/** 015 FR-D02 (A-25): no guideline within 8 dp of the goal line, so the goal never sits on one; the label stays. */
private class ClearOfGoal(
    private val base: VerticalAxis.ItemPlacer,
    private val goal: Double?,
) : VerticalAxis.ItemPlacer by base {
    override fun getLineValues(
        context: CartesianDrawingContext,
        axisHeight: Float,
        maxLabelHeight: Float,
        axisPosition: Axis.Position.Vertical,
    ): List<Double>? {
        val labels = base.getLabelValues(context, axisHeight, maxLabelHeight, axisPosition)
        if (goal == null) return labels
        val r = context.ranges.getYRange(axisPosition)
        val pxPerUnit = context.layerBounds.height / r.length.toFloat()
        return clearOfGoal(labels, goal, pxPerUnit, with(context.density) { GOAL_CLEAR.toPx() })
    }
}

/** 015 FR-D02: the guideline values at least [clearPx] from [goal] (y is linear in the value). */
internal fun clearOfGoal(values: List<Double>, goal: Double, pxPerUnit: Float, clearPx: Float): List<Double> =
    values.filter { kotlin.math.abs(it - goal) * pxPerUnit >= clearPx }

/** 015 FR-D03: the axis unit — counts get a word too („צעדים“, „פעמים“). */
@Composable
private fun axisUnitOf(topic: ChartTopic): String = when (topic) {
    ChartTopic.STEPS -> stringResource(R.string.unit_steps)
    ChartTopic.MICRO -> stringResource(R.string.unit_times)
    else -> unitOf(topic).orEmpty()
}

/** 015 T703 (FR-D07): models built so far; a test proves a scrub, a selection or a pan builds none. */
internal var modelBuilds = 0

/** BUG-206: the weigh-in dots — never on YEAR (FR-G04), and none when the range has none. */
internal fun hasWeighInDots(points: List<ChartPoint>, range: ChartRange): Boolean =
    range != ChartRange.YEAR && points.any { it.value != null }

/** BUG-206: the ring on today's trend — only when the plot ends today and today has a trend. */
internal fun hasTodayRing(points: List<ChartPoint>, endsToday: Boolean): Boolean =
    endsToday && points.lastOrNull()?.trend != null

/**
 * BUG-206: a line series needs at least one entry, so an empty one is a placeholder at the axis minimum — and
 * [LineCartesianLayer.PointProvider.single] drew it, a dot that looked like a weigh-in at the bottom left. This one
 * draws nothing while [empty].
 */
private class EmptyHides(private val point: LineCartesianLayer.Point) : LineCartesianLayer.PointProvider {
    var empty = false

    override fun getPoint(
        entry: com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel.Entry,
        seriesIndex: Int,
        extraStore: ExtraStore,
    ): LineCartesianLayer.Point? = point.takeUnless { empty }

    override fun getLargestPoint(extraStore: ExtraStore): LineCartesianLayer.Point = point
}

/** FR-G08: the model at [grow] (0 → 1); bars by column with a left → right stagger, the line drawn in. */
private fun buildModel(
    points: List<ChartPoint>,
    topic: ChartTopic,
    grow: Float,
    axisMin: Double,
    range: ChartRange,
    /** 015 FR-D10: false while a zoomed window ends before today — its last point gets no today ring. */
    endsToday: Boolean,
): CartesianChartModel {
    modelBuilds++
    val n = points.size
    return if (topic == ChartTopic.WEIGHT) {
        val shown = kotlin.math.ceil(grow * n).toInt().coerceIn(1, n)
        val trend = points.withIndex().filter { (i, p) -> i < shown && p.trend != null }
        val weighIns = points.withIndex().filter { it.value.value != null && hasWeighInDots(points, range) }
        val ring = hasTodayRing(points, endsToday) && n - 1 < shown
        val today = if (ring) listOf(IndexedValue(n - 1, points.last())) else emptyList()
        CartesianChartModel(
            LineCartesianLayerModel.build {
                // A series needs at least one point: an empty one sits at the axis minimum, invisible.
                series(
                    trend.map {
                        it.index
                    }.ifEmpty { listOf(0) },
                    trend.map { it.value.trend!! }.ifEmpty { listOf(axisMin) },
                )
                series(
                    weighIns.map {
                        it.index
                    }.ifEmpty { listOf(0) },
                    weighIns.map { it.value.value!! }.ifEmpty { listOf(axisMin) },
                )
                series(
                    today.map {
                        it.index
                    }.ifEmpty { listOf(0) },
                    today.map { it.value.trend!! }.ifEmpty { listOf(axisMin) },
                )
                series(points.indices.toList(), List(n) { axisMin })
            },
        )
    } else {
        CartesianChartModel(
            ColumnCartesianLayerModel.build {
                series(
                    points.indices.toList(),
                    points.mapIndexed { i, p ->
                        val v = if (p.kind == ChartDayKind.FASTED) 0.0 else p.value ?: 0.0
                        v * stagger(grow, i, n)
                    },
                )
            },
        )
    }
}

/** FR-G08: column [i] of [n] grows a little after the one on its left (≈ 300 ms in all, left → right). */
internal fun stagger(grow: Float, i: Int, n: Int): Double {
    if (grow >= 1f) return 1.0
    val delay = STAGGER_SHARE * i / (n - 1).coerceAtLeast(1)
    return ((grow - delay) / (1 - STAGGER_SHARE)).coerceIn(0f, 1f).toDouble()
}

private const val STAGGER_SHARE = 0.3f

@Composable
private fun topicColor(topic: ChartTopic): Color = when (topic) {
    ChartTopic.CALORIES -> KalilTheme.area.food.accent
    ChartTopic.WEIGHT -> KalilTheme.area.weight.accent
    ChartTopic.STEPS -> KalilTheme.area.movement.accent
    ChartTopic.PROTEIN -> KalilTheme.data.protein
    ChartTopic.WATER -> KalilTheme.area.water.accent
    ChartTopic.MICRO -> KalilTheme.area.movement.accent
}

fun rangeLabelRes(r: ChartRange): Int = when (r) {
    ChartRange.WEEK -> R.string.range_week
    ChartRange.MONTH -> R.string.range_month
    ChartRange.QUARTER -> R.string.range_quarter
    ChartRange.YEAR -> R.string.range_year
}

/** FR-G02 time labels: week every day, month every 7th, 3 months every 3rd week, year every 2nd month. */
private fun labelSpacing(range: ChartRange): Int = when (range) {
    ChartRange.WEEK -> 1
    ChartRange.MONTH -> MONTH_LABEL_EVERY
    ChartRange.QUARTER -> QUARTER_LABEL_EVERY
    ChartRange.YEAR -> YEAR_LABEL_EVERY
}

private fun timeLabel(p: ChartPoint, last: Boolean, range: ChartRange, locale: Locale, today: String): String = when {
    last && range != ChartRange.YEAR && range != ChartRange.QUARTER -> today
    range == ChartRange.WEEK -> p.start.dayOfWeek.getDisplayName(TextStyle.NARROW, locale)
    range == ChartRange.YEAR -> p.start.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
    else -> shortDate(p.start)
}

/** An axis number: whole numbers with grouping; a decimal only when the ticks need one (weight). */
internal fun axisNumber(v: Double, ticks: List<Double>, locale: Locale): String {
    val step = if (ticks.size > 1) ticks[1] - ticks[0] else 1.0
    val f = java.text.NumberFormat.getNumberInstance(locale)
    // BUG-140: as many decimals as the step needs (0.25 → 2), so no tick is shown rounded.
    f.maximumFractionDigits = (0..2).firstOrNull { d ->
        val scaled = step * TEN_POW[d]
        kotlin.math.abs(scaled - kotlin.math.round(scaled)) < STEP_EPSILON
    } ?: 2
    f.minimumFractionDigits = 0
    return f.format(v)
}

/**
 * BUG-141: the weekday for `readout_day`. Hebrew's copy says „יום %1$s“, so it takes the day's letter („ב׳“); the
 * short name already reads „יום ב׳“.
 */
private fun readoutWeekday(day: LocalDate, locale: Locale): String =
    if (locale.language == "iw" || locale.language == "he") {
        day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale)
    } else {
        weekday(day, locale)
    }

/** BUG-138: an x from Vico as a day index — NaN or infinite → null, never a crash (BUG-102 RR3). */
internal fun Double.plotIndex(): Int? = if (isFinite()) kotlin.math.round(this).toInt() else null

private val TEN_POW = doubleArrayOf(1.0, 10.0, 100.0)
private const val STEP_EPSILON = 1e-6

internal const val PLOT_TAG = "kalil_chart_plot"
const val CHART_TAG = "kalil_chart"
internal const val ALL_TAG = "kalil_chart_all"
internal const val LEGEND_BURN_TAG = "kalil_chart_legend_burn"

/** 015 A-32: the time labels over a zoomed window. */
private const val ZOOM_LABELS = 4
private val PLOT_HEIGHT = 220.dp
private val LABEL_BAND = 24.dp

/** 015 FR-D02, FR-D04: guidelines at 50 %, none within 8 dp of the goal; the band ±[ChartSeries.NEAR_TARGET]. */
private const val GRID_ALPHA = 0.5f
private val GOAL_CLEAR = 8.dp
internal const val BAND_ALPHA = 0.6f
private const val BAND_LOW = 1 - ChartSeries.NEAR_TARGET
private const val BAND_HIGH = 1 + ChartSeries.NEAR_TARGET

/** T684: the least room between two time labels. */
private val LABEL_GAP = 8.dp
private val VALUE_LABEL_GAP = 4.dp
private val MAX_BAR = 24.dp
private const val BAR_SHARE = 0.62f
private val CAP = 2.dp
private val DOT = 5.dp
private val WEIGH_IN_DOT = 6.dp
private val WEIGH_IN_RING = 1.5.dp
private const val MONTH_LABEL_EVERY = 7
private const val QUARTER_LABEL_EVERY = 3

/**
 * The range buttons (48 dp). From 150 % text they stand in two rows of two, so „3 months“ stays whole at 200 %
 * (P5, F12 E1) without shrinking below 12 sp (FR-V02); a label may still wrap between words, never be cut.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangeRow(range: ChartRange, onRangeChange: (ChartRange) -> Unit) {
    val perRow = if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) 2 else ChartRange.entries.size
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChartRange.entries.chunked(perRow).forEach { row ->
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                row.forEachIndexed { i, r ->
                    SegmentedButton(
                        selected = r == range,
                        onClick = { if (r != range) onRangeChange(r) },
                        shape = SegmentedButtonDefaults.itemShape(i, row.size),
                        icon = {},
                        // T684 (BUG-150): the chosen range in ink / mint like Progress's topics — a 1.1:1 tint was
                        // the only sign of it (a state needs 3:1, WCAG 1.4.11).
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primary,
                            activeContentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.fillMaxHeight().heightIn(min = 48.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 4.dp,
                            vertical = 4.dp,
                        ),
                        label = {
                            Text(
                                stringResource(rangeLabelRes(r)),
                                maxLines = 2,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        },
                    )
                }
            }
        }
    }
}

/** The readout (FR-G01, 72 dp): the range summary, or the selected day. */
@Composable
private fun ChartReadout(
    topic: ChartTopic,
    range: ChartRange,
    points: List<ChartPoint>,
    goal: Double?,
    selected: Int?,
    firstWeek: Boolean,
    lastTrend: LastTrend?,
    /** 015 FR-D04: CALORIES card — the band named under the summary (the full view has its legend row). */
    bandLine: Boolean,
    modifier: Modifier,
) {
    val text = readoutText(topic, range, points, goal, selected, firstWeek, lastTrend)
    val reduced = rememberReduceMotion()
    val shown = remember { Animatable(text.number?.toFloat() ?: 0f) }
    LaunchedEffect(text.number) {
        text.number?.let { target ->
            if (reduced) {
                shown.snapTo(
                    target.toFloat(),
                )
            } else {
                shown.animateTo(target.toFloat(), KalilMotion.countUp(reduced))
            }
        }
    }
    val locale = LocalConfiguration.current.locales[0]
    val value = text.number?.let { formatValue(shown.value.toDouble(), topic, locale) } ?: "—"
    Column(modifier.heightIn(min = 72.dp).semantics(mergeDescendants = true) {}) {
        Text(text.label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                ltr(value),
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            text.unit?.let { Text(it, fontSize = 13.sp, modifier = Modifier.padding(bottom = 4.dp)) }
        }
        text.detail?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (bandLine) {
            // The line keeps its room while a day is selected: the plot must not jump under the finger mid-scrub.
            val shown = selected == null && text.number != null
            Text(
                stringResource(R.string.chart_band),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = if (shown) Modifier else Modifier.alpha(0f).clearAndSetSemantics {},
            )
        }
    }
}

/** What the readout says (FR-G01, copy.md §Charts) — also the TalkBack summary's parts. */
@Immutable
data class Readout(val label: String, val number: Double?, val unit: String?, val detail: String?)

@Suppress("CyclomaticComplexMethod", "LongMethod")
@Composable
fun readoutText(
    topic: ChartTopic,
    range: ChartRange,
    points: List<ChartPoint>,
    goal: Double?,
    selected: Int?,
    /** Read only for the range summary ([selected] = null): [ChartSeries.firstWeek] over his history. */
    firstWeek: Boolean = false,
    /** Weight only, for the range summary: the last trend when the range has none (BUG-181). */
    lastTrend: LastTrend? = null,
): Readout {
    val locale = LocalConfiguration.current.locales[0]
    val unit = unitOf(topic)
    val p = selected?.let { points.getOrNull(it) }
    val bucket = range == ChartRange.QUARTER || range == ChartRange.YEAR
    if (topic == ChartTopic.WEIGHT) return weightReadout(range, points, p, unit, lastTrend)
    if (p == null) {
        val s = ChartSeries.summary(points, okRule(topic))
        // 014 T680 (FR-V41): the first week shows the days that exist, and no average until a week of data.
        if (s.average == null || firstWeek) {
            return Readout(stringResource(R.string.readout_first_week), null, null, null)
        }
        val dates = ltr("${shortDate(points.first().start)}–${shortDate(points.last().end)}")
        return Readout(
            stringResource(R.string.readout_avg, stringResource(rangeTextRes(range))),
            s.average,
            unit,
            goal?.let { stringResource(R.string.readout_detail, dates, formatValue(it, topic, locale)) } ?: dates,
        )
    }
    val label = if (bucket) {
        ltr("${shortDate(p.start)}–${shortDate(p.end)}")
    } else {
        stringResource(R.string.readout_day, readoutWeekday(p.start, locale), ltr(shortDate(p.start)))
    }
    val detail = when {
        // Review R2: a bucket holding only today (the 1st of a month on YEAR) counts no day yet — today's words.
        bucket && p.totalDays == 0 -> stringResource(R.string.readout_today_partial)
        bucket -> pluralStringResource(R.plurals.readout_bucket, p.totalDays, p.loggedDays, p.totalDays)
        p.kind == ChartDayKind.TODAY -> stringResource(R.string.readout_today_partial)
        p.kind == ChartDayKind.EMPTY -> stringResource(R.string.readout_not_logged)
        p.kind == ChartDayKind.FASTED -> stringResource(R.string.readout_fasted)
        p.kind == ChartDayKind.PARTIAL -> stringResource(R.string.readout_partial_day)
        p.kind == ChartDayKind.PENDING -> stringResource(R.string.readout_pending)
        p.partialData -> stringResource(R.string.readout_protein_partial)
        else -> p.target?.let {
            stringResource(
                R.string.readout_detail,
                stringResource(topicLabelRes(topic)),
                formatValue(it, topic, locale),
            )
        }
    }
    return Readout(label, p.value, unit.takeIf { p.value != null }, detail)
}

/** The weight readout: the trend now and its change over the range, or the selected day's trend and weigh-in. */
@Composable
private fun weightReadout(
    range: ChartRange,
    points: List<ChartPoint>,
    p: ChartPoint?,
    unit: String?,
    lastTrend: LastTrend?,
): Readout {
    val locale = LocalConfiguration.current.locales[0]
    if (p == null) {
        val s = ChartSeries.weightSummary(points)
        // BUG-181: no trend in the range (his last weigh-in is older) — the last trend and when, never a bare „—“.
        if (s.trendNow == null && lastTrend != null) {
            val ago = lastTrend.daysAgo.toInt()
            return Readout(
                stringResource(R.string.readout_trend_last),
                lastTrend.kg,
                unit,
                pluralStringResource(R.plurals.readout_trend_ago, ago, ago),
            )
        }
        val change = s.change?.let { signedLtr(String.format(locale, "%+.1f", it).replace('-', '\u2212')) }
        // O-2 (BUG-174): the readout on open names the last weigh-in beside the trend („שקילה אחרונה 117.5“).
        val last = points.lastOrNull { it.value != null }?.value?.let { kg ->
            val shown = isolate("${formatValue(kg, ChartTopic.WEIGHT, locale)} $unit")
            stringResource(R.string.readout_last_weighin, shown)
        }
        // #66 (BUG-203): the change stays whole („−1.6 ק״ג ב-30 יום“), never split from its unit.
        val changed = change?.let { c ->
            stringResource(R.string.readout_trend_change, c, stringResource(inRangeRes(range))).replace(' ', ' ')
        }
        // Large text: one part per line; else the „·“ goes with the part after it — never left at a line's end.
        val joint = if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) "\n" else " · "
        return Readout(
            stringResource(R.string.readout_trend),
            s.trendNow,
            unit,
            listOfNotNull(last, changed).joinToString(joint).ifEmpty { null },
        )
    }
    val label = stringResource(R.string.readout_day, readoutWeekday(p.start, locale), ltr(shortDate(p.start)))
    val detail = p.value?.let {
        stringResource(R.string.readout_weighin, isolate("${formatValue(it, ChartTopic.WEIGHT, locale)} $unit"))
    } ?: stringResource(R.string.readout_no_weighin)
    return Readout(label, p.trend, unit, detail)
}

fun okRule(topic: ChartTopic): (Double, Double?) -> Boolean = when (topic) {
    ChartTopic.CALORIES -> ChartSeries::okCalories
    ChartTopic.STEPS, ChartTopic.WATER -> ChartSeries::okSteps
    ChartTopic.PROTEIN -> ChartSeries::okProtein
    ChartTopic.WEIGHT, ChartTopic.MICRO -> { _, _ -> false } // MICRO has no goal (A-11(e))
}

@Composable
fun unitOf(topic: ChartTopic): String? = when (topic) {
    ChartTopic.CALORIES -> stringResource(R.string.unit_kcal)
    ChartTopic.WEIGHT -> stringResource(R.string.unit_kg)
    ChartTopic.PROTEIN -> stringResource(R.string.unit_g)
    ChartTopic.WATER -> stringResource(R.string.unit_ml)
    ChartTopic.STEPS, ChartTopic.MICRO -> null // A-61: counts, no unit
}

fun topicLabelRes(topic: ChartTopic): Int = when (topic) {
    ChartTopic.CALORIES -> R.string.topic_calories
    ChartTopic.WEIGHT -> R.string.topic_weight
    ChartTopic.STEPS -> R.string.topic_steps
    ChartTopic.PROTEIN -> R.string.topic_protein
    ChartTopic.WATER -> R.string.area_water
    ChartTopic.MICRO -> R.string.topic_micro
}

internal fun rangeTextRes(r: ChartRange): Int = when (r) {
    ChartRange.WEEK -> R.string.readout_range_week
    ChartRange.MONTH -> R.string.readout_range_month
    ChartRange.QUARTER -> R.string.readout_range_quarter
    ChartRange.YEAR -> R.string.readout_range_year
}

private fun inRangeRes(r: ChartRange): Int = when (r) {
    ChartRange.WEEK -> R.string.in_week
    ChartRange.MONTH -> R.string.in_month
    ChartRange.QUARTER -> R.string.in_quarter
    ChartRange.YEAR -> R.string.in_year
}

fun weekday(day: LocalDate, locale: Locale): String = day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)

/** A topic's value as the readout and table write it: weight one decimal, everything else whole with grouping. */
fun formatValue(v: Double, topic: ChartTopic, locale: Locale): String {
    val f = java.text.NumberFormat.getNumberInstance(locale)
    // A-61: a MICRO average reads to 0.1 („1.4“); its days are whole counts, shown without a decimal.
    f.maximumFractionDigits = if (topic == ChartTopic.WEIGHT || topic == ChartTopic.MICRO) 1 else 0
    f.minimumFractionDigits = if (topic == ChartTopic.WEIGHT) 1 else 0
    return f.format(v)
}

/**
 * BUG-163 (FR-G02): a daily series on 3 months or a year (weight, FR-G04) is labelled where the bars are — the first
 * day of every 3rd rolling week, the 1st of every 2nd month — counting back from today as the bars' labels do (the
 * oldest week, on the plot's edge, has none). Null = the placer's own step (days, weeks or months as points).
 */
internal fun dailyLabelIndices(points: List<ChartPoint>, range: ChartRange): List<Int>? {
    if (range != ChartRange.QUARTER && range != ChartRange.YEAR) return null
    if (points.isEmpty() || points.any { it.start != it.end }) return null
    val last = points.last().start
    return points.indices.filter { i ->
        val day = points[i].start
        when (range) {
            ChartRange.QUARTER -> {
                val back = java.time.temporal.ChronoUnit.DAYS.between(day, last) - (WEEK_DAYS - 1)
                back >= 0 && back % (WEEK_DAYS * QUARTER_LABEL_EVERY) == 0L && i >= WEEK_DAYS * QUARTER_LABEL_EVERY / 2
            }
            else ->
                day.dayOfMonth == 1 &&
                    java.time.temporal.ChronoUnit.MONTHS.between(
                        java.time.YearMonth.from(day),
                        java.time.YearMonth.from(last),
                    ) % YEAR_LABEL_EVERY == 0L
        }
    }
}

private const val WEEK_DAYS = 7
private const val YEAR_LABEL_EVERY = 2
