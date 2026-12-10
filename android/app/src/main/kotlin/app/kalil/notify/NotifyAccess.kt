package app.kalil.notify

import android.app.NotificationManager
import android.content.Context
import app.kalil.core.notify.AlarmChannel

/**
 * T583 (FR-L30, K-4, A-5 (1)): can a reminder channel show anything right now? The app may notify ([canNotify]: the
 * app-level switch, and on API 33+ the POST_NOTIFICATIONS permission) AND its Android notification channel is not
 * turned off (importance NONE) or in a blocked group. A channel not created yet counts as on (it is created on first
 * post). Channels without a notification (`kind == null`: widget edges, planned entries, held) are always armed.
 */
object NotifyAccess {
    /** The Android notification channel each reminder channel posts on. */
    fun channelIdOf(channel: AlarmChannel): String? = when (channel) {
        AlarmChannel.WATER -> ReminderScheduler.CHANNEL_WATER
        AlarmChannel.MEAL, AlarmChannel.CLOSE_DAY -> ReminderScheduler.CHANNEL_MEALS
        AlarmChannel.WEIGH_IN -> ReminderScheduler.CHANNEL_WEIGH
        AlarmChannel.FAST_WINDOW_OPENS, AlarmChannel.FAST_WINDOW_CLOSES_SOON, AlarmChannel.FAST_CUTOFF_SOON ->
            app.kalil.habits.FastingAlarms.CHANNEL
        AlarmChannel.FAST_ONGOING -> app.kalil.habits.FastingOngoing.LIVE_CHANNEL
        AlarmChannel.MOVEMENT_MICRO, AlarmChannel.MOVEMENT_MICRO_LATER ->
            app.kalil.movement.MovementAlarms.CHANNEL_MICRO
        AlarmChannel.MOVEMENT_WORKOUT, AlarmChannel.MOVEMENT_WORKOUT_LATER, AlarmChannel.MOVEMENT_NUDGE,
        AlarmChannel.MOVEMENT_WALK,
        -> app.kalil.movement.MovementAlarms.CHANNEL
        AlarmChannel.CRAVING -> app.kalil.habits.CravingTimer.CHANNEL
        AlarmChannel.CLAUDE -> ClaudeNotifier.CHANNEL_NORMAL
        AlarmChannel.MED_DOSE, AlarmChannel.MED_FOLLOW_UP, AlarmChannel.MED_TASK -> app.kalil.med.ModuleState.CHANNEL
        AlarmChannel.MED_EVE -> MedAlarmPlanner.QUIET_CHANNEL
        AlarmChannel.PLANNED_ENTRY, AlarmChannel.HELD, AlarmChannel.WIDGET_EDGE -> null
    }

    /** A-5 (1): the channel [id] is on — not importance NONE, its group not blocked; absent = on. */
    fun channelEnabled(context: Context, id: String): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return true
        val channel = nm.getNotificationChannel(id) ?: return true
        if (channel.importance == NotificationManager.IMPORTANCE_NONE) return false
        val group = channel.group?.let { nm.getNotificationChannelGroup(it) }
        return group?.isBlocked != true
    }

    /** [channel] can show its reminder now (A-5 (2): only channels with a notification are ever suppressed). */
    fun allowed(context: Context, channel: AlarmChannel): Boolean {
        if (channel.kind == null) return true
        if (!canNotify(context)) return false
        return channelIdOf(channel)?.let { channelEnabled(context, it) } ?: true
    }

    /** The reminder channels that can't show anything now (the coordinator doesn't arm them). */
    fun blocked(context: Context): Set<AlarmChannel> =
        AlarmChannel.entries.filterNot { allowed(context, it) }.toSet()
}
