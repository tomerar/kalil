package app.kalil.habits

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.kalil.MainActivity
import app.kalil.R
import app.kalil.core.habits.FastingStateMachine
import app.kalil.core.habits.ReminderKind
import app.kalil.core.logicalday.LogicalDay
import app.kalil.data.repo.DayClock
import app.kalil.notify.ReminderRepository
import app.kalil.notify.canNotify
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fasting / cut-off notifications (T079, US4 #4–#5): when the eating window opens, 30 min before
 * it closes, and 30 min before the kitchen closes. One wall-clock alarm per kind, re-armed after
 * firing, boot and update; quiet hours respected; the fast log follows the plan.
 */
@Singleton
class FastingAlarms
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val habits: HabitsRepository,
        private val reminders: ReminderRepository,
        private val clock: DayClock,
        /** The ongoing notification follows every plan change, boot and phase edge (T223). */
        private val ongoing: FastingOngoing = FastingOngoing(context, habits, clock),
    ) {
        private val alarms get() = context.getSystemService(AlarmManager::class.java)

        fun createChannel() {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    context.getString(R.string.channel_fasting),
                    NotificationManager.IMPORTANCE_HIGH,
                ),
            )
        }

        suspend fun rescheduleAll() {
            ReminderKind.entries.forEach { alarms.cancel(intent(it)) }
            val plan = habits.plan()
            val stamp = clock.stamp()
            val minute = LogicalDay.minuteOfDay(stamp.epochMillis, stamp.tzOffsetMin)
            val today = Instant.ofEpochMilli(stamp.epochMillis).atZone(clock.zone()).toLocalDate()
            for (r in FastingStateMachine.reminders(plan)) {
                val day = if (r.minuteOfDay > minute) today else today.plusDays(1)
                val at = day.atTime(
                    LocalTime.of(r.minuteOfDay / HOUR, r.minuteOfDay % HOUR),
                ).atZone(clock.zone()).toInstant().toEpochMilli()
                val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
                if (exact) {
                    alarms.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        at,
                        intent(r.kind),
                    )
                } else {
                    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(r.kind))
                }
            }
            ongoing.update()
        }

        /** Refresh tick or "End fast" from the ongoing notification. */
        suspend fun onOngoing(action: String?) {
            if (action == FastingOngoing.ACTION_END) habits.endFastNow()
            habits.syncFastLog()
            ongoing.update()
        }

        /** Boot / update / time change: bring the fast log up to date, then re-arm. */
        suspend fun refresh() {
            habits.syncFastLog()
            rescheduleAll()
        }

        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        suspend fun fire(kind: ReminderKind) {
            habits.syncFastLog()
            val minute = clock.stamp().let { LogicalDay.minuteOfDay(it.epochMillis, it.tzOffsetMin) }
            // SM-T-13: he already started fasting by hand — "the window closes soon" would be noise.
            val skip = kind == ReminderKind.WINDOW_CLOSES_SOON && habits.earlyFastRunning()
            val allowed = canNotify(context) && !reminders.quietHours().contains(minute) && !habits.fastingPaused()
            if (allowed && !skip) {
                val (title, text) = when (kind) {
                    ReminderKind.WINDOW_OPENS -> R.string.fasting_opens_title to R.string.fasting_opens_text
                    ReminderKind.WINDOW_CLOSES_SOON -> R.string.fasting_closes_title to R.string.fasting_closes_text
                    ReminderKind.CUTOFF_SOON -> R.string.fasting_cutoff_title to R.string.fasting_closes_text
                }
                val open = PendingIntent.getActivity(
                    context,
                    REQUEST + kind.ordinal,
                    Intent(context, MainActivity::class.java).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                    ),
                    PendingIntent.FLAG_IMMUTABLE,
                )
                val n = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_stat_kalil)
                    .setContentTitle(context.getString(title)).setContentText(context.getString(text))
                    .setContentIntent(open).setAutoCancel(true).build()
                NotificationManagerCompat.from(context).notify(REQUEST + kind.ordinal, n)
            }
            rescheduleAll()
        }

        private fun intent(kind: ReminderKind) = PendingIntent.getBroadcast(
            context,
            REQUEST + kind.ordinal,
            Intent(context, FastingReceiver::class.java).setAction(ACTION).putExtra(EXTRA_KIND, kind.name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        companion object {
            const val CHANNEL = "fasting"
            const val ACTION = "app.kalil.FASTING_ALARM"
            const val EXTRA_KIND = "kind"
            private const val REQUEST = 7300
            private const val HOUR = 60
        }
    }

private val fastingScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

@AndroidEntryPoint
class FastingReceiver : BroadcastReceiver() {
    @Inject lateinit var alarms: FastingAlarms

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        fastingScope.launch {
            try {
                runCatching {
                    when (intent.action) {
                        FastingAlarms.ACTION -> intent.getStringExtra(FastingAlarms.EXTRA_KIND)
                            ?.let { k -> ReminderKind.entries.firstOrNull { it.name == k } }?.let { alarms.fire(it) }
                        FastingOngoing.ACTION_REFRESH, FastingOngoing.ACTION_END -> alarms.onOngoing(intent.action)
                        else -> alarms.refresh() // boot, update, time change
                    }
                }.onFailure { app.kalil.util.KLog.w("KalilFasting", "fasting alarm failed", it) }
            } finally {
                pending.finish()
            }
        }
    }
}
