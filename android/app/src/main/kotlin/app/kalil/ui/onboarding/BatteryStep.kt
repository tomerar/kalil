package app.kalil.ui.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.kalil.R
import app.kalil.core.model.ReminderType
import app.kalil.core.reminders.ReminderRules
import app.kalil.data.settings.SettingsStore
import app.kalil.notify.ReminderLog
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.theme.KalilTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What stands between Kalil and reminders that actually arrive (T065, T066). */
data class ReminderAccess(
    val notificationsAllowed: Boolean,
    val batteryUnrestricted: Boolean,
    /** Reminders that were due but never fired (OS killed the alarm). */
    val missed: List<ReminderType> = emptyList(),
)

fun reminderAccess(context: Context, now: Long = System.currentTimeMillis()): ReminderAccess {
    val notifications = app.kalil.notify.canNotify(context)
    val power = context.getSystemService(PowerManager::class.java)
    val battery = power?.isIgnoringBatteryOptimizations(context.packageName) ?: true
    val missed = ReminderRepository.TYPES.filter { type ->
        val log = ReminderLog.read(context, type)
        ReminderRules.missed(log.scheduledAt, log.firedAt, now)
    }
    return ReminderAccess(notifications, battery, missed)
}

/** Re-checks every time the screen comes back (the owner returns from system settings). */
@Composable
fun rememberReminderAccess(): ReminderAccess {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var access by remember { mutableStateOf(reminderAccess(context)) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { access = reminderAccess(context) }
    }
    return access
}

/** System screens for the two fixes; OnePlus/OxygenOS needs both. */
class ReminderFixes(val askNotifications: () -> Unit, val exemptBattery: () -> Unit, val openAppSettings: () -> Unit)

@Composable
fun rememberReminderFixes(onAsked: () -> Unit = {}): ReminderFixes {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onAsked() }
    return remember(context) {
        ReminderFixes(
            askNotifications = {
                val needsPrompt = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                if (needsPrompt) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    // Blocked in system settings → the app's notification settings page.
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APP_NOTIFICATION_SETTINGS,
                        ).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            },
            exemptBattery = {
                val direct = Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:${context.packageName}"),
                )
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(direct) }.onFailure {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            },
            openAppSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
        )
    }
}

@Composable
fun RemindersStepRoute(
    onDone: () -> Unit,
    viewModel: RemindersStepViewModel = hiltViewModel(),
) {
    val scope = rememberCoroutineScope()
    val fixes = rememberReminderFixes()
    RemindersStepScreen(
        rememberReminderAccess(),
        fixes,
        onContinue = {
            scope.launch {
                viewModel.finish()
                onDone()
            }
        },
    )
}

/** Marks the permission as asked (MainActivity won't ask again) and arms the reminders. */
@HiltViewModel
class RemindersStepViewModel
    @Inject
    constructor(
        private val settings: SettingsStore,
        private val reminders: ReminderScheduler,
    ) : ViewModel() {
        suspend fun finish() {
            settings.setNotificationsAsked()
            runCatching { reminders.rescheduleAll() }
        }
    }

/** Onboarding step (ux-flows §9, FR-024): notifications + battery, so reminders arrive. Skippable. */
@Composable
fun RemindersStepScreen(access: ReminderAccess, fixes: ReminderFixes, onContinue: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(Icons.Rounded.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary)
            Text(
                stringResource(R.string.onb_reminders_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.onb_reminders_body), style = MaterialTheme.typography.bodyLarge)
            ReminderAccessCard(access, fixes)
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(
                    stringResource(
                        if (access.notificationsAllowed &&
                            access.batteryUnrestricted
                        ) {
                            R.string.action_continue
                        } else {
                            R.string.onb_reminders_later
                        },
                    ),
                )
            }
        }
    }
}

/** The two checks + OnePlus guidance; also shown in Settings › Reminders ("reminder reliability"). */
@Composable
fun ReminderAccessCard(access: ReminderAccess, fixes: ReminderFixes) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CheckRow(access.notificationsAllowed, R.string.onb_notifications_ok, R.string.onb_notifications_off)
        if (!access.notificationsAllowed) {
            OutlinedButton(onClick = fixes.askNotifications, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.onb_notifications_allow))
            }
        }
        CheckRow(access.batteryUnrestricted, R.string.onb_battery_ok, R.string.onb_battery_off)
        if (!access.batteryUnrestricted) {
            OutlinedButton(onClick = fixes.exemptBattery, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.onb_battery_allow))
            }
        }
        if (access.missed.isNotEmpty()) {
            CheckRow(false, R.string.reminder_reliability_ok, R.string.reminder_reliability_missed)
        }
        Text(
            stringResource(R.string.onb_oneplus_steps),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = fixes.openAppSettings, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.onb_open_app_settings))
        }
    }
}

@Composable
private fun CheckRow(ok: Boolean, okText: Int, offText: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Icon(
            if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
        )
        Text(
            stringResource(if (ok) okText else offText),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@KalilPreviews
@Composable
private fun RemindersStepPreview() = KalilTheme {
    RemindersStepScreen(
        ReminderAccess(notificationsAllowed = true, batteryUnrestricted = false),
        ReminderFixes({
        }, {}, {}),
        {},
    )
}
