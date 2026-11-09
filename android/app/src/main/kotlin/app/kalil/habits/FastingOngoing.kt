package app.kalil.habits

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
import app.kalil.core.habits.FastState
import app.kalil.core.habits.FastingStateMachine
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.notify.NotificationKind
import app.kalil.data.repo.DayClock
import app.kalil.notify.AlarmCoordinator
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
        /** T447a: the post goes through the gate (quiet hours → silent, G16). */
        private val coordinator: AlarmCoordinator = AlarmCoordinator.local(context, habits.database, clock),
        /** D4-09: his cups (the usual one is the drink action); none = the default cups (built in a test). */
        private val settings: app.kalil.data.settings.SettingsStore? = null,
    ) {
        /** Tests replace the system's promotion check (Robolectric can't grant it). */
        internal var promotionAllowed: () -> Boolean = {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA &&
                runCatching { nm.canPostPromotedNotifications() }.getOrDefault(false)
        }

        private val nm get() = context.getSystemService(NotificationManager::class.java)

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

        /**
         * Post (or clear) the notification for the current fast state. It is updated in place, never re-alerts;
         * [AlarmCoordinator] wakes it again only at the next phase edge ([nextWake], SM-T-13).
         */
        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        suspend fun update() {
            habits.syncFastLog()
            val content = content()
            val posted = content != null &&
                canNotify(context) &&
                run {
                    createChannel()
                    val cup = usualCup(fasting = content.phase != Phase.EATING)
                    coordinator.post(NotificationKind.FAST_ONGOING, NOTIFICATION_ID) { build(content, cup) }
                }
            if (!posted) NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        }

        /**
         * When the notification changes next (read-only, for the planner): the end of the shown phase, or — with
         * nothing shown — the next edge, so a cut-off kitchen closing posts it on time (review).
         */
        suspend fun nextWake(now: Long = clock.nowMillis()): Long? {
            val content = content()
            return if (content != null && canNotify(context)) {
                FastingNotificationModel.nextUpdateAt(content)
            } else {
                FastingNotificationModel.nextEdgeAt(planned(), now)
            }
        }

        private suspend fun planned(): FastState {
            val stamp = clock.stamp()
            val minute = LogicalDay.minuteOfDay(stamp.epochMillis, stamp.tzOffsetMin)
            return FastingStateMachine.state(habits.plan(), minute)
        }

        private suspend fun content(): FastingNotificationModel.Content? {
            // A fast ended early tonight (End fast, a meal): nothing ongoing until the window opens (review).
            val ended = planned() is FastState.Fasting && !habits.hasActiveFast()
            // Sick / Break (FR-D09): fasting itself is paused — nothing is running, so nothing ongoing to show.
            if (ended || habits.fastingPaused()) return null
            // "Start fast" from Today (T319) shows as fasting at once; the plan decides everything else.
            return FastingNotificationModel.content(habits.currentState(), clock.nowMillis())
        }

        /** True when Android 16+ lets this app post a promoted Live Update right now (T224). */
        fun canPromote(): Boolean = Build.VERSION.SDK_INT >= PROMOTED_API && promotionAllowed()

        /**
         * D4-09: his usual cup (most used, last 14 days), as the drink notification offers it. CR2-04 (G15): while
         * fasting only one that keeps the fast (kcal ≤ his threshold) — none of his does → a glass of water.
         */
        private suspend fun usualCup(fasting: Boolean): app.kalil.core.food.Cup {
            val usual = app.kalil.notify.usualCups(habits.database, settings?.cups(), clock.nowMillis())
            val offered = if (fasting) {
                val catalog = settings?.drinkCatalog() ?: app.kalil.core.food.DrinkCatalog()
                val threshold = settings?.fastBreakKcal() ?: app.kalil.core.habits.FastLog.DEFAULT_BREAK_KCAL
                app.kalil.core.food.DrinkCups.keepsFast(usual, catalog, threshold)
            } else {
                usual.firstOrNull()
            }
            return offered ?: app.kalil.core.food.Cup("water", "", app.kalil.core.food.DrinkCatalog.WATER, WATER_ML)
        }

        private fun build(c: FastingNotificationModel.Content, cup: app.kalil.core.food.Cup): Notification {
            // An in-place update of the same fast: OnlyAlertOnce + silent (SM-T-04 keeps that for updates only).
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
            b.addAction(0, app.kalil.notify.cupLabel(context, cup), water(cup))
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

        private fun water(cup: app.kalil.core.food.Cup) = PendingIntent.getBroadcast(
            context,
            REQ_WATER,
            Intent(context, ReminderActionReceiver::class.java)
                .setAction(ReminderScheduler.ACTION_WATER).putExtra(ReminderScheduler.EXTRA_ML, cup.ml)
                .putExtra(ReminderScheduler.EXTRA_DRINK, cup.drink)
                // CR2-04 (B7, NEW-13): one action id per post — a double tap or a redelivered broadcast logs it once.
                // CR3-01: a logged tap posts this again (a fresh id), so the next glass logs too.
                .putExtra(ReminderScheduler.EXTRA_ACTION_ID, java.util.UUID.randomUUID().toString())
                .putExtra(EXTRA_FROM_FAST, true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        companion object {
            const val LIVE_CHANNEL = "fasting_live"
            const val ACTION_END = "app.kalil.FASTING_END"
            const val NOTIFICATION_ID = 7350

            /** CR3-01: the cup came from this notification — re-post it after a logged tap. */
            const val EXTRA_FROM_FAST = "fromFast"
            private const val REQ_OPEN = 7351
            private const val REQ_END = 7352
            private const val REQ_WATER = 7353
            private const val PROGRESS_MAX = 1000
            private const val WATER_ML = 250
            private const val PROMOTED_API = 36
        }
    }
