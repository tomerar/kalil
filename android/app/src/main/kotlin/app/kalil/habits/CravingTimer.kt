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
import app.kalil.data.repo.DayClock
import app.kalil.notify.canNotify
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 003 T319 (U-D-09): the "wait 10 minutes" of the snack flow keeps running when he leaves Kalil — a notification
 * tells him when it's over, and the sheet picks up where it was. Device-only and short-lived: not a setting, never
 * in a backup (a restored timer would be meaningless).
 */
@Singleton
class CravingTimer
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val clock: DayClock,
    ) {
        private val prefs get() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        /** When the current wait ends (epoch ms), or null when no wait is running or it was dismissed. */
        fun endsAt(): Long? = prefs.getLong(KEY_ENDS, 0L).takeIf { it > 0L }

        /** The wait ended and he hasn't answered yet: Today shows the sheet's "and now?" once. */
        fun awaitingAnswer(): Boolean {
            val ends = endsAt() ?: return false
            val now = clock.nowMillis()
            if (now - ends > ANSWER_WINDOW_MS) {
                clear() // hours later the question no longer fits (review L1)
                return false
            }
            return ends <= now
        }

        /** The sheet was closed: a running wait keeps going (that's the point); a finished one is done. */
        fun closed() {
            if (endsAt()?.let { it > clock.nowMillis() } != true) clear()
        }

        fun start(): Long {
            val at = clock.nowMillis() + WAIT_MS
            prefs.edit().putLong(KEY_ENDS, at).apply()
            val alarms = context.getSystemService(AlarmManager::class.java)
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
            if (exact) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent())
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent())
            }
            return at
        }

        /** "It passed" / logged something / closed after the wait: nothing left to remind. */
        fun clear() {
            prefs.edit().remove(KEY_ENDS).apply()
            context.getSystemService(AlarmManager::class.java).cancel(intent())
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        }

        fun createChannel() {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    context.getString(R.string.channel_craving),
                    NotificationManager.IMPORTANCE_HIGH,
                ),
            )
        }

        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        fun fire() {
            if (endsAt() == null || !canNotify(context)) return
            val open = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                Intent(context, MainActivity::class.java)
                    // Today reopens the snack sheet by itself once the wait is over.
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val n = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_stat_kalil)
                .setContentTitle(context.getString(R.string.craving_done_title))
                .setContentText(context.getString(R.string.craving_done_text))
                .setContentIntent(open).setAutoCancel(true).build()
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
        }

        private fun intent() = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID,
            Intent(context, CravingReceiver::class.java).setAction(ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        companion object {
            const val CHANNEL = "craving"
            const val ACTION = "app.kalil.CRAVING_DONE"
            const val WAIT_MS = 10 * 60_000L
            private const val ANSWER_WINDOW_MS = 2 * 60 * 60_000L
            private const val PREFS = "craving_timer"
            private const val KEY_ENDS = "ends_at"
            private const val NOTIFICATION_ID = 7400
        }
    }

@dagger.hilt.android.AndroidEntryPoint
class CravingReceiver : BroadcastReceiver() {
    @Inject lateinit var timer: CravingTimer

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == CravingTimer.ACTION) {
            runCatching { timer.fire() }.onFailure { app.kalil.util.KLog.w("KalilCraving", "craving timer failed", it) }
        }
    }
}
