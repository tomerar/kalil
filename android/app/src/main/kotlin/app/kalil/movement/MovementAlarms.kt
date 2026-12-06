package app.kalil.movement

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.kalil.R
import app.kalil.core.habits.MicroWorkouts
import app.kalil.core.habits.WorkoutStats
import app.kalil.core.model.MicroStatus
import app.kalil.core.model.WorkoutType
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.ChannelInput
import app.kalil.core.notify.Due
import app.kalil.core.notify.NotificationIntensityRules
import app.kalil.core.notify.NotificationKind
import app.kalil.core.reminders.ReminderRules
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

enum class MovementKind { WORKOUT, NUDGE, MICRO, MICRO_LATER, WALK, WORKOUT_LATER }

/**
 * Movement notifications (T084–T086): the planned workout at its time, one "Still possible — even
 * 15 minutes counts" at 19:00 if it isn't done, micro-workout prompts with Done / Later / Skip, and
 * an optional walk reminder. A pure planner since T446b: wall-clock times from saved settings (micro-workouts per
 * day scaled by intensity, DR-02), "Later" persisted (SM-T-10); [AlarmCoordinator] arms them. Every post goes
 * through the gate (T447a: quiet hours, Sick/Break drop them); nothing is shown once the workout is done.
 */
@Singleton
class MovementAlarms
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val movement: MovementRepository,
        private val steps: HealthConnectSteps,
        private val reminders: ReminderRepository,
        private val clock: DayClock,
        private val coordinator: AlarmCoordinator = AlarmCoordinator.local(context, movement.database, clock),
        /** 012 FR-W14: the watch's workouts, read once before a workout reminder (null = none, as before 1.9.2). */
        private val watch: app.kalil.health.HealthConnectWorkouts? = null,
    ) : AlarmPlanner {
        init {
            coordinator.attach(this)
        }

        override val channels = CHANNELS.values.toSet()

        /**
         * DR-B09: workouts (with the evening nudge and walks) keep the old `movement` id, so the owner's settings
         * stay; micro-workouts get their own `micro` channel and can be silenced alone. A new `micro` channel
         * starts as the owner had set `movement` (silenced stays silenced).
         */
        fun createChannel() {
            val nm = context.getSystemService(NotificationManager::class.java)
            // Read before (re)creating `movement`: a first-time `micro` copies the owner's choice for it.
            val micro = if (nm.getNotificationChannel(CHANNEL_MICRO) == null) {
                nm.getNotificationChannel(CHANNEL)?.importance ?: NotificationManager.IMPORTANCE_DEFAULT
            } else {
                NotificationManager.IMPORTANCE_DEFAULT // ignored for an existing channel: the owner's setting stays
            }
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    context.getString(R.string.channel_movement),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_MICRO, context.getString(R.string.channel_micro), micro),
            )
        }

        suspend fun rescheduleAll() = coordinator.recompute()

        /** Off = no input, so its alarm and any "Later" are cancelled. */
        override suspend fun inputs(ctx: PlanContext): List<ChannelInput> {
            val s = movement.settings()
            val local = Instant.ofEpochMilli(ctx.now).atZone(ctx.zone)
            val minute = local.hour * HOUR + local.minute
            val today = local.toLocalDate()
            val inputs = mutableListOf<ChannelInput>()
            if (s.workoutReminders) {
                val sum = movement.summary()
                val holds = sum.plannedToday != null && !sum.doneToday
                val next = nextWorkout(today, minute)?.let { Due.Wall(it) }
                inputs += ChannelInput(AlarmChannel.MOVEMENT_WORKOUT, next, conditionHolds = holds)
                inputs += ChannelInput(AlarmChannel.MOVEMENT_WORKOUT_LATER, conditionHolds = holds)
            }
            if (s.eveningNudge) {
                val nudge = Due.Wall(daily(today, minute, WorkoutStats.EVENING_NUDGE_MIN))
                inputs += ChannelInput(AlarmChannel.MOVEMENT_NUDGE, nudge)
            }
            if (s.microEnabled) {
                val count = NotificationIntensityRules.microWorkoutsPerDay(s.microPerDay, coordinator.intensity())
                val next = MicroWorkouts.next(count, s.microStartMin, s.microEndMin, minute)?.let { at(today, it) }
                    ?: MicroWorkouts.promptTimes(count, s.microStartMin, s.microEndMin).firstOrNull()
                        ?.let { at(today.plusDays(1), it) }
                inputs += ChannelInput(AlarmChannel.MOVEMENT_MICRO, next?.let { Due.Wall(it) })
                inputs += ChannelInput(AlarmChannel.MOVEMENT_MICRO_LATER)
            }
            if (s.walkReminder) {
                inputs += ChannelInput(AlarmChannel.MOVEMENT_WALK, Due.Wall(daily(today, minute, s.walkAtMin)))
            }
            return inputs
        }

        /** Planned workout: the next plan time within a week. */
        private suspend fun nextWorkout(today: LocalDate, minute: Int): LocalDateTime? {
            val plans = movement.plans().filter { it.deletedAt == null }
            return (0..DAYS_AHEAD).asSequence().flatMap { d ->
                val day = today.plusDays(d.toLong())
                plans.filter { it.daysMask and MovementRepository.maskOf(day.dayOfWeek) != 0 }.map { day to it.timeMin }
            }.filter { (day, m) -> day != today || m > minute }
                .minWithOrNull(compareBy({ it.first }, { it.second }))?.let { (day, m) -> at(day, m) }
        }

        override suspend fun fire(channel: AlarmChannel, ctx: FireContext) {
            val kind = CHANNELS.entries.firstOrNull { it.value == channel }?.key ?: return
            val local = Instant.ofEpochMilli(ctx.now).atZone(clock.zone())
            runCatching { post(kind, local.hour * HOUR + local.minute) }
                .onFailure { app.kalil.util.KLog.w(TAG, "movement notification failed", it) }
        }

        /** The [kind] alarm goes off now: shown if it still matters, then everything re-arms. */
        suspend fun fire(kind: MovementKind) = coordinator.fireNow(CHANNELS.getValue(kind))

        private suspend fun post(kind: MovementKind, minute: Int) {
            // D4-04: "Mute today" from the notification keeps this kind quiet until the logical day ends.
            muteChannelOf(kind)?.let { if (coordinator.mutedToday(it)) return }
            // 012 FR-W14, A-22: a workout the watch already recorded means no "time to work out" (US-W4).
            if (kind in WATCH_FIRST) importWatch()
            // T447a: Sick / Break drop movement prompts in the gate (G16); Travel keeps them optional.
            val b = when (kind) {
                MovementKind.WORKOUT, MovementKind.WORKOUT_LATER -> workout()
                MovementKind.NUDGE -> nudge()
                MovementKind.MICRO, MovementKind.MICRO_LATER -> micro(minute)
                MovementKind.WALK -> walk(minute)
            } ?: return
            coordinator.post(NotificationKind.MOVEMENT, notificationId(kind)) { silent -> b.setSilent(silent).build() }
        }

        /**
         * 012 FR-W14 (A-22): one import, at most 5 s, before the workout reminder, its „later“ and the 19:00 nudge —
         * here, never in [inputs] (a planner recompute never calls Health Connect). Off, denied, slow or failing =
         * nothing imported, and the reminder posts as before.
         */
        private suspend fun importWatch() {
            val w = watch ?: return
            runCatching { withTimeoutOrNull(WATCH_TIMEOUT_MS) { w.importIfEnabled() } }
                .onFailure { app.kalil.util.KLog.w(TAG, "watch import before a reminder failed", it) }
        }

        /** The planned workout, unless it's already done today. */
        private suspend fun workout(): NotificationCompat.Builder? {
            val sum = movement.summary()
            val plan = sum.plannedToday?.takeIf { !sum.doneToday } ?: return null
            return builder(
                context.getString(R.string.workout_time_title, context.getString(workoutTypeName(plan.type))),
                context.getString(R.string.workout_time_text, plan.minDurationMin),
            ).addAction(
                0,
                context.getString(R.string.workout_done),
                workoutDone(MovementKind.WORKOUT, plan.type, plan.minDurationMin),
            )
                .addAction(0, context.getString(R.string.reminder_later), action(ACTION_WORKOUT_LATER))
                .addAction(0, context.getString(R.string.reminder_mute_today), mute(MovementKind.WORKOUT))
        }

        /** 19:00 on a planned day, not done yet, and the plan's time was before 19:00 (US6 #1). */
        private suspend fun nudge(): NotificationCompat.Builder? {
            val sum = movement.summary()
            val plan = sum.plannedToday ?: return null
            val due = WorkoutStats.eveningNudgeDue(true, sum.doneToday) && plan.timeMin < WorkoutStats.EVENING_NUDGE_MIN
            return if (due) {
                builder(context.getString(R.string.workout_nudge_title), context.getString(R.string.workout_nudge_text))
                    .addAction(
                        0,
                        context.getString(R.string.workout_done),
                        workoutDone(MovementKind.NUDGE, plan.type, NUDGE_MIN),
                    )
                    // D4-04 (US-L9): Later and Mute today here too.
                    .addAction(0, context.getString(R.string.reminder_later), action(ACTION_WORKOUT_LATER))
                    .addAction(0, context.getString(R.string.reminder_mute_today), mute(MovementKind.NUDGE))
            } else {
                null
            }
        }

        private suspend fun micro(minute: Int): NotificationCompat.Builder? {
            val s = movement.settings()
            if (!s.microEnabled) return null
            val count = NotificationIntensityRules.microWorkoutsPerDay(s.microPerDay, coordinator.intensity())
            val index = MicroWorkouts.promptTimes(count, s.microStartMin, s.microEndMin).count { it <= minute }
            val ex = movement.suggestion(index) ?: return null
            val firing = java.util.UUID.randomUUID().toString() // F1-28: Done / Skip once per firing
            return builder(
                context.getString(R.string.micro_title),
                exerciseLabel(context, ex.name, ex.amount, ex.unit),
                CHANNEL_MICRO,
            )
                .addAction(0, context.getString(R.string.micro_done), micro(ACTION_MICRO_DONE, ex.id, firing))
                .addAction(0, context.getString(R.string.reminder_later), micro(ACTION_MICRO_LATER, ex.id, firing))
                .addAction(0, context.getString(R.string.micro_skip), micro(ACTION_MICRO_SKIP, ex.id, firing))
        }

        /** Only while behind the step goal's pace (DR-06), or when steps aren't known. */
        private suspend fun walk(minute: Int): NotificationCompat.Builder? {
            steps.refresh() // may fail in the background; then only a reading from the last hour is quoted
            val now = movement.freshSteps()
            val goal = movement.stepGoal()
            if (now != null && ReminderRules.stepsOnTrack(now, goal, minute, reminders.quietHours())) return null
            val text =
                now?.let {
                    context.getString(R.string.walk_text_steps, formatInt(context, it), formatInt(context, goal))
                }
                    ?: context.getString(R.string.walk_text)
            // D4-04 (US-L9): Later and Mute today.
            return builder(context.getString(R.string.walk_title), text)
                .addAction(0, context.getString(R.string.reminder_later), action(ACTION_WALK_LATER))
                .addAction(0, context.getString(R.string.reminder_mute_today), mute(MovementKind.WALK))
        }

        /** Notification buttons — work with the app closed (FR-054). */
        private val actionLock = Mutex()

        /** One at a time: two quick taps can't log twice (review L2). */
        suspend fun onAction(action: String, intent: Intent) = actionLock.withLock {
            when (action) {
                ACTION_MICRO_DONE, ACTION_MICRO_SKIP -> {
                    val status = if (action == ACTION_MICRO_DONE) MicroStatus.DONE else MicroStatus.SKIPPED
                    intent.getStringExtra(EXTRA_ID)?.let {
                        movement.logMicro(it, status, intent.getStringExtra(EXTRA_FIRING))
                    }
                    cancel(MovementKind.MICRO)
                }
                ACTION_MICRO_LATER -> {
                    cancel(MovementKind.MICRO)
                    coordinator.snooze(AlarmChannel.MOVEMENT_MICRO_LATER)
                }
                ACTION_WORKOUT_DONE -> {
                    val type = intent.getStringExtra(EXTRA_TYPE)?.let { t ->
                        WorkoutType.entries.firstOrNull {
                            it.name ==
                                t
                        }
                    }
                    val min = intent.getIntExtra(EXTRA_MIN, NUDGE_MIN)
                    if (type != null && !movement.summary().doneToday) movement.logWorkout(type, min, null, null)
                    cancel(MovementKind.WORKOUT)
                    cancel(MovementKind.NUDGE)
                }
                ACTION_WORKOUT_LATER -> {
                    cancel(MovementKind.WORKOUT)
                    cancel(MovementKind.NUDGE)
                    coordinator.snooze(AlarmChannel.MOVEMENT_WORKOUT_LATER)
                }
                ACTION_WALK_LATER -> {
                    cancel(MovementKind.WALK)
                    coordinator.snooze(AlarmChannel.MOVEMENT_WALK)
                }
                ACTION_MUTE -> intent.getStringExtra(EXTRA_KIND)
                    ?.let { k -> MovementKind.entries.firstOrNull { it.name == k } }
                    ?.let { muteToday(it) }
            }
        }

        private fun cancel(kind: MovementKind) = NotificationManagerCompat.from(context).cancel(notificationId(kind))

        /** D4-04: this kind (workout and its evening nudge together; walks) stays quiet for the rest of today. */
        suspend fun muteToday(kind: MovementKind) {
            val channel = muteChannelOf(kind) ?: return
            CHANNELS.keys.filter { muteChannelOf(it) == channel }.forEach { cancel(it) }
            coordinator.muteToday(channel)
        }

        private fun mute(kind: MovementKind) = action(ACTION_MUTE, kind.ordinal) { putExtra(EXTRA_KIND, kind.name) }

        private fun builder(title: String, text: String, channel: String = CHANNEL) =
            NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_kalil).setContentTitle(title).setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                // FT-10 (US-L9): tapping it opens its settings (Settings › Workouts); SM-T-04: a new firing alerts.
                .setContentIntent(open()).setAutoCancel(true)

        private fun daily(today: LocalDate, minute: Int, atMin: Int) = at(
            if (atMin >
                minute
            ) {
                today
            } else {
                today.plusDays(1)
            },
            atMin,
        )

        /** Wall clock: 19:00 stays 19:00 across a daylight-saving change (resolved by AlarmPlan, B18). */
        private fun at(day: LocalDate, minute: Int): LocalDateTime =
            day.atTime(LocalTime.of(minute / HOUR, minute % HOUR))

        private fun action(name: String, request: Int = 0, extras: Intent.() -> Unit = {}) = PendingIntent.getBroadcast(
            context,
            ACTION_REQUEST + name.hashCode().mod(ACTION_SPREAD) + request,
            Intent(context, MovementReceiver::class.java).setAction(name).apply(extras),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun micro(name: String, id: String, firing: String) = action(name) {
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_FIRING, firing)
        }

        /** One PendingIntent per kind: the nudge's 15 min never replaces the workout's own Done (review L1). */
        private fun workoutDone(
            kind: MovementKind,
            type: WorkoutType,
            min: Int,
        ) = action(ACTION_WORKOUT_DONE, kind.ordinal) {
            putExtra(EXTRA_TYPE, type.name)
            putExtra(EXTRA_MIN, min)
        }

        private fun open() = PendingIntent.getActivity(
            context,
            REQUEST,
            app.kalil.ui.navigation.SettingsLinks.intent(context, app.kalil.ui.navigation.SettingsSection.WORKOUTS),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        companion object {
            /** Workouts, the evening nudge and walks (the id from before DR-B09, kept). */
            const val CHANNEL = "movement"

            /** Micro-workout prompts (DR-B09). */
            const val CHANNEL_MICRO = "micro"
            const val ACTION_MICRO_DONE = "app.kalil.MICRO_DONE"
            const val ACTION_MICRO_LATER = "app.kalil.MICRO_LATER"
            const val ACTION_MICRO_SKIP = "app.kalil.MICRO_SKIP"
            const val ACTION_WORKOUT_DONE = "app.kalil.WORKOUT_DONE"
            const val ACTION_WORKOUT_LATER = "app.kalil.WORKOUT_LATER"

            /** D4-04 (US-L9): the walk reminder's Later, and "Mute today" for workouts and walks. */
            const val ACTION_WALK_LATER = "app.kalil.WALK_LATER"
            const val ACTION_MUTE = "app.kalil.MOVEMENT_MUTE"
            const val EXTRA_KIND = "kind"
            const val EXTRA_ID = "id"

            /** F1-28: the prompt firing a Done / Skip belongs to (written once per firing). */
            const val EXTRA_FIRING = "firing"
            const val EXTRA_TYPE = "type"
            const val EXTRA_MIN = "min"
            private const val TAG = "KalilMovement"

            /** Own ranges: fasting uses 7300+, reminders and Claude theirs (review H1). */
            private const val REQUEST = 7600
            private const val ACTION_REQUEST = 7700
            private const val ACTION_SPREAD = 90
            private const val DAYS_AHEAD = 7
            private const val HOUR = 60
            private const val WATCH_TIMEOUT_MS = 5_000L
            private val WATCH_FIRST = setOf(MovementKind.WORKOUT, MovementKind.WORKOUT_LATER, MovementKind.NUDGE)
            private val CHANNELS = mapOf(
                MovementKind.WORKOUT to AlarmChannel.MOVEMENT_WORKOUT,
                MovementKind.WORKOUT_LATER to AlarmChannel.MOVEMENT_WORKOUT_LATER,
                MovementKind.NUDGE to AlarmChannel.MOVEMENT_NUDGE,
                MovementKind.MICRO to AlarmChannel.MOVEMENT_MICRO,
                MovementKind.MICRO_LATER to AlarmChannel.MOVEMENT_MICRO_LATER,
                MovementKind.WALK to AlarmChannel.MOVEMENT_WALK,
            )

            /** "Even 15 minutes counts": the nudge's Done logs 15 minutes. */
            private const val NUDGE_MIN = 15

            /** D4-04: the channel "Mute today" is kept under (micro-workouts have no room for it). */
            fun muteChannelOf(kind: MovementKind): AlarmChannel? = when (kind) {
                MovementKind.WORKOUT, MovementKind.WORKOUT_LATER, MovementKind.NUDGE -> AlarmChannel.MOVEMENT_WORKOUT
                MovementKind.WALK -> AlarmChannel.MOVEMENT_WALK
                MovementKind.MICRO, MovementKind.MICRO_LATER -> null
            }

            fun notificationId(kind: MovementKind) = REQUEST + when (kind) {
                MovementKind.MICRO_LATER -> MovementKind.MICRO.ordinal
                MovementKind.WORKOUT_LATER -> MovementKind.WORKOUT.ordinal
                else -> kind.ordinal
            }
        }
    }

/** 011 A-5: every write from a notification button is journaled with its source (FR-H47). */
private val movementScope = CoroutineScope(
    SupervisorJob() + Dispatchers.Default +
        app.kalil.data.journal.ChangeSource(app.kalil.core.journal.Source.NOTIFICATION),
)

/** Notification buttons (Done / Later / Skip); alarms and system triggers go to AlarmTriggerReceiver (T446c). */
@AndroidEntryPoint
class MovementReceiver : BroadcastReceiver() {
    @Inject lateinit var alarms: MovementAlarms

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action?.takeIf { it.startsWith("app.kalil.") } ?: return
        val pending = goAsync()
        movementScope.launch {
            try {
                runCatching { alarms.onAction(action, intent) }
                    .onFailure { app.kalil.util.KLog.w("KalilMovement", "movement action failed", it) }
            } finally {
                pending.finish()
            }
        }
    }
}
