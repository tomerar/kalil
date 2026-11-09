package app.kalil.habits

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.kalil.MainActivity
import app.kalil.R
import app.kalil.core.fasting.FastingNotificationModel
import app.kalil.core.fasting.FastingNotificationModel.Phase
import app.kalil.core.habits.FastingStateMachine
import app.kalil.core.logicalday.LogicalDay
import app.kalil.data.repo.DayClock
import app.kalil.notify.ReminderActionReceiver
import app.kalil.notify.ReminderScheduler
import app.kalil.notify.canNotify
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The ongoing fasting notification (002 US-D6, T223–T224). P1 (Android ≤ 15, the owner's phone): a silent
 * ongoing notification with a countdown chronometer, a progress bar, public on the lock screen, actions
 * End fast · +250 ml; the system chronometer counts and it is re-posted only at phase edges (SM-T-13: no
 * 15-minute wake-ups). Android 16+: the same content
 * as a promoted Live Update when the system allows it — otherwise the P1 notification (automatic fallback).
 */
@Singleton
class FastingOngoing
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val habits: HabitsRepository,
        private val clock: DayClock,
    ) {
        /** Tests replace the system's promotion check (Robolectric can't grant it). */
        internal var promotionAllowed: () -> Boolean = {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA &&
                runCatching { nm.canPostPromotedNotifications() }.getOrDefault(false)
        }

        private val nm get() = context.getSystemService(NotificationManager::class.java)
        private val alarms get() = context.getSystemService(AlarmManager::class.java)

        fun createChannel() {
            nm.createNotificationChannel(
                NotificationChannel(
                    LIVE_CHANNEL,
                    context.getString(R.string.channel_fasting_live),
                    NotificationManager.IMPORTANCE_LOW,
                )
                    .apply { setShowBadge(false) },
            )
        }

        /** Post (or clear) the notification for the current fast state and arm the next refresh. */
        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        suspend fun update() {
            alarms.cancel(refreshIntent())
            habits.syncFastLog()
            val stamp = clock.stamp()
            val planned = FastingStateMachine.state(
                habits.plan(),
                LogicalDay.minuteOfDay(stamp.epochMillis, stamp.tzOffsetMin),
            )
            // "Start fast" from Today (T319) shows as fasting at once; the plan decides everything else.
            val state = habits.currentState()
            // A fast ended early tonight (End fast, a meal): nothing ongoing until the window opens (review).
            val ended = planned is app.kalil.core.habits.FastState.Fasting && !habits.hasActiveFast()
            // Sick / Break (FR-D09): fasting is paused — nothing ongoing on the lock screen.
            val content = if (ended ||
                habits.fastingPaused()
            ) {
                null
            } else {
                FastingNotificationModel.content(state, stamp.epochMillis)
            }
            val wakeAt = if (content != null && canNotify(context)) {
                createChannel()
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, build(content))
                FastingNotificationModel.nextUpdateAt(content)
            } else {
                NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
                // Still wake at the next edge: a cut-off kitchen closing posts the notification on time (review).
                FastingNotificationModel.nextEdgeAt(planned, stamp.epochMillis)
            }
            wakeAt?.let { arm(it) }
        }

        private fun arm(at: Long) {
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
            if (exact) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, refreshIntent())
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, refreshIntent())
            }
        }

        /** True when Android 16+ lets this app post a promoted Live Update right now (T224). */
        fun canPromote(): Boolean = Build.VERSION.SDK_INT >= PROMOTED_API && promotionAllowed()

        private fun build(c: FastingNotificationModel.Content): Notification {
            val title = context.getString(
                when (c.phase) {
                    Phase.FASTING -> R.string.live_fasting_title
                    Phase.KITCHEN_CLOSED -> R.string.live_kitchen_title
                    Phase.EATING -> R.string.live_eating_title
                },
            )
            val text = context.getString(
                if (c.phase ==
                    Phase.EATING
                ) {
                    R.string.live_eating_text
                } else {
                    R.string.live_fasting_text
                },
            )
            val b = NotificationCompat.Builder(context, LIVE_CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_kalil)
                .setContentTitle(title)
                .setContentText(text)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC) // countdown on the lock screen, nothing private
                .setColor(context.getColor(R.color.data_fasting))
                .setWhen(c.endsAt)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setContentIntent(open())
            if (c.phase == Phase.FASTING) b.setProgress(PROGRESS_MAX, (c.progress * PROGRESS_MAX).toInt(), false)
            if (c.canEndFast) b.addAction(0, context.getString(R.string.live_end_fast), action(ACTION_END, REQ_END))
            b.addAction(0, context.getString(R.string.reminder_add_ml, app.kalil.widget.num(WATER_ML)), water())
            if (canPromote()) {
                // Android 16+ Live Update: one segment for the fast, a tracker at "now" (T224).
                b.setRequestPromotedOngoing(true).setShortCriticalText(title)
                if (c.phase == Phase.FASTING) {
                    b.setStyle(
                        NotificationCompat.ProgressStyle()
                            .setProgressSegments(listOf(NotificationCompat.ProgressStyle.Segment(PROGRESS_MAX)))
                            .setProgress((c.progress * PROGRESS_MAX).toInt())
                            .setStyledByProgress(true),
                    )
                }
            }
            return b.build()
        }

        private fun open() = PendingIntent.getActivity(
            context,
            REQ_OPEN,
            Intent(context, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
            PendingIntent.FLAG_IMMUTABLE,
        )

        private fun action(action: String, request: Int) = PendingIntent.getBroadcast(
            context,
            request,
            Intent(context, FastingReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun water() = PendingIntent.getBroadcast(
            context,
            REQ_WATER,
            Intent(context, ReminderActionReceiver::class.java)
                .setAction(ReminderScheduler.ACTION_WATER).putExtra(ReminderScheduler.EXTRA_ML, WATER_ML),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun refreshIntent() = action(ACTION_REFRESH, REQ_REFRESH)

        companion object {
            const val LIVE_CHANNEL = "fasting_live"
            const val ACTION_REFRESH = "app.kalil.FASTING_LIVE_REFRESH"
            const val ACTION_END = "app.kalil.FASTING_END"
            const val NOTIFICATION_ID = 7350
            private const val REQ_OPEN = 7351
            private const val REQ_END = 7352
            private const val REQ_WATER = 7353
            private const val REQ_REFRESH = 7354
            private const val PROGRESS_MAX = 1000
            private const val WATER_ML = 250
            private const val PROMOTED_API = 36
        }
    }
