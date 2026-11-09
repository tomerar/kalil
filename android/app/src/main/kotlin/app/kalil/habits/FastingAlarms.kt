package app.kalil.habits

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.kalil.MainActivity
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
            KINDS.entries.firstOrNull { it.value == channel }?.let { show(it.key) }
        }

        /** B8: a planned meal's time came — the fast log reads it now. */
        override suspend fun onPlannedEntry() = habits.syncFastLog()

        /** Refresh tick or "End fast" from the ongoing notification. */
        suspend fun onOngoing(action: String?) {
            if (action == FastingOngoing.ACTION_END) habits.endFastNow()
            habits.syncFastLog()
            ongoing.update()
            coordinator.recompute()
        }

        /** Boot / update / time change: bring the fast log up to date, then re-arm. */
        suspend fun refresh() {
            habits.syncFastLog()
            rescheduleAll()
        }

        /** The [kind] alarm goes off now. */
        suspend fun fire(kind: ReminderKind) = coordinator.fireNow(KINDS.getValue(kind))

        private suspend fun show(kind: ReminderKind) {
            habits.syncFastLog()
            // SM-T-13: he already started fasting by hand — "the window closes soon" would be noise.
            if (kind == ReminderKind.WINDOW_CLOSES_SOON && habits.earlyFastRunning()) return
            if (habits.fastingPaused()) return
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
            coordinator.post(NotificationKind.FAST_PHASE, REQUEST + kind.ordinal) { silent ->
                NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_stat_kalil)
                    .setContentTitle(context.getString(title)).setContentText(context.getString(text))
                    .setContentIntent(open).setAutoCancel(true).setSilent(silent).build()
            }
        }

        companion object {
            const val CHANNEL = "fasting"
            private const val REQUEST = 7300
            private const val HOUR = 60
            private val KINDS = mapOf(
                ReminderKind.WINDOW_OPENS to AlarmChannel.FAST_WINDOW_OPENS,
                ReminderKind.WINDOW_CLOSES_SOON to AlarmChannel.FAST_WINDOW_CLOSES_SOON,
                ReminderKind.CUTOFF_SOON to AlarmChannel.FAST_CUTOFF_SOON,
            )
        }
    }

private val fastingScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/** "End fast" from the ongoing notification (alarms and system triggers go to AlarmTriggerReceiver, T446c). */
@AndroidEntryPoint
class FastingReceiver : BroadcastReceiver() {
    @Inject lateinit var alarms: FastingAlarms

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != FastingOngoing.ACTION_END) return
        val pending = goAsync()
        fastingScope.launch {
            try {
                runCatching { alarms.onOngoing(intent.action) }
                    .onFailure { app.kalil.util.KLog.w("KalilFasting", "fasting action failed", it) }
            } finally {
                pending.finish()
            }
        }
    }
}
