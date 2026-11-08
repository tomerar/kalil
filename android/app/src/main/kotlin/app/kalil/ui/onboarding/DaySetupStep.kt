package app.kalil.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import app.kalil.core.reminders.DaySetup
import app.kalil.core.reminders.MealWindow
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.notify.ReminderRepository
import app.kalil.ui.components.KalilPreviews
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

@Serializable
data class DaySetupUiState(
    val wakeMin: Int = DaySetup.DEFAULT_WAKE,
    val sleepMin: Int = DaySetup.DEFAULT_SLEEP,
    val windows: List<DayWindow> = emptyList(),
    val problems: Set<DaySetup.Problem> = emptySet(),
    val done: Boolean = false,
    /** The owner changed something: the initial load must never overwrite it. */
    val touched: Boolean = false,
)

/** Onboarding step 5 (ux-flows §9, A8): wake-up and bedtime (→ quiet hours) and meal times. Skippable. */
@HiltViewModel
class DaySetupViewModel
    @Inject
    constructor(
        private val handle: SavedStateHandle,
        private val db: KalilDatabase,
        private val reminders: ReminderRepository,
        private val clock: DayClock,
        private val settings: app.kalil.data.settings.SettingsStore,
    ) : ViewModel() {
        private val _state = MutableStateFlow(
            handle.get<String>(DRAFT)?.let { runCatching { json.decodeFromString<DaySetupUiState>(it) }.getOrNull() }
                ?: DaySetupUiState(),
        )
        val state: StateFlow<DaySetupUiState> = _state

        init {
            if (handle.get<String>(DRAFT) == null) {
                viewModelScope.launch {
                    val quiet = reminders.quietHours()
                    val windows = db.mealWindowDao().all().filter { it.deletedAt == null }
                        .sortedBy { it.startMin }
                        .map { DayWindow(it.id, it.mealSlot, it.startMin, it.endMin) }
                    edit(keepProblems = true) {
                        if (it.touched) {
                            it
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

        fun setWake(min: Int) = edit { it.copy(wakeMin = min, touched = true) }

        fun setSleep(min: Int) = edit { it.copy(sleepMin = min, touched = true) }

        fun setWindow(index: Int, start: Int? = null, end: Int? = null) = edit { s ->
            s.copy(
                touched = true,
                windows = s.windows.mapIndexed { i, w ->
                    if (i == index) w.copy(startMin = start ?: w.startMin, endMin = end ?: w.endMin) else w
                },
            )
        }

        /** Saves only when the day makes sense; problems are shown next to the fields. */
        fun save() = viewModelScope.launch {
            val s = _state.value
            val problems = DaySetup.check(
                s.wakeMin,
                s.sleepMin,
                s.windows.map {
                    MealWindow(it.slot, it.startMin, it.endMin)
                },
            )
            if (problems.isNotEmpty()) {
                edit(keepProblems = true) { it.copy(problems = problems) }
                return@launch
            }
            reminders.saveQuietHours(DaySetup.quietHours(s.wakeMin, s.sleepMin))
            val now = clock.nowMillis()
            val rows = db.mealWindowDao().all().associateBy { it.id }
            s.windows.forEach { w ->
                rows[w.id]?.let {
                    db.mealWindowDao().upsert(it.copy(startMin = w.startMin, endMin = w.endMin, updatedAt = now))
                }
            }
            settings.setCoachMark(0) // a fresh setup: 3 tips on the first Today
            edit { it.copy(done = true) }
        }

        /** "Use the usual times": keep the defaults, still show the tips. */
        fun skip() = viewModelScope.launch {
            settings.setCoachMark(0)
            edit { it.copy(done = true) }
        }

        /** Any field change clears the shown problems (they're re-checked on Continue). */
        private fun edit(keepProblems: Boolean = false, change: (DaySetupUiState) -> DaySetupUiState) {
            _state.update { change(it).let { n -> if (keepProblems || n.done) n else n.copy(problems = emptySet()) } }
            handle[DRAFT] = json.encodeToString(DaySetupUiState.serializer(), _state.value)
        }

        private companion object {
            const val DRAFT = "day_setup_draft"
            const val DAY = 24 * 60
            const val WIND_DOWN = 30 // quiet hours start 30 min before sleep (DaySetup)
            val json = Json { ignoreUnknownKeys = true }
        }
    }

@Composable
fun DaySetupRoute(onDone: () -> Unit, viewModel: DaySetupViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onDone() }
    DaySetupScreen(
        state = state,
        onWake = viewModel::setWake,
        onSleep = viewModel::setSleep,
        onWindow = { i, start, end -> viewModel.setWindow(i, start, end) },
        onSave = { viewModel.save() },
        onSkip = { viewModel.skip() },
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
    onSave: () -> Unit,
    onSkip: () -> Unit,
) {
    var picking by rememberSaveable(stateSaver = PickingSaver) { mutableStateOf<Picking?>(null) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(Icons.Rounded.WbTwilight, null, tint = MaterialTheme.colorScheme.primary)
            Text(
                stringResource(R.string.onb_day_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.onb_day_body), style = MaterialTheme.typography.bodyLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TimeButton(R.string.onb_day_wake, state.wakeMin) { picking = Picking.Wake }
                TimeButton(R.string.onb_day_sleep, state.sleepMin) { picking = Picking.Sleep }
            }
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
            state.windows.forEachIndexed { i, w ->
                Text(stringResource(slotName(w.slot)), style = MaterialTheme.typography.bodyLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TimeButton(R.string.onb_day_from, w.startMin) { picking = Picking.Start(i) }
                    TimeButton(R.string.onb_day_to, w.endMin) { picking = Picking.End(i) }
                }
            }
            if (state.problems.isNotEmpty()) {
                val texts = state.problems.map { problemText(it) }
                Text(
                    texts.joinToString("\n"),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Button(onClick = onSave, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(R.string.action_continue))
            }
            TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.onb_day_skip))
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

@Composable
private fun problemText(p: DaySetup.Problem) = stringResource(
    when (p) {
        DaySetup.Problem.SHORT_DAY -> R.string.onb_day_short
        DaySetup.Problem.WINDOW_ORDER -> R.string.onb_day_order
        DaySetup.Problem.WINDOW_OUTSIDE_DAY -> R.string.onb_day_outside
    },
)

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
    )
}
