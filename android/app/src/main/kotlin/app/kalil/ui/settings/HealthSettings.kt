package app.kalil.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.data.settings.SettingsStore
import app.kalil.health.HealthConnectWeights
import app.kalil.ui.components.LabeledSwitch
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * T634 PT-2: what every watch switch in Settings shows (A-12) — [on] follows the actual grant, and a flag on without
 * it shows [denied].
 */
interface HealthSwitchUi {
    val available: Boolean
    val needsUpdate: Boolean
    val on: Boolean
    val denied: Boolean
}

/** 012 FR-W01, W15: the workouts switch; [last] = the newest workout the watch brought. */
@androidx.compose.runtime.Immutable
data class WatchWorkoutsUi(
    override val available: Boolean = false,
    override val needsUpdate: Boolean = false,
    override val on: Boolean = false,
    override val denied: Boolean = false,
    val last: app.kalil.data.entity.WorkoutLogEntity? = null,
    /** The logical day now and the zone, for „היום 07:10“ (from the DayClock, so a screenshot is fixed). */
    val today: java.time.LocalDate? = null,
    val zone: java.time.ZoneId = java.time.ZoneOffset.UTC,
) : HealthSwitchUi

/**
 * 012 FR-W30: the sleep switch; [lastMinutes] = the night read in this process (memory only, FR-W33) for
 * „אתמול בלילה: 6:40“ — only the night that belongs to today (T634 R-7), else the "none yet" line.
 */
@androidx.compose.runtime.Immutable
data class WatchSleepUi(
    override val available: Boolean = false,
    override val needsUpdate: Boolean = false,
    override val on: Boolean = false,
    override val denied: Boolean = false,
    val lastMinutes: Int? = null,
) : HealthSwitchUi

/**
 * T634 R-7: the minutes Settings' sleep line names „אתמול בלילה“ — only a night that belongs to [today] (a night from
 * an earlier day, or the switch off, reads as "none yet").
 */
internal fun todaysNight(night: app.kalil.health.HealthConnectSleep.Night?, on: Boolean, today: java.time.LocalDate?) =
    night?.takeIf { on && today != null && it.day == today }?.minutes

/** T634 PT-2: a switch's [on] and [denied] from its stored flag, its denied flag and the live grant. */
private data class SwitchState(val on: Boolean, val denied: Boolean)

private suspend fun switchState(flag: Boolean, denied: Boolean, granted: suspend () -> Boolean): SwitchState {
    val held = flag && runCatching { granted() }.getOrDefault(false)
    return SwitchState(held, denied || (flag && !held))
}

/** Settings › Health & watch (T073; 012 FR-W01, W30): optional weight import, workouts and sleep from the watch. */
@HiltViewModel
class HealthSettingsViewModel
    @Inject
    constructor(
        private val settings: SettingsStore,
        val health: HealthConnectWeights,
        val watch: app.kalil.health.HealthConnectWorkouts,
        val sleep: app.kalil.health.HealthConnectSleep,
        movement: app.kalil.movement.MovementRepository,
        private val clock: app.kalil.data.repo.DayClock,
    ) : ViewModel() {
        /** Bumped when back from Health Connect: the grant may have changed there. */
        private val regrant = kotlinx.coroutines.flow.MutableStateFlow(0)

        val watchUi: StateFlow<WatchWorkoutsUi> = kotlinx.coroutines.flow.combine(
            settings.healthConnectWorkouts,
            settings.healthWorkoutsDenied,
            movement.observeLastWatchWorkout(),
            regrant,
        ) { flag, denied, last, _ ->
            val sw = switchState(flag, denied) { watch.granted() }
            WatchWorkoutsUi(
                available = watch.available(),
                needsUpdate = watch.needsUpdate(),
                on = sw.on,
                denied = sw.denied,
                last = last,
                today = today(),
                zone = clock.zone(),
            )
        }.flowOn(Dispatchers.IO) // T634 R-6: the SDK status and the grant are binder calls, never on Main
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), WatchWorkoutsUi())

        val sleepUi: StateFlow<WatchSleepUi> = kotlinx.coroutines.flow.combine(
            settings.healthConnectSleep,
            settings.healthSleepDenied,
            sleep.night,
            regrant,
        ) { flag, denied, night, _ ->
            val sw = switchState(flag, denied) { sleep.granted() }
            WatchSleepUi(
                available = sleep.available(),
                needsUpdate = sleep.needsUpdate(),
                on = sw.on,
                denied = sw.denied,
                // T634 R-7: „אתמול בלילה“ only for today's night — an older one reads as "none yet".
                lastMinutes = todaysNight(night, sw.on, today()),
            )
        }.flowOn(Dispatchers.IO) // T634 R-6
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), WatchSleepUi())

        private suspend fun today(): java.time.LocalDate? =
            runCatching { java.time.LocalDate.parse(clock.stamp().logicalDay) }.getOrNull()

        fun onSleepPermissionResult(granted: Set<String>) = viewModelScope.launch {
            sleep.onPermissionResult(granted)
            regrant.value++
        }

        fun disableSleep() = viewModelScope.launch {
            sleep.disable()
            regrant.value++
        }

        /** FR-W02: once connected, Movement's „לחבר את השעון“ is gone for good — [watch] hides it (PT-8). */
        fun onWatchPermissionResult(granted: Set<String>) = viewModelScope.launch {
            watch.onPermissionResult(granted)
            regrant.value++
        }

        fun disableWatch() = viewModelScope.launch {
            watch.disable()
            regrant.value++
        }

        val enabled: StateFlow<Boolean> = settings.settings.map { it.healthConnectWeight }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), false)

        /**
         * The last ask was declined (003 U-O-19): say so and offer the permissions screen — never a silent "off".
         * N-08: remembered (not only in memory) until he allows it or switches it off.
         */
        val denied: StateFlow<Boolean> = settings.healthWeightDenied
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), false)

        fun onPermissionResult(granted: Set<String>) = viewModelScope.launch {
            val ok = granted.containsAll(health.permissions)
            settings.setHealthWeightDenied(!ok)
            settings.setHealthConnectWeight(ok)
            if (ok) health.importIfEnabled()
        }

        fun disable() = viewModelScope.launch {
            settings.setHealthConnectWeight(false)
            settings.setHealthWeightDenied(false)
        }

        /** Re-audit E-08: back from Health Connect's screen — if he allowed it there, switch on and say so. */
        fun recheck() = viewModelScope.launch {
            runCatching { watch.recheck() }
            runCatching { sleep.recheck() }
            regrant.value++
            if (!settings.healthWeightDenied.first()) return@launch
            if (runCatching { health.granted() }.getOrDefault(false)) {
                settings.setHealthWeightDenied(false)
                settings.setHealthConnectWeight(true)
                health.importIfEnabled()
            }
        }

        companion object {
            private const val STOP_TIMEOUT = 5_000L
        }
    }

@Composable
fun HealthSettingsSection(viewModel: HealthSettingsViewModel = hiltViewModel()) {
    val enabled by viewModel.enabled.collectAsStateWithLifecycle()
    val denied by viewModel.denied.collectAsStateWithLifecycle()
    val available = viewModel.health.available()
    val context = androidx.compose.ui.platform.LocalContext.current
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        viewModel.onPermissionResult(it)
    }
    val watch by viewModel.watchUi.collectAsStateWithLifecycle()
    val watchLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { viewModel.onWatchPermissionResult(it) }
    val sleep by viewModel.sleepUi.collectAsStateWithLifecycle()
    val sleepLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { viewModel.onSleepPermissionResult(it) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.recheck()
        onPauseOrDispose {}
    }
    HealthSettingsContent(
        available,
        enabled,
        onToggle = { on -> if (on) launcher.launch(viewModel.health.permissions) else viewModel.disable() },
        denied = denied && !enabled,
        needsUpdate = viewModel.health.needsUpdate(),
        onOpenPermissions = {
            app.kalil.ui.handoff.SystemIntents.launch(
                context,
                app.kalil.ui.handoff.SystemIntents.healthPermissions(context),
            )
        },
        onUpdate = {
            app.kalil.ui.handoff.SystemIntents.launch(context, app.kalil.ui.handoff.SystemIntents.healthUpdate())
        },
        watch = watch,
        onWatchToggle = { on ->
            if (on) watchLauncher.launch(viewModel.watch.permissions()) else viewModel.disableWatch()
        },
        sleep = sleep,
        onSleepToggle = { on ->
            if (on) sleepLauncher.launch(viewModel.sleep.permissions()) else viewModel.disableSleep()
        },
    )
}

@Composable
fun HealthSettingsContent(
    available: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    denied: Boolean = false,
    needsUpdate: Boolean = false,
    onOpenPermissions: () -> Unit = {},
    onUpdate: () -> Unit = {},
    /** 012: the workouts switch (null = not shown, as before 1.9.2). */
    watch: WatchWorkoutsUi? = null,
    onWatchToggle: (Boolean) -> Unit = {},
    /** 012: the sleep switch (null = not shown). */
    sleep: WatchSleepUi? = null,
    onSleepToggle: (Boolean) -> Unit = {},
) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.settings_health),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp).semantics { heading() },
        )
        LabeledSwitch(
            stringResource(R.string.health_import_weight),
            enabled && available,
            onToggle,
            enabled = available,
        )
        Text(
            stringResource(
                when {
                    available -> R.string.health_weight_note
                    needsUpdate -> R.string.health_needs_update
                    else -> R.string.health_unavailable
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (needsUpdate && !available) {
            androidx.compose.material3.Button(onClick = onUpdate, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.health_update))
            }
        }
        // 003 U-O-19: he said no (or tapped past it) — explain, and offer the exact screen to change it.
        if (denied && available) {
            app.kalil.ui.components.NoticeBanner(
                stringResource(R.string.health_denied),
                stringResource(R.string.health_open_permissions),
                onAction = onOpenPermissions,
            )
        }
        if (watch != null) WatchWorkoutsRows(watch, onWatchToggle, onOpenPermissions)
        if (sleep != null) WatchSleepRows(sleep, onSleepToggle, onOpenPermissions)
        // 012 A-13: what Health Connect's "why" link opens — what Kalil reads, and that calories burned never are.
        Text(
            stringResource(R.string.hc_rationale_extra),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** 012 FR-W01, W15 (mockup 1): the workouts switch and its status line — the last workout, or none yet. */
@Composable
private fun WatchWorkoutsRows(w: WatchWorkoutsUi, onToggle: (Boolean) -> Unit, onOpenPermissions: () -> Unit) {
    val status = when {
        !w.available -> stringResource(
            if (w.needsUpdate) R.string.health_needs_update_any else R.string.health_unavailable_any,
        )
        w.on -> w.last?.let {
            stringResource(R.string.health_workouts_last, workoutName(it), whenText(it, w))
        } ?: stringResource(R.string.health_workouts_none)
        // FR-W15: off — what the watch already brought stays.
        w.last != null -> stringResource(R.string.health_workouts_off_keeps)
        else -> null
    }
    HealthSwitchRows(
        R.string.health_workouts,
        R.string.health_workouts_sub,
        R.string.health_workouts_denied,
        w,
        status,
        onToggle,
        onOpenPermissions,
    )
}

/** 012 FR-W30 (mockup 1): the sleep switch and its status line — today's night, or none yet (R-7). */
@Composable
private fun WatchSleepRows(s: WatchSleepUi, onToggle: (Boolean) -> Unit, onOpenPermissions: () -> Unit) {
    val status = when {
        !s.on || !s.available -> null
        s.lastMinutes != null -> stringResource(
            R.string.health_sleep_last,
            app.kalil.ui.components.ltr(app.kalil.ui.components.hoursMinutes(s.lastMinutes)),
        )
        else -> stringResource(R.string.health_sleep_none)
    }
    HealthSwitchRows(
        R.string.health_sleep,
        R.string.health_sleep_sub,
        R.string.health_sleep_denied,
        s,
        status,
        onToggle,
        onOpenPermissions,
    )
}

/**
 * T634 PT-2: one watch switch (A-12) — the switch with its line, its [status] line (each feature says its own), and
 * the denied banner with the way to Health Connect's screen.
 */
@Composable
@Suppress("LongParameterList") // three texts, the state, its line and two actions: one per piece of the rows
private fun HealthSwitchRows(
    title: Int,
    sub: Int,
    deniedText: Int,
    ui: HealthSwitchUi,
    status: String?,
    onToggle: (Boolean) -> Unit,
    onOpenPermissions: () -> Unit,
) {
    LabeledSwitch(
        stringResource(title),
        ui.on && ui.available,
        onToggle,
        enabled = ui.available,
        supporting = stringResource(sub),
    )
    if (status != null) {
        Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (ui.denied && ui.available && !ui.on) {
        app.kalil.ui.components.NoticeBanner(
            stringResource(deniedText),
            stringResource(R.string.health_open_permissions),
            onAction = onOpenPermissions,
        )
    }
}

@Composable
private fun workoutName(w: app.kalil.data.entity.WorkoutLogEntity) =
    stringResource(app.kalil.movement.workoutTypeName(w.type))

/** „היום 07:10“ / „אתמול 18:30“ / a date and time: when the newest watch workout started (its createdAt, A-8). */
@Composable
private fun whenText(w: app.kalil.data.entity.WorkoutLogEntity, ui: WatchWorkoutsUi): String {
    val day = java.time.LocalDate.parse(w.logicalDay)
    val dayText = ui.today?.let { app.kalil.ui.components.relativeDayLabel(day, it) }
        ?: app.kalil.ui.components.mediumDate(day)
    // T634 R-11: the order of day and time comes from the strings file.
    return stringResource(R.string.day_and_time, dayText, app.kalil.ui.components.startTimeText(w.createdAt, ui.zone))
}
