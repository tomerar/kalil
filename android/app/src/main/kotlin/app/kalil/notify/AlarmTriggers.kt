package app.kalil.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

private val triggerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/**
 * T446c (004 G17, SM-T-11, SM-T-16): the one receiver for every system trigger and every alarm Kalil sets. Each
 * trigger ends in [AlarmCoordinator.recompute] — boot, app update, a clock or time-zone change, and (API 31–32) exact
 * alarms being allowed again. In-app triggers (settings, quiet hours, restore, data changes) call it directly.
 */
@AndroidEntryPoint
class AlarmTriggerReceiver : BroadcastReceiver() {
    @Inject lateinit var coordinator: AlarmCoordinator

    @Inject lateinit var triggers: AlarmTriggers

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != ACTION_ALARM && action !in SYSTEM) return
        // NEW-08: the firing is recorded first, before any async work — a recompute already running can't arm a
        // catch-up for this same firing (it would post twice).
        val dispatch = if (action == ACTION_ALARM) {
            runCatching {
                val due = intent.getLongExtra(EXTRA_DUE, Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }
                intent.getStringExtra(EXTRA_KEY)?.let { coordinator.dispatching(it, due) }
            }
                .onFailure { app.kalil.util.KLog.w("KalilAlarms", "alarm record failed", it) }.getOrNull()
        } else {
            null
        }
        val pending = goAsync()
        triggerScope.launch {
            try {
                runCatching {
                    if (action == ACTION_ALARM) {
                        dispatch?.let { coordinator.deliver(it) }
                    } else {
                        triggers.onSystem(action)
                    }
                }.onFailure { app.kalil.util.KLog.w("KalilAlarms", "trigger $action failed", it) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_ALARM = "app.kalil.ALARM"
        const val EXTRA_KEY = "requestKey"

        /** R2-01: the due time this firing was armed for (a catch-up keeps its original one). */
        const val EXTRA_DUE = "dueAt"

        /** Not in Build.VERSION_CODES before API 31; the literal is stable. */
        const val EXACT_ALARM_PERMISSION = "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"

        val SYSTEM = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            EXACT_ALARM_PERMISSION,
            // T583 (A-6): Kalil's notifications or one of its channels were turned on/off → re-arm or drop.
            android.app.NotificationManager.ACTION_APP_BLOCK_STATE_CHANGED,
            android.app.NotificationManager.ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED,
            android.app.NotificationManager.ACTION_NOTIFICATION_CHANNEL_GROUP_BLOCK_STATE_CHANGED,
        )
    }
}

/** What a system trigger does before the recompute: the boot time (R04), the one-time legacy clean-up (T446b). */
class AlarmTriggers
    @Inject
    constructor(
        @param:dagger.hilt.android.qualifiers.ApplicationContext private val context: Context,
        private val coordinator: AlarmCoordinator,
        private val clock: app.kalil.data.repo.DayClock,
    ) {
        suspend fun onSystem(action: String) {
            when (action) {
                // An alarm due while the phone was off was missed by the phone, not the OS (ReminderReliability).
                Intent.ACTION_BOOT_COMPLETED -> coordinator.ledger.booted(clock.nowMillis())
                Intent.ACTION_MY_PACKAGE_REPLACED -> cancelLegacyOnce(context, coordinator.ledger)
                // 010 T592 (FR-L31, A-28): stamps from a clock that was ahead would silence the next reminders.
                Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED ->
                    coordinator.ledger.clockChanged(clock.nowMillis())
            }
            coordinator.recompute()
        }
    }

/**
 * ≤ 1.3 armed each alarm from its own receiver with its own request code; an update keeps those alarms. They are
 * cancelled once (MY_PACKAGE_REPLACED) so nothing fires twice; the old `reminder_log` prefs go too (B11).
 */
fun cancelLegacyOnce(context: Context, ledger: AlarmLedger) {
    if (ledger.read().legacyCancelled) return
    val alarms = context.getSystemService(AlarmManager::class.java)
    LEGACY.forEach { (receiver, action, codes) ->
        codes.forEach { code ->
            val intent = Intent(action).setClassName(context, receiver)
            PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
            )
                ?.let {
                    alarms.cancel(it)
                    it.cancel()
                }
        }
    }
    context.deleteSharedPreferences("reminder_log")
    ledger.update { it.copy(legacyCancelled = true) }
}

/** The platform level [exactAlarmsDenied] checks (tests pin API 31; Robolectric has only the API 36 jar offline). */
@androidx.annotation.VisibleForTesting
internal var exactAlarmSdk: Int = Build.VERSION.SDK_INT

/** DR-07 (API 31–32): exact alarms can be switched off for Kalil; API 33+ holds USE_EXACT_ALARM. */
@android.annotation.SuppressLint("NewApi") // guarded by `sdk in S..S_V2`; tests pin [exactAlarmSdk] on API 36
fun exactAlarmsDenied(context: Context, sdk: Int = exactAlarmSdk): Boolean =
    sdk in Build.VERSION_CODES.S..Build.VERSION_CODES.S_V2 &&
        !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

/** receiver class, action, request codes — exactly as ≤ 1.3 built them. */
private val LEGACY: List<Triple<String, String, IntRange>> = listOf(
    Triple("app.kalil.notify.ReminderReceiver", "app.kalil.REMINDER_FIRE", 5100..5104),
    Triple("app.kalil.notify.ClaudeAlarmReceiver", "app.kalil.CLAUDE_DELIVER", 4201..4201),
    Triple("app.kalil.habits.FastingReceiver", "app.kalil.FASTING_ALARM", 7300..7302),
    Triple("app.kalil.habits.FastingReceiver", "app.kalil.FASTING_LIVE_REFRESH", 7354..7354),
    Triple("app.kalil.movement.MovementReceiver", "app.kalil.MOVEMENT_ALARM", 7600..7605),
    Triple("app.kalil.habits.CravingReceiver", "app.kalil.CRAVING_DONE", 7400..7400),
)
