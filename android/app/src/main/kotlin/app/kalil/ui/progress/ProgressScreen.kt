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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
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
    /** 014 T670: ⤢ and „איך נקבע היעד“ open a chart's full view; null = not shown (previews, tests). */
    onOpenChart: ((app.kalil.ui.navigation.ChartFullDest) -> Unit)? = null,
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
        onOpenChart = onOpenChart,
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
    /** 014 T670: a chart's full view (⤢, A-36's „איך נקבע היעד“); null = not shown. */
    onOpenChart: ((app.kalil.ui.navigation.ChartFullDest) -> Unit)? = null,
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
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.testTag(PROGRESS_LIST_TAG),
        ) {
            item {
                app.kalil.ui.components.ScreenHeader(
                    title = stringResource(R.string.nav_progress),
                    bubble = bubble.takeIf { !emptyBubble },
                    contentPadding = PaddingValues(0.dp),
                )
            }
            item { ProgressTabs(tab) { tab = it } }
            when (tab) {
                ProgressTab.WEIGHT -> weightTab(state, onLogWeight, onMaintenance, onWeighIns, onOpenChart) {
                    pastFasts =
                        true
                }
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
    onOpenChart: ((app.kalil.ui.navigation.ChartFullDest) -> Unit)?,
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
        item {
            Box(Modifier.kalilShared(app.kalil.ui.navigation.SharedKeys.WEIGHT)) { WeightChart(state, onOpenChart) }
        }
        item { Summary(state) }
    }
    item {
        Button(onClick = onLogWeight, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.progress_log_weight))
        }
    }
    // T479 (G-08, P1/P5): an "עוד" section of rows with a chevron instead of two centred text links. T463 (Goldfish
    // #15): Progress → "Past fasts" → the history = 2 taps, on the tab Progress opens on.
    item {
        MoreSection(
            showWeighIns = state.trend.isNotEmpty(),
            onWeighIns,
            onPastFasts,
            // 014 A-36: „איך נקבע היעד“ → the Calories full view at that section (1 tap, as the Target tab was).
            onHowTarget = onOpenChart?.let { open ->
                {
                    open(
                        app.kalil.ui.navigation.ChartFullDest(
                            app.kalil.core.chart.ChartTopic.CALORIES.name,
                            ChartRange.MONTH.name,
                            app.kalil.ui.navigation.ChartFullDest.TARGET,
                        ),
                    )
                }
            },
        )
    }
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
    targetCards(state, onHowCalculated)
}

/**
 * 013 FR-I02: one text button that explains every target change, then the weekly targets with their reasons — the
 * Target tab's cards, also the Calories full view's „איך נקבע היעד“ (014 T670, A-15).
 */
internal fun androidx.compose.foundation.lazy.LazyListScope.targetCards(
    state: ProgressUiState,
    onHowCalculated: (() -> Unit)?,
) {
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
internal fun WeightChart(
    full: ProgressUiState,
    onOpenChart: ((app.kalil.ui.navigation.ChartFullDest) -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { WeightChartContent(full, onOpenChart) }
}

/**
 * 014 T669: the weight chart is a `KalilChart(WEIGHT)` — daily trend points from `ChartSeries`, today on the right
 * (R-02), the goal line when the goal is near, the readout with the trend and the change over the range.
 */
@Composable
private fun WeightChartContent(
    full: ProgressUiState,
    onOpenChart: ((app.kalil.ui.navigation.ChartFullDest) -> Unit)?,
) {
    var range by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(ChartRange.MONTH)
    }
    val points = remember(full, range) { full.weightPoints(range) }
    val shown = points.mapNotNull { it.trend } + points.mapNotNull { it.value }
    app.kalil.ui.components.KalilChart(
        topic = app.kalil.core.chart.ChartTopic.WEIGHT,
        range = range,
        points = points,
        goal = full.goalKg?.takeIf { goalNear(it, shown) },
        onRangeChange = { range = it },
        onOpenFull = onOpenChart?.let { open ->
            { open(app.kalil.ui.navigation.ChartFullDest(app.kalil.core.chart.ChartTopic.WEIGHT.name, range.name)) }
        },
    )
    // Milestone (US-D7 #2): a new lowest trend — shown under the chart, never over the data.
    val trend = points.mapNotNull { it.trend }
    if (trend.size > 1 && trend.last() <= full.trend.min()) {
        Text(
            stringResource(R.string.chart_new_low, kg(trend.last())),
            style = MaterialTheme.typography.labelLarge,
            color = KalilTheme.data.weightTrend,
        )
    }
}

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
private fun MoreSection(
    showWeighIns: Boolean,
    onWeighIns: () -> Unit,
    onPastFasts: () -> Unit,
    onHowTarget: (() -> Unit)? = null,
) {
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
                onHowTarget?.let {
                    androidx.compose.material3.HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    MoreRow(stringResource(R.string.full_how_target), it)
                }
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
internal fun TargetCard(row: TargetRow) {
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

/** 014 T670: the Progress list (tests scroll it to the „עוד“ rows). */
internal const val PROGRESS_LIST_TAG = "progress_list"

/** The goal line fits the chart when it is within [GOAL_NEAR_KG] of the weights shown. */
internal fun goalNear(goal: Double, data: List<Double>): Boolean =
    data.isEmpty() || goal >= data.min() - GOAL_NEAR_KG && goal <= data.max() + GOAL_NEAR_KG
