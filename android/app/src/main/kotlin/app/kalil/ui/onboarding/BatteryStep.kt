package app.kalil.ui.onboarding

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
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
import app.kalil.data.settings.SettingsStore
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.handoff.HandoffStatus
import app.kalil.ui.handoff.SystemHandoffCard
import app.kalil.ui.handoff.SystemIntents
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
    /** DR-07 (API 31–32): exact alarms are off for Kalil — reminders may arrive late. */
    val exactAlarmsDenied: Boolean = false,
)

fun reminderAccess(context: Context): ReminderAccess {
    val notifications = app.kalil.notify.canNotify(context)
    val power = context.getSystemService(PowerManager::class.java)
    val battery = power?.isIgnoringBatteryOptimizations(context.packageName) ?: true
    // Recorded by the AlarmCoordinator before a stale alarm is replaced (the device-local AlarmLedger).
    val ledger = app.kalil.notify.AlarmLedger(context).read()
    val missed = ReminderRepository.TYPES.filter { type ->
        ReminderScheduler.channelOf(type)?.let { ledger.missedRecently(it) } == true
    }
    return ReminderAccess(notifications, battery, missed, app.kalil.notify.exactAlarmsDenied(context))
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

/** System screens for the fixes (003 FR-E05/E07); every launch goes through [SystemIntents] (never a crash). */
class ReminderFixes(
    val askNotifications: () -> Unit,
    val exemptBattery: () -> Unit,
    val openAppSettings: () -> Unit,
    /** DR-07: Settings › Alarms & reminders for Kalil (API 31–32). */
    val allowExactAlarms: () -> Unit = {},
)

@Composable
fun rememberReminderFixes(onAsked: () -> Unit = {}): ReminderFixes {
    val context = LocalContext.current
    val activity = context.findActivity()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onAsked() }
    return remember(context) {
        val prefs = context.getSharedPreferences(HANDOFF_PREFS, Context.MODE_PRIVATE)
        ReminderFixes(
            askNotifications = {
                val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
                val askedBefore = prefs.getBoolean(KEY_NOTIF_REQUESTED, false)
                val rationale =
                    activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true
                // Android shows its dialog twice at most; after that (no rationale) only Settings can
                // turn it on (U-O-08).
                if (notificationAction(granted, askedBefore, rationale) == NotificationAction.PROMPT) {
                    prefs.edit().putBoolean(KEY_NOTIF_REQUESTED, true).apply()
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    SystemIntents.launch(context, SystemIntents.notifications(context))
                }
            },
            exemptBattery = { SystemIntents.launch(context, SystemIntents.battery(context)) },
            openAppSettings = { SystemIntents.launch(context, SystemIntents.onePlus(context)) },
            allowExactAlarms = { SystemIntents.launch(context, SystemIntents.exactAlarms(context)) },
        )
    }
}

enum class NotificationAction { PROMPT, SETTINGS }

/**
 * Android shows the notification dialog at most twice; after the second "no" (no rationale) only the app's
 * notification settings can turn it on (U-O-08). Already granted → settings (channel tweaks), never a dialog.
 */
fun notificationAction(granted: Boolean, askedBefore: Boolean, rationale: Boolean): NotificationAction =
    if (!granted && (!askedBefore || rationale)) NotificationAction.PROMPT else NotificationAction.SETTINGS

private const val HANDOFF_PREFS = "kalil_handoff"
private const val KEY_ONEPLUS_DONE = "oneplus_confirmed"

/** The owner said the OnePlus steps are done (can't be read back; the missed-reminder check covers lapses). */
fun onePlusConfirmed(context: Context) =
    context.getSharedPreferences(HANDOFF_PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ONEPLUS_DONE, false)

fun setOnePlusConfirmed(context: Context) =
    context.getSharedPreferences(HANDOFF_PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ONEPLUS_DONE, true).apply()

private const val KEY_NOTIF_REQUESTED = "notifications_requested"

private fun Context.findActivity(): android.app.Activity? {
    var c: Context? = this
    while (c is android.content.ContextWrapper) {
        if (c is android.app.Activity) return c
        c = c.baseContext
    }
    return null
}

/** OnePlus/OPPO/realme (OxygenOS/ColorOS) close background apps even with battery allowed (dontkillmyapp). */
fun isOnePlusFamily(): Boolean = Build.MANUFACTURER.lowercase() in setOf("oneplus", "oppo", "realme")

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

/** Onboarding step (ux-flows §9, FR-024; v2: 003 FR-E05/E07): notifications, battery, OnePlus — the fix is primary. */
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
            // Re-audit R-09/A-03: on his OnePlus the background step counts too — and "Yes, done" shows at once.
            val context = androidx.compose.ui.platform.LocalContext.current
            var onePlusOk by androidx.compose.runtime.remember {
                androidx.compose.runtime.mutableStateOf(!isOnePlusFamily() || onePlusConfirmed(context))
            }
            ReminderAccessCard(access, fixes, onOnePlusConfirmed = { onePlusOk = true })
            val ready = access.notificationsAllowed && access.batteryUnrestricted && onePlusOk
            if (ready) {
                Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.action_continue))
                }
            } else {
                // Skipping is possible but secondary, and says what it costs (U-O-12).
                TextButton(onClick = onContinue, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.onb_reminders_later))
                }
            }
        }
    }
}

/** Notifications, battery and (on OnePlus) background activity, each as a SystemHandoff card; also in Settings. */
@Composable
fun ReminderAccessCard(access: ReminderAccess, fixes: ReminderFixes, onOnePlusConfirmed: () -> Unit = {}) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SystemHandoffCard(
            title = stringResource(R.string.handoff_notif_title),
            why = stringResource(R.string.handoff_notif_why),
            steps = listOf(stringResource(R.string.handoff_notif_step1), stringResource(R.string.handoff_notif_step2)),
            openLabel = stringResource(R.string.onb_notifications_allow),
            check = { if (reminderAccess(context).notificationsAllowed) HandoffStatus.DONE else HandoffStatus.NOT_YET },
            onOpen = fixes.askNotifications,
        )
        SystemHandoffCard(
            title = stringResource(R.string.handoff_battery_title),
            why = stringResource(R.string.onb_battery_off),
            steps = listOf(
                stringResource(R.string.handoff_battery_step1),
                stringResource(R.string.handoff_battery_step2),
            ),
            openLabel = stringResource(R.string.onb_battery_allow),
            check = { if (reminderAccess(context).batteryUnrestricted) HandoffStatus.DONE else HandoffStatus.NOT_YET },
            onOpen = fixes.exemptBattery,
        )
        if (isOnePlusFamily()) {
            SystemHandoffCard(
                title = stringResource(R.string.handoff_oneplus_title),
                why = stringResource(R.string.handoff_oneplus_why),
                steps = listOf(
                    stringResource(R.string.handoff_oneplus_step1),
                    stringResource(R.string.handoff_oneplus_step2),
                ),
                openLabel = stringResource(R.string.onb_open_app_settings),
                check = { if (onePlusConfirmed(context)) HandoffStatus.DONE else HandoffStatus.UNKNOWN },
                onOpen = fixes.openAppSettings,
                onUserConfirmed = {
                    setOnePlusConfirmed(context)
                    onOnePlusConfirmed()
                },
            )
        }
        if (access.exactAlarmsDenied) {
            // DR-07 (SM-T-16): with exact alarms off, reminders still come — only late; the fix is one switch.
            SystemHandoffCard(
                title = stringResource(R.string.handoff_exact_title),
                why = stringResource(R.string.handoff_exact_why),
                steps = listOf(stringResource(R.string.handoff_exact_step1)),
                openLabel = stringResource(R.string.handoff_exact_open),
                check = {
                    if (reminderAccess(context).exactAlarmsDenied) HandoffStatus.NOT_YET else HandoffStatus.DONE
                },
                onOpen = fixes.allowExactAlarms,
            )
        }
        if (access.missed.isNotEmpty()) {
            CheckRow(false, R.string.reminder_reliability_ok, R.string.reminder_reliability_missed)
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
