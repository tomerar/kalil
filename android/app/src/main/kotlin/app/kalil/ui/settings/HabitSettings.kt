package app.kalil.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.core.habits.FastingPlan
import app.kalil.core.habits.FloorSafety
import app.kalil.core.model.FastingMode
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.settings.SettingsStore
import app.kalil.habits.FastingAlarms
import app.kalil.habits.HabitsRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.notify.ReminderScheduler.Companion.slotName
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.formatNumber
import app.kalil.ui.theme.KalilTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Settings › Meal times & fasting (T077, T079; FR-030, FR-033…FR-035). */
@HiltViewModel
class HabitSettingsViewModel
    @Inject
    constructor(
        private val habits: HabitsRepository,
        private val reminders: ReminderScheduler,
        private val fastingAlarms: FastingAlarms,
        private val settings: SettingsStore,
    ) : ViewModel() {
        val windows: StateFlow<List<MealWindowEntity>> =
            habits.observeWindows().stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())
        val plan: StateFlow<FastingPlan> =
            habits.observePlan().stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT),
                FastingPlan(FastingMode.OFF),
            )

        /** B9: "food and drinks under N kcal don't break the fast" (0 = strict). */
        val fastBreakKcal: StateFlow<Int> = settings.fastBreakKcal.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            SettingsStore.DEFAULT_FAST_BREAK,
        )

        /** A new threshold re-judges the recent fasts at once (G15: broken iff food over the threshold). */
        fun setFastBreakKcal(kcal: Int) = viewModelScope.launch {
            settings.setFastBreakKcal(kcal)
            habits.syncFastLog()
        }

        fun saveWindow(w: MealWindowEntity) = viewModelScope.launch {
            habits.saveWindow(w)
            reminders.rescheduleAll() // meal reminders follow the windows
        }

        fun savePlan(p: FastingPlan, preset: String? = null) = viewModelScope.launch {
            habits.savePlan(p, preset) // the fast log follows in the same transaction (T445)
            fastingAlarms.rescheduleAll()
        }

        companion object {
            private const val STOP_TIMEOUT = 5_000L
        }
    }

@Composable
fun HabitSettingsSection(showMeals: Boolean = true, viewModel: HabitSettingsViewModel = hiltViewModel()) {
    val windows by viewModel.windows.collectAsStateWithLifecycle()
    val plan by viewModel.plan.collectAsStateWithLifecycle()
    val fastBreak by viewModel.fastBreakKcal.collectAsStateWithLifecycle()
    HabitSettingsContent(
        if (showMeals) windows else emptyList(),
        plan,
        viewModel::saveWindow,
        showMeals = showMeals,
        fastBreakKcal = fastBreak,
        onFastBreak = viewModel::setFastBreakKcal,
    ) { p, preset -> viewModel.savePlan(p, preset) }
}

@Composable
fun HabitSettingsContent(
    windows: List<MealWindowEntity>,
    plan: FastingPlan,
    onWindow: (MealWindowEntity) -> Unit,
    showMeals: Boolean = true,
    fastBreakKcal: Int = SettingsStore.DEFAULT_FAST_BREAK,
    onFastBreak: (Int) -> Unit = {},
    onPlan: (FastingPlan, String?) -> Unit,
) {
    var picking by remember { mutableStateOf<Pair<Int, (Int) -> Unit>?>(null) }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showMeals) {
            Text(
                stringResource(R.string.settings_meal_times),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp).semantics { heading() },
            )
        }
        windows.forEach { w ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(slotName(w.mealSlot)),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                TimeButton(R.string.reminder_from, w.startMin) {
                    picking =
                        w.startMin to { m -> onWindow(w.copy(startMin = m)) }
                }
                TimeButton(R.string.reminder_until, w.endMin) {
                    picking =
                        w.endMin to { m -> onWindow(w.copy(endMin = m)) }
                }
            }
        }
        if (showMeals) {
            Text(
                stringResource(R.string.meal_times_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            stringResource(R.string.settings_fasting),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp).semantics { heading() },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(plan.mode == FastingMode.OFF, onClick = {
                onPlan(FastingPlan(FastingMode.OFF), null)
            }, label = { Text(stringResource(R.string.fasting_off)) })
            FilterChip(
                plan.mode == FastingMode.CUTOFF,
                onClick = {
                    onPlan(FastingPlan(FastingMode.CUTOFF, cutoffMin = plan.cutoffMin ?: DEFAULT_CUTOFF), null)
                },
                label = { Text(stringResource(R.string.fasting_cutoff)) },
            )
            PRESETS.forEach { name ->
                val selected =
                    plan.mode == FastingMode.INTERMITTENT &&
                        FastingPlan.preset(name, plan.windowStartMin ?: DEFAULT_START) == plan
                FilterChip(
                    selected,
                    onClick = {
                        FastingPlan.preset(name, plan.windowStartMin ?: DEFAULT_START)?.let { onPlan(it, name) }
                    },
                    label = { Text(name) },
                )
            }
        }
        when (plan.mode) {
            FastingMode.CUTOFF -> TimeButton(R.string.fasting_kitchen_closes, plan.cutoffMin ?: DEFAULT_CUTOFF) {
                picking = (plan.cutoffMin ?: DEFAULT_CUTOFF) to { m -> onPlan(plan.copy(cutoffMin = m), null) }
            }
            FastingMode.INTERMITTENT -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeButton(R.string.reminder_from, plan.windowStartMin ?: DEFAULT_START) {
                    picking =
                        (plan.windowStartMin ?: DEFAULT_START) to { m -> onPlan(plan.copy(windowStartMin = m), null) }
                }
                TimeButton(R.string.reminder_until, plan.windowEndMin ?: DEFAULT_START) {
                    picking = (plan.windowEndMin ?: DEFAULT_START) to { m -> onPlan(plan.copy(windowEndMin = m), null) }
                }
            }
            FastingMode.OFF -> Unit
        }
        if (plan.mode == FastingMode.INTERMITTENT) FastBreakRow(fastBreakKcal, onFastBreak)
        if (FloorSafety.windowTooShort(plan)) {
            Text(
                stringResource(R.string.fasting_window_short),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Text(
            stringResource(R.string.fasting_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    picking?.let { (minute, onPick) ->
        TimeDialog(minute, onDismiss = { picking = null }) {
            onPick(it)
            picking = null
        }
    }
}

/** B9 / D-57: Settings › Habits — what may pass during a fast without ending it (0 = strict, 20, 50 kcal). */
@Composable
private fun FastBreakRow(kcal: Int, onPick: (Int) -> Unit) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.fast_break_title), style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FAST_BREAK_CHOICES.forEach { choice ->
                FilterChip(
                    kcal == choice,
                    onClick = { onPick(choice) },
                    label = {
                        Text(
                            if (choice == 0) {
                                stringResource(R.string.fast_break_strict)
                            } else {
                                stringResource(R.string.fast_break_under, formatNumber(choice))
                            },
                        )
                    },
                )
            }
        }
        Text(
            stringResource(R.string.fast_break_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val FAST_BREAK_CHOICES = listOf(0, 20, 50)
private val PRESETS = listOf("14:10", "16:8", "18:6")
private const val DEFAULT_START = 12 * 60
private const val DEFAULT_CUTOFF = 21 * 60

@KalilPreviews
@Composable
private fun HabitSettingsPreview() = KalilTheme {
    HabitSettingsContent(emptyList(), FastingPlan(FastingMode.INTERMITTENT, 12 * 60, 20 * 60), {}, onPlan = { _, _ -> })
}
