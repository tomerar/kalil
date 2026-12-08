package app.kalil.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.core.habits.WalkGoal
import app.kalil.core.model.ExerciseUnit
import app.kalil.core.model.WorkoutType
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.MicroExerciseEntity
import app.kalil.data.entity.WorkoutPlanEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.SettingsStore
import app.kalil.movement.HealthConnectSteps
import app.kalil.movement.MovementAlarms
import app.kalil.movement.MovementRepository
import app.kalil.movement.MovementSettings
import app.kalil.movement.exerciseLabel
import app.kalil.movement.workoutTypeName
import app.kalil.notify.ReminderRepository
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.LabeledSwitch
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.hhmm
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.format.TextStyle
import javax.inject.Inject

data class MovementSettingsUi(
    val plans: List<WorkoutPlanEntity> = emptyList(),
    val settings: MovementSettings = MovementSettings(),
    val exercises: List<MicroExerciseEntity> = emptyList(),
    val stepsOn: Boolean = false,
    val stepGoal: Int = MovementRepository.DEFAULT_STEP_GOAL,
)

/** Settings › Workouts & micro-workouts (T083, T085, T086; FR-050, FR-053, FR-054, FR-052). */
@HiltViewModel
class MovementSettingsViewModel
    @Inject
    constructor(
        private val movement: MovementRepository,
        private val alarms: MovementAlarms,
        private val reminders: ReminderRepository,
        private val store: SettingsStore,
        val steps: HealthConnectSteps,
        private val db: KalilDatabase,
        private val clock: DayClock,
    ) : ViewModel() {
        val state: StateFlow<MovementSettingsUi> = combine(
            db.invalidationTracker.createFlow("workout_plan", "micro_exercise", "profile"),
            movement.observeSettings(),
            store.settings.map { it.healthConnectSteps },
        ) { _, s, stepsOn ->
            MovementSettingsUi(movement.plans(), s, movement.allExercises(), stepsOn, movement.stepGoal())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), MovementSettingsUi())

        private fun changed(block: suspend () -> Unit) = viewModelScope.launch {
            block()
            alarms.rescheduleAll()
        }

        fun savePlan(p: WorkoutPlanEntity) = changed { movement.savePlan(p) }

        fun removePlan(p: WorkoutPlanEntity) = changed { movement.deletePlan(p) }

        fun addPlan() = changed {
            val now = clock.nowMillis()
            movement.savePlan(
                WorkoutPlanEntity(
                    DayClock.newId(),
                    now,
                    now,
                    null,
                    MovementRepository.maskOf(DayOfWeek.SATURDAY),
                    NEW_PLAN_TIME,
                    WorkoutType.RUN,
                    NEW_PLAN_MIN,
                ),
            )
        }

        fun updateSettings(change: (MovementSettings) -> MovementSettings) =
            changed { movement.updateSettings(reminders.quietHours(), change) }

        fun setExercise(e: MicroExerciseEntity, on: Boolean) = viewModelScope.launch {
            movement.saveExercise(e.copy(enabled = on))
        }

        fun addExercise(name: String, amount: Int, unit: ExerciseUnit) = viewModelScope.launch {
            runCatching { movement.addExercise(name, amount, unit) }
        }

        fun editExercise(e: MicroExerciseEntity) = viewModelScope.launch { movement.saveExercise(e) }

        fun deleteExercise(e: MicroExerciseEntity) = viewModelScope.launch { movement.deleteExercise(e) }

        fun setStepGoal(goal: Int) = viewModelScope.launch { movement.saveStepGoal(goal) }

        fun setWalkTarget(minutes: Int) = viewModelScope.launch { movement.saveWalkTarget(minutes) }

        /** Re-audit #4 A-02: a "no" is explained with the permissions screen, and re-checked on return. */
        val stepsDenied = kotlinx.coroutines.flow.MutableStateFlow(false)

        fun onStepsPermission(granted: Set<String>) = viewModelScope.launch {
            val ok = granted.containsAll(steps.permissions)
            stepsDenied.value = !ok
            store.setHealthConnectSteps(ok)
            if (ok) steps.refresh()
        }

        fun recheckSteps() = viewModelScope.launch {
            if (!stepsDenied.value) return@launch
            if (runCatching { steps.granted() }.getOrDefault(false)) {
                stepsDenied.value = false
                store.setHealthConnectSteps(true)
                steps.refresh()
            }
        }

        fun disableSteps() = viewModelScope.launch { store.setHealthConnectSteps(false) }

        companion object {
            private const val STOP_TIMEOUT = 5_000L
            private const val NEW_PLAN_TIME = 9 * 60
            private const val NEW_PLAN_MIN = 30
        }
    }

@Composable
fun MovementSettingsSection(viewModel: MovementSettingsViewModel = hiltViewModel(), stepsFirst: Boolean = false) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val denied by viewModel.stepsDenied.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.recheckSteps()
        onPauseOrDispose {}
    }
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        viewModel.onStepsPermission(it)
    }
    MovementSettingsContent(
        state = state,
        stepsAvailable = viewModel.steps.available(),
        actions = MovementSettingsActions(
            onPlan = viewModel::savePlan,
            onRemovePlan = viewModel::removePlan,
            onAddPlan = viewModel::addPlan,
            onSettings = viewModel::updateSettings,
            onEditExercise = viewModel::editExercise,
            onDeleteExercise = viewModel::deleteExercise,
            onExercise = viewModel::setExercise,
            onAddExercise = viewModel::addExercise,
            onStepGoal = viewModel::setStepGoal,
            onWalkTarget = viewModel::setWalkTarget,
            onSteps = { on -> if (on) launcher.launch(viewModel.steps.permissions) else viewModel.disableSteps() },
        ),
        stepsFirst = stepsFirst,
        stepsDenied = denied,
        onOpenStepsPermissions = {
            app.kalil.ui.handoff.SystemIntents.launch(
                context,
                app.kalil.ui.handoff.SystemIntents.healthPermissions(context),
            )
        },
    )
}

class MovementSettingsActions(
    val onPlan: (WorkoutPlanEntity) -> Unit = {},
    val onRemovePlan: (WorkoutPlanEntity) -> Unit = {},
    val onAddPlan: () -> Unit = {},
    /** A change to apply to the stored settings (read-modify-write in the repository). */
    val onSettings: ((MovementSettings) -> MovementSettings) -> Unit = {},
    val onEditExercise: (MicroExerciseEntity) -> Unit = {},
    val onDeleteExercise: (MicroExerciseEntity) -> Unit = {},
    val onExercise: (MicroExerciseEntity, Boolean) -> Unit = { _, _ -> },
    val onAddExercise: (String, Int, ExerciseUnit) -> Unit = { _, _, _ -> },
    val onStepGoal: (Int) -> Unit = {},
    /** 009 FR-RX42: the weekly walking target, 30–300 minutes. */
    val onWalkTarget: (Int) -> Unit = {},
    val onSteps: (Boolean) -> Unit = {},
)

@Composable
fun MovementSettingsContent(
    state: MovementSettingsUi,
    stepsAvailable: Boolean,
    actions: MovementSettingsActions,
    /** Re-audit #4 A-01: a "connect steps" link lands on the steps part, shown first. */
    stepsFirst: Boolean = false,
    stepsDenied: Boolean = false,
    onOpenStepsPermissions: () -> Unit = {},
) {
    var picking by remember { mutableStateOf<Pair<Int, (Int) -> Unit>?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MicroExerciseEntity?>(null) }
    val s = state.settings
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (stepsFirst) StepsPart(state, stepsAvailable, actions, stepsDenied, onOpenStepsPermissions)
        Heading(R.string.settings_movement)
        SubHeading(R.string.movement_plan)
        state.plans.forEach { plan ->
            PlanEditor(plan, actions.onPlan, actions.onRemovePlan) {
                picking =
                    plan.timeMin to { m -> actions.onPlan(plan.copy(timeMin = m)) }
            }
        }
        OutlinedButton(onClick = actions.onAddPlan, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.movement_add_plan))
        }
        SwitchRow(R.string.movement_reminders, s.workoutReminders) {
            actions.onSettings { st ->
                st.copy(workoutReminders = it)
            }
        }
        SwitchRow(
            stringResource(R.string.movement_nudge, ltr(hhmm(app.kalil.core.habits.WorkoutStats.EVENING_NUDGE_MIN))),
            s.eveningNudge,
        ) {
            actions.onSettings { st ->
                st.copy(eveningNudge = it)
            }
        }
        Text(
            stringResource(R.string.movement_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Heading(R.string.tile_micro)
        SwitchRow(R.string.movement_micro, s.microEnabled) { actions.onSettings { st -> st.copy(microEnabled = it) } }
        if (s.microEnabled) {
            Stepper(
                stringResource(R.string.movement_micro_per_day, s.microPerDay),
                onLess = { actions.onSettings { st -> st.copy(microPerDay = (st.microPerDay - 1).coerceAtLeast(1)) } },
                onMore = {
                    actions.onSettings { st ->
                        st.copy(microPerDay = (st.microPerDay + 1).coerceAtMost(MovementSettings.MAX_MICRO))
                    }
                },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeButton(R.string.reminder_from, s.microStartMin) {
                    picking =
                        s.microStartMin to
                        { m -> actions.onSettings { st -> st.copy(microStartMin = minOf(m, st.microEndMin - 1)) } }
                }
                TimeButton(R.string.reminder_until, s.microEndMin) {
                    picking =
                        s.microEndMin to
                        { m -> actions.onSettings { st -> st.copy(microEndMin = maxOf(m, st.microStartMin + 1)) } }
                }
            }
            SubHeading(R.string.movement_exercises)
            val context = LocalContext.current
            state.exercises.forEach { e ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
                    // Tap to change the amount (or rename / delete a custom one) — FR-054, review M5.
                    TextButton(onClick = { editing = e }, modifier = Modifier.weight(1f)) {
                        Text(
                            exerciseLabel(context, e.name, e.amount, e.unit),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    val name = stringResource(R.string.exercise_use, exerciseLabel(context, e.name, e.amount, e.unit))
                    Switch(
                        checked = e.enabled,
                        onCheckedChange = { actions.onExercise(e, it) },
                        modifier = Modifier.semantics { contentDescription = name },
                    )
                }
            }
            OutlinedButton(onClick = { adding = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.movement_add_exercise))
            }
        }

        if (!stepsFirst) StepsPart(state, stepsAvailable, actions, stepsDenied, onOpenStepsPermissions)
        SwitchRow(R.string.movement_walk, s.walkReminder) { actions.onSettings { st -> st.copy(walkReminder = it) } }
        if (s.walkReminder) {
            TimeButton(R.string.reminder_at, s.walkAtMin) {
                picking = s.walkAtMin to { m -> actions.onSettings { st -> st.copy(walkAtMin = m) } }
            }
        }
    }
    picking?.let { (minute, onPick) ->
        TimeDialog(minute, onDismiss = { picking = null }) {
            onPick(it)
            picking = null
        }
    }
    if (adding) {
        ExerciseDialog(null, onDismiss = { adding = false }) { name, amount, unit ->
            actions.onAddExercise(name, amount, unit)
            adding = false
        }
    }
    editing?.let { e ->
        val seeded = e.name.startsWith(MovementRepository.SEED_PREFIX)
        ExerciseDialog(
            e,
            onDismiss = { editing = null },
            onDelete = if (seeded) {
                null
            } else {
                {
                    actions.onDeleteExercise(e)
                    editing = null
                }
            },
        ) { name, amount, unit ->
            actions.onEditExercise(e.copy(name = if (seeded) e.name else name, amount = amount, unit = unit))
            editing = null
        }
    }
}

@Composable
private fun SubHeading(text: Int) = Text(
    stringResource(text),
    style = MaterialTheme.typography.titleSmall,
    modifier = Modifier.semantics { heading() },
)

@Composable
private fun Heading(text: Int) = Text(
    stringResource(text),
    style = MaterialTheme.typography.titleMedium,
    modifier = Modifier.padding(top = 16.dp).semantics { heading() },
)

@Composable
private fun SwitchRow(
    label: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) = SwitchRow(stringResource(label), checked, onChange)

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) = LabeledSwitch(label, checked, onChange)

@Composable
private fun Stepper(text: String, onLess: () -> Unit, onMore: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = onLess) { Icon(Icons.Rounded.Remove, stringResource(R.string.cd_less, text)) }
        IconButton(onClick = onMore) { Icon(Icons.Rounded.Add, stringResource(R.string.cd_more, text)) }
    }
}

/** One planned workout: type, days (week starts Sunday), time, minimum duration. */
@Composable
private fun PlanEditor(
    plan: WorkoutPlanEntity,
    onPlan: (WorkoutPlanEntity) -> Unit,
    onRemove: (WorkoutPlanEntity) -> Unit,
    onPickTime: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = CardShape) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkoutType.entries.forEach { t ->
                    FilterChip(plan.type == t, onClick = {
                        onPlan(plan.copy(type = t))
                    }, label = { Text(stringResource(workoutTypeName(t))) })
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                WEEK.forEach { day ->
                    val bit = MovementRepository.maskOf(day)
                    FilterChip(
                        plan.daysMask and bit != 0,
                        onClick = { onPlan(plan.copy(daysMask = plan.daysMask xor bit)) },
                        label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
                    )
                }
            }
            // T684 (BUG-146): at large text the time takes its own line, so „30 דק׳“ keeps room beside − and +.
            val large = androidx.compose.ui.platform.LocalDensity.current.fontScale >=
                app.kalil.ui.components.STACK_FONT_SCALE
            if (large) TimeButton(R.string.reminder_at, plan.timeMin, onClick = onPickTime)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!large) TimeButton(R.string.reminder_at, plan.timeMin, onClick = onPickTime)
                val minutesText = stringResource(R.string.movement_minutes, plan.minDurationMin)
                Text(
                    minutesText,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = {
                    onPlan(
                        plan.copy(minDurationMin = (plan.minDurationMin - DURATION_STEP).coerceAtLeast(DURATION_STEP)),
                    )
                }) { Icon(Icons.Rounded.Remove, stringResource(R.string.cd_less, minutesText)) }
                IconButton(onClick = {
                    onPlan(plan.copy(minDurationMin = (plan.minDurationMin + DURATION_STEP).coerceAtMost(MAX_DURATION)))
                }) { Icon(Icons.Rounded.Add, stringResource(R.string.cd_more, minutesText)) }
                IconButton(onClick = { onRemove(plan) }) {
                    Icon(Icons.Rounded.Delete, stringResource(R.string.movement_remove_plan))
                }
            }
        }
    }
}

@Composable
private fun ExerciseDialog(
    initial: MicroExerciseEntity?,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (String, Int, ExerciseUnit) -> Unit,
) {
    val seeded = initial?.name?.startsWith(MovementRepository.SEED_PREFIX) == true
    var name by rememberSaveable { mutableStateOf(initial?.name?.takeIf { !seeded }.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(initial?.amount?.toString().orEmpty()) }
    var unit by rememberSaveable { mutableStateOf(initial?.unit ?: ExerciseUnit.REPS) }
    val n = amount.toIntOrNull()?.takeIf { it in 1..MAX_AMOUNT }
    val valid = n != null && (seeded || (name.isNotBlank() && !name.trim().startsWith(MovementRepository.SEED_PREFIX)))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initial ==
                        null
                    ) {
                        R.string.movement_add_exercise
                    } else {
                        R.string.exercise_edit
                    },
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!seeded) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(MAX_NAME) },
                        label = { Text(stringResource(R.string.exercise_name)) },
                        singleLine = true,
                    )
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { v -> amount = v.filter { it.isDigit() }.take(AMOUNT_CHARS) },
                    label = { Text(stringResource(R.string.exercise_amount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(unit == ExerciseUnit.REPS, onClick = { unit = ExerciseUnit.REPS }, label = {
                        Text(stringResource(R.string.exercise_reps))
                    })
                    FilterChip(unit == ExerciseUnit.SECONDS, onClick = { unit = ExerciseUnit.SECONDS }, label = {
                        Text(stringResource(R.string.exercise_seconds))
                    })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(name.trim(), n!!, unit)
            }, enabled = valid) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(onClick = it) { Text(stringResource(R.string.action_delete)) } }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

/** Weeks start on Sunday (Israel), like the weekly target. */
private val WEEK = listOf(DayOfWeek.SUNDAY) + DayOfWeek.entries.filter { it != DayOfWeek.SUNDAY }
private const val STEP_GOAL_STEP = 500
private const val DURATION_STEP = 5
private const val MAX_DURATION = 300
private const val MAX_AMOUNT = 999
private const val MAX_NAME = 40
private const val AMOUNT_CHARS = 3

@KalilPreviews
@Composable
private fun MovementSettingsPreview() = KalilTheme {
    MovementSettingsContent(
        MovementSettingsUi(
            plans = listOf(WorkoutPlanEntity("p", 0, 0, null, 1 shl 6, 7 * 60, WorkoutType.RUN, 30)),
            exercises = listOf(MicroExerciseEntity("e", 0, 0, null, "@pushups", 10, ExerciseUnit.REPS)),
        ),
        stepsAvailable = true,
        actions = MovementSettingsActions(),
    )
}

/** Steps from the phone (Health Connect): the switch, why it's off, the fix (re-audit #4 A-02), the daily goal. */
@Composable
private fun StepsPart(
    state: MovementSettingsUi,
    stepsAvailable: Boolean,
    actions: MovementSettingsActions,
    denied: Boolean,
    onOpenPermissions: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading(R.string.movement_steps)
        LabeledSwitch(
            stringResource(R.string.health_import_steps),
            state.stepsOn && stepsAvailable,
            actions.onSteps,
            enabled = stepsAvailable,
        )
        if (!stepsAvailable) {
            Text(
                stringResource(R.string.health_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Stepper(
            stringResource(R.string.movement_step_goal, formatNumber(state.stepGoal)),
            onLess = { actions.onStepGoal(state.stepGoal - STEP_GOAL_STEP) },
            onMore = { actions.onStepGoal(state.stepGoal + STEP_GOAL_STEP) },
        )
        // 009 FR-RX42: the weekly walking target; general advice, never clearance (FR-RX73).
        val walk = state.settings.walkTarget
        Stepper(
            stringResource(R.string.walk_target, formatNumber(walk)),
            onLess = { actions.onWalkTarget(walk - WalkGoal.TARGET_STEP) },
            onMore = { actions.onWalkTarget(walk + WalkGoal.TARGET_STEP) },
        )
        Text(
            stringResource(R.string.walk_target_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (denied && stepsAvailable && !state.stepsOn) {
            app.kalil.ui.components.NoticeBanner(
                stringResource(R.string.steps_denied),
                stringResource(R.string.health_open_permissions),
                onAction = onOpenPermissions,
            )
        }
    }
}
