package app.kalil.habits

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.kalil.R
import app.kalil.core.habits.FastingStateMachine
import app.kalil.core.habits.ReminderKind
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.AlarmPlan
import app.kalil.core.notify.ChannelInput
import app.kalil.core.notify.Due
import app.kalil.core.notify.NotificationKind
import app.kalil.data.repo.DayClock
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.AlarmPlanner
import app.kalil.notify.FireContext
import app.kalil.notify.PlanContext
import app.kalil.notify.ReminderRepository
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
 * Fasting / cut-off notifications (T079, US4 #4–#5): when the eating window opens, 30 min before it closes, and
 * 30 min before the kitchen closes; plus the ongoing notification's phase edges (T445). A pure planner since
 * T446b: wall-clock times from the plan, armed by [AlarmCoordinator]; every post goes through the gate (T447a —
 * quiet hours drop a heads-up). While Sick or Break pause fasting (FR-D09) no fast runs, so nothing is planned.
 */
@Singleton
class FastingAlarms
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val habits: HabitsRepository,
        @Suppress("UnusedPrivateProperty") private val reminders: ReminderRepository,
        private val clock: DayClock,
        private val coordinator: AlarmCoordinator = AlarmCoordinator.local(context, habits.database, clock),
        /** The ongoing notification follows every plan change, boot and phase edge (T223). */
        private val ongoing: FastingOngoing = FastingOngoing(context, habits, clock, coordinator),
    ) : AlarmPlanner {
        init {
            coordinator.attach(this)
        }

        override val channels = KINDS.values.toSet() + AlarmChannel.FAST_ONGOING

        fun createChannel() {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    context.getString(R.string.channel_fasting),
                    NotificationManager.IMPORTANCE_HIGH,
                ),
            )
        }

        /** The ongoing notification now, and every alarm re-armed from saved state. */
        suspend fun rescheduleAll() {
            ongoing.update()
            coordinator.recompute()
        }

        override suspend fun inputs(ctx: PlanContext): List<ChannelInput> {
            val ongoingNext = ChannelInput(AlarmChannel.FAST_ONGOING, ongoing.nextWake(ctx.now)?.let { Due.At(it) })
            if (habits.fastingPaused()) return listOf(ongoingNext)
            val local = Instant.ofEpochMilli(ctx.now).atZone(ctx.zone)
            val earlyFast = habits.earlyFastRunning()
            return FastingStateMachine.reminders(habits.plan()).map { r ->
                val today = local.toLocalDate().atTime(LocalTime.of(r.minuteOfDay / HOUR, r.minuteOfDay % HOUR))
                val wall = if (AlarmPlan.resolve(today, ctx.zone, ctx.now) != null) today else today.plusDays(1)
                // SM-T-13: an early fast is running → "the window closes soon" has nothing to say (no catch-up).
                val holds = !(r.kind == ReminderKind.WINDOW_CLOSES_SOON && earlyFast)
                ChannelInput(KINDS.getValue(r.kind), Due.Wall(wall), conditionHolds = holds)
            } + ongoingNext
        }

        override suspend fun fire(channel: AlarmChannel, ctx: FireContext) {
            if (channel == AlarmChannel.FAST_ONGOING) return ongoing.update()
            KINDS.entries.firstOrNull { it.value == channel }?.let { show(it.key, late = ctx.snoozeExtra != null) }
        }

        /** B8: a planned meal's time came — the fast log reads it now. */
        override suspend fun onPlannedEntry() = habits.syncFastLog()

        /** BUG-090 (F19_R1): notifications back on mid-fast — the ongoing notification returns now, not at the edge. */
        override suspend fun onNotifyAccessChanged(changed: Set<AlarmChannel>) {
            if (AlarmChannel.FAST_ONGOING in changed) ongoing.update()
        }

        /** Refresh tick or "End fast" from the ongoing notification. */
        suspend fun onOngoing(action: String?) {
            if (action == FastingOngoing.ACTION_END) habits.endFastNow()
            habits.syncFastLog()
            ongoing.update()
            coordinator.recompute()
        }

        /** D4-04 / D4-10 (DR-B11): the heads-up's own actions — End fast, Later (30 min), Mute today. */
        suspend fun onHeadsUp(action: String, kind: ReminderKind) {
            NotificationManagerCompat.from(context).cancel(REQUEST + kind.ordinal)
            when (action) {
                ACTION_HEADS_UP_END -> onOngoing(FastingOngoing.ACTION_END)
                ACTION_HEADS_UP_LATER -> {
                    coordinator.snooze(KINDS.getValue(kind), extra = LATER, minutes = SNOOZE_MIN)
                    answerLater(kind)
                }
                ACTION_HEADS_UP_MUTE -> coordinator.muteToday(*KINDS.values.toTypedArray()) // every heads-up, today
            }
        }

        /** Boot / update / time change: bring the fast log up to date, then re-arm. */
        suspend fun refresh() {
            habits.syncFastLog()
            rescheduleAll()
        }

        /** The [kind] alarm goes off now. */
        suspend fun fire(kind: ReminderKind) = coordinator.fireNow(KINDS.getValue(kind))

        /**
         * FT2-03: "Later" answers in place — "back at 13:30" — with "Adjust reminders" (Settings › My day, where
         * fasting is set): tuning lives here, the heads-up's own tap opens Today. Silent, and it leaves by itself.
         */
        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        private fun answerLater(kind: ReminderKind) {
            if (!app.kalil.notify.canNotify(context)) return
            val until = coordinator.ledger.read().snoozes[KINDS.getValue(kind).name]?.until ?: return
            val time = Instant.ofEpochMilli(until).atZone(clock.zone()).toLocalTime()
            val tune = PendingIntent.getActivity(
                context,
                REQUEST_TUNE + kind.ordinal,
                app.kalil.ui.navigation.SettingsLinks.intent(context, app.kalil.ui.navigation.SettingsSection.MY_DAY),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val hhmm = "%02d:%02d".format(java.util.Locale.ROOT, time.hour, time.minute)
            val b = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_stat_kalil)
                .setContentTitle(context.getString(R.string.reminder_snoozed, "\u2068$hhmm\u2069"))
                .setContentIntent(openToday(kind))
                .setAutoCancel(true).setOnlyAlertOnce(true).setSilent(true)
                .setTimeoutAfter(ANSWER_TIMEOUT_MS)
                .addAction(0, context.getString(R.string.fasting_adjust), tune) // FT3-06: it opens the fast's settings
            NotificationManagerCompat.from(context).notify(REQUEST + kind.ordinal, b.build())
        }

        /** FT2-03: a heads-up's tap opens Today (where the fast and the day are). */
        private fun openToday(kind: ReminderKind) = PendingIntent.getActivity(
            context,
            REQUEST + kind.ordinal,
            Intent(context, app.kalil.MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private suspend fun show(kind: ReminderKind, late: Boolean = false) {
            habits.syncFastLog()
            // CR2-08: his "Later" that comes after the window closed (or the cut-off passed) has nothing true to say.
            if (late && !FastingStateMachine.snoozedHeadsUpStillTrue(habits.plan(), minuteNow(), kind)) return
            // SM-T-13: he already started fasting by hand — "the window closes soon" would be noise.
            if (kind == ReminderKind.WINDOW_CLOSES_SOON && habits.earlyFastRunning()) return
            if (habits.fastingPaused()) return
            if (coordinator.mutedToday(KINDS.getValue(kind))) return // D4-04: "Mute today"
            val (title, text) = when (kind) {
                ReminderKind.WINDOW_OPENS -> R.string.fasting_opens_title to R.string.fasting_opens_text
                ReminderKind.WINDOW_CLOSES_SOON -> R.string.fasting_closes_title to R.string.fasting_closes_text
                ReminderKind.CUTOFF_SOON -> R.string.fasting_cutoff_title to R.string.fasting_closes_text
            }
            // FT2-03: tapping it opens Today (1.3's behaviour); tuning is on Later's answer ("Adjust reminders").
            val open = openToday(kind)
            // D4-10 (DR-B11) + D4-04: End fast (while one runs) · Later · Mute today — Android's three.
            val endFast = habits.hasActiveFast()
            coordinator.post(NotificationKind.FAST_PHASE, REQUEST + kind.ordinal) { silent ->
                NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_stat_kalil)
                    .setContentTitle(context.getString(title)).setContentText(context.getString(text))
                    .setContentIntent(open).setAutoCancel(true).setSilent(silent)
                    .apply {
                        if (endFast) {
                            addAction(0, context.getString(R.string.live_end_fast), headsUp(ACTION_HEADS_UP_END, kind))
                        }
                    }
                    .addAction(0, context.getString(R.string.reminder_later), headsUp(ACTION_HEADS_UP_LATER, kind))
                    .addAction(0, context.getString(R.string.reminder_mute_today), headsUp(ACTION_HEADS_UP_MUTE, kind))
                    .build()
            }
        }

        private suspend fun minuteNow(): Int {
            val s = clock.stamp()
            return app.kalil.core.logicalday.LogicalDay.minuteOfDay(s.epochMillis, s.tzOffsetMin)
        }

        private fun headsUp(action: String, kind: ReminderKind) = PendingIntent.getBroadcast(
            context,
            REQUEST_ACTION + HEADS_UP_ACTIONS.indexOf(action) * ReminderKind.entries.size + kind.ordinal,
            Intent(context, FastingReceiver::class.java).setAction(action).putExtra(EXTRA_KIND, kind.name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        companion object {
            const val CHANNEL = "fasting"

            /** D4-10 (DR-B11) / D4-04: the heads-up actions; [EXTRA_KIND] names the heads-up. */
            const val ACTION_HEADS_UP_END = "app.kalil.FASTING_HEADS_UP_END"
            const val ACTION_HEADS_UP_LATER = "app.kalil.FASTING_HEADS_UP_LATER"
            const val ACTION_HEADS_UP_MUTE = "app.kalil.FASTING_HEADS_UP_MUTE"
            const val EXTRA_KIND = "kind"
            private val HEADS_UP_ACTIONS = listOf(ACTION_HEADS_UP_END, ACTION_HEADS_UP_LATER, ACTION_HEADS_UP_MUTE)
            private const val SNOOZE_MIN = 30

            /** CR2-08: the snooze extra that marks a firing as his "Later". */
            private const val LATER = "LATER"
            private const val REQUEST_TUNE = 7320
            private const val ANSWER_TIMEOUT_MS = 15_000L
            private const val REQUEST = 7300
            private const val REQUEST_ACTION = 7310
            private const val HOUR = 60
            private val KINDS = mapOf(
                ReminderKind.WINDOW_OPENS to AlarmChannel.FAST_WINDOW_OPENS,
                ReminderKind.WINDOW_CLOSES_SOON to AlarmChannel.FAST_WINDOW_CLOSES_SOON,
                ReminderKind.CUTOFF_SOON to AlarmChannel.FAST_CUTOFF_SOON,
            )
        }
    }

/** 011 A-5: every write from a notification button is journaled with its source (FR-H47). */
private val fastingScope = CoroutineScope(
    SupervisorJob() + Dispatchers.Default +
        app.kalil.data.journal.ChangeSource(app.kalil.core.journal.Source.NOTIFICATION),
)

/**
 * "End fast" from the ongoing notification, and the heads-ups' End fast / Later / Mute today (D4-10); alarms and system
 * triggers go to AlarmTriggerReceiver (T446c).
 */
@AndroidEntryPoint
class FastingReceiver : BroadcastReceiver() {
    @Inject lateinit var alarms: FastingAlarms

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val kind = intent.getStringExtra(FastingAlarms.EXTRA_KIND)
            ?.let { k -> ReminderKind.entries.firstOrNull { it.name == k } }
        if (action != FastingOngoing.ACTION_END && kind == null) return
        val pending = goAsync()
        fastingScope.launch {
            try {
                runCatching {
                    if (kind != null) alarms.onHeadsUp(action, kind) else alarms.onOngoing(action)
                }
                    .onFailure { app.kalil.util.KLog.w("KalilFasting", "fasting action failed", it) }
            } finally {
                pending.finish()
            }
        }
    }
}
