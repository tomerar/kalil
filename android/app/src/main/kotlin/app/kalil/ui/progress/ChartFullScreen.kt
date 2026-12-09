package app.kalil.ui.progress

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.chart.ChartDayKind
import app.kalil.core.chart.ChartPoint
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartSeries
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.Comparison
import app.kalil.core.chart.MacroSplit
import app.kalil.core.target.GoalDate
import app.kalil.core.trend.Pace
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.ui.components.ChartWindow
import app.kalil.ui.components.KalilChart
import app.kalil.ui.components.KalilChartPair
import app.kalil.ui.components.formatValue
import app.kalil.ui.components.isolate
import app.kalil.ui.components.ltr
import app.kalil.ui.components.okRule
import app.kalil.ui.components.readoutText
import app.kalil.ui.components.signedLtr
import app.kalil.ui.components.topicLabelRes
import app.kalil.ui.components.unitOf
import app.kalil.ui.navigation.ChartFullDest
import app.kalil.ui.navigation.kalilShared
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/** What a full-view row does on a tap (plan §3.4); week and month rows expand instead. */
class ChartFullActions(
    val onBack: () -> Unit = {},
    /** Calories and protein: Food on that day. */
    val onOpenFood: (LocalDate) -> Unit = {},
    /** Water: Water on that day. */
    val onOpenWater: (LocalDate) -> Unit = {},
    /** 013 FR-I02: „איך זה מחושב?“ under „איך נקבע היעד“; null = not shown (tests). */
    val onHowCalculated: (() -> Unit)? = null,
)

@Composable
fun ChartFullRoute(
    topic: ChartTopic,
    initialRange: ChartRange,
    section: String?,
    actions: ChartFullActions,
    viewModel: ChartFullViewModel = hiltViewModel(),
    progress: ProgressViewModel = hiltViewModel(),
    weighIns: WeighInsViewModel = hiltViewModel(),
    // 015 FR-D33 (A-10): the pair's calories in the Weight full view (the Calories one has them already).
    pair: ChartFullViewModel = hiltViewModel(key = "pair"),
) {
    LaunchedEffect(topic) { viewModel.show(topic) }
    LaunchedEffect(topic) { if (topic == ChartTopic.WEIGHT) pair.show(ChartTopic.CALORIES) }
    val pairData by pair.state.collectAsStateWithLifecycle()
    val data by viewModel.state.collectAsStateWithLifecycle()
    val weight by progress.state.collectAsStateWithLifecycle()
    val rows by weighIns.rows.collectAsStateWithLifecycle()
    ChartFullScreen(
        topic,
        initialRange,
        section,
        data,
        weight,
        rows,
        ChartFullActions(
            onBack = actions.onBack,
            onOpenFood = {
                viewModel.openDay(it)
                actions.onOpenFood(it)
            },
            onOpenWater = {
                viewModel.openDay(it)
                actions.onOpenWater(it)
            },
            onHowCalculated = actions.onHowCalculated,
        ),
        onEditWeighIn = weighIns::edit,
        onDeleteWeighIn = weighIns::delete,
        pairData = pairData.takeIf { topic == ChartTopic.WEIGHT },
    )
}

/**
 * 014 T670 (FR-G07, plan §3.4): a chart's full view — the chart at 220 dp, four summary tiles, for calories the
 * macro split and „איך נקבע היעד“ (the Target tab's cards, A-15: `section = TARGET` opens there), and „כל הנתונים“:
 * every plotted value in a table, newest first (SC-G2: the rows are the chart's own points and readouts).
 */
@Suppress("LongParameterList", "LongMethod")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartFullScreen(
    topic: ChartTopic,
    initialRange: ChartRange,
    section: String?,
    data: ChartFullData,
    weight: ProgressUiState,
    weighIns: List<WeightEntryEntity>,
    actions: ChartFullActions,
    onEditWeighIn: (WeightEntryEntity, Double) -> Unit = { _, _ -> },
    onDeleteWeighIn: (String) -> Unit = {},
    /** 015 FR-D33: the calories for the pair in the Weight full view; the Calories one uses [data]. */
    pairData: ChartFullData? = null,
) {
    var range by rememberSaveable { mutableStateOf(initialRange) }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    // 015 FR-D10, FR-D11 (A-22): the zoom window — kept through rotation and process death; a new range resets it.
    var window by rememberSaveable(range, stateSaver = ChartWindow.Saver) { mutableStateOf<ChartWindow?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val points = remember(topic, range, data, weight) { fullPoints(topic, range, data, weight) }
    val goal = fullGoal(topic, points, data, weight)
    val firstWeek = fullFirstWeek(topic, data)
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // 015 FR-D31: the learned weeks' burn, calories only (never a watch's calories, D-97).
    val energy = remember(topic, points, data.learned) {
        data.learned.takeIf { topic == ChartTopic.CALORIES && it.isNotEmpty() }?.let { ChartSeries.energy(points, it) }
    }
    var scrolled by rememberSaveable { mutableStateOf(false) }
    val landing = when {
        section == ChartFullDest.TARGET && topic == ChartTopic.CALORIES -> HOW_TARGET_KEY
        section == ChartFullDest.TABLE -> TABLE_KEY
        else -> null
    }
    val ready = !data.loading && !weight.loading
    LaunchedEffect(landing, ready) {
        // A-15, A-14: open at „איך נקבע היעד“ or „כל הנתונים“ once, when the list has its items (restored after process
        // death) — by item key, so the items above can change.
        if (landing != null && ready && !scrolled) {
            list.scrollToKey(landing)
            scrolled = true
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(topicLabelRes(topic))) },
                // 015 FR-D11: the compact bar in landscape.
                expandedHeight = if (landscape) COMPACT_BAR else TopAppBarDefaults.TopAppBarExpandedHeight,
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        BoxWithConstraints {
            // 015 FR-D01, FR-D11: in landscape the plot takes the height left after the bar and the readout row,
            // at least 200 dp. shortcut: the readout row counts as its 72 dp minimum × the font scale; measure it if
            // it ever grows.
            val plotHeight = if (landscape) {
                val row = READOUT_ROW * LocalDensity.current.fontScale.coerceAtLeast(1f)
                (maxHeight - padding.calculateTopPadding() - row - LANDSCAPE_CHROME).coerceAtLeast(MIN_LANDSCAPE_PLOT)
            } else {
                FULL_PLOT
            }
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding(),
                    bottom = 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize().testTag(FULL_TAG),
            ) {
                item(key = "chart") {
                    KalilChart(
                        topic,
                        range,
                        points,
                        goal,
                        firstWeek = firstWeek,
                        onRangeChange = { range = it },
                        plotHeight = plotHeight,
                        lastTrend = weight.lastTrend(range).takeIf { topic == ChartTopic.WEIGHT },
                        fullView = true,
                        window = window,
                        onWindowChange = { window = it },
                        wide = landscape,
                        summary = if (topic == ChartTopic.WEIGHT) weightA11y(weight, range, points) else null,
                        energy = energy,
                    )
                }
                item(key = "tiles") {
                    val learned = data.learned.takeIf { topic == ChartTopic.CALORIES }
                    val compare = remember(topic, range, data) { fullCompare(topic, range, data) }
                    SummaryTiles(topic, points, firstWeek, weight, learned, compare, range) {
                        scope.launch { list.scrollToKey(HOW_TARGET_KEY) }
                    }
                }
                if (topic == ChartTopic.WEIGHT) pairItem(range, pairData, weight)
                if (topic == ChartTopic.CALORIES) {
                    item(key = "split") { SplitCard(macroSplit(points, data)) }
                    pairItem(range, data, weight)
                    howTarget(weight, actions.onHowCalculated)
                }
                table(topic, range, points, goal) { p -> rowTap(topic, p, weighIns, actions) { editingId = it } }
            }
        }
    }
    editingId?.let { id -> weighIns.firstOrNull { it.id == id } }?.let { row ->
        WeighInEditor(row, onSave = { onEditWeighIn(row, it) }, onDelete = { onDeleteWeighIn(row.id) }) {
            editingId = null
        }
    }
}

/**
 * 015 FR-D33: „קלוריות ומשקל יחד“ — the range's calories over the weight trend at the same x positions
 * ([ChartSeries.weightAt]). Its own zoom window (one for both plots), reset by a new range. Nothing until the calories
 * have loaded.
 */
private fun LazyListScope.pairItem(range: ChartRange, cal: ChartFullData?, weight: ProgressUiState) {
    if (cal?.today == null || cal.loading) return
    item(key = PAIR_KEY) {
        var window by rememberSaveable(range, stateSaver = ChartWindow.Saver) { mutableStateOf<ChartWindow?>(null) }
        val calories = remember(range, cal, weight) { fullPoints(ChartTopic.CALORIES, range, cal, weight) }
        val kg = remember(calories, weight, range) { ChartSeries.weightAt(calories, weight.weightPoints(range)) }
        KalilChartPair(
            range,
            calories,
            kg,
            fullGoal(ChartTopic.CALORIES, calories, cal, weight),
            window,
            { window = it },
        )
    }
}

/** 015 FR-D30: every bar topic is compared with the period before; weight has pace instead. */
internal fun fullCompare(topic: ChartTopic, range: ChartRange, data: ChartFullData): Comparison? =
    data.today?.takeUnless { topic == ChartTopic.WEIGHT }?.let { ChartSeries.compare(data.days, it, range) }

/** The points the chart plots — the table reads the very same list (SC-G2). */
internal fun fullPoints(
    topic: ChartTopic,
    range: ChartRange,
    data: ChartFullData,
    weight: ProgressUiState,
): List<ChartPoint> =
    when {
        topic == ChartTopic.WEIGHT -> weight.weightPoints(range)
        data.today == null -> emptyList()
        else -> ChartSeries.series(data.days, data.today, range)
    }

/** FR-V41 (BUG-176): the first week from his stored days, not the range; weight has its own readout. */
internal fun fullFirstWeek(topic: ChartTopic, data: ChartFullData): Boolean =
    topic != ChartTopic.WEIGHT && (data.today == null || ChartSeries.firstWeek(data.days, data.today))

internal fun fullGoal(
    topic: ChartTopic,
    points: List<ChartPoint>,
    data: ChartFullData,
    weight: ProgressUiState,
): Double? =
    when (topic) {
        // FR-G03: the goal line shows today's target — a bucket's own days, never its average (BUG-170).
        ChartTopic.CALORIES ->
            points.flatMap { it.days.ifEmpty { listOf(it) } }.lastOrNull { it.target != null }?.target
        ChartTopic.WEIGHT -> {
            val shown = points.mapNotNull { it.trend } + points.mapNotNull { it.value }
            weight.goalKg?.takeIf { goalNear(it, shown) }
        }
        else -> data.goal
    }

/** „חלוקה ממוצעת“ over the range's counted days (LOGGED and FASTED; a fast has no grams and is left out). */
private fun macroSplit(points: List<ChartPoint>, data: ChartFullData): MacroSplit? {
    val today = data.today ?: return null
    val first = points.firstOrNull()?.start ?: return null
    val counted = data.days.filter { (day, input) ->
        day >= first && ChartSeries.kind(input, day, today) == ChartDayKind.LOGGED
    }.keys
    return MacroSplit.of(counted.mapNotNull { data.macros[it] })
}

private fun rowTap(
    topic: ChartTopic,
    p: ChartPoint,
    weighIns: List<WeightEntryEntity>,
    actions: ChartFullActions,
    edit: (String) -> Unit,
): (() -> Unit)? = when (topic) {
    ChartTopic.CALORIES, ChartTopic.PROTEIN -> ({ actions.onOpenFood(p.start) })
    ChartTopic.WATER -> ({ actions.onOpenWater(p.start) })
    ChartTopic.WEIGHT -> weighIns.filter { it.deletedAt == null && it.logicalDay == p.start.toString() }
        .maxByOrNull { it.updatedAt }?.let { row -> { edit(row.id) } }
    ChartTopic.STEPS, ChartTopic.MICRO -> null
}

@Composable
private fun SummaryTiles(
    topic: ChartTopic,
    points: List<ChartPoint>,
    firstWeek: Boolean,
    weight: ProgressUiState,
    /** 015 FR-D32: calories' learned weeks (the „מאזן משוער“ tile); null = no tile. */
    learned: List<Pair<LocalDate, Int>>? = null,
    /** 015 FR-D30: the period before (the „לעומת …“ tile); null = no tile (weight). */
    compare: Comparison? = null,
    range: ChartRange = ChartRange.MONTH,
    onHowEnergy: () -> Unit = {},
) {
    val locale = LocalConfiguration.current.locales[0]
    val unit = unitOf(topic)

    fun v(x: Double?) =
        x?.let { ltrIn(locale, formatValue(it, topic, locale)) + (unit?.let { u -> " $u" } ?: "") } ?: "—"
    var howDate by rememberSaveable { mutableStateOf(false) }
    val pace = weight.pace as? Pace.Known
    val tiles = if (topic == ChartTopic.WEIGHT) {
        // 015 FR-D25: six tiles (five with no date to give); D15-04 (A-51): the date tile opens „איך חישבתי“.
        val dated = weight.goalDate is GoalDate.OnDate || weight.goalDate == GoalDate.Far
        weightTiles(weight, points, onHowDate = { howDate = true }.takeIf { pace != null && dated })
    } else {
        val s = ChartSeries.summary(points, okRule(topic))
        val ok = when (topic) {
            ChartTopic.CALORIES -> R.string.full_ok_cal
            ChartTopic.PROTEIN -> R.string.full_ok_protein
            else -> R.string.full_ok_steps
        }
        listOfNotNull(
            // T680 (FR-V41): no average in the first week — the readout says „אחרי שבוע אראה ממוצע“.
            Tile(stringResource(R.string.full_avg), v(s.average.takeUnless { firstWeek })),
            Tile(stringResource(R.string.full_min), v(s.min)),
            Tile(stringResource(R.string.full_max), v(s.max)),
            // A-11(e): MICRO has no goal, so no "days at the goal" tile.
            Tile(stringResource(ok), stringResource(R.string.full_ok_value, s.daysOk, s.daysCounted))
                .takeUnless { topic == ChartTopic.MICRO },
            compare?.let { compareTile(topic, range, it, unit) },
            learned?.let { energyTile(points, it, onHowEnergy) },
        )
    }
    // ux §Full view: a 2×2 grid, corner 20; 015 FR-D25: stacked at 150 % font.
    TileGrid(tiles) { tile, modifier ->
        val tap = tile.onTap?.let { open ->
            Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = open).testTag(DATE_TILE_TAG)
        } ?: Modifier
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = modifier.clip(RoundedCornerShape(20.dp)).then(tap),
        ) {
            Column(Modifier.padding(12.dp).semantics(mergeDescendants = true) {}) {
                Text(
                    tile.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(tile.value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                tile.detail?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                tile.onHow?.let { how ->
                    TextButton(onClick = how, modifier = Modifier.heightIn(min = 48.dp).testTag(HOW_ENERGY_TAG)) {
                        Text(stringResource(R.string.how_calculated))
                    }
                }
            }
        }
    }
    if (howDate && pace != null) HowPaceSheet(pace, weight.goalDate, weight.goalKg, null) { howDate = false }
}

/** A-3: grams and share of the calories only — no carbs or fat target is stored, so none is shown. */
@Composable
private fun SplitCard(split: MacroSplit?) {
    if (split == null) return
    val locale = LocalConfiguration.current.locales[0]
    val parts = listOf(
        Triple(R.string.manual_protein, split.proteinPct, split.proteinG),
        Triple(R.string.manual_carbs, split.carbsPct, split.carbsG),
        Triple(R.string.manual_fat, split.fatPct, split.fatG),
    )
    val colors = listOf(KalilTheme.data.protein, KalilTheme.data.carbs, KalilTheme.data.fat)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag(SPLIT_TAG)) {
        Text(
            stringResource(R.string.full_split),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Row(Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(8.dp))) {
            parts.forEachIndexed { i, (_, pct, _) ->
                if (pct > 0) {
                    Box(
                        Modifier.weight(pct.toFloat()).fillMaxHeight().background(colors[i]),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            ltr("$pct%"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = onMacro(colors[i]),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        parts.forEachIndexed { i, (name, pct, grams) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(colors[i]))
                Text(
                    stringResource(name) + " · " +
                        isolate(
                            ltr(formatValue(grams, ChartTopic.PROTEIN, locale)) + " " + stringResource(R.string.unit_g),
                        ) +
                        " · " + isolate("$pct%") + " " + stringResource(R.string.full_split_of),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

private fun onMacro(fill: Color): Color = if (fill.luminance() > LIGHT_FILL) ON_LIGHT_FILL else Color.White

/** „איך נקבע היעד“ — the old Target tab: the link to „איך קליל מחשב“ and the weekly targets with their reasons. */
private fun LazyListScope.howTarget(weight: ProgressUiState, onHowCalculated: (() -> Unit)?) {
    item(key = HOW_TARGET_KEY) {
        Text(
            stringResource(R.string.full_how_target),
            style = MaterialTheme.typography.titleMedium,
            // 014 A-15: where the hero's ring lands (shared element; reduce motion → the route's fade).
            modifier = Modifier.padding(top = 8.dp).kalilShared(app.kalil.ui.navigation.SharedKeys.RING)
                .semantics { heading() }.testTag(HOW_TARGET_KEY),
        )
    }
    // 015 FR-D32 (A-57): where „איך חישבתי“ on „מאזן משוער“ lands — each learned week's burn is listed below.
    item(key = "how_energy_note") {
        Text(
            stringResource(R.string.how_energy_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    targetCards(weight, onHowCalculated)
}

@Suppress("LongParameterList")
private fun LazyListScope.table(
    topic: ChartTopic,
    range: ChartRange,
    points: List<ChartPoint>,
    goal: Double?,
    tap: (ChartPoint) -> (() -> Unit)?,
) {
    if (points.none { it.value != null || it.trend != null }) return
    item(key = TABLE_KEY) {
        Text(
            stringResource(R.string.full_table),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
        )
    }
    item(key = "table") { Table(topic, range, points, goal, tap) }
}

@Composable
private fun Table(
    topic: ChartTopic,
    range: ChartRange,
    points: List<ChartPoint>,
    goal: Double?,
    tap: (ChartPoint) -> (() -> Unit)?,
) {
    val bucket = topic != ChartTopic.WEIGHT && (range == ChartRange.QUARTER || range == ChartRange.YEAR)
    var all by rememberSaveable(range) { mutableStateOf(false) }
    var open by rememberSaveable(range) { mutableStateOf<String?>(null) }
    val newest = points.indices.reversed().toList()
    val shown = if (all) newest else newest.take(TABLE_ROWS)
    Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column {
            shown.forEachIndexed { n, i ->
                if (n > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                val p = points[i]
                if (bucket) {
                    val expanded = open == p.start.toString()
                    TableRow(readoutText(topic, range, points, goal, i), topic, TABLE_ROW_TAG) {
                        open = if (expanded) null else p.start.toString()
                    }
                    if (expanded) {
                        val days = p.days // the week's or month's own days, oldest first
                        days.indices.reversed().forEach { d ->
                            TableRow(
                                readoutText(topic, ChartRange.MONTH, days, goal, d),
                                topic,
                                TABLE_DAY_TAG,
                                inset = true,
                                onClick = tap(days[d]),
                            )
                        }
                    }
                } else {
                    TableRow(readoutText(topic, range, points, goal, i), topic, TABLE_ROW_TAG, onClick = tap(p))
                }
            }
            val rest = newest.size - shown.size
            if (rest > 0) {
                val res = when {
                    !bucket -> R.plurals.full_more_days
                    range == ChartRange.YEAR -> R.plurals.full_more_months
                    else -> R.plurals.full_more_weeks
                }
                TextButton(onClick = { all = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(pluralStringResource(res, rest, rest))
                }
            }
        }
    }
}

@Composable
private fun TableRow(
    r: app.kalil.ui.components.Readout,
    topic: ChartTopic,
    tag: String,
    inset: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val locale = LocalConfiguration.current.locales[0]
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(start = if (inset) 32.dp else 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
            .semantics(mergeDescendants = true) {}
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(r.label, fontSize = 13.5.sp)
            r.detail?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Spacer(Modifier.size(8.dp))
        Text(
            tableValue(r, topic, locale),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

/** SC-G2: the number a row shows — the readout's number, formatted as the chart formats it. */
internal fun tableValue(r: app.kalil.ui.components.Readout, topic: ChartTopic, locale: java.util.Locale): String =
    r.number?.let { ltrIn(locale, formatValue(it, topic, locale)) + (r.unit?.let { u -> " $u" } ?: "") } ?: "—"

/**
 * 015 FR-D30: „לעומת 30 הימים שלפני / ‎−50‎ קק״ל ליום / לפני: 1,830“ — signed with U+2212, no colour for direction;
 * „—“ + „אין מספיק ימים לפני“ when either period is too thin.
 */
@Composable
private fun compareTile(topic: ChartTopic, range: ChartRange, c: Comparison, unit: String?): Tile {
    val label = stringResource(
        when (range) {
            ChartRange.WEEK -> R.string.compare_week
            ChartRange.MONTH -> R.string.compare_month
            ChartRange.QUARTER -> R.string.compare_quarter
            ChartRange.YEAR -> R.string.compare_year
        },
    )
    if (c !is Comparison.Known) return Tile(label, "—", stringResource(R.string.compare_not_enough))
    val locale = LocalConfiguration.current.locales[0]
    val size = formatValue(kotlin.math.abs(c.delta), topic, locale)
    val signed = when {
        size.none { it in '1'..'9' } -> ltr(size) // rounds to 0: no sign
        c.delta > 0 -> signedLtr("+$size")
        else -> signedLtr("−$size")
    }
    val value = stringResource(R.string.compare_value, signed, unit.orEmpty()).replace("  ", " ")
    return Tile(label, value, stringResource(R.string.compare_before, ltr(formatValue(c.before, topic, locale))))
}

/** [ltr] for a known locale, outside composition. */
private fun ltrIn(locale: java.util.Locale, text: String): String =
    if (android.text.TextUtils.getLayoutDirectionFromLocale(locale) == android.view.View.LAYOUT_DIRECTION_RTL) {
        app.kalil.ui.components.ltrRun(text)
    } else {
        text
    }

internal const val FULL_TAG = "chart_full"
internal const val SPLIT_TAG = "chart_full_split"
internal const val TABLE_ROW_TAG = "chart_full_row"
internal const val TABLE_DAY_TAG = "chart_full_day"
internal const val HOW_TARGET_KEY = "how_target"
internal const val HOW_ENERGY_TAG = "how_energy"
internal const val DATE_TILE_TAG = "goal_date_tile"
internal const val PAIR_KEY = "pair"
internal const val TABLE_KEY = "table_title"
private const val TABLE_ROWS = 31
private const val LIGHT_FILL = 0.6f
private val ON_LIGHT_FILL = Color(0xFF1B1B1B)
private val FULL_PLOT = 300.dp

/** 015 FR-D11: the compact landscape bar; the readout row's minimum; under it, the gap, label band and margin. */
private val COMPACT_BAR = 56.dp
private val READOUT_ROW = 72.dp
private val LANDSCAPE_CHROME = 48.dp
private val MIN_LANDSCAPE_PLOT = 200.dp

/** 015 A-14: scrolls to the item with [key], wherever the items above it put it. */
internal suspend fun LazyListState.scrollToKey(key: Any) {
    // Opened from a link, the list may not have laid out its items yet.
    androidx.compose.runtime.snapshotFlow { layoutInfo.totalItemsCount }.first { it > 0 }
    for (i in 0 until layoutInfo.totalItemsCount) {
        scrollToItem(i)
        val found = layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
        if (found != null) return scrollToItem(found.index)
    }
}
