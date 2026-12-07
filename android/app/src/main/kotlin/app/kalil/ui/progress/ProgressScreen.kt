package app.kalil.ui.progress

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.chart.ChartRange
import app.kalil.core.target.Mode
import app.kalil.ui.components.EmptyState
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.WeightDialog
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.navigation.kalilShared
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun ProgressRoute(
    onOpenStory: (String) -> Unit = {},
    /** 011 A-26 (P11): „שקילות“ opens the Weight area; null = the 1.8 sheet (previews, tests). */
    onOpenWeighIns: (() -> Unit)? = null,
    /** 013 FR-I02: the targets' „איך זה מחושב?“ → „איך קליל מחשב“; null = not shown. */
    onHowCalculated: (() -> Unit)? = null,
    storyViewModel: app.kalil.ui.story.StoryViewModel = hiltViewModel(),
    viewModel: ProgressViewModel = hiltViewModel(),
    movementViewModel: app.kalil.ui.movement.MovementViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val movement by movementViewModel.state.collectAsStateWithLifecycle()
    val weekly by viewModel.weeklyReview.collectAsStateWithLifecycle()
    val patterns by viewModel.patterns.collectAsStateWithLifecycle()
    var weighing by remember { mutableStateOf(false) }
    var weighIns by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.loadPatterns() }
    ProgressScreen(
        state,
        onLogWeight = { weighing = true },
        onMaintenance = viewModel::switchToMaintenance,
        patterns = patterns,
        movement = movement,
        onDeleteWorkout = movementViewModel::deleteWorkout,
        onEditWorkout = movementViewModel::editWorkout,
        weekly = weekly,
        latestStory = storyViewModel.all.collectAsStateWithLifecycle().value?.firstOrNull()?.row?.id,
        onOpenStory = onOpenStory,
        onWeighIns = { onOpenWeighIns?.invoke() ?: run { weighIns = true } },
        fastHistory = viewModel.fastHistory.collectAsStateWithLifecycle().value,
        consistency = viewModel.consistency.collectAsStateWithLifecycle().value,
        onHowCalculated = onHowCalculated,
    )
    if (weighIns) WeighInsSheet(onDismiss = { weighIns = false })
    if (weighing) {
        WeightDialog(initial = null, referenceKg = state.latestTrendKg, onDismiss = { weighing = false }) {
            viewModel.logWeight(it)
            weighing = false
        }
    }
}

/** Progress (ux-flows Progress tab, US5): chart first, then numbers, then weekly targets with reasons. */
@Composable
fun ProgressScreen(
    state: ProgressUiState,
    onLogWeight: () -> Unit,
    onMaintenance: () -> Unit,
    patterns: app.kalil.habits.PatternsUi? = null,
    movement: app.kalil.ui.movement.MovementUi? = null,
    onDeleteWorkout: (String) -> Unit = {},
    /** 012 A-6: the workout editor's save. */
    onEditWorkout: app.kalil.ui.movement.WorkoutEdit = { _, _, _, _, _ -> },
    weekly: WeeklyReviewUi? = null,
    /** 002 FR-D10: the newest stored Weekly Story, viewable any time. */
    latestStory: String? = null,
    onOpenStory: (String) -> Unit = {},
    /** A-05: fix or remove a past weigh-in. */
    onWeighIns: () -> Unit = {},
    /** DR-35 / ux-flows §5: segmented tabs; weight first. */
    initialTab: ProgressTab = ProgressTab.WEIGHT,
    /** T463: the fast history behind "Past fasts" (newest first). */
    fastHistory: List<app.kalil.ui.today.FastHistoryRow> = emptyList(),
    /** 008 FR-E62: the 8 weekly bars of „ימים עם רישום“ (Insights' first card); empty = no card. */
    consistency: List<app.kalil.core.day.WeekBar> = emptyList(),
    /** 013 FR-I02: under the target changes and their reasons; null = not shown (previews, tests). */
    onHowCalculated: (() -> Unit)? = null,
) {
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialTab) }
    var pastFasts by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (pastFasts) app.kalil.ui.today.FastHistorySheet(fastHistory, onDismiss = { pastFasts = false })
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        // 014 FR-V12 (D-104): one bubble per screen — an empty state's own PROGRESS bubble wins over the header's.
        val emptyBubble = when (tab) {
            ProgressTab.WEIGHT -> !state.loading && state.trend.isEmpty()
            ProgressTab.INSIGHTS ->
                listOf(patterns, weekly, latestStory).all { it == null } && consistency.none { it.logged > 0 }
            else -> false
        }
        val bubble = app.kalil.ui.components.tabBubble(app.kalil.ui.components.BubbleKind.PROGRESS)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                app.kalil.ui.components.ScreenHeader(
                    title = stringResource(R.string.nav_progress),
                    bubble = bubble.takeIf { !emptyBubble },
                    contentPadding = PaddingValues(0.dp),
                )
            }
            item { ProgressTabs(tab) { tab = it } }
            when (tab) {
                ProgressTab.WEIGHT -> weightTab(state, onLogWeight, onMaintenance, onWeighIns) { pastFasts = true }
                ProgressTab.TARGET -> targetTab(state, onHowCalculated)
                ProgressTab.WORKOUTS -> workoutsTab(movement, onDeleteWorkout, onEditWorkout)
                ProgressTab.INSIGHTS -> insightsTab(patterns, weekly, latestStory, onOpenStory, consistency)
            }
        }
    }
}

/** ux-flows §5: Weight · Target · Workouts · Insights. */
enum class ProgressTab(val label: Int) {
    WEIGHT(R.string.progress_tab_weight),
    TARGET(R.string.progress_tab_target),
    WORKOUTS(R.string.progress_tab_workouts),
    INSIGHTS(R.string.progress_tab_insights),
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ProgressTabs(selected: ProgressTab, onSelect: (ProgressTab) -> Unit) {
    androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        ProgressTab.entries.forEachIndexed { i, t ->
            SegmentedButton(
                selected = t == selected,
                onClick = { onSelect(t) },
                shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(i, ProgressTab.entries.size),
                icon = {},
                // At 200 % text the four labels shrink to fit instead of being cut (P5).
                label = {
                    androidx.compose.foundation.text.BasicText(
                        stringResource(t.label),
                        maxLines = 1,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = androidx.compose.material3.LocalContentColor.current,
                        ),
                        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                            minFontSize = 9.sp,
                            maxFontSize = MaterialTheme.typography.labelLarge.fontSize,
                        ),
                    )
                },
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.weightTab(
    state: ProgressUiState,
    onLogWeight: () -> Unit,
    onMaintenance: () -> Unit,
    onWeighIns: () -> Unit,
    onPastFasts: () -> Unit,
) {
    if (!state.loading && state.trend.isEmpty()) {
        item {
            EmptyState(
                title = stringResource(R.string.progress_empty_title),
                body = stringResource(R.string.progress_empty_body),
                bubble = app.kalil.ui.components.BubbleKind.PROGRESS, // 013 A-3 (E2)
            )
        }
    } else if (state.trend.isNotEmpty()) {
        item { Box(Modifier.kalilShared(app.kalil.ui.navigation.SharedKeys.WEIGHT)) { WeightChart(state) } }
        item { Summary(state) }
    }
    item {
        Button(onClick = onLogWeight, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.progress_log_weight))
        }
    }
    // T479 (G-08, P1/P5): an "עוד" section of rows with a chevron instead of two centred text links. T463 (Goldfish
    // #15): Progress → "Past fasts" → the history = 2 taps, on the tab Progress opens on.
    item { MoreSection(showWeighIns = state.trend.isNotEmpty(), onWeighIns, onPastFasts) }
    if (state.unconfirmedDays.isNotEmpty()) {
        item {
            Text(
                stringResource(R.string.progress_unconfirmed, state.unconfirmedDays.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (state.proposeMaintenance) item { MaintenanceCard(onMaintenance) }
    if (state.regainAlert) item { RegainNote() }
}

private fun androidx.compose.foundation.lazy.LazyListScope.insightsTab(
    patterns: app.kalil.habits.PatternsUi?,
    weekly: WeeklyReviewUi?,
    latestStory: String?,
    onOpenStory: (String) -> Unit,
    consistency: List<app.kalil.core.day.WeekBar> = emptyList(),
) {
    // 008 FR-E62: „ימים עם רישום“ comes first.
    val logged = consistency.any { it.logged > 0 }
    if (logged) item { ConsistencyCard(consistency) }
    latestStory?.let { id ->
        item {
            androidx.compose.material3.FilledTonalButton(
                onClick = { onOpenStory(id) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.story_open)) }
        }
    }
    weekly?.let { w -> item { WeeklySummaryCard(w.weekStart, w.stats, w.narrative) } }
    patterns?.let { item { PatternsCard(it) } }
    if (listOf(patterns, weekly, latestStory).all { it == null } && !logged) {
        // 013 A-3 (E3): the first week — PROGRESS fills the empty tab.
        item {
            EmptyState(
                stringResource(R.string.progress_insights_empty),
                "",
                bubble = app.kalil.ui.components.BubbleKind.PROGRESS,
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.workoutsTab(
    movement: app.kalil.ui.movement.MovementUi?,
    onDeleteWorkout: (String) -> Unit,
    onEditWorkout: app.kalil.ui.movement.WorkoutEdit,
) {
    val m = movement?.takeIf { it.summary != null }
    if (m == null) {
        item { EmptyState(stringResource(R.string.progress_workouts_empty), "") }
    } else {
        item { app.kalil.ui.movement.WorkoutsCard(m, onDeleteWorkout, onEditWorkout) }
    }
}

@Composable
private fun RegainNote() {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            stringResource(R.string.weekly_regain),
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.targetTab(
    state: ProgressUiState,
    onHowCalculated: (() -> Unit)?,
) {
    if (state.targets.isEmpty()) item { EmptyState(stringResource(R.string.progress_target_empty), "") }
    if (state.targets.isNotEmpty()) {
        item {
            Text(
                stringResource(R.string.progress_targets),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp).semantics { heading() },
            )
        }
    }
    // 013 FR-I02: one text button that explains every target change (the weekly learning section).
    if (onHowCalculated != null) item(key = "calc_link") { app.kalil.ui.components.CalcLink(onHowCalculated) }
    if (state.targets.isNotEmpty()) {
        itemsIndexed(state.targets, key = { _, t -> t.id }) { i, t ->
            // The current target receives the ring from Today (US-D5 #1).
            Box(
                if (i ==
                    0
                ) {
                    Modifier.kalilShared(app.kalil.ui.navigation.SharedKeys.RING)
                } else {
                    Modifier
                },
            ) { TargetCard(t) }
        }
    }
}

/**
 * 014 T668 (FR-G04, plan §3.1): the weight points of [range] from `:core` `ChartSeries` — daily, oldest first, today
 * last. [ProgressUiState.today] is the logical day (the clock); without it, the last day of the trend.
 */
internal fun ProgressUiState.weightPoints(range: ChartRange): List<app.kalil.core.chart.ChartPoint> {
    val first = firstDay ?: return emptyList()
    val trendByDay = trend.withIndex().associate { (i, kg) -> first.plusDays(i.toLong()) to kg }
    val weighInsByDay = weighIns.associate { (i, kg) -> first.plusDays(i.toLong()) to kg }
    val end = today ?: first.plusDays((trend.size - 1).coerceAtLeast(0).toLong())
    return app.kalil.core.chart.ChartSeries.weight(weighInsByDay, trendByDay, end, range)
}

@Composable
internal fun WeightChart(full: ProgressUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { WeightChartContent(full) }
}

@Composable
private fun WeightChartContent(full: ProgressUiState) {
    var range by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(ChartRange.MONTH)
    }
    val points = remember(full, range) { full.weightPoints(range) }
    // x = the day's index in the range; the trend on every day it has one, weigh-ins as dots (R-02: oldest left).
    val trendXs = points.indices.filter { points[it].trend != null }
    val state = full.copy(
        trend = trendXs.map { points[it].trend!! },
        weighIns = points.indices.filter { points[it].value != null }.map { it to points[it].value!! },
        firstDay = points.firstOrNull()?.start,
    )
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChartRange.entries.forEach { r ->
            androidx.compose.material3.FilterChip(
                selected = range == r,
                onClick = { range = r },
                label = { Text(stringResource(rangeLabel(r))) },
            )
        }
    }
    val trendColor = KalilTheme.data.weightTrend
    val pointColor = MaterialTheme.colorScheme.onSurfaceVariant
    val model = remember(state.trend, state.weighIns, trendXs) {
        CartesianChartModel(
            LineCartesianLayerModel.build {
                series(trendXs, state.trend)
                if (state.weighIns.isNotEmpty()) {
                    series(
                        state.weighIns.map {
                            it.first
                        },
                        state.weighIns.map { it.second },
                    )
                }
            },
        )
    }
    val trendLine = LineCartesianLayer.rememberLine(
        fill = remember(trendColor) {
            LineCartesianLayer.LineFill.single(Fill(trendColor))
        },
        // Trend band (US-D7 #2): a soft area under the trend, never mistaken for the data.
        areaFill = remember(trendColor) {
            LineCartesianLayer.AreaFill.single(Fill(trendColor.copy(alpha = BAND_ALPHA)))
        },
    )
    // Weigh-ins: dots only (transparent line), so daily noise never looks like the trend.
    val dots = LineCartesianLayer.rememberLine(
        fill = remember { LineCartesianLayer.LineFill.single(Fill(Color.Transparent)) },
        pointProvider = LineCartesianLayer.PointProvider.single(
            LineCartesianLayer.Point(rememberShapeComponent(fill = Fill(pointColor), shape = CircleShape), size = 6.dp),
        ),
    )
    val lines = if (state.weighIns.isEmpty()) listOf(trendLine) else listOf(trendLine, dots)
    // A weight chart from 0 kg hides every change: fit the y-axis to the data and the goal (± 1 kg).
    // A goal far below the data would flatten the line, so it is shown only when it is near (review).
    val data = state.trend + state.weighIns.map { it.second }
    val shownGoal = state.goalKg?.takeIf { goalNear(it, data) }
    val all = data + listOfNotNull(shownGoal)
    val yRange = remember(all) {
        CartesianLayerRangeProvider.fixed(
            minY = kotlin.math.floor(all.min() - 1),
            maxY = kotlin.math.ceil(all.max() + 1),
        )
    }
    val weekly = remember(range) {
        HorizontalAxis.ItemPlacer.aligned(spacing = { if (range == ChartRange.WEEK) 1 else DAYS_PER_LABEL })
    }
    val locale = LocalConfiguration.current.locales[0]
    val first = state.firstDay
    val dates = remember(first, locale) {
        val f = DateTimeFormatter.ofPattern("d/M", locale)
        CartesianValueFormatter { _, x, _ -> first?.plusDays(x.toLong())?.format(f) ?: "" }
    }
    val description = stringResource(
        R.string.progress_chart_cd,
        state.latestTrendKg?.let { kg(it) } ?: "—",
        state.change7Kg?.let { signedKg(it) } ?: "—",
    )
    // Goal line (US-D7 #2) with its label at the end, above the line (never on the data).
    val goalLabel = stringResource(R.string.chart_goal)
    val goalLine = shownGoal?.let { goal ->
        val line = com.patrykandpatrick.vico.compose.common.component.rememberLineComponent(
            fill = Fill(MaterialTheme.colorScheme.outline),
            thickness = 1.dp,
        )
        val label = com.patrykandpatrick.vico.compose.common.component.rememberTextComponent(
            style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
        )
        remember(goal, line, label, goalLabel) {
            com.patrykandpatrick.vico.compose.cartesian.decoration.HorizontalLine(
                y = { goal },
                line = line,
                labelComponent = label,
                label = { goalLabel },
            )
        }
    }
    // Scrub (US-D7 #1): marker + value bubble; a frequent tick per day passed.
    val haptics = app.kalil.ui.haptics.rememberKalilHaptics()
    val marker = com.patrykandpatrick.vico.compose.cartesian.marker.rememberDefaultCartesianMarker(
        label = com.patrykandpatrick.vico.compose.common.component.rememberTextComponent(
            style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        ),
    )
    val scrubTicks = remember(haptics) {
        object : com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarkerVisibilityListener {
            private var lastX: Double? = null

            /** One tick per weigh-in crossed, not per touch move (review). */
            private fun tickOnNewPoint(
                targets: List<com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker.Target>,
            ) {
                val x = targets.firstOrNull()?.x ?: return
                if (x != lastX) {
                    lastX = x
                    haptics.perform(app.kalil.ui.haptics.KalilHaptic.SEGMENT_FREQUENT_TICK)
                }
            }

            override fun onShown(
                marker: com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker,
                targets: List<com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker.Target>,
            ) = tickOnNewPoint(targets)

            override fun onUpdated(
                marker: com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker,
                targets: List<com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker.Target>,
            ) = tickOnNewPoint(targets)

            override fun onHidden(marker: com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker) {
                lastX = null
            }
        }
    }
    // Re-audit R-02: time runs left → right in Hebrew too — a falling weight must never draw as a rising line.
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
    ) {
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberLineCartesianLayer(LineCartesianLayer.LineProvider.series(lines), rangeProvider = yRange),
                startAxis = VerticalAxis.rememberStart(),
                bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = dates, itemPlacer = weekly),
                marker = marker,
                markerVisibilityListener = scrubTicks,
                decorations = listOfNotNull(goalLine),
            ),
            model = model,
            // The chosen range at a glance: no scrolling, no zoom (the range chips change the window).
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
            modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp).semantics { contentDescription = description },
        )
    }
    // Milestone (US-D7 #2): a new lowest trend — shown under the chart, never over the data.
    if (state.trend.size > 1 && state.trend.last() <= full.trend.min()) {
        Text(
            stringResource(R.string.chart_new_low, kg(state.trend.last())),
            style = MaterialTheme.typography.labelLarge,
            color = KalilTheme.data.weightTrend,
        )
    }
}

internal fun rangeLabel(r: ChartRange) = when (r) {
    ChartRange.WEEK -> R.string.range_week
    ChartRange.MONTH -> R.string.range_month
    ChartRange.QUARTER -> R.string.range_quarter
    ChartRange.YEAR -> R.string.range_year
}

private const val BAND_ALPHA = 0.12f

@Composable
private fun Summary(state: ProgressUiState) {
    val tiles = listOf(
        stringResource(R.string.progress_trend) to (state.latestTrendKg?.let { kg(it) } ?: "—"),
        stringResource(R.string.progress_change_7) to (state.change7Kg?.let { signedKg(it) } ?: "—"),
        // R-20: an empty tile says why, never a bare dash.
        stringResource(R.string.progress_change_30) to
            (state.change30Kg?.let { signedKg(it) } ?: stringResource(R.string.progress_needs_month)),
    )
    // T479 (F32 E1, P5): at large text three tiles side by side wrap to 4–5 lines; stacked, each stays short.
    if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            tiles.forEach { (label, value) -> Stat(label, value, Modifier.fillMaxWidth()) }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            tiles.forEach { (label, value) -> Stat(label, value, Modifier.weight(1f)) }
        }
    }
}

private const val STACK_FONT_SCALE = 1.5f

/** T479: a heading and rows that read as buttons (role Button, ≥ 48 dp, a chevron that mirrors in RTL). */
@Composable
private fun MoreSection(showWeighIns: Boolean, onWeighIns: () -> Unit, onPastFasts: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.progress_more),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainer) {
            Column {
                if (showWeighIns) {
                    MoreRow(stringResource(R.string.weigh_ins_open), onWeighIns)
                    androidx.compose.material3.HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                }
                MoreRow(stringResource(R.string.progress_past_fasts), onPastFasts)
            }
        }
    }
}

@Composable
private fun MoreRow(text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        androidx.compose.material3.Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        Column(Modifier.padding(12.dp).semantics(mergeDescendants = true) {}) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun MaintenanceCard(onMaintenance: () -> Unit) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.progress_maintenance_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.progress_maintenance_body), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onMaintenance, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.progress_maintenance_switch))
            }
        }
    }
}

@Composable
private fun TargetCard(row: TargetRow) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(16.dp).semantics(mergeDescendants = true) {
            },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row {
                Text(
                    weekLabel(row.weekStart),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(R.string.progress_target_kcal, formatNumber(row.targetKcal)),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Text(
                reasonText(row),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** target_history.reason → one supportive line in the owner's language. Unknown codes show as written. */
@Composable
private fun reasonText(row: TargetRow): String {
    val v = row.values
    return when (row.code) {
        "UPDATED" -> stringResource(
            R.string.reason_updated,
            formatNumber(burn(v)),
            signedKg(
                v["trend"]?.toDoubleOrNull() ?: 0.0,
            ),
        )
        "CLAMPED" -> stringResource(R.string.reason_clamped, formatNumber(burn(v)))
        "PACE" -> stringResource(R.string.reason_pace, formatNumber(burn(v)))
        "MAINTENANCE" -> stringResource(R.string.reason_maintenance, formatNumber(burn(v)))
        "NO_WEIGH_INS" -> stringResource(R.string.reason_no_weigh_ins)
        "EARLY_WEEKS" -> stringResource(R.string.reason_early_weeks) // 013 A-8
        "FLOOR" -> stringResource(R.string.reason_floor)
        "NOT_ENOUGH_DATA" -> stringResource(
            R.string.reason_not_enough,
            v["complete"]?.toIntOrNull() ?: 0,
            v["required"]?.toIntOrNull() ?: 0,
        )
        else -> row.code
    }
}

/** 008 FR-E62: the first Insights card — days with logging, 8 weeks (dataviz: one neutral colour, no red). */
@Composable
private fun ConsistencyCard(bars: List<app.kalil.core.day.WeekBar>) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.consistency_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            app.kalil.ui.components.ConsistencyBars(bars)
        }
    }
}

/** Progress › Eating patterns (T080, FR-032): plain facts from the last 30 days. */
@Composable
private fun PatternsCard(p: app.kalil.habits.PatternsUi) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.patterns_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics {
                    heading()
                },
            )
            val i = p.insights
            if (i == null) {
                Text(
                    stringResource(
                        R.string.patterns_need_days,
                        app.kalil.core.habits.InsightStats.MIN_DAYS,
                        p.daysWithData,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Text(
                    stringResource(R.string.patterns_after_nine, i.afterNinePmPercent),
                    style = MaterialTheme.typography.bodyMedium,
                )
                i.topReason?.let {
                    Text(
                        stringResource(
                            R.string.patterns_top_reason,
                            stringResource(app.kalil.ui.today.reasonLabel(it)),
                            i.topReasonPercent,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    stringResource(
                        R.string.patterns_week,
                        String.format(LocalConfiguration.current.locales[0], "%.1f", i.weekdayPerDay),
                        String.format(LocalConfiguration.current.locales[0], "%.1f", i.weekendPerDay),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(R.string.patterns_busiest, ltr("%02d:00".format(i.busiestHour))),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (p.fastsTotal > 0) {
                Text(
                    stringResource(R.string.patterns_fasts, p.fastsCompleted, p.fastsTotal),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/** The smoothed estimate the target is based on (older rows only stored the raw observation). */
private fun burn(v: Map<String, String>) = (v["estimate"] ?: v["observed"])?.toIntOrNull() ?: 0

@Composable
private fun weekLabel(weekStart: String): String {
    val locale = LocalConfiguration.current.locales[0]
    val day = runCatching { LocalDate.parse(weekStart) }.getOrNull() ?: return weekStart
    return stringResource(
        R.string.progress_week_of,
        day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)),
    )
}

@Composable
// Re-audit R-07: only the number is LTR-isolated, so in Hebrew it reads "91.4 ק״ג" (number first), like the tiles.
private fun kg(value: Double) =
    ltr(String.format(LocalConfiguration.current.locales[0], "%.1f", value)) + " " + stringResource(R.string.unit_kg)

@Composable
internal fun signedKg(value: Double) = app.kalil.ui.components.signedLtr(
    String.format(LocalConfiguration.current.locales[0], "%+.1f", value),
) + " " + stringResource(R.string.unit_kg)

private const val DAYS_PER_LABEL = 7

@KalilPreviews
@Composable
private fun ProgressPreview() = KalilTheme { ProgressScreen(ProgressSamples.sample, {}, {}) }

/** Fixed data for previews and screenshot tests. */
object ProgressSamples {
    private val trend = (0 until 28).map { 93.0 - it * 0.06 }
    val sample = ProgressUiState(
        loading = false,
        weighIns = (0 until 28 step 2).map { it to trend[it] + if (it % 4 == 0) 0.4 else -0.3 },
        trend = trend,
        firstDay = LocalDate.of(2026, 10, 11),
        latestTrendKg = trend.last(),
        change7Kg = -0.42,
        change30Kg = null,
        goalKg = 80.0,
        targets = listOf(
            TargetRow("a", "2026-11-01", 1890, "UPDATED", mapOf("estimate" to "2410", "trend" to "-0.84")),
            TargetRow("b", "2026-10-25", 1990, "NOT_ENOUGH_DATA", mapOf("complete" to "8", "required" to "10")),
        ),
        mode = Mode.LOSS,
    )
}

private const val GOAL_NEAR_KG = 5.0

/** The goal line fits the chart when it is within [GOAL_NEAR_KG] of the weights shown. */
internal fun goalNear(goal: Double, data: List<Double>): Boolean =
    data.isEmpty() || goal >= data.min() - GOAL_NEAR_KG && goal <= data.max() + GOAL_NEAR_KG
