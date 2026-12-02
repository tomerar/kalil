package app.kalil.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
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
import app.kalil.core.model.NotificationIntensity
import app.kalil.core.model.ReminderType
import app.kalil.core.reminders.ReminderRules
import app.kalil.core.reminders.ReminderSchedule
import app.kalil.data.settings.SettingsStore
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.notify.ReminderSetting
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.LabeledSwitch
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.slotName
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Settings › Reminders (T064, FR-020…FR-022): per type on/off, schedule, shared quiet hours, and how often
 * (DR-02: Calm / Normal / Intense). Every change re-arms through the AlarmCoordinator at once (T446c).
 */
@HiltViewModel
class ReminderSettingsViewModel
    @Inject
    constructor(
        private val repo: ReminderRepository,
        private val scheduler: ReminderScheduler,
        private val settings: SettingsStore,
    ) : ViewModel() {
        val intensity: StateFlow<NotificationIntensity> =
            settings.notificationIntensity.stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                NotificationIntensity.INTENSE,
            )

        fun setIntensity(level: NotificationIntensity) = viewModelScope.launch {
            settings.setNotificationIntensity(level)
            scheduler.rescheduleAll()
        }

        private val _state = MutableStateFlow<List<ReminderSetting>>(emptyList())
        val state: StateFlow<List<ReminderSetting>> = _state.asStateFlow()

        /** The meal windows the meal reminder follows — shown as times, not a rule (U-S-11). */
        private val _meals = MutableStateFlow<List<app.kalil.core.reminders.MealWindow>>(emptyList())
        val meals: StateFlow<List<app.kalil.core.reminders.MealWindow>> = _meals.asStateFlow()

        init {
            viewModelScope.launch {
                _state.value = repo.all()
                _meals.value = repo.mealWindows().sortedBy { it.startMin }
            }
        }

        fun update(setting: ReminderSetting) = viewModelScope.launch {
            repo.save(setting)
            reload()
        }

        private suspend fun reload() {
            _state.value = repo.all()
            scheduler.rescheduleAll() // changes take effect at once
        }
    }

@Composable
fun ReminderSettingsSection(onOpenMyDay: () -> Unit = {}, viewModel: ReminderSettingsViewModel = hiltViewModel()) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    val meals by viewModel.meals.collectAsStateWithLifecycle()
    val intensity by viewModel.intensity.collectAsStateWithLifecycle()
    ReminderSettingsPlace(
        settings,
        viewModel::update,
        meals = meals,
        onOpenMyDay = onOpenMyDay,
        intensity = intensity,
        onIntensity = viewModel::setIntensity,
        access = app.kalil.ui.onboarding.rememberReminderAccess(),
        fixes = app.kalil.ui.onboarding.rememberReminderFixes(),
    )
}

/**
 * The whole Settings › Reminders place: the reminders, then "so reminders arrive" with the access cards.
 * T495 (owner 2026-11-30): ONE root — Settings' anchor used to be a Box, which drew the cards on top of the controls.
 */
@Composable
fun ReminderSettingsPlace(
    settings: List<ReminderSetting>,
    onUpdate: (ReminderSetting) -> Unit,
    meals: List<app.kalil.core.reminders.MealWindow> = emptyList(),
    onOpenMyDay: () -> Unit = {},
    intensity: NotificationIntensity = NotificationIntensity.INTENSE,
    onIntensity: (NotificationIntensity) -> Unit = {},
    access: app.kalil.ui.onboarding.ReminderAccess,
    fixes: app.kalil.ui.onboarding.ReminderFixes,
) {
    Column {
        ReminderSettingsContent(settings, onUpdate, meals, onOpenMyDay, intensity, onIntensity)
        // Reminder reliability (T065, U-S-12): a titled card — "so reminders arrive".
        Text(
            stringResource(R.string.reminders_arrive_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).semantics { heading() },
        )
        androidx.compose.foundation.layout.Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            app.kalil.ui.onboarding.ReminderAccessCard(access, fixes)
        }
    }
}

@Composable
fun ReminderSettingsContent(
    settings: List<ReminderSetting>,
    onUpdate: (ReminderSetting) -> Unit,
    meals: List<app.kalil.core.reminders.MealWindow> = emptyList(),
    onOpenMyDay: () -> Unit = {},
    intensity: NotificationIntensity = NotificationIntensity.INTENSE,
    onIntensity: (NotificationIntensity) -> Unit = {},
) {
    var picking by remember { mutableStateOf<TimeTarget?>(null) }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.settings_reminders),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp).semantics { heading() },
        )
        IntensityRow(intensity, onIntensity)
        settings.forEach { s ->
            ToggleRow(stringResource(label(s.type)), s.enabled) { onUpdate(s.copy(enabled = it)) }
            if (!s.enabled) return@forEach
            // T418 (G14, one setting): water by his pace instead of the fixed times.
            val pace = s.type == app.kalil.core.model.ReminderType.WATER && s.pace
            if (s.type == ReminderType.WATER) {
                ToggleRow(stringResource(R.string.reminder_pace), s.pace) { onUpdate(s.copy(pace = it)) }
            }
            if (pace) {
                Text(
                    stringResource(R.string.reminder_pace_explain),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ScheduleControls(s, meals, onUpdate) { picking = it }
            }
            // Never cancel silently (review M6): say why this reminder can't show.
            // T496: an untouched weigh-in follows his wake-up, so only a time he chose can be stuck in quiet hours.
            val rings = s.effectiveSchedule
            if (s.type == ReminderType.CLOSE_DAY) {
                CloseDayNote(s)
            } else if (!pace && rings != null && ReminderRules.inQuiet(rings, s.quiet)) {
                QuietFix(s, onUpdate)
            }
        }
        val quiet = settings.firstOrNull()?.quiet ?: ReminderRepository.DEFAULT_QUIET
        Text(
            stringResource(R.string.reminder_quiet_computed, ltr("${hhmm(quiet.startMin)}–${hhmm(quiet.endMin)}")),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 8.dp),
        )
        androidx.compose.material3.TextButton(onClick = onOpenMyDay, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.reminder_change_sleep))
        }
        Text(
            stringResource(R.string.reminder_quiet_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    picking?.let { target ->
        TimeDialog(target.minute, onDismiss = { picking = null }) {
            target.onPick(it)
            picking = null
        }
    }
}

private class TimeTarget(val minute: Int, val onPick: (Int) -> Unit)

/** One reminder's fixed schedule: interval (every N min, from–until), a daily time, or the meal times. */
@Composable
private fun ScheduleControls(
    s: ReminderSetting,
    meals: List<app.kalil.core.reminders.MealWindow>,
    onUpdate: (ReminderSetting) -> Unit,
    pick: (TimeTarget) -> Unit,
) {
    when (val sch = s.effectiveSchedule) { // T496: the time that actually rings
        is ReminderSchedule.Interval -> {
            Stepper(
                stringResource(R.string.reminder_every, sch.everyMin),
                canDown = sch.everyMin > MIN_INTERVAL,
                canUp = sch.everyMin < MAX_INTERVAL,
                onDown = { onUpdate(s.copy(schedule = sch.copy(everyMin = sch.everyMin - STEP))) },
                onUp = { onUpdate(s.copy(schedule = sch.copy(everyMin = sch.everyMin + STEP))) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeButton(R.string.reminder_from, sch.startMin) {
                    pick(TimeTarget(sch.startMin) { m -> onUpdate(s.copy(schedule = sch.copy(startMin = m))) })
                }
                TimeButton(R.string.reminder_until, sch.endMin) {
                    pick(TimeTarget(sch.endMin) { m -> onUpdate(s.copy(schedule = sch.copy(endMin = m))) })
                }
            }
        }
        is ReminderSchedule.Daily -> TimeButton(R.string.reminder_at, sch.atMin) {
            pick(TimeTarget(sch.atMin) { m -> onUpdate(s.copy(schedule = ReminderSchedule.Daily(m))) })
        }
        // Meal reminders: the actual times (from My day), each meal at its window's start.
        else -> Text(
            if (meals.isEmpty()) {
                stringResource(R.string.reminder_meal_rule)
            } else {
                val names = meals.map { stringResource(slotName(it.slot)) }
                meals.mapIndexed { i, m -> "${names[i]} ${ltr(hhmm(m.startMin))}" }.joinToString(" · ")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 008 FR-E10 (G8-18): what the evening check is, and when it really comes if set inside quiet hours. */
@Composable
private fun CloseDayNote(s: ReminderSetting) {
    Text(
        stringResource(R.string.reminder_close_day_explain),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val at = (s.schedule as? ReminderSchedule.Daily)?.atMin ?: return
    val rings = app.kalil.core.day.CloseDay.fireMinute(at, s.quiet)
    if (rings != at) {
        Text(
            stringResource(R.string.reminder_close_day_in_quiet, ltr(hhmm(rings))),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Review M6 / re-audit E-01: why this reminder can't show, and a button that moves it into his day. */
@Composable
private fun QuietFix(s: ReminderSetting, onUpdate: (ReminderSetting) -> Unit) {
    Text(
        stringResource(R.string.reminder_in_quiet),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
    // Quiet ends at wake-up: move it to just after he wakes.
    val fitted = app.kalil.core.reminders.DaySetup.fitReminder(
        s.schedule,
        wakeMin = s.quiet.endMin,
        sleepMin = s.quiet.startMin + QUIET_WIND_DOWN,
    )
    if (fitted != null && fitted != s.schedule) {
        androidx.compose.material3.OutlinedButton(
            onClick = { onUpdate(s.copy(schedule = fitted)) },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.reminder_move_into_day))
        }
    }
}

/** DR-02 (FR-086): one choice for how often reminders come — radio semantics with a check (FR-D11). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IntensityRow(selected: NotificationIntensity, onSelect: (NotificationIntensity) -> Unit) {
    val levels = listOf(NotificationIntensity.CALM, NotificationIntensity.NORMAL, NotificationIntensity.INTENSE)
    Text(stringResource(R.string.reminder_intensity_title), style = MaterialTheme.typography.bodyLarge)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        levels.forEachIndexed { i, level ->
            SegmentedButton(
                selected = level == selected,
                onClick = { onSelect(level) },
                shape = SegmentedButtonDefaults.itemShape(i, levels.size),
                label = { Text(stringResource(intensityLabel(level)), maxLines = 1) },
            )
        }
    }
    Text(
        stringResource(intensityNote(selected)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun intensityLabel(level: NotificationIntensity) = when (level) {
    NotificationIntensity.CALM -> R.string.reminder_intensity_calm
    NotificationIntensity.NORMAL -> R.string.reminder_intensity_normal
    NotificationIntensity.INTENSE -> R.string.reminder_intensity_intense
}

private fun intensityNote(level: NotificationIntensity) = when (level) {
    NotificationIntensity.CALM -> R.string.reminder_intensity_calm_note
    NotificationIntensity.NORMAL -> R.string.reminder_intensity_normal_note
    NotificationIntensity.INTENSE -> R.string.reminder_intensity_intense_note
}

@Composable
private fun ToggleRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    LabeledSwitch(text, checked, onChange)
}

@Composable
private fun Stepper(text: String, canDown: Boolean, canUp: Boolean, onDown: () -> Unit, onUp: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        IconButton(onClick = onDown, enabled = canDown) {
            Icon(Icons.Rounded.Remove, stringResource(R.string.reminder_shorter_interval))
        }
        IconButton(onClick = onUp, enabled = canUp) {
            Icon(Icons.Rounded.Add, stringResource(R.string.reminder_longer_interval))
        }
    }
}

@Composable
internal fun TimeButton(label: Int, minute: Int, isError: Boolean = false, onClick: () -> Unit) {
    // FR-E02: a time with a problem gets a red outline and an icon (never colour alone).
    val error = MaterialTheme.colorScheme.error
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        border = if (isError) {
            androidx.compose.foundation.BorderStroke(
                2.dp,
                error,
            )
        } else {
            ButtonDefaults.outlinedButtonBorder()
        },
    ) {
        if (isError) {
            Icon(
                androidx.compose.material.icons.Icons.Rounded.ErrorOutline,
                contentDescription = stringResource(R.string.cd_needs_fix),
                tint = error,
                modifier = Modifier.padding(end = 4.dp),
            )
        }
        Text(stringResource(label, ltr(hhmm(minute))))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeDialog(minute: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    // A stored value outside 0..1439 (old backup / synced JSON) must not crash the picker (1.0.1).
    val safe = Math.floorMod(minute, HOUR * HOURS_PER_DAY)
    val state = rememberTimePickerState(initialHour = safe / HOUR, initialMinute = safe % HOUR, is24Hour = true)
    app.kalil.ui.haptics.TimePickerTicks(state) // DR-29
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state) },
        confirmButton = {
            TextButton(onClick = {
                onPick(state.hour * HOUR + state.minute)
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun label(type: ReminderType) = when (type) {
    ReminderType.WATER -> R.string.reminder_type_water
    ReminderType.MEAL -> R.string.reminder_type_meal
    ReminderType.CLOSE_DAY -> R.string.reminder_type_close_day
    ReminderType.WEIGH_IN -> R.string.reminder_type_weigh
    ReminderType.WORKOUT, ReminderType.WALK -> R.string.reminder_type_water
}

internal fun hhmm(minute: Int) = "%02d:%02d".format(minute / HOUR, minute % HOUR)

private const val HOUR = 60
private const val HOURS_PER_DAY = 24
private const val STEP = 15
private const val MIN_INTERVAL = 30
private const val MAX_INTERVAL = 240

@KalilPreviews
@Composable
private fun ReminderSettingsPreview() = KalilTheme {
    ReminderSettingsContent(ReminderRepository.TYPES.map { ReminderRepository.default(it) }, {})
}

private const val QUIET_WIND_DOWN = 30 // DaySetup: quiet hours start 30 min before sleep
