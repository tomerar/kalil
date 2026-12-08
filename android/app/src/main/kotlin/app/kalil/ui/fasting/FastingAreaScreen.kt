package app.kalil.ui.fasting

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.core.habits.FastControls
import app.kalil.core.habits.FastDial
import app.kalil.core.habits.FastPill
import app.kalil.core.habits.FastState
import app.kalil.core.habits.FastWeek
import app.kalil.core.habits.FastingPlan
import app.kalil.core.habits.FastingStateMachine
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.FastingMode
import app.kalil.ui.areas.AreaScaffold
import app.kalil.ui.components.AreaAction
import app.kalil.ui.components.AreaHero
import app.kalil.ui.components.BubbleKind
import app.kalil.ui.components.KalilRing
import app.kalil.ui.components.ltr
import app.kalil.ui.navigation.SharedKeys
import app.kalil.ui.settings.TimeDialog
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.BreakFastDialog
import app.kalil.ui.today.FastHistoryRow
import app.kalil.ui.today.FastHistorySheet
import app.kalil.ui.today.FastTimesUi
import app.kalil.ui.today.fastHistoryRows
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 014 T691 (FR-V23, ux §9, D-110): what the fasting area shows — always the live fast NOW, whatever day Today shows.
 * [secondOfMinute] is the wall clock's second when [state] was built (the countdown's seconds).
 */
@Immutable
data class FastingAreaUi(
    val loaded: Boolean = false,
    val plan: FastingPlan = FastingPlan(FastingMode.OFF),
    val state: FastState = FastState.Off,
    val dial: FastDial? = null,
    /** DR-33: the running fast's start and end, editable (null = no running fast). */
    val times: FastTimesUi? = null,
    /** DR-05: every fast, newest first („צומות קודמים“). */
    val history: List<FastHistoryRow> = emptyList(),
    val week: FastWeek = FastWeek(List(FastWeek.DAYS) { FastPill.NONE }, 0, 0),
    val secondOfMinute: Int = 0,
)

/**
 * 014 T691: the fasting area's data. The same fast as Today's hero (plan + fast log, `FastControls`, `FastHistory`,
 * `:core` `FastWeek` / `FastDial`), but always for now — Today's ‹ › never empties it. Start, end and the time edits
 * call exactly what Today's controls call (1.9.3 behaviour: not journaled, D-88, A-5).
 */
@HiltViewModel
class FastingAreaViewModel
    @Inject
    constructor(
        private val clock: app.kalil.data.repo.DayClock,
        private val habits: app.kalil.habits.HabitsRepository,
        private val fastingAlarms: app.kalil.habits.FastingAlarms,
    ) : ViewModel() {
        /** One tick a second, on the second, only while collected (the countdown's seconds; nothing moves). */
        private val ticks = flow {
            while (true) {
                val now = clock.nowMillis()
                emit(now)
                delay(TICK_MS - Math.floorMod(now, TICK_MS))
            }
        }

        val state: StateFlow<FastingAreaUi> = combine(
            combine(habits.observePlan(), habits.observeFastLog()) { p, logs -> p to logs },
            ticks,
        ) { (plan, logs), now -> build(plan, logs, now, clock.dayStartHour()) }
            .flowOn(kotlinx.coroutines.Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), FastingAreaUi())

        private fun build(
            plan: FastingPlan,
            logs: List<app.kalil.data.entity.FastLogEntity>,
            now: Long,
            dayStartHour: Int,
        ): FastingAreaUi {
            val zone = clock.zone()
            val manual = app.kalil.habits.HabitsRepository.manualOf(logs, plan, now, zone)
            val fast = FastControls.state(plan, minuteOf(now), manual)
            val history = fastHistoryRows(plan, logs, zone, now)
            val running = app.kalil.habits.HabitsRepository.rows(logs)
                .firstOrNull { it.status == app.kalil.core.model.FastStatus.ACTIVE && it.startAt <= now }
            return FastingAreaUi(
                loaded = true,
                plan = plan,
                state = fast,
                dial = FastDial.of(fast, plan),
                times = running?.let { FastTimesUi(it.id, minuteOf(it.startAt), minuteOf(it.plannedEndAt)) },
                history = history,
                week = FastWeek.of(history.map { it.item }, LogicalDay.of(now, zone, dayStartHour), zone, dayStartHour),
                secondOfMinute = java.time.Instant.ofEpochMilli(now).atZone(zone).second,
            )
        }

        private fun minuteOf(ms: Long): Int = LogicalDay.minuteOfDay(ms, LogicalDay.offsetMinutes(ms, clock.zone()))

        /** 003 T319: start a fast now — Today's call. */
        fun startFast() = viewModelScope.launch {
            if (habits.startFastNow()) runCatching { fastingAlarms.onOngoing(null) }
        }

        /** 003 T319: end the fast early, recorded neutrally — Today's call. */
        fun endFast() = viewModelScope.launch {
            habits.endFastNow()
            runCatching { fastingAlarms.onOngoing(null) }
        }

        private val refused = kotlinx.coroutines.flow.MutableStateFlow(false)

        /** DR-33: the last start/end edit was impossible (in the future, or end before start). */
        val editRefused: StateFlow<Boolean> = refused

        /** DR-33: the running fast's start or end at [minuteOfDay] (the latest such time at or before now). */
        fun editFast(minuteOfDay: Int, start: Boolean) = viewModelScope.launch {
            val id = state.value.times?.id ?: return@launch
            val now = java.time.ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(clock.nowMillis()), clock.zone())
            val at = FastControls.latestAt(minuteOfDay, now)
            val ok = if (start) habits.editFastTimes(id, at, null) else habits.editFastTimes(id, null, at)
            refused.value = !ok
            if (ok) runCatching { fastingAlarms.onOngoing(null) }
        }

        private companion object {
            const val TICK_MS = 1_000L
            const val STOP_MS = 5_000L
        }
    }

/** The fasting area's actions (start/end/edit = Today's; the rest open places). */
class FastingAreaActions(
    val onBack: () -> Unit = {},
    val onOpenChanges: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onStart: () -> Unit = {},
    val onEnd: () -> Unit = {},
    val onEditStart: (Int) -> Unit = {},
    val onEditEnd: (Int) -> Unit = {},
    val onOpenLockScreen: () -> Unit = {},
)

/**
 * 014 T691: `FastingDest`. Fasting off → no place: it leaves at once (a stale link lands back where it came from),
 * as `MedAreaRoute` does for the module. [lifted] = Today's FR-035 note (under the floor → the fast is off today).
 */
@Composable
fun FastingAreaRoute(
    onBack: () -> Unit,
    onOpenChanges: () -> Unit,
    onOpenSettings: () -> Unit,
    lifted: Boolean = false,
    viewModel: FastingAreaViewModel = hiltViewModel(),
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val refused by viewModel.editRefused.collectAsStateWithLifecycle()
    LaunchedEffect(ui.loaded, ui.plan.mode) { if (ui.loaded && ui.plan.mode == FastingMode.OFF) onBack() }
    if (!ui.loaded || ui.plan.mode == FastingMode.OFF) return
    // A-5 (D-88): a fast started or ended from its own controls is not journaled — the hop only.
    val moment = app.kalil.ui.components.LocalSaveMoment.current
    val context = LocalContext.current
    val lockOn = rememberChannelOn(app.kalil.habits.FastingOngoing.LIVE_CHANNEL)
    FastingAreaScreen(
        ui,
        FastingAreaActions(
            onBack = onBack,
            onOpenChanges = onOpenChanges,
            onOpenSettings = onOpenSettings,
            onStart = {
                viewModel.startFast()
                moment?.fast()
            },
            onEnd = {
                viewModel.endFast()
                moment?.fast()
            },
            onEditStart = { viewModel.editFast(it, start = true) },
            onEditEnd = { viewModel.editFast(it, start = false) },
            onOpenLockScreen = {
                app.kalil.ui.handoff.SystemIntents.launch(
                    context,
                    app.kalil.ui.handoff.SystemIntents.channel(context, app.kalil.habits.FastingOngoing.LIVE_CHANNEL),
                )
            },
        ),
        lifted = lifted,
        editRefused = refused,
        lockScreenOn = lockOn,
        secondOfMinute = rememberTickingSecond(ui.secondOfMinute),
    )
}

/**
 * The countdown's second: the view model's, then the wall clock's each second while the screen is started. An
 * infinite-animation frame gates each tick, so UI tests and screenshots (which cancel those) hold still.
 */
@Composable
private fun rememberTickingSecond(fromState: Int): Int {
    var second by remember { mutableIntStateOf(fromState) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(fromState) {
        second = fromState
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                withInfiniteAnimationFrameMillis { }
                second = (System.currentTimeMillis() / SECOND_MS % SECONDS).toInt()
                delay(SECOND_MS - System.currentTimeMillis() % SECOND_MS)
            }
        }
    }
    return second
}

/** Whether the phone shows the ongoing fast (Kalil's notifications and the channel on); re-read on every resume. */
@Composable
private fun rememberChannelOn(channel: String): Boolean {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var on by remember { mutableStateOf(channelOn(context, channel)) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { on = channelOn(context, channel) }
    }
    return on
}

private fun channelOn(context: android.content.Context, channel: String): Boolean {
    val manager = androidx.core.app.NotificationManagerCompat.from(context)
    if (!manager.areNotificationsEnabled()) return false
    val c = manager.getNotificationChannelCompat(channel) ?: return true // made on first post: on by default
    return c.importance != androidx.core.app.NotificationManagerCompat.IMPORTANCE_NONE
}

/**
 * 014 T691 (ux §9): the fasting area, stateless — the ring clock in the fasting container, the week as 7 pills with a
 * calm line, „צומות קודמים“, the lock-screen row, „הגדרות צום“ and one 60 dp pill: „התחל צום עכשיו“ / „סיים צום“
 * by state (a kitchen cut-off has no fast to start or end: no pill).
 */
@Suppress("LongParameterList")
@Composable
fun FastingAreaScreen(
    ui: FastingAreaUi,
    actions: FastingAreaActions,
    lifted: Boolean = false,
    editRefused: Boolean = false,
    lockScreenOn: Boolean = true,
    secondOfMinute: Int = ui.secondOfMinute,
) {
    val roles = KalilTheme.area.fasting
    var confirmEnd by rememberSaveable { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    val action = when (FastControls.button(ui.state)) {
        FastControls.Button.START -> AreaAction(stringResource(R.string.fast_start_now), roles, actions.onStart)
        FastControls.Button.END -> AreaAction(stringResource(R.string.live_end_fast), roles) { confirmEnd = true }
        null -> null
    }
    AreaScaffold(
        R.string.more_fasting,
        actions.onBack,
        actions.onOpenChanges,
        bubble = BubbleKind.FASTING,
        subtitle = planLine(ui.plan),
        action = action,
    ) {
        ui.dial?.let { dial ->
            item(key = "hero") {
                AreaHero(roles, Modifier.padding(horizontal = 16.dp), sharedKey = SharedKeys.AREA_FASTING) {
                    FastingClock(ui, dial, secondOfMinute, actions, editRefused, lifted)
                }
            }
        }
        item(key = "week") { WeekCard(ui.week) }
        item(key = "past") {
            LinkRow(Icons.Rounded.History, stringResource(R.string.progress_past_fasts), null, FAST_PAST_TAG) {
                showHistory = true
            }
        }
        item(key = "lock") { LockScreenRow(lockScreenOn, actions.onOpenLockScreen) }
        item(key = "settings") {
            LinkRow(Icons.Rounded.Tune, stringResource(R.string.fast_settings), null, FAST_SETTINGS_TAG) {
                actions.onOpenSettings()
            }
        }
    }
    if (confirmEnd) {
        BreakFastDialog(
            onConfirm = {
                confirmEnd = false
                actions.onEnd()
            },
            onDismiss = { confirmEnd = false },
        )
    }
    if (showHistory) FastHistorySheet(ui.history, onDismiss = { showHistory = false })
}

/** The header's line: the eating window („12:00–20:00“) or the kitchen's closing time. */
@Composable
private fun planLine(plan: FastingPlan): String? = when (plan.mode) {
    FastingMode.INTERMITTENT -> {
        val start = plan.windowStartMin
        val end = plan.windowEndMin
        if (start == null || end == null) null else ltr("${clock(start)}–${clock(end)}")
    }
    FastingMode.CUTOFF -> plan.cutoffMin?.let { stringResource(R.string.fasting_kitchen_closes, ltr(clock(it))) }
    FastingMode.OFF -> null
}

/**
 * The ring clock (ux §9): a 210/18 ring in the fasting accent on its track, the side („חלון האכילה פתוח“ / „בצום“, or
 * the kitchen's words for a cut-off), the countdown „7:18:21“ 44/800 tabular (seconds tick, nothing moves), „עד שהוא
 * נסגר“ / „עד שהוא נפתח“, then the two times — the running fast's start and end are buttons (DR-33, as Today's).
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
private fun FastingClock(
    ui: FastingAreaUi,
    dial: FastDial,
    secondOfMinute: Int,
    actions: FastingAreaActions,
    editRefused: Boolean,
    lifted: Boolean,
) {
    val roles = KalilTheme.area.fasting
    val cut = ui.plan.mode == FastingMode.CUTOFF
    val side = stringResource(
        when {
            cut && dial.fasting -> R.string.fast_kitchen_closed
            cut -> R.string.fast_kitchen_open
            dial.fasting -> R.string.live_fasting_title
            else -> R.string.tile_fast_open
        },
    )
    val until = stringResource(if (dial.fasting) R.string.fast_until_open else R.string.fast_until_close)
    val countdown = FastDial.clock(dial.remainingSeconds(secondOfMinute))
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.testTag(FAST_CLOCK_TAG)) {
            KalilRing(
                progress = dial.progress,
                value = "",
                unit = "",
                caption = "",
                contentDescription = "$side, ${countdownWords(dial.remainingSeconds(secondOfMinute))} $until",
                color = roles.accent,
                overflowColor = roles.accent,
                size = RING,
                strokeWidth = RING_STROKE,
                trackColor = roles.track,
            )
            // Inside a fixed ring: the words and digits cap their font scale at 1.3×, like every ring (§4).
            val scale = LocalDensity.current.fontScale
            val cap = minOf(scale, MAX_RING_FONT_SCALE) / scale
            Column(
                Modifier.clearAndSetSemantics { },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(side, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp * cap), color = roles.text)
                Text(
                    ltr(countdown),
                    style = TextStyle(
                        fontSize = 44.sp * cap,
                        lineHeight = 50.sp * cap,
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = roles.text,
                    maxLines = 1,
                    modifier = Modifier.testTag(FAST_COUNTDOWN_TAG),
                )
                Text(
                    until,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp * cap),
                    color = roles.text,
                )
            }
        }
        val times = ui.times.takeIf { dial.fasting && !cut }
        val startMin = times?.startMin ?: if (dial.fasting) dial.closesMin else dial.opensMin
        val endMin = times?.endMin ?: if (dial.fasting) dial.opensMin else dial.closesMin
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TimeCorner(
                stringResource(R.string.fasting_started, ltr(clock(startMin))),
                stringResource(R.string.fast_edit_start),
                times?.let { { picking = START } },
            )
            TimeCorner(
                stringResource(R.string.fasting_ends, ltr(clock(endMin))),
                stringResource(R.string.fast_edit_end),
                times?.let { { picking = END } },
            )
        }
        if (editRefused) {
            Text(
                stringResource(R.string.fast_edit_refused),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (lifted) {
            Text(
                stringResource(R.string.fast_lifted),
                style = MaterialTheme.typography.bodyMedium,
                color = roles.text,
                textAlign = TextAlign.Center,
            )
        }
    }
    val editing = picking
    val times = ui.times
    if (editing != null && times != null) {
        TimeDialog(if (editing == START) times.startMin else times.endMin, onDismiss = { picking = null }) {
            if (editing == START) actions.onEditStart(it) else actions.onEditEnd(it)
            picking = null
        }
    }
}

/** „7 hours 18 minutes“ for TalkBack: the clock's digits read badly; seconds are left out (they change each second). */
@Composable
private fun countdownWords(seconds: Int): String {
    val minutes = seconds / SECONDS
    return app.kalil.ui.today.fastDuration(minutes)
}

@Composable
private fun TimeCorner(text: String, editLabel: String, onEdit: (() -> Unit)?) {
    val style = MaterialTheme.typography.titleSmall
    val color = KalilTheme.area.fasting.text
    if (onEdit == null) {
        Text(text, style = style, color = color, modifier = Modifier.heightIn(min = 48.dp).padding(vertical = 12.dp))
    } else {
        TextButton(
            onClick = onEdit,
            modifier = Modifier.heightIn(min = 48.dp).semantics {
                onClick(label = editLabel) {
                    onEdit()
                    true
                }
            },
        ) { Text(text, style = style, color = color) }
    }
}

/**
 * The week (ux §9, A-17): 7 pills, oldest first in reading order (today last), 36 high, corner 12 — FULL solid, SHORT
 * at 35 %, ACTIVE (today, running) dashed, NONE empty — and one calm line, never a judgement (D-57).
 */
@Composable
private fun WeekCard(week: FastWeek) {
    val roles = KalilTheme.area.fasting
    val line = weekLine(week)
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag(FAST_WEEK_TAG),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.readout_range_week),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Row(
                // The pills are drawn for the eye; the line under them says the same in words (TalkBack reads it).
                Modifier.fillMaxWidth().clearAndSetSemantics { },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                week.pills.forEachIndexed { i, pill ->
                    Pill(pill, roles, Modifier.weight(1f).testTag("$FAST_PILL_TAG$i:${pill.name}"))
                }
            }
            line?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Pill(pill: FastPill, roles: app.kalil.ui.theme.AreaRoles, modifier: Modifier) {
    val shape = RoundedCornerShape(PILL_CORNER)
    val px = with(LocalDensity.current) { 2.dp.toPx() }
    val dash = with(LocalDensity.current) { 6.dp.toPx() }
    val base = modifier.height(PILL_HEIGHT)
    when (pill) {
        FastPill.FULL -> Box(base.background(roles.accent, shape))
        FastPill.SHORT -> Box(base.background(roles.accent.copy(alpha = SHORT_ALPHA), shape))
        FastPill.ACTIVE -> Box(base.dashedOutline(roles.accent, px, dash))
        FastPill.NONE -> Box(base.border(BorderStroke(1.dp, roles.track), shape))
    }
}

/** A dashed rounded outline (the running fast's pill). */
private fun Modifier.dashedOutline(color: Color, width: Float, dash: Float): Modifier =
    drawBehind {
        val r = PILL_CORNER.toPx()
        drawRoundRect(
            color = color,
            topLeft = androidx.compose.ui.geometry.Offset(width / 2, width / 2),
            size = androidx.compose.ui.geometry.Size(size.width - width, size.height - width),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
            style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash / 2))),
        )
    }

/** „5 צומות מלאים, אחד קצר יותר. זה בסדר.“ — with shorter fasts; full fasts alone are just counted; none → no line. */
@Composable
private fun weekLine(week: FastWeek): String? {
    val full = pluralStringResource(R.plurals.fast_full_count, week.full, week.full)
    return when {
        week.short > 0 -> stringResource(
            R.string.fast_week_line,
            full,
            pluralStringResource(R.plurals.fast_short_count, week.short, week.short),
        )
        week.full > 0 -> full
        else -> null
    }
}

/** The lock-screen row: the ongoing fast on the lock screen, its switch read from the phone (the system holds it). */
@Composable
private fun LockScreenRow(on: Boolean, onOpen: () -> Unit) {
    val roles = KalilTheme.area.fasting
    val title = stringResource(R.string.fast_lock)
    val sub = stringResource(R.string.channel_fasting_live)
    Surface(
        onClick = onOpen,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag(FAST_LOCK_TAG)
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                toggleableState = ToggleableState(on)
            },
    ) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                Modifier.size(44.dp).background(roles.container, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.NotificationsActive, null, tint = roles.text) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    sub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = on, onCheckedChange = null)
        }
    }
}

@Composable
private fun LinkRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    sub: String?,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag(tag).semantics { role = Role.Button },
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleMedium)
                sub?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** „20:00“ — a minute of the day; „–“ when unknown. */
private fun clock(minuteOfDay: Int?): String =
    minuteOfDay?.let { "%02d:%02d".format(java.util.Locale.ROOT, it / HOUR, it % HOUR) } ?: "–"

private const val START = "start"
private const val END = "end"
private const val HOUR = 60
private const val SECONDS = 60
private const val SECOND_MS = 1_000L
private const val MAX_RING_FONT_SCALE = 1.3f
private const val SHORT_ALPHA = 0.35f
private val RING = 210.dp
private val RING_STROKE = 18.dp
private val PILL_HEIGHT = 36.dp
private val PILL_CORNER = 12.dp

const val FAST_CLOCK_TAG = "fast_clock"
const val FAST_COUNTDOWN_TAG = "fast_countdown"
const val FAST_WEEK_TAG = "fast_week"
const val FAST_PILL_TAG = "fast_pill_"
const val FAST_PAST_TAG = "fast_past"
const val FAST_LOCK_TAG = "fast_lock"
const val FAST_SETTINGS_TAG = "fast_settings"

/** 014 T691: samples for previews, tests and screenshots — 16:8 (12:00–20:00), a week of five full and one shorter. */
object FastingSamples {
    private val plan = FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 12 * HOUR, windowEndMin = 20 * HOUR)
    private val week = FastWeek(
        listOf(
            FastPill.FULL,
            FastPill.FULL,
            FastPill.SHORT,
            FastPill.FULL,
            FastPill.FULL,
            FastPill.FULL,
            FastPill.NONE,
        ),
        full = 5,
        short = 1,
    )

    /** 12:41:39, the eating window open: 7:18:21 until it closes. */
    val eating: FastingAreaUi = FastingStateMachine.state(plan, 12 * HOUR + 41).let { state ->
        FastingAreaUi(true, plan, state, FastDial.of(state, plan), null, emptyList(), week, secondOfMinute = 39)
    }

    /** 04:10, fasting since 20:00 (a running fast with its times), today's pill dashed. */
    val fasting: FastingAreaUi = FastingStateMachine.state(plan, 4 * HOUR + 10).let { state ->
        FastingAreaUi(
            true,
            plan,
            state,
            FastDial.of(state, plan),
            FastTimesUi("f", 20 * HOUR, 12 * HOUR),
            emptyList(),
            week.copy(pills = week.pills.dropLast(1) + FastPill.ACTIVE),
            secondOfMinute = 0,
        )
    }
}

@app.kalil.ui.components.KalilPreviews
@Composable
private fun FastingAreaPreview() = KalilTheme { FastingAreaScreen(FastingSamples.eating, FastingAreaActions()) }
