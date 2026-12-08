package app.kalil.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import app.kalil.core.reminders.DaySetup
import app.kalil.core.reminders.MealPlanSuggester
import app.kalil.core.reminders.MealWindow
import app.kalil.core.reminders.ReminderRules
import app.kalil.core.reminders.ReminderSchedule
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.notify.ReminderRepository
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.hhmm
import app.kalil.ui.components.ltr
import app.kalil.ui.settings.TimeButton
import app.kalil.ui.settings.TimeDialog
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.slotName
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject

@Serializable
data class DayWindow(val id: String, val slot: MealSlot, val startMin: Int, val endMin: Int)

/** A meal the app moved to follow wake/sleep (FR-E03) — shown with "Undo". */
@Serializable
data class AutoMove(val slot: MealSlot, val fromStart: Int, val fromEnd: Int)

@Serializable
data class DaySetupUiState(
    val wakeMin: Int = DaySetup.DEFAULT_WAKE,
    val sleepMin: Int = DaySetup.DEFAULT_SLEEP,
    val windows: List<DayWindow> = emptyList(),
    /** Meals the owner set by hand: they never move on their own, they get a suggestion instead. */
    val touchedSlots: Set<MealSlot> = emptySet(),
    val autoMoved: List<AutoMove> = emptyList(),
    /** Meals fixed on Continue (for the confirmation). */
    val fixedOnSave: Int = 0,
    /** Weigh-in / water times moved into the awake day on save (re-audit E-01). */
    val remindersMovedOnSave: Int = 0,
    /** Bedtime Continue had to set (an impossible day) — always told (review M5). */
    val sleepSetOnSave: Int? = null,
    val done: Boolean = false,
    /** The owner changed something: the initial load must never overwrite it. */
    val touched: Boolean = false,
) {
    /** Live validation (FR-E02): always current, per meal. */
    val problems: List<DaySetup.DayProblem>
        get() = DaySetup.problems(wakeMin, sleepMin, windows.map { MealWindow(it.slot, it.startMin, it.endMin) })
}

/**
 * Onboarding "Your day" (ux-flows §9, A8; v2: 003 FR-E02/E03) and Settings › My day (FR-E04): wake-up and bedtime
 * (→ quiet hours) and meal times. The app moves untouched meals itself, shows each problem under its meal with a
 * one-tap fix, and Continue never blocks — it applies the remaining fixes and says so.
 */
@HiltViewModel
class DaySetupViewModel
    @Inject
    constructor(
        private val handle: SavedStateHandle,
        private val db: KalilDatabase,
        private val reminders: ReminderRepository,
        private val clock: DayClock,
        private val settings: app.kalil.data.settings.SettingsStore,
        private val scheduler: app.kalil.notify.ReminderScheduler,
        private val claude: app.kalil.notify.ClaudeNotifier,
        /** B1 (BUG-023): meal windows are stamped by the one WriteClock. */
        private val stamps: app.kalil.data.repo.WriteClock = app.kalil.data.repo.WriteClock.forDatabase(clock, db),
    ) : ViewModel() {
        private val _state = MutableStateFlow(
            handle.get<String>(DRAFT)?.let { runCatching { json.decodeFromString<DaySetupUiState>(it) }.getOrNull() }
                ?: DaySetupUiState(),
        )
        val state: StateFlow<DaySetupUiState> = _state

        /** Settings › My day reuses this screen: no first-run tips there. */
        var fromSettings = false

        init {
            if (handle.get<String>(DRAFT) == null) {
                viewModelScope.launch {
                    val quiet = reminders.quietHours()
                    val windows = db.mealWindowDao().all().filter { it.deletedAt == null }
                        .sortedBy { it.startMin }
                        .map { DayWindow(it.id, it.mealSlot, it.startMin, it.endMin) }
                    edit {
                        if (it.touched) {
                            // A tap before the meals loaded must not leave the list empty (review L16).
                            if (it.windows.isEmpty()) it.copy(windows = windows) else it
                        } else {
                            it.copy(
                                wakeMin = quiet.endMin,
                                sleepMin = Math.floorMod(quiet.startMin + WIND_DOWN, DAY),
                                windows = windows,
                            )
                        }
                    }
                }
            }
        }

        fun setWake(min: Int) = edit { follow(it.copy(wakeMin = min, touched = true)) }

        fun setSleep(min: Int) = edit { follow(it.copy(sleepMin = min, touched = true)) }

        fun setWindow(index: Int, start: Int? = null, end: Int? = null) = edit { s ->
            val slot = s.windows.getOrNull(index)?.slot ?: return@edit s
            s.copy(
                touched = true,
                touchedSlots = s.touchedSlots + slot,
                autoMoved = s.autoMoved.filter { it.slot != slot },
                windows = s.windows.mapIndexed { i, w ->
                    if (i == index) w.copy(startMin = start ?: w.startMin, endMin = end ?: w.endMin) else w
                },
            )
        }

        /** "Fix it" on one meal (or "yes, I meant 23:00" for the day itself). */
        fun fix(problem: DaySetup.DayProblem) = edit { s ->
            val sleep = problem.suggestedSleepMin
            val window = problem.fix
            when {
                sleep != null -> follow(s.copy(sleepMin = sleep, touched = true))
                problem.slot != null && window != null -> s.copy(
                    touched = true,
                    windows = s.windows.map {
                        if (it.slot == problem.slot) it.copy(startMin = window.startMin, endMin = window.endMin) else it
                    },
                )
                else -> s
            }
        }

        /** The next step was shown: back from it lands here again, without re-confirming (review L15). */
        fun consumeDone() = edit {
            it.copy(done = false, fixedOnSave = 0, sleepSetOnSave = null, remindersMovedOnSave = 0)
        }

        /** Undo an automatic move: the meal goes back and counts as set by hand. */
        fun undoMove(slot: MealSlot) = edit { s ->
            val move = s.autoMoved.firstOrNull { it.slot == slot } ?: return@edit s
            s.copy(
                touchedSlots = s.touchedSlots + slot,
                autoMoved = s.autoMoved - move,
                windows = s.windows.map {
                    if (it.slot ==
                        slot
                    ) {
                        it.copy(startMin = move.fromStart, endMin = move.fromEnd)
                    } else {
                        it
                    }
                },
            )
        }

        /** Continue (and the skip link) never block: remaining fixes are applied, then the day is saved. */
        fun save() = viewModelScope.launch {
            val s = settle(_state.value)
            reminders.saveQuietHours(DaySetup.quietHours(s.wakeMin, s.sleepMin))
            // Re-audit E-01: a weigh-in at 07:30 with a wake-up at 08:30 would never ring — move it into the day.
            var movedReminders = 0
            reminders.all().filter { it.schedule != null }.forEach { r ->
                val weigh = r.schedule as? ReminderSchedule.Daily
                if (r.type == ReminderType.WEIGH_IN && weigh != null && !ReminderRules.weighInChosen(weigh)) {
                    // T496: the untouched default follows the wake-up by itself (+ 15 min) — never pinned here.
                    if (r.effectiveSchedule != weigh) movedReminders++
                    return@forEach
                }
                val fitted = DaySetup.fitReminder(r.schedule, s.wakeMin, s.sleepMin)
                if (fitted != r.schedule) {
                    reminders.save(r.copy(schedule = fitted))
                    movedReminders++
                }
            }
            val rows = db.mealWindowDao().all().associateBy { it.id }
            s.windows.forEach { w ->
                rows[w.id]?.let {
                    val at = stamps.stamp(it.updatedAt)
                    db.mealWindowDao().upsert(it.copy(startMin = w.startMin, endMin = w.endMin, updatedAt = at))
                }
            }
            if (!fromSettings) settings.setCoachMark(0) // a fresh setup: 3 tips on the first Today
            // New meal times and quiet hours take effect at once: meal reminders and Claude's next alarm.
            runCatching { scheduler.rescheduleAll() }
            runCatching { claude.deliver() }
            edit { s.copy(done = true, remindersMovedOnSave = movedReminders) }
        }

        /** Untouched meals follow wake/sleep (FR-E03); a moved meal is listed so the owner can undo it. */
        private fun follow(s: DaySetupUiState): DaySetupUiState {
            val plan = MealPlanSuggester.suggest(s.wakeMin, s.sleepMin).associateBy { it.slot }
            var moves = s.autoMoved
            val windows = s.windows.map { w ->
                val target = plan[w.slot]
                if (w.slot in s.touchedSlots || target == null) return@map w
                if (target.startMin == w.startMin && target.endMin == w.endMin) return@map w
                if (moves.none { it.slot == w.slot }) moves = moves + AutoMove(w.slot, w.startMin, w.endMin)
                w.copy(startMin = target.startMin, endMin = target.endMin)
            }
            return s.copy(windows = windows, autoMoved = moves)
        }

        /** Applies every remaining fix (an impossible day gets a 16-hour day) and counts the meals changed. */
        private fun settle(start: DaySetupUiState): DaySetupUiState {
            var s = start
            var sleepSet: Int? = null
            DaySetup.problems(s.wakeMin, s.sleepMin, emptyList()).firstOrNull()?.let { short ->
                sleepSet = short.suggestedSleepMin ?: Math.floorMod(s.wakeMin + DEFAULT_DAY, DAY)
                s = s.copy(sleepMin = sleepSet!!)
            }
            val before = s.windows
            val fixed = DaySetup.applyFixes(
                s.wakeMin,
                s.sleepMin,
                before.map {
                    MealWindow(it.slot, it.startMin, it.endMin)
                },
            )
                .associateBy { it.slot }
            val windows = before.map { w ->
                fixed[w.slot]?.let { w.copy(startMin = it.startMin, endMin = it.endMin) }
                    ?: w
            }
            return s.copy(
                windows = windows,
                fixedOnSave = windows.zip(before).count { (a, b) -> a != b },
                sleepSetOnSave = sleepSet,
            )
        }

        private fun edit(change: (DaySetupUiState) -> DaySetupUiState) {
            _state.update(change)
            handle[DRAFT] = json.encodeToString(DaySetupUiState.serializer(), _state.value)
        }

        private companion object {
            const val DRAFT = "day_setup_draft_v2"
            const val DAY = 24 * 60
            const val DEFAULT_DAY = 16 * 60
            const val WIND_DOWN = 30 // quiet hours start 30 min before sleep (DaySetup)
            val json = Json { ignoreUnknownKeys = true }
        }
    }

@Composable
fun DaySetupRoute(
    onDone: () -> Unit,
    viewModel: DaySetupViewModel = hiltViewModel(),
    fromSettings: Boolean = false,
    footer: @Composable () -> Unit = {},
) {
    viewModel.fromSettings = fromSettings
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val meals = if (state.fixedOnSave > 0) {
        androidx.compose.ui.res.pluralStringResource(R.plurals.onb_day_fixed, state.fixedOnSave, state.fixedOnSave)
    } else {
        null
    }
    val sleep = state.sleepSetOnSave?.let { stringResource(R.string.onb_day_sleep_set, ltr(hhmm(it))) }
    // Re-audit R-11: from Settings, Save always answers ("Saved ✓"), with the fixes when there were any.
    val saved = if (fromSettings) stringResource(R.string.day_saved) else null
    val moved = if (state.remindersMovedOnSave > 0) stringResource(R.string.day_reminders_moved) else null
    val fixedText = listOfNotNull(saved, sleep, meals, moved).joinToString(" · ").ifEmpty { null }
    LaunchedEffect(state.done) {
        if (state.done) {
            // FR-E03: "we arranged 1 meal around your day" — a toast survives the step change.
            fixedText?.let { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show() }
            viewModel.consumeDone()
            onDone()
        }
    }
    DaySetupScreen(
        state = state,
        onWake = viewModel::setWake,
        onSleep = viewModel::setSleep,
        onWindow = { i, start, end -> viewModel.setWindow(i, start, end) },
        onFix = viewModel::fix,
        onUndoMove = viewModel::undoMove,
        onSave = { viewModel.save() },
        showSkip = !fromSettings,
        footer = footer,
        bubble = !fromSettings,
    )
}

private sealed interface Picking {
    data object Wake : Picking

    data object Sleep : Picking

    data class Start(val index: Int) : Picking

    data class End(val index: Int) : Picking
}

@Composable
fun DaySetupScreen(
    state: DaySetupUiState,
    onWake: (Int) -> Unit,
    onSleep: (Int) -> Unit,
    onWindow: (Int, Int?, Int?) -> Unit,
    onFix: (DaySetup.DayProblem) -> Unit,
    onUndoMove: (MealSlot) -> Unit,
    onSave: () -> Unit,
    showSkip: Boolean = true,
    footer: @Composable () -> Unit = {},
    /** 013 A-4: the MORNING bubble in onboarding; Settings › „היום שלי“ keeps the icon (its title has FASTING). */
    bubble: Boolean = false,
) {
    var picking by rememberSaveable(stateSaver = PickingSaver) { mutableStateOf<Picking?>(null) }
    val problems = state.problems
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (bubble) {
                app.kalil.ui.components.KalilBubble(
                    app.kalil.ui.components.BubbleKind.MORNING,
                    app.kalil.ui.components.BubbleSize.LARGE,
                    Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally),
                )
            } else {
                Icon(Icons.Rounded.WbTwilight, null, tint = MaterialTheme.colorScheme.primary)
            }
            Text(
                stringResource(R.string.onb_day_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.onb_day_body), style = MaterialTheme.typography.bodyLarge)
            // 1. Wake-up and bedtime first: the meals follow them.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val short = problems.firstOrNull { it.kind == DaySetup.Kind.SHORT_DAY }
                TimeButton(R.string.onb_day_wake, state.wakeMin) { picking = Picking.Wake }
                TimeButton(R.string.onb_day_sleep, state.sleepMin, isError = short != null) { picking = Picking.Sleep }
            }
            problems.firstOrNull { it.kind == DaySetup.Kind.SHORT_DAY }?.let { p ->
                ProblemLine(
                    dayProblemText(p, state),
                    p.suggestedSleepMin?.let {
                        stringResource(R.string.onb_day_yes_meant, ltr(hhmm(it)))
                    },
                ) {
                    onFix(p)
                }
            }
            val quiet = DaySetup.quietHours(state.wakeMin, state.sleepMin)
            Text(
                stringResource(R.string.reminder_quiet_computed, ltr("${hhmm(quiet.startMin)}–${hhmm(quiet.endMin)}")),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                stringResource(R.string.onb_day_quiet_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.windows.isNotEmpty()) {
                Text(
                    stringResource(R.string.onb_day_meals),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
            }
            // 2. Meals, each with its own problem and fix right under it (FR-E02).
            state.windows.forEachIndexed { i, w ->
                val problem = problems.firstOrNull { it.slot == w.slot }
                Text(stringResource(slotName(w.slot)), style = MaterialTheme.typography.bodyLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TimeButton(R.string.onb_day_from, w.startMin, isError = problem != null) {
                        picking =
                            Picking.Start(i)
                    }
                    TimeButton(R.string.onb_day_to, w.endMin, isError = problem != null) { picking = Picking.End(i) }
                }
                if (problem != null) {
                    val fix = problem.fix
                    val label = fix?.let {
                        stringResource(
                            if (problem.kind ==
                                DaySetup.Kind.MEAL_AFTER_QUIET
                            ) {
                                R.string.onb_day_fix_earlier
                            } else {
                                R.string.onb_day_fix_move
                            },
                            ltr("${hhmm(it.startMin)}–${hhmm(it.endMin)}"),
                        )
                    }
                    ProblemLine(dayProblemText(problem, state), label) { onFix(problem) }
                } else {
                    state.autoMoved.firstOrNull { it.slot == w.slot }?.let { move ->
                        AutoMoveLine(
                            stringResource(
                                R.string.onb_day_auto_moved,
                                stringResource(slotName(w.slot)),
                                ltr("${hhmm(w.startMin)}–${hhmm(w.endMin)}"),
                            ),
                        ) { onUndoMove(move.slot) }
                    }
                }
            }
            footer()
            // One button (review M6): with problems left it says it will fix them; Continue never blocks.
            Button(onClick = onSave, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(
                    stringResource(
                        when {
                            problems.isNotEmpty() -> R.string.onb_day_skip
                            showSkip -> R.string.action_continue
                            else -> R.string.action_save
                        },
                    ),
                )
            }
        }
    }
    picking?.let { p ->
        val current = when (p) {
            Picking.Wake -> state.wakeMin
            Picking.Sleep -> state.sleepMin
            is Picking.Start -> state.windows[p.index].startMin
            is Picking.End -> state.windows[p.index].endMin
        }
        TimeDialog(current, onDismiss = { picking = null }) { m ->
            picking = null
            when (p) {
                Picking.Wake -> onWake(m)
                Picking.Sleep -> onSleep(m)
                is Picking.Start -> onWindow(p.index, m, null)
                is Picking.End -> onWindow(p.index, null, m)
            }
        }
    }
}

/** P3: what's wrong, right where it is, and the fix as a button. Announced when it appears. */
@Composable
private fun ProblemLine(text: String, fixLabel: String?, onFix: () -> Unit) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = false) { liveRegion = LiveRegionMode.Polite }) {
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.Top) {
            Icon(
                androidx.compose.material.icons.Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(end = 8.dp),
            )
            Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        if (fixLabel != null) {
            androidx.compose.material3.FilledTonalButton(onClick = onFix, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(fixLabel)
            }
        }
    }
}

@Composable
private fun AutoMoveLine(text: String, onUndo: () -> Unit) {
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onUndo, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.action_undo))
        }
    }
}

@Composable
private fun dayProblemText(p: DaySetup.DayProblem, s: DaySetupUiState): String {
    val w = s.windows.firstOrNull { it.slot == p.slot }
    val meal = p.slot?.let { stringResource(slotName(it)) }.orEmpty()
    return when (p.kind) {
        DaySetup.Kind.SHORT_DAY -> {
            val hours = Math.floorMod(s.sleepMin - s.wakeMin, 24 * 60) / 60.0
            val h = String.format(
                androidx.compose.ui.platform.LocalConfiguration.current.locales[0],
                "%.1f",
                hours,
            ).removeSuffix(".0").removeSuffix(",0")
            stringResource(R.string.onb_day_short_v2, ltr(hhmm(s.wakeMin)), ltr(hhmm(s.sleepMin)), h)
        }
        DaySetup.Kind.MEAL_BEFORE_WAKE ->
            stringResource(R.string.onb_day_before_wake, meal, ltr(hhmm(w?.startMin ?: 0)), ltr(hhmm(s.wakeMin)))
        DaySetup.Kind.MEAL_AFTER_QUIET -> stringResource(
            R.string.onb_day_after_quiet,
            meal,
            ltr(hhmm(w?.endMin ?: 0)),
            ltr(hhmm(DaySetup.quietHours(s.wakeMin, s.sleepMin).startMin)),
        )
        DaySetup.Kind.WINDOW_ORDER ->
            stringResource(R.string.onb_day_order_v2, meal, ltr(hhmm(w?.endMin ?: 0)), ltr(hhmm(w?.startMin ?: 0)))
    }
}

private val PickingSaver = androidx.compose.runtime.saveable.Saver<Picking?, String>(
    save = {
        when (it) {
            null -> ""
            Picking.Wake -> "w"
            Picking.Sleep -> "s"
            is Picking.Start -> "a${it.index}"
            is Picking.End -> "b${it.index}"
        }
    },
    restore = {
        when {
            it == "w" -> Picking.Wake
            it == "s" -> Picking.Sleep
            it.startsWith("a") -> Picking.Start(it.drop(1).toInt())
            it.startsWith("b") -> Picking.End(it.drop(1).toInt())
            else -> null
        }
    },
)

@KalilPreviews
@Composable
private fun DaySetupPreview() = KalilTheme {
    DaySetupScreen(
        DaySetupUiState(
            windows = listOf(
                DayWindow("b", MealSlot.BREAKFAST, 8 * 60, 9 * 60 + 30),
                DayWindow("l", MealSlot.LUNCH, 12 * 60 + 30, 14 * 60),
                DayWindow("d", MealSlot.DINNER, 18 * 60 + 30, 20 * 60),
            ),
        ),
        {},
        {},
        { _, _, _ -> },
        {},
        {},
        {},
    )
}
