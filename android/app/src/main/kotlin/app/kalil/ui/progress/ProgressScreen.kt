package app.kalil.ui.progress

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.chart.ChartPoint
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.target.Mode
import app.kalil.ui.components.EmptyState
import app.kalil.ui.components.KalilChart
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.STACK_FONT_SCALE
import app.kalil.ui.components.WeightDialog
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.components.shortDate
import app.kalil.ui.components.topicLabelRes
import app.kalil.ui.navigation.ChartFullDest
import app.kalil.ui.navigation.kalilShared
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.rememberReduceMotion
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun ProgressRoute(
    onOpenStory: (String) -> Unit = {},
    /** 011 A-26 (P11): „כל השקילות“ opens the Weight area; null = the 1.8 sheet (previews, tests). */
    onOpenWeighIns: (() -> Unit)? = null,
    /** 014 T670: ⤢ and „איך נקבע היעד“ open a chart's full view; null = not shown (previews, tests). */
    onOpenChart: ((ChartFullDest) -> Unit)? = null,
    /** 014 T675 (D-110, A-7): „עוד“ › „אימונים“ opens Movement, where the workouts live. */
    onOpenWorkouts: (() -> Unit)? = null,
    /** 015 FR-D24 (A-45): the „איך חישבתי“ sheet's link to the method page. */
    onOpenMethod: (() -> Unit)? = null,
    storyViewModel: app.kalil.ui.story.StoryViewModel = hiltViewModel(),
    viewModel: ProgressViewModel = hiltViewModel(),
    /** 014 T675: the bar topics' days — the same reading as the full view, so the chart is the table (SC-G2). */
    topics: ChartFullViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val weekly by viewModel.weeklyReview.collectAsStateWithLifecycle()
    val patterns by viewModel.patterns.collectAsStateWithLifecycle()
    val topicData by topics.state.collectAsStateWithLifecycle()
    var weighing by remember { mutableStateOf(false) }
    var weighIns by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.loadPatterns() }
    ProgressScreen(
        state,
        onLogWeight = { weighing = true },
        onMaintenance = viewModel::switchToMaintenance,
        patterns = patterns,
        weekly = weekly,
        latestStory = storyViewModel.all.collectAsStateWithLifecycle().value?.firstOrNull()?.row?.id,
        onOpenStory = onOpenStory,
        onWeighIns = { onOpenWeighIns?.invoke() ?: run { weighIns = true } },
        fastHistory = viewModel.fastHistory.collectAsStateWithLifecycle().value,
        consistency = viewModel.consistency.collectAsStateWithLifecycle().value,
        onOpenChart = onOpenChart,
        topicData = topicData,
        onTopic = topics::show,
        onOpenWorkouts = onOpenWorkouts,
        onOpenMethod = onOpenMethod,
    )
    if (weighIns) WeighInsSheet(onDismiss = { weighIns = false })
    if (weighing) {
        WeightDialog(initial = null, referenceKg = state.latestTrendKg, onDismiss = { weighing = false }) {
            viewModel.logWeight(it)
            weighing = false
        }
    }
}

/**
 * 014 T675 (FR-V22, D-107, D-110, A-7): Progress — the header with the dates in view, the topic selector
 * (Calories · Weight · Steps · Protein, opening on Weight), one `KalilChart` for the topic, then every 1.9.3 Progress
 * card in its D-110 place, and an „עוד“ section at the end of every topic.
 */
@Suppress("LongMethod", "LongParameterList")
@Composable
fun ProgressScreen(
    state: ProgressUiState,
    onLogWeight: () -> Unit,
    onMaintenance: () -> Unit,
    patterns: app.kalil.habits.PatternsUi? = null,
    weekly: WeeklyReviewUi? = null,
    /** 002 FR-D10: the newest stored Weekly Story, viewable any time. */
    latestStory: String? = null,
    onOpenStory: (String) -> Unit = {},
    /** A-05: fix or remove a past weigh-in. */
    onWeighIns: () -> Unit = {},
    /** A-7 (DR-35): Progress opens on Weight; the topic is then kept in memory only (never stored). */
    initialTopic: ChartTopic = ChartTopic.WEIGHT,
    /** T463: the fast history behind "Past fasts" (newest first). */
    fastHistory: List<app.kalil.ui.today.FastHistoryRow> = emptyList(),
    /** 008 FR-E62: the 8 weekly bars of „ימים עם רישום“; empty = no card. */
    consistency: List<app.kalil.core.day.WeekBar> = emptyList(),
    /** 014 T670: a chart's full view (⤢, A-36's „איך נקבע היעד“); null = not shown. */
    onOpenChart: ((ChartFullDest) -> Unit)? = null,
    /** The bar topic's days ([ChartFullViewModel]); weight reads [state]. */
    topicData: ChartFullData = ChartFullData(),
    /** The topic on screen changed: load its days. */
    onTopic: (ChartTopic) -> Unit = {},
    /** A-7: „אימונים“ → Movement; null = no row (previews). */
    onOpenWorkouts: (() -> Unit)? = null,
    /** 015 FR-D24: the „איך חישבתי“ sheet's method link; null = no link. */
    onOpenMethod: (() -> Unit)? = null,
) {
    var topic by rememberSaveable { mutableStateOf(initialTopic) }
    var ranges by rememberSaveable { mutableStateOf("") }
    val range = rangeOf(ranges, topic)
    LaunchedEffect(topic) { onTopic(topic) }
    var pastFasts by rememberSaveable { mutableStateOf(false) }
    if (pastFasts) app.kalil.ui.today.FastHistorySheet(fastHistory, onDismiss = { pastFasts = false })
    val data = topicData.takeIf { topic != ChartTopic.WEIGHT && (it.topic == null || it.topic == topic) }
    val points = remember(topic, range, data, state) {
        fullPoints(topic, range, data ?: ChartFullData(), state)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        // 014 FR-V12 (D-104): one bubble per screen — Weight's empty state has its own PROGRESS bubble.
        val emptyBubble = topic == ChartTopic.WEIGHT && !state.loading && state.trend.isEmpty()
        val bubble = app.kalil.ui.components.tabBubble(app.kalil.ui.components.BubbleKind.PROGRESS)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.testTag(PROGRESS_LIST_TAG),
        ) {
            item(key = "header") {
                app.kalil.ui.components.ScreenHeader(
                    title = stringResource(R.string.nav_progress),
                    bubble = bubble.takeIf { !emptyBubble },
                    contentPadding = PaddingValues(0.dp),
                    subtitle = rangeDates(points)?.let { dates -> { Text(dates) } },
                )
            }
            item(key = "topics") { TopicSelector(topic) { topic = it } }
            if (emptyBubble) {
                item(key = "empty") {
                    EmptyState(
                        title = stringResource(R.string.progress_empty_title),
                        body = stringResource(R.string.progress_empty_body),
                        bubble = app.kalil.ui.components.BubbleKind.PROGRESS, // 013 A-3 (E2)
                    )
                }
            } else if (topic != ChartTopic.WEIGHT || state.trend.isNotEmpty()) {
                item(key = "chart") {
                    TopicChartCard(topic, range, points, state, data, onOpenMethod, onRange = {
                        ranges = withRange(ranges, topic, it)
                    }) { section ->
                        onOpenChart?.let { open -> { open(ChartFullDest(topic.name, range.name, section)) } }
                    }
                }
            }
            topicCards(
                topic,
                TopicCards(state, patterns, weekly, latestStory, consistency),
                TopicActions(onLogWeight, onMaintenance, onOpenStory),
            )
            item(key = "more") {
                MoreSection(
                    showWeighIns = state.trend.isNotEmpty(),
                    onWeighIns,
                    onPastFasts = { pastFasts = true },
                    onWorkouts = onOpenWorkouts,
                    // 014 A-36: „איך נקבע היעד“ → the Calories full view at that section (1 tap, as the
                    // Target tab was).
                    onHowTarget = onOpenChart?.let { open ->
                        { open(ChartFullDest(ChartTopic.CALORIES.name, ChartRange.MONTH.name, ChartFullDest.TARGET)) }
                    },
                )
            }
        }
    }
}

/** D-107: the four topics, in the selector's order. */
internal val PROGRESS_TOPICS = listOf(ChartTopic.CALORIES, ChartTopic.WEIGHT, ChartTopic.STEPS, ChartTopic.PROTEIN)

/** Each topic's range, kept in memory only (A-7); weight opens on a month (1.9.3, T669), the bars on a week. */
internal fun rangeOf(saved: String, topic: ChartTopic): ChartRange =
    saved.split(',').firstNotNullOfOrNull { pair ->
        pair.split('=').takeIf { it.size == 2 && it[0] == topic.name }?.let { ChartRange.valueOf(it[1]) }
    } ?: if (topic == ChartTopic.WEIGHT) ChartRange.MONTH else ChartRange.WEEK

internal fun withRange(saved: String, topic: ChartTopic, range: ChartRange): String =
    (saved.split(',').filter { it.isNotEmpty() && !it.startsWith("${topic.name}=") } + "${topic.name}=${range.name}")
        .joinToString(",")

/** The header's subtitle: the dates of the range in view („1.11–7.11“, one isolated run); none without points. */
@Composable
private fun rangeDates(points: List<ChartPoint>): String? {
    val first = points.firstOrNull() ?: return null
    return ltr("${shortDate(first.start)}–${shortDate(points.last().end)}")
}

/**
 * FR-V22 (ux §4): a 48 dp segmented pill. The ink indicator slides to the chosen topic (spatial default; it jumps
 * under reduce motion). From 150 % text the topics stand in two rows of two, whole, at 12 sp or more (FR-V02).
 */
@Composable
internal fun TopicSelector(selected: ChartTopic, onSelect: (ChartTopic) -> Unit) {
    val large = LocalDensity.current.fontScale >= STACK_FONT_SCALE
    val perRow = if (large) 2 else PROGRESS_TOPICS.size
    Surface(
        shape = if (large) CardShape else CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().testTag(TOPICS_TAG),
    ) {
        Column(Modifier.padding(4.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PROGRESS_TOPICS.chunked(perRow).forEach { row ->
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val index = row.indexOf(selected)
                    val width = maxWidth / row.size
                    val reduced = rememberReduceMotion()
                    val x by animateDpAsState(
                        width * index.coerceAtLeast(0),
                        if (reduced) snap() else KalilMotion.Spatial.default(),
                        label = "topic indicator",
                    )
                    if (index >= 0) {
                        Box(
                            Modifier.offset(x = x).width(width).heightIn(min = 48.dp).height(48.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                                .testTag(TOPIC_INDICATOR_TAG),
                        )
                    }
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { t -> TopicItem(t, t == selected, Modifier.weight(1f)) { onSelect(t) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopicItem(topic: ChartTopic, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(topicLabelRes(topic)),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** The topic's chart in a surface card (ux §4: padding 14/14/8); weight keeps its shared key from the home tile. */
@Suppress("LongParameterList")
@Composable
private fun TopicChartCard(
    topic: ChartTopic,
    range: ChartRange,
    points: List<ChartPoint>,
    state: ProgressUiState,
    data: ChartFullData?,
    onOpenMethod: (() -> Unit)?,
    onRange: (ChartRange) -> Unit,
    /** The full view at [section] (null = the top, [ChartFullDest.TABLE] = the table); null = no ⤢. */
    onOpenFull: (section: String?) -> (() -> Unit)?,
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().let {
            if (topic == ChartTopic.WEIGHT) it.kalilShared(app.kalil.ui.navigation.SharedKeys.WEIGHT) else it
        },
    ) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp)) {
            KalilChart(
                topic = topic,
                range = range,
                points = points,
                goal = fullGoal(topic, points, data ?: ChartFullData(), state),
                firstWeek = fullFirstWeek(topic, data ?: ChartFullData()),
                onRangeChange = onRange,
                onOpenFull = onOpenFull(null),
                onOpenTable = onOpenFull(ChartFullDest.TABLE),
                summary = if (topic == ChartTopic.WEIGHT) weightA11y(state, range, points) else null,
            )
            if (topic == ChartTopic.WEIGHT) {
                NewLow(points, state)
                GoalDateLines(state, onOpenMethod = onOpenMethod)
            }
        }
    }
}

/** What the topic cards read (plan §4.1). */
internal class TopicCards(
    val state: ProgressUiState,
    val patterns: app.kalil.habits.PatternsUi?,
    val weekly: WeeklyReviewUi?,
    val latestStory: String?,
    val consistency: List<app.kalil.core.day.WeekBar>,
)

internal class TopicActions(
    val onLogWeight: () -> Unit,
    val onMaintenance: () -> Unit,
    val onOpenStory: (String) -> Unit,
)

/**
 * Plan §4.1 (D-110): each 1.9.3 card in its place under the chart — the Weight topic's „שקילה“, the maintenance,
 * regain and unconfirmed-weigh-in notes and the summary tiles; the weekly summary and its Story under Calories;
 * „ימים עם רישום“ and the patterns under every topic.
 */
private fun LazyListScope.topicCards(topic: ChartTopic, c: TopicCards, a: TopicActions) {
    val state = c.state
    if (topic == ChartTopic.WEIGHT) {
        if (state.trend.isNotEmpty()) item(key = "summary") { Summary(state) }
        item(key = "weigh") {
            Button(onClick = a.onLogWeight, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(R.string.area_quick_weigh))
            }
        }
        if (state.proposeMaintenance) item(key = "maintenance") { MaintenanceCard(a.onMaintenance) }
        if (state.regainAlert) item(key = "regain") { RegainNote() }
        if (state.unconfirmedDays.isNotEmpty()) {
            item(key = "unconfirmed") {
                Text(
                    stringResource(R.string.progress_unconfirmed, state.unconfirmedDays.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    // 008 FR-E62: „ימים עם רישום“, under every topic (D-73's 8 weekly bars, no new metric).
    if (c.consistency.any { it.logged > 0 }) item(key = "consistency") { ConsistencyCard(c.consistency) }
    if (topic == ChartTopic.CALORIES) {
        c.latestStory?.let { id ->
            item(key = "story") {
                androidx.compose.material3.FilledTonalButton(
                    onClick = { a.onOpenStory(id) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.story_open)) }
            }
        }
        c.weekly?.let { w -> item(key = "weekly") { WeeklySummaryCard(w.weekStart, w.stats, w.narrative) } }
    }
    c.patterns?.let { item(key = "patterns") { PatternsCard(it) } }
}

/** Milestone (US-D7 #2): a new lowest trend — shown under the chart, never over the data (015 G-17: one place). */
@Composable
private fun NewLow(points: List<ChartPoint>, full: ProgressUiState) {
    val trend = points.mapNotNull { it.trend }
    if (trend.size > 1 && full.trend.isNotEmpty() && trend.last() <= full.trend.min()) {
        Text(
            stringResource(R.string.chart_new_low, kg(trend.last())),
            style = MaterialTheme.typography.labelLarge,
            color = KalilTheme.data.weightTrend,
        )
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
    val weighInsByDay = weighIns.associate { (i, kg) -> first.plusDays(i.toLong()) to kg }
    return app.kalil.core.chart.ChartSeries.weight(weighInsByDay, trendByDay(first), weightEnd(first), range)
}

/** BUG-181: the last trend when his last weigh-in is older than [range] — the readout names it (never plotted). */
internal fun ProgressUiState.lastTrend(range: ChartRange): app.kalil.core.chart.LastTrend? {
    val first = firstDay ?: return null
    return app.kalil.core.chart.ChartSeries.lastTrend(trendByDay(first), weightEnd(first), range)
}

private fun ProgressUiState.trendByDay(first: java.time.LocalDate) =
    trend.withIndex().associate { (i, kg) -> first.plusDays(i.toLong()) to kg }

private fun ProgressUiState.weightEnd(first: java.time.LocalDate) =
    today ?: first.plusDays((trend.size - 1).coerceAtLeast(0).toLong())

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
        firstWeek = false, // weight has its own readout (FR-G04)
        onRangeChange = { range = it },
        onOpenFull = onOpenChart?.let { open ->
            { open(app.kalil.ui.navigation.ChartFullDest(app.kalil.core.chart.ChartTopic.WEIGHT.name, range.name)) }
        },
        onOpenTable = onOpenChart?.let { open ->
            {
                open(
                    app.kalil.ui.navigation.ChartFullDest(
                        app.kalil.core.chart.ChartTopic.WEIGHT.name,
                        range.name,
                        app.kalil.ui.navigation.ChartFullDest.TABLE,
                    ),
                )
            }
        },
        lastTrend = remember(full, range) { full.lastTrend(range) },
        summary = weightA11y(full, range, points),
    )
    NewLow(points, full)
}

@Composable
internal fun Summary(state: ProgressUiState) {
    val tiles = listOf(
        Tile(stringResource(R.string.progress_trend), state.latestTrendKg?.let { kg(it) } ?: "—"),
        // DS-2: the same U+2212 minus as the pace tile beside them.
        Tile(stringResource(R.string.progress_change_7), state.change7Kg?.let { minusKg(it) } ?: "—"),
        // R-20: an empty tile says why, never a bare dash.
        Tile(
            stringResource(R.string.progress_change_30),
            state.change30Kg?.let { minusKg(it) } ?: stringResource(R.string.progress_needs_month),
        ),
        paceTile(state.pace), // 015 FR-D21: the 4th tile, nothing lost (D-110)
    )
    // T479 (F32 E1, P5): at large text tiles side by side wrap to 4–5 lines; stacked, each stays short. 015: 2 × 2.
    TileGrid(tiles) { tile, modifier -> Stat(tile, modifier) }
}

/** T479: a heading and rows that read as buttons (role Button, ≥ 48 dp, a chevron that mirrors in RTL). */
@Composable
private fun MoreSection(
    showWeighIns: Boolean,
    onWeighIns: () -> Unit,
    onPastFasts: () -> Unit,
    onWorkouts: (() -> Unit)? = null,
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
                // 014 A-7 (D-110): the Workouts tab's place — Movement lists them; 1 tap, as the tab was.
                onWorkouts?.let {
                    androidx.compose.material3.HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    MoreRow(stringResource(R.string.progress_tab_workouts), it)
                }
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
private fun Stat(tile: Tile, modifier: Modifier) {
    Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        Column(Modifier.padding(12.dp).semantics(mergeDescendants = true) {}) {
            Text(
                tile.label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(tile.value, style = MaterialTheme.typography.titleMedium)
            tile.detail?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
internal fun kg(value: Double) =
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
        today = LocalDate.of(2026, 11, 7),
    ).let { s ->
        // DS-3: the pace its weigh-ins give, from :core as in the ViewModel. The date stays None (screens that copy
        // this sample keep their layout; the date states have their own fixtures in PaceScreenshotTest).
        val first = s.firstDay!!
        val weighed = s.weighIns.toMap()
        val points = trend.mapIndexed { i, t ->
            app.kalil.core.trend.TrendPoint(first.plusDays(i.toLong()), weighed[i] ?: t, t, i !in weighed, false)
        }
        s.copy(pace = app.kalil.core.trend.WeightPace.of(points, s.today!!))
    }

    /** 30 days of calories ending on [sample]'s today: logged days around the target, a few unlogged, today so far. */
    @Suppress("MagicNumber")
    val calories: ChartFullData = LocalDate.of(2026, 11, 7).let { today ->
        ChartFullData(
            loading = false,
            today = today,
            days = (0L until 30L).associate { back ->
                val day = today.minusDays(back)
                val kcal = if (back == 0L) 1100.0 else 1700.0 + (back * 137) % 500
                day to DayInput(kcal.takeIf { back % 9 != 4L }, 1950.0, entries = 3)
            },
        )
    }
}

private const val GOAL_NEAR_KG = 5.0

/** 014 T670: the Progress list (tests scroll it to the „עוד“ rows). */
internal const val PROGRESS_LIST_TAG = "progress_list"

/** 014 T675: the topic selector. */
internal const val TOPICS_TAG = "progress_topics"
internal const val TOPIC_INDICATOR_TAG = "progress_topic_indicator"

/** The goal line fits the chart when it is within [GOAL_NEAR_KG] of the weights shown. */
internal fun goalNear(goal: Double, data: List<Double>): Boolean =
    data.isEmpty() || goal >= data.min() - GOAL_NEAR_KG && goal <= data.max() + GOAL_NEAR_KG
