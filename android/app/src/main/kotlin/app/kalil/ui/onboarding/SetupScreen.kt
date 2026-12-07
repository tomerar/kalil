package app.kalil.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.model.Language
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Limit
import app.kalil.core.target.Sex
import app.kalil.i18n.AppLanguage
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.LabeledSwitch
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

@Composable
fun SetupRoute(
    onDone: () -> Unit,
    // Activity-scoped: going back to the folder/welcome step and forward again keeps the values (F01 R1).
    viewModel: SetupViewModel = hiltViewModel(
        viewModelStoreOwner = androidx.activity.compose.LocalActivity.current as androidx.lifecycle.ViewModelStoreOwner,
    ),
    /** 013 A-15: Settings › „היעד שלי“ only — „בדיקת בטיחות“ under the target preview. */
    onSafetyCheck: (() -> Unit)? = null,
    /** 013 A-15 / FR-I02: „איך זה מחושב?“ → „איך קליל מחשב“ at its calories section; null = not shown. */
    onHowCalculated: (() -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // SM-F-02: a one-shot event — coming Back to this step later doesn't move on again by itself.
    val latestOnDone by androidx.compose.runtime.rememberUpdatedState(onDone)
    LaunchedEffect(viewModel) { viewModel.done.collect { latestOnDone() } }
    val language = when (AppLanguage.fromTag(LocalConfiguration.current.locales[0].language)) {
        AppLanguage.HEBREW -> Language.HE
        AppLanguage.ENGLISH -> Language.EN
    }
    // F01 R1: system Back on the goal step goes back to the profile step (values kept).
    androidx.activity.compose.BackHandler(enabled = state.step == 1) { viewModel.onEvent(SetupEvent.Back) }
    SetupScreen(state, GoalLinks(onHowCalculated, onSafetyCheck)) { event ->
        viewModel.onEvent(
            when (event) {
                is SetupEvent.Finish -> SetupEvent.Finish(language)
                is SetupEvent.LowGoalConfirmed -> event.copy(language = language)
                else -> event
            },
        )
    }
}

/** 013 A-15: the goal step's text buttons in Settings › „היעד שלי“ (editing mode only); null = not shown. */
class GoalLinks(val onHowCalculated: (() -> Unit)? = null, val onSafetyCheck: (() -> Unit)? = null)

/** Onboarding steps 3 (about you) and 4 (goal), ux-flows §9. */
@Composable
fun SetupScreen(state: SetupUiState, links: GoalLinks = GoalLinks(), onEvent: (SetupEvent) -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.step == 0) ProfileStep(state, onEvent) else GoalStep(state, links, onEvent)
        }
    }
}

@Composable
private fun Title(text: String, body: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ProfileStep(state: SetupUiState, onEvent: (SetupEvent) -> Unit) {
    Title(stringResource(R.string.setup_profile_title), stringResource(R.string.setup_profile_body))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(state.sex == Sex.MALE, {
            onEvent(SetupEvent.SexChanged(Sex.MALE))
        }, { Text(stringResource(R.string.sex_male)) })
        FilterChip(state.sex == Sex.FEMALE, {
            onEvent(SetupEvent.SexChanged(Sex.FEMALE))
        }, { Text(stringResource(R.string.sex_female)) })
    }
    NumberField(
        SetupViewModel.BIRTH_YEAR,
        state.birthYear,
        R.string.setup_birth_year,
        null,
        state,
        onEvent,
        decimal = false,
    )
    NumberField(SetupViewModel.HEIGHT, state.heightCm, R.string.setup_height, R.string.unit_cm, state, onEvent)
    NumberField(
        SetupViewModel.WEIGHT,
        state.weightKg,
        R.string.setup_weight,
        R.string.unit_kg,
        state,
        onEvent,
        imeAction = ImeAction.Done,
    )
    Text(stringResource(R.string.setup_activity), style = MaterialTheme.typography.titleMedium)
    Column(Modifier.selectableGroup()) {
        ActivityLevel.entries.forEach { level ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .selectable(state.activity == level, role = Role.RadioButton) {
                        onEvent(SetupEvent.ActivityChanged(level))
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = state.activity == level, onClick = null)
                // 013 FR-C02 (copy.md §3): the level with two concrete examples.
                Text(
                    stringResource(activityExamples(level)),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                )
            }
        }
    }
    Text(
        stringResource(R.string.act_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Button(onClick = { onEvent(SetupEvent.Next) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Text(stringResource(R.string.action_continue))
    }
}

@Composable
private fun GoalStep(state: SetupUiState, links: GoalLinks, onEvent: (SetupEvent) -> Unit) {
    Title(stringResource(R.string.setup_goal_title), stringResource(R.string.setup_goal_body))
    NumberField(
        SetupViewModel.GOAL,
        state.goalWeightKg,
        R.string.setup_goal_weight,
        R.string.unit_kg,
        state,
        onEvent,
        imeAction = ImeAction.Done,
    )
    Text(
        stringResource(R.string.setup_pace, ltr(formatKg(state.paceKgPerWeek))),
        style = MaterialTheme.typography.titleMedium,
    )
    val steps = ((state.maxPace - SetupUiState.MIN_PACE) / PACE_STEP).roundToInt() - 1
    Slider(
        value = state.paceKgPerWeek.toFloat(),
        onValueChange = { onEvent(SetupEvent.PaceChanged((it / PACE_STEP).roundToInt() * PACE_STEP)) },
        valueRange = SetupUiState.MIN_PACE.toFloat()..state.maxPace.toFloat(),
        steps = steps.coerceAtLeast(0),
    )
    Text(
        stringResource(R.string.setup_pace_cap, ltr(formatKg(state.maxPace))),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val weeks = state.weeksToGoal
    val goalDate = state.goalDate
    if (weeks != null && weeks > 0 && goalDate != null) {
        Text(
            pluralStringResource(R.plurals.setup_projection, weeks, weeks, ltr(formatDate(goalDate))),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    // 010 FR-L21: under 18 — a kind note (not a block).
    if (state.minor(LocalDate.now().year)) {
        Text(
            stringResource(R.string.setup_minor_note),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("setup_minor_note"),
        )
    }
    TargetPreview(state)
    if (state.editing) GoalLinkRow(links) // 013 A-15: under the target preview, Settings › My goal only
    if (state.editing) FloorRow(state, onEvent) // 010 FR-L20: Settings › My goal only
    if (state.lowGoalAsk) LowGoalDialog(onEvent)
    LabeledSwitch(stringResource(R.string.setup_manual_target), state.manualTargetOn, {
        onEvent(SetupEvent.ManualTargetToggled(it))
    })
    if (state.manualTargetOn) {
        NumberField(
            SetupViewModel.MANUAL,
            state.manualTarget,
            R.string.setup_manual_value,
            R.string.unit_kcal,
            state,
            onEvent,
            decimal = false,
            imeAction = ImeAction.Done,
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { onEvent(SetupEvent.Back) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.cd_back))
        }
    }
    Button(
        onClick = { onEvent(SetupEvent.Finish(Language.EN)) },
        enabled = !state.saving,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) { Text(stringResource(if (state.editing) R.string.action_save else R.string.setup_finish)) }
}

@Composable
private fun GoalLinkRow(links: GoalLinks) {
    if (links.onHowCalculated == null && links.onSafetyCheck == null) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        links.onHowCalculated?.let { open ->
            TextButton(onClick = open, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.calc_link))
            }
        }
        links.onSafetyCheck?.let { open ->
            TextButton(onClick = open, modifier = Modifier.heightIn(min = 48.dp).testTag("goal_safety_check")) {
                Text(stringResource(R.string.safety_settings_row))
            }
        }
    }
}

@Composable
private fun TargetPreview(state: SetupUiState) {
    val preview = state.preview ?: return
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.setup_target_label), style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(formatNumber(preview.targetKcal), style = MaterialTheme.typography.displaySmall)
                Text(
                    stringResource(R.string.unit_kcal),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                )
            }
            Text(
                stringResource(
                    limitReason(preview.limitedBy),
                    formatNumber(preview.tdeeKcal),
                    formatNumber(preview.deficitKcal),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            // 010 FR-L20 (D-91): the floor is at or above maintenance — the target is maintenance, said kindly.
            if (preview.atMaintenance) {
                Text(
                    stringResource(R.string.setup_target_at_maintenance),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("setup_at_maintenance"),
                )
            }
        }
    }
}

/** 010 FR-L21 (K-8): the goal is under BMI 18.5 — once more, kindly, with a professional suggested. */
@Composable
private fun LowGoalDialog(onEvent: (SetupEvent) -> Unit) {
    val language = Language.EN // SetupRoute puts the app's language in
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { onEvent(SetupEvent.LowGoalConfirmed(false, language)) },
        modifier = Modifier.testTag("setup_low_goal"),
        title = { Text(stringResource(R.string.setup_low_goal_title)) },
        text = { Text(stringResource(R.string.setup_low_goal_body)) },
        confirmButton = {
            TextButton(
                onClick = { onEvent(SetupEvent.LowGoalConfirmed(false, language)) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("setup_low_goal_change"),
            ) { Text(stringResource(R.string.setup_low_goal_change)) }
        },
        dismissButton = {
            TextButton(
                onClick = { onEvent(SetupEvent.LowGoalConfirmed(true, language)) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("setup_low_goal_keep"),
            ) { Text(stringResource(R.string.setup_low_goal_keep)) }
        },
    )
}

/**
 * 010 FR-L20 (A-7, Constitution IV 1.3.0): the daily calorie floor in Settings › My goal — −/+ in steps of 50 within
 * 1,000–3,000, with the warning always shown; going under 1,200 asks once more (a second warning).
 */
@Composable
private fun FloorRow(state: SetupUiState, onEvent: (SetupEvent) -> Unit) {
    val floor = state.floorKcal ?: return
    val step = app.kalil.core.target.SafeTarget.FLOOR_STEP
    Text(stringResource(R.string.setup_floor_title), style = MaterialTheme.typography.titleMedium)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val less = stringResource(R.string.setup_floor_less_cd)
        val more = stringResource(R.string.setup_floor_more_cd)
        androidx.compose.material3.OutlinedButton(
            onClick = { onEvent(SetupEvent.FloorChanged(floor - step)) },
            enabled = floor > app.kalil.core.target.SafeTarget.FLOOR_MIN,
            modifier = Modifier.heightIn(min = 48.dp).semantics {
                contentDescription = less
            }.testTag("setup_floor_less"),
        ) { Text("−") }
        Text(
            stringResource(R.string.setup_floor_value, ltr(formatNumber(floor))),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.testTag("setup_floor_value"),
        )
        androidx.compose.material3.OutlinedButton(
            onClick = { onEvent(SetupEvent.FloorChanged(floor + step)) },
            enabled = floor < app.kalil.core.target.SafeTarget.FLOOR_MAX,
            modifier = Modifier.heightIn(min = 48.dp).semantics {
                contentDescription = more
            }.testTag("setup_floor_more"),
        ) { Text("+") }
    }
    Text(
        stringResource(R.string.setup_floor_warning),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    state.pendingFloor?.let { pending ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { onEvent(SetupEvent.FloorConfirmed(false)) },
            modifier = Modifier.testTag("setup_floor_confirm"),
            title = { Text(stringResource(R.string.setup_floor_low_title, ltr(formatNumber(pending)))) },
            text = { Text(stringResource(R.string.setup_floor_low_body)) },
            confirmButton = {
                TextButton(
                    onClick = { onEvent(SetupEvent.FloorConfirmed(true)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("setup_floor_confirm_yes"),
                ) { Text(stringResource(R.string.setup_floor_low_yes)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { onEvent(SetupEvent.FloorConfirmed(false)) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun NumberField(
    key: String,
    value: String,
    label: Int,
    unit: Int?,
    state: SetupUiState,
    onEvent: (SetupEvent) -> Unit,
    decimal: Boolean = true,
    imeAction: ImeAction = ImeAction.Next,
) {
    val error = state.errors[key]
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = { onEvent(SetupEvent.Field(key, it)) },
        label = { Text(stringResource(label)) },
        suffix = unit?.let { { Text(stringResource(it)) } },
        isError = error != null,
        supportingText = error?.let { { Text(fieldErrorText(key, it, label, state)) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = imeAction,
        ),
        // Last field of a step: Done hides the keyboard (owner report 1.0.1).
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus(force = true) }),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun activityExamples(l: ActivityLevel) = when (l) {
    ActivityLevel.SEDENTARY -> R.string.act_sedentary
    ActivityLevel.LIGHT -> R.string.act_light
    ActivityLevel.MODERATE -> R.string.act_moderate
    ActivityLevel.ACTIVE -> R.string.act_active
}

private fun limitReason(limit: Limit) = when (limit) {
    Limit.PACE -> R.string.target_reason_pace
    Limit.ONE_PERCENT -> R.string.target_reason_one_percent
    Limit.MAX_DEFICIT -> R.string.target_reason_max_deficit
    Limit.FLOOR -> R.string.target_reason_floor
    Limit.MANUAL -> R.string.target_reason_manual
    Limit.NONE -> R.string.target_reason_none
}

@Composable
private fun formatKg(kg: Double): String {
    val nf = NumberFormat.getNumberInstance(LocalConfiguration.current.locales[0]).apply { maximumFractionDigits = 2 }
    return nf.format(kg)
}

@Composable
private fun formatDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(LocalConfiguration.current.locales[0]))

private const val PACE_STEP = 0.05

@KalilPreviews
@Composable
private fun SetupGoalPreview() = KalilTheme {
    SetupScreen(
        SetupUiState(
            step = 1,
            birthYear = "1988",
            heightCm = "178",
            weightKg = "92",
            goalWeightKg = "80",
            preview = app.kalil.core.target.TargetResult(1848, 2540, 550, 1990, Limit.PACE),
            maxPace = 0.92,
            weeksToGoal = 24,
        ),
    ) {}
}

/** What's wrong with this field, in its own words: which field, the unit and range, or why (P3). */
@Composable
private fun fieldErrorText(key: String, error: FieldError, label: Int, state: SetupUiState): String {
    val year = java.time.LocalDate.now().year
    return when (error) {
        FieldError.REQUIRED -> stringResource(R.string.error_required_field, stringResource(label))
        FieldError.GOAL_NOT_BELOW -> stringResource(R.string.error_goal_below, state.weightKg.ifBlank { "—" })
        FieldError.OUT_OF_RANGE -> when (key) {
            SetupViewModel.BIRTH_YEAR -> stringResource(
                R.string.error_range_year,
                year - SetupViewModel.MAX_AGE,
                year - SetupViewModel.MIN_AGE,
            )
            SetupViewModel.HEIGHT -> stringResource(
                R.string.error_range_height,
                SetupViewModel.MIN_HEIGHT.toInt(),
                SetupViewModel.MAX_HEIGHT.toInt(),
            )
            SetupViewModel.MANUAL -> stringResource(
                R.string.error_range_kcal,
                SetupViewModel.MIN_MANUAL.toInt(),
                SetupViewModel.MAX_MANUAL.toInt(),
            )
            else -> stringResource(
                R.string.error_range_weight,
                app.kalil.core.target.TargetCalculator.MIN_WEIGHT_KG.toInt(),
                app.kalil.core.target.TargetCalculator.MAX_WEIGHT_KG.toInt(),
            )
        }
    }
}
