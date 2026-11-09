package app.kalil.habits

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.kalil.MainActivity
import app.kalil.R
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.ChannelInput
import app.kalil.core.notify.Due
import app.kalil.core.notify.NotificationKind
import app.kalil.data.repo.DayClock
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.AlarmPlanner
import app.kalil.notify.FireContext
import app.kalil.notify.PlanContext
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 003 T319 (U-D-09): the "wait 10 minutes" of the snack flow keeps running when he leaves Kalil — a notification
 * tells him when it's over, and the sheet picks up where it was. Device-only and short-lived: not a setting, never
 * in a backup (a restored timer would be meaningless). A pure planner since T446b: the saved end time is the
 * CRAVING alarm, so a reboot mid-wait re-arms it (SM-T-10); the post goes through the gate (T447a).
 */
@Singleton
class CravingTimer
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val clock: DayClock,
        private val coordinator: AlarmCoordinator = AlarmCoordinator.local(context, null, clock),
    ) : AlarmPlanner {
        init {
            coordinator.attach(this)
        }

        private val prefs get() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        override val channels = setOf(AlarmChannel.CRAVING)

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

        /** Starts the wait (saved first, then armed in the background); returns when it ends. */
        fun start(): Long {
            val at = clock.nowMillis() + WAIT_MS
            prefs.edit().putLong(KEY_ENDS, at).commit()
            rearm()
            return at
        }

        /** "It passed" / logged something / closed after the wait: nothing left to remind. */
        fun clear() {
            prefs.edit().remove(KEY_ENDS).commit()
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            rearm()
        }

        /** Arms (or cancels) the CRAVING alarm now; [start] and [clear] do it in the background. */
        suspend fun arm() = coordinator.recompute()

        private fun rearm() {
            scope.launch {
                runCatching { arm() }.onFailure { app.kalil.util.KLog.w("KalilCraving", "craving re-arm failed", it) }
            }
        }

        override suspend fun inputs(ctx: PlanContext): List<ChannelInput> =
            listOfNotNull(endsAt()?.let { ChannelInput(AlarmChannel.CRAVING, Due.At(it)) })

        override suspend fun fire(channel: AlarmChannel, ctx: FireContext) = fire()

        fun createChannel() {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    context.getString(R.string.channel_craving),
                    NotificationManager.IMPORTANCE_HIGH,
                ),
            )
        }

        /** The wait is over: one notification (quiet hours and Sick/Break drop it — G16). */
        suspend fun fire() {
            if (endsAt() == null) return
            val open = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                Intent(context, MainActivity::class.java)
                    // Today reopens the snack sheet by itself once the wait is over.
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            coordinator.post(NotificationKind.CRAVING, NOTIFICATION_ID) { silent ->
                NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_stat_kalil)
                    .setContentTitle(context.getString(R.string.craving_done_title))
                    .setContentText(context.getString(R.string.craving_done_text))
                    .setContentIntent(open).setAutoCancel(true).setSilent(silent).build()
            }
        }

        companion object {
            const val CHANNEL = "craving"
            const val WAIT_MS = 10 * 60_000L
            private const val ANSWER_WINDOW_MS = 2 * 60 * 60_000L
            private const val PREFS = "craving_timer"
            private const val KEY_ENDS = "ends_at"
            private const val NOTIFICATION_ID = 7400
        }
    }
