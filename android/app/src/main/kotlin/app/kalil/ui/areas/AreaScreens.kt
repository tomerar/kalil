package app.kalil.ui.areas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.core.med.ModuleEntry
import app.kalil.core.med.ModuleGate
import app.kalil.core.model.WorkoutType
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.ui.components.BubbleKind
import app.kalil.ui.components.BubbleSize
import app.kalil.ui.components.KalilBubble
import app.kalil.ui.components.saveHop
import app.kalil.ui.components.AreaAction
import app.kalil.ui.components.AreaActionPill
import app.kalil.ui.components.FrameAreaAction
import app.kalil.ui.theme.KalilTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.kalil.ui.food.DayHeader
import app.kalil.ui.movement.MovementViewModel
import app.kalil.ui.movement.WorkoutDialog
import app.kalil.ui.movement.WorkoutsCard
import app.kalil.ui.progress.ProgressViewModel
import app.kalil.ui.progress.WeighInEditor
import app.kalil.ui.progress.WeighInsViewModel
import app.kalil.ui.progress.WeightChart
import app.kalil.ui.progress.weighInRows
import app.kalil.ui.today.DrinksActions
import app.kalil.ui.today.TodayViewModel
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 011 T610 (FR-H11, ux §4, §5): an area's screen — its name, Back and 🕒 „שינויים“ pre-filtered to the area. Each
 * area is a destination of its own (predictive back comes with the navigation).
 * 014 T676 (FR-V23, FR-V12): one family — Back (48), the title (26/800) and a subtitle, 🕒, the area's bubble at the
 * end; 24 dp to the content; the screen may sit on the area's container ([background]); one 60 dp primary [action]
 * at the bottom, under the change bar on the frame (A-22).
 */
@Composable
fun AreaScaffold(
    title: Int,
    onBack: () -> Unit,
    onOpenChanges: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    /**
     * 014 FR-V12 (D-104): the area's own kind, HEADER (56 dp), at the end of the header (decorative); null on
     * medication and while the screen shows another bubble (one per screen).
     */
    bubble: BubbleKind? = null,
    subtitle: String? = null,
    background: Color = MaterialTheme.colorScheme.background,
    action: AreaAction? = null,
    content: LazyListScope.() -> Unit,
) {
    val onFrame = FrameAreaAction(action)
    Scaffold(
        containerColor = background,
        topBar = { AreaHeader(title, subtitle, bubble, onBack, onOpenChanges) },
        bottomBar = {
            if (action != null && !onFrame) {
                AreaActionPill(
                    action,
                    Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).testTag(AREA_LIST_TAG),
            contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

/** FR-V23: Back (48 dp, a circle), the title and subtitle, 🕒 „שינויים“, the bubble at the end. */
@Composable
private fun AreaHeader(
    title: Int,
    subtitle: String?,
    bubble: BubbleKind?,
    onBack: () -> Unit,
    onOpenChanges: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 12.dp, end = 12.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        androidx.compose.material3.FilledTonalIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(title),
                style = KalilTheme.type.screenTitle,
                modifier = Modifier.semantics { heading() },
            )
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        IconButton(onClick = onOpenChanges) {
            Icon(Icons.Rounded.History, stringResource(R.string.changes_title))
        }
        bubble?.let { KalilBubble(it, BubbleSize.HEADER, Modifier.saveHop()) }
    }
}

/**
 * ux §4: the day's drinks (‹ › day switch), the cups (one tap = one drink, journaled), the timeline whose rows open
 * the drink editor with „מחק“ (no swipe), and „ערוך כוסות“ — the 1.8 drinks card, its functions unchanged.
 * 014 T676 (FR-V23, A-14): restyled as the Water area — on the water container, ‹ date › and 🕒 kept.
 */
@Composable
fun WaterAreaRoute(
    onBack: () -> Unit,
    onOpenChanges: (day: String) -> Unit,
    viewModel: TodayViewModel = hiltViewModel(),
    medVm: app.kalil.ui.med.MedCardViewModel = hiltViewModel(),
    /** 014 T676: ⤢ opens the water full view. */
    onOpenChart: ((app.kalil.ui.navigation.ChartFullDest) -> Unit)? = null,
    /** The chart's days (400, for every range); null (a test rig) = the day's 7-day week from [viewModel]. */
    chartVm: app.kalil.ui.progress.ChartFullViewModel? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 009 FR-RX25: the fluids line after vomiting or diarrhea today (module on, today only), as the 1.8 sheet had it.
    val med by medVm.state.collectAsStateWithLifecycle()
    val fluids = ModuleGate.visible(ModuleEntry.FLUIDS_LINE, med.on) && med.fluids
    LaunchedEffect(chartVm) { chartVm?.show(app.kalil.core.chart.ChartTopic.WATER) }
    val chart = chartVm?.state?.collectAsStateWithLifecycle()?.value
    // T414a–c: on an earlier day the cups log onto that day.
    val day = state.day.takeIf { state.dayOffset > 0 }
    val actions = DrinksActions(
        onAdd = { drink, ml, name -> viewModel.addDrink(drink, ml, name, day) },
        onRemoveLast = viewModel::removeLastDrink,
        onRemove = viewModel::removeWater,
        onEdit = viewModel::editDrink,
        onSaveCups = viewModel::saveCups,
    )
    androidx.compose.runtime.CompositionLocalProvider(app.kalil.ui.today.LocalFluidsLine provides fluids) {
        WaterAreaScreen(
            state,
            actions,
            chart,
            onBack = onBack,
            onOpenChanges = { onOpenChanges(state.day) },
            onPreviousDay = { viewModel.previousDay() },
            onNextDay = { viewModel.nextDay() },
            onOpenChart = onOpenChart,
        )
    }
}

/** 014 T676 (ux §6): the Water area, stateless — the glass, his cups, the day's drinks, the week against his goal. */
@Suppress("LongParameterList")
@Composable
fun WaterAreaScreen(
    state: app.kalil.ui.today.TodayUiState,
    actions: DrinksActions,
    chart: app.kalil.ui.progress.ChartFullData? = null,
    onBack: () -> Unit = {},
    onOpenChanges: () -> Unit = {},
    onPreviousDay: () -> Unit = {},
    onNextDay: () -> Unit = {},
    onOpenChart: ((app.kalil.ui.navigation.ChartFullDest) -> Unit)? = null,
) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    var range by rememberSaveable { mutableStateOf(app.kalil.core.chart.ChartRange.WEEK) }
    AreaScaffold(
        R.string.area_water,
        onBack,
        onOpenChanges,
        bubble = BubbleKind.WATER,
        subtitle = stringResource(
            R.string.water_goal_sub,
            app.kalil.ui.components.ltr(app.kalil.ui.today.litres(state.waterGoalMl, locale)),
        ),
        background = KalilTheme.area.water.container,
    ) {
        // A-14: ‹ date › under the header, following SelectedDay (48 dp each).
        item(key = "day") { DayHeader(state, onPreviousDay, onNextDay, withKcal = false) }
        item(key = "water") {
            app.kalil.ui.today.WaterAreaContent(state, actions) {
                val data = chart ?: weekOf(state)
                val today = data.today
                val points = if (today == null) {
                    emptyList()
                } else {
                    app.kalil.core.chart.ChartSeries.series(data.days, today, range)
                }
                androidx.compose.material3.Surface(
                    shape = app.kalil.ui.theme.CardShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    app.kalil.ui.components.KalilChart(
                        topic = app.kalil.core.chart.ChartTopic.WATER,
                        range = range,
                        points = points,
                        goal = state.waterGoalMl.takeIf { it > 0 }?.toDouble() ?: data.goal,
                        onRangeChange = { range = it },
                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp),
                        onOpenFull = onOpenChart?.let { open ->
                            {
                                open(
                                    app.kalil.ui.navigation.ChartFullDest(
                                        app.kalil.core.chart.ChartTopic.WATER.name,
                                        range.name,
                                    ),
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

/** Without the chart's own days (a rig, a preview): the shown day's week of drinks, as the 1.9.3 strip had it. */
internal fun weekOf(state: app.kalil.ui.today.TodayUiState): app.kalil.ui.progress.ChartFullData {
    val day = runCatching { java.time.LocalDate.parse(state.day) }.getOrNull()
        ?: return app.kalil.ui.progress.ChartFullData(loading = false)
    val goal = state.waterGoalMl.takeIf { it > 0 }?.toDouble()
    val n = state.fluidWeek.size
    return app.kalil.ui.progress.ChartFullData(
        loading = false,
        today = day.plusDays(state.dayOffset.toLong()),
        days = state.fluidWeek.withIndex().associate { (i, ml) ->
            day.minusDays((n - 1 - i).toLong()) to app.kalil.core.chart.DayInput.measured(ml.toDouble(), goal)
        },
        goal = goal,
    )
}

/** ux §5, A-26: the trend chart, „שקילה“ and the weigh-ins — a row opens its editor with „מחק“ (journaled). */
@Composable
fun WeightAreaRoute(
    onBack: () -> Unit,
    onOpenChanges: () -> Unit,
    /** 014 T676: ⤢ opens the Weight full view. */
    onOpenChart: ((app.kalil.ui.navigation.ChartFullDest) -> Unit)? = null,
    progress: ProgressViewModel = hiltViewModel(),
    weighIns: WeighInsViewModel = hiltViewModel(),
) {
    val state by progress.state.collectAsStateWithLifecycle()
    val rows by weighIns.rows.collectAsStateWithLifecycle()
    WeightAreaScreen(
        state,
        rows,
        onBack,
        onOpenChanges,
        onWeigh = progress::logWeight,
        onEdit = weighIns::edit,
        onDelete = weighIns::delete,
        onOpenChart = onOpenChart,
    )
}

/**
 * 014 T676 (FR-V23, ux §7): the chart card is the hero (the weight container, today on the right), „הדרך ליעד“ from
 * `:core` `GoalProgress` (LOSS only; „שמירה על משקל“ otherwise — no date, no forecast, no pace claim), the recent
 * weigh-ins and „כל השקילות“, and „שקילה“ as the 60 dp pill (the typed `WeightDialog`, ± added).
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
fun WeightAreaScreen(
    state: app.kalil.ui.progress.ProgressUiState,
    rows: List<WeightEntryEntity>,
    onBack: () -> Unit,
    onOpenChanges: () -> Unit,
    onWeigh: (Double) -> Unit,
    onEdit: (WeightEntryEntity, Double) -> Unit,
    onDelete: (String) -> Unit,
    onOpenChart: ((app.kalil.ui.navigation.ChartFullDest) -> Unit)? = null,
) {
    // F1-36a: the open editor is kept by its row id, so a rotation keeps it open.
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val editing = editingId?.let { id -> rows.firstOrNull { it.id == id } }
    var weighing by rememberSaveable { mutableStateOf(false) }
    var all by rememberSaveable { mutableStateOf(false) }
    val empty = state.trend.isEmpty() && rows.isEmpty()
    val roles = KalilTheme.area.weight
    // 014 FR-V12 (D-104): WEIGHT in the header, except while the empty place shows its own (one bubble per screen).
    AreaScaffold(
        R.string.area_weight,
        onBack,
        onOpenChanges,
        bubble = BubbleKind.WEIGHT.takeIf { !empty },
        subtitle = stringResource(R.string.weight_sub),
        action = AreaAction(stringResource(R.string.area_quick_weigh), roles) { weighing = true },
    ) {
        // FR-V12: 24 dp between the header and the readout, so the bubble stays ≥ 48 dp from the kg (SC-B3).
        // 014 T669: the chart keeps the screen's 16 dp gutters, so its value axis on the right is never cut.
        if (state.trend.isNotEmpty()) {
            item(key = "hero") {
                app.kalil.ui.components.AreaHero(
                    roles,
                    Modifier.padding(horizontal = 16.dp),
                    sharedKey = app.kalil.ui.navigation.SharedKeys.AREA_WEIGHT,
                ) { WeightChart(state, onOpenChart) }
            }
            item(key = "road") { GoalRoad(state) }
        }
        // 013 A-3 (E6): no weigh-ins yet — the WEIGHT bubble fills the empty place above „שקילה“ (no header bubble).
        if (empty) {
            item(key = "empty_bubble") {
                // DS-5: the bubble says what the area will show (title + one line), like Progress's empty state.
                Column(
                    Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KalilBubble(BubbleKind.WEIGHT, BubbleSize.LARGE)
                    Text(
                        stringResource(R.string.progress_empty_title),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        stringResource(R.string.weight_empty_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        weighInRows(if (all) rows else rows.take(RECENT_WEIGH_INS)) { editingId = it.id }
        if (!all && rows.size > RECENT_WEIGH_INS) {
            item(key = "all_weighins") {
                androidx.compose.material3.TextButton(
                    onClick = { all = true },
                    modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.all_weighins)) }
            }
        }
    }
    editing?.let { row ->
        WeighInEditor(row, onSave = { onEdit(row, it) }, onDelete = { onDelete(row.id) }) { editingId = null }
    }
    if (weighing) {
        app.kalil.ui.components.WeightDialog(
            initial = null,
            referenceKg = state.latestTrendKg,
            onDismiss = { weighing = false },
        ) {
            onWeigh(it)
            weighing = false
        }
    }
}

/**
 * „הדרך ליעד“ (FR-V23, A-27): in LOSS a 10 dp bar and „עברת N% מהדרך“ with start → goal; outside LOSS (or before a
 * start above the goal) „שמירה על משקל“ with no bar. Neutral colours only: no red, no praise.
 */
@Composable
private fun GoalRoad(state: app.kalil.ui.progress.ProgressUiState) {
    val roles = KalilTheme.area.weight
    val share = state.goalShare
    androidx.compose.material3.Surface(
        shape = app.kalil.ui.theme.CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag(ROAD_TAG),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (share != null) R.string.weight_road else R.string.weight_maintain),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                val start = state.startKg
                val goal = state.goalKg
                if (share != null && start != null && goal != null) {
                    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
                    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current ==
                        androidx.compose.ui.unit.LayoutDirection.Rtl
                    val s = String.format(locale, "%.1f", start)
                    val g = String.format(locale, "%.1f", goal)
                    Text(
                        app.kalil.ui.components.ltr(if (rtl) "$g ← $s" else "$s → $g"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (share != null) {
                Box(
                    Modifier.fillMaxWidth().height(10.dp)
                        .background(roles.track, androidx.compose.foundation.shape.CircleShape),
                ) {
                    Box(
                        Modifier.fillMaxWidth(share.toFloat()).height(10.dp)
                            .background(roles.accent, androidx.compose.foundation.shape.CircleShape),
                    )
                }
                Text(
                    stringResource(
                        R.string.weight_road_done,
                        app.kalil.core.target.GoalProgress.percent(share),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private const val RECENT_WEIGH_INS = 5
internal const val ROAD_TAG = "weight_road"

/** A-26: the Movement area — the workouts card (walking bar, micro „done“, the workouts with their editor), + אימון. */
@Composable
fun MovementAreaRoute(
    onBack: () -> Unit,
    onOpenChanges: () -> Unit,
    onOpenSteps: () -> Unit = {},
    viewModel: MovementViewModel = hiltViewModel(),
) {
    val m by viewModel.state.collectAsStateWithLifecycle()
    val watchLink by viewModel.watchLink.collectAsStateWithLifecycle()
    // 012 FR-W03 (c): opening Movement brings the watch's workouts in.
    androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.importWatch() }
    val watchLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.health.connect.client.PermissionController.createRequestPermissionResultContract(),
    ) { viewModel.onWatchPermissionResult(it) }
    MovementAreaScreen(
        m,
        onBack,
        onOpenChanges,
        viewModel::deleteWorkout,
        onOpenSteps,
        onEditWorkout = viewModel::editWorkout,
        watchLink = if (watchLink) {
            WatchLink(onConnect = { watchLauncher.launch(viewModel.watchPermissions()) }, onHide = {
                viewModel.hideWatchLink()
            })
        } else {
            null
        },
    ) { type, min, distance, note ->
        viewModel.logWorkout(type, min, distance, note)
    }
}

/** 012 FR-W02: Movement's „לחבר את השעון“ with its ✕ (null = not shown). */
class WatchLink(val onConnect: () -> Unit, val onHide: () -> Unit)

@Composable
fun MovementAreaScreen(
    m: app.kalil.ui.movement.MovementUi,
    onBack: () -> Unit,
    onOpenChanges: () -> Unit,
    onDeleteWorkout: (String) -> Unit,
    onOpenSteps: () -> Unit = {},
    onEditWorkout: app.kalil.ui.movement.WorkoutEdit = { _, _, _, _, _ -> },
    watchLink: WatchLink? = null,
    onLogWorkout: (WorkoutType, Int, Int?, String?) -> Unit,
) {
    var logging by rememberSaveable { mutableStateOf(false) }
    AreaScaffold(R.string.area_movement, onBack, onOpenChanges, bubble = BubbleKind.MOVEMENT) {
        // 011 T611 (function table): the 1.8 steps tile and its 7-day sheet live here — and, with steps off, the way
        // to connect them (U-D-13).
        item { app.kalil.ui.today.StepsWeekContent(m) }
        if (!m.stepsOn) {
            item {
                androidx.compose.material3.TextButton(
                    onClick = onOpenSteps,
                    modifier = Modifier.padding(horizontal = 16.dp).heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.tile_steps_enable)) }
            }
        }
        item {
            Button(
                onClick = { logging = true },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.area_quick_workout)) }
        }
        item { WorkoutsCard(m, onDeleteWorkout, onEditWorkout) }
        if (watchLink != null) item { WatchLinkRow(watchLink) }
    }
    if (logging) {
        val planned = m.summary?.plannedToday
        WorkoutDialog(
            initialType = planned?.type ?: WorkoutType.RUN,
            initialMinutes = planned?.minDurationMin,
            onDismiss = { logging = false },
        ) { type, min, distance, note ->
            onLogWorkout(type, min, distance, note)
            logging = false
        }
    }
}

/**
 * P13 / D-80: „התרופה שלי“ — the 009 medication place, only while the module is on. With it off this destination
 * shows nothing and leaves at once (no entry anywhere: a stale deep link lands back where it came from).
 */
@Composable
fun MedAreaRoute(
    onBack: () -> Unit,
    onOpenChanges: () -> Unit,
    gate: MedGateViewModel = hiltViewModel(),
) {
    val module by gate.on.collectAsStateWithLifecycle()
    val on = module?.let { ModuleGate.visible(ModuleEntry.HUB_PLACE, it) }
    LaunchedEffect(on) { if (on == false) onBack() }
    if (on != true) return
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    AreaScaffold(R.string.area_med, onBack, onOpenChanges, snackbar) {
        item {
            app.kalil.ui.med.MedicationPlace(
                about = false,
                onAboutDone = {},
                onSkip = onBack,
                onMessage = { text, _ -> scope.launch { snackbar.showSnackbar(text) } },
                week4 = app.kalil.ui.med.week4Offer(),
            )
        }
    }
}

/** P13: whether the medication module is on (null = not read yet, so nothing flashes or leaves early). */
@dagger.hilt.android.lifecycle.HiltViewModel
class MedGateViewModel
    @javax.inject.Inject
    constructor(journal: app.kalil.data.journal.ChangeJournalRepository) : androidx.lifecycle.ViewModel() {
        val on: kotlinx.coroutines.flow.StateFlow<Boolean?> = journal.medOn.stateIn(
            viewModelScope,
            kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(STOP_MS),
            null,
        )

        private companion object {
            const val STOP_MS = 5_000L
        }
    }

const val AREA_LIST_TAG = "area_list"

/** 012 FR-W02 (mockup 3): one text link to the same permission flow as Settings, and ✕ hides it for good. */
@Composable
private fun WatchLinkRow(link: WatchLink) {
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        androidx.compose.material3.TextButton(
            onClick = link.onConnect,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
            androidx.compose.material3.Icon(
                Icons.Outlined.Watch,
                contentDescription = null,
            )
            androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.movement_connect_watch), modifier = Modifier.weight(1f))
        }
        androidx.compose.material3.IconButton(onClick = link.onHide) {
            androidx.compose.material3.Icon(
                Icons.Outlined.Close,
                contentDescription = stringResource(R.string.movement_connect_watch_hide),
            )
        }
    }
}
