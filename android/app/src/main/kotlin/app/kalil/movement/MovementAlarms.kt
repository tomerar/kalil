package app.kalil.movement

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
import app.kalil.core.habits.MicroWorkouts
import app.kalil.core.habits.WorkoutStats
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.MicroStatus
import app.kalil.core.model.ReminderType
import app.kalil.core.model.WorkoutType
import app.kalil.core.reminders.ReminderRules
import app.kalil.data.repo.DayClock
import app.kalil.notify.ReminderRepository
import app.kalil.notify.canNotify
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

enum class MovementKind { WORKOUT, NUDGE, MICRO, MICRO_LATER, WALK, WORKOUT_LATER }

/**
 * Movement notifications (T084–T086): the planned workout at its time, one "Still possible — even
 * 15 minutes counts" at 19:00 if it isn't done, micro-workout prompts with Done / Later / Skip, and
 * an optional walk reminder. One wall-clock alarm per kind, re-armed after firing, boot and time
 * change; quiet hours respected; nothing shown once the workout is done.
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
    ) {
        private val alarms get() = context.getSystemService(AlarmManager::class.java)
        private val lock = Mutex()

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

        suspend fun rescheduleAll() = lock.withLock {
            val s = movement.settings()
            val stamp = clock.stamp()
            val minute = LogicalDay.minuteOfDay(stamp.epochMillis, stamp.tzOffsetMin)
            val today = Instant.ofEpochMilli(stamp.epochMillis).atZone(clock.zone()).toLocalDate()
            val plans = movement.plans().filter { it.deletedAt == null }
            // Planned workout: the next plan time within a week.
            val nextWorkout = if (!s.workoutReminders) {
                null
            } else {
                (0..DAYS_AHEAD).asSequence().flatMap { d ->
                    val day = today.plusDays(d.toLong())
                    plans.filter { it.daysMask and MovementRepository.maskOf(day.dayOfWeek) != 0 }
                        .map { day to it.timeMin }
                }.filter { (day, m) ->
                    day != today || m > minute
                }.minWithOrNull(compareBy({ it.first }, { it.second }))
            }
            arm(MovementKind.WORKOUT, nextWorkout?.let { (day, m) -> at(day, m) })
            arm(MovementKind.NUDGE, if (s.eveningNudge) daily(today, minute, WorkoutStats.EVENING_NUDGE_MIN) else null)
            val micro = if (s.microEnabled) {
                MicroWorkouts.next(s.microPerDay, s.microStartMin, s.microEndMin, minute)?.let { at(today, it) }
                    ?: MicroWorkouts.promptTimes(s.microPerDay, s.microStartMin, s.microEndMin).firstOrNull()
                        ?.let { at(today.plusDays(1), it) }
            } else {
                null
            }
            arm(MovementKind.MICRO, micro)
            arm(MovementKind.WALK, if (s.walkReminder) daily(today, minute, s.walkAtMin) else null)
        }

        /** The alarm went off: show it if it still matters, then re-arm. */
        suspend fun fire(kind: MovementKind) {
            val minute = clock.stamp().let { LogicalDay.minuteOfDay(it.epochMillis, it.tzOffsetMin) }
            if (canNotify(context) && !reminders.quietHours().contains(minute)) {
                runCatching {
                    post(kind, minute)
                }.onFailure { app.kalil.util.KLog.w(TAG, "movement notification failed", it) }
            }
            if (kind != MovementKind.MICRO_LATER && kind != MovementKind.WORKOUT_LATER) rescheduleAll()
        }

        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        private suspend fun post(kind: MovementKind, minute: Int) {
            // Sick / Break: workouts, micro-workouts and walks pause (FR-D09); Travel keeps them optional.
            val type = if (kind == MovementKind.WALK) ReminderType.WALK else ReminderType.WORKOUT
            if (!movement.lifeEffects().allows(type)) return
            val b = when (kind) {
                MovementKind.WORKOUT, MovementKind.WORKOUT_LATER -> workout()
                MovementKind.NUDGE -> nudge()
                MovementKind.MICRO, MovementKind.MICRO_LATER -> micro(minute)
                MovementKind.WALK -> walk(minute)
            } ?: return
            NotificationManagerCompat.from(context).notify(notificationId(kind), b.build())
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
            } else {
                null
            }
        }

        private suspend fun micro(minute: Int): NotificationCompat.Builder? {
            val s = movement.settings()
            if (!s.microEnabled) return null
            val index = MicroWorkouts.promptTimes(s.microPerDay, s.microStartMin, s.microEndMin).count { it <= minute }
            val ex = movement.suggestion(index) ?: return null
            return builder(
                context.getString(R.string.micro_title),
                exerciseLabel(context, ex.name, ex.amount, ex.unit),
                CHANNEL_MICRO,
            )
                .addAction(0, context.getString(R.string.micro_done), micro(ACTION_MICRO_DONE, ex.id))
                .addAction(0, context.getString(R.string.reminder_later), micro(ACTION_MICRO_LATER, ex.id))
                .addAction(0, context.getString(R.string.micro_skip), micro(ACTION_MICRO_SKIP, ex.id))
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
            return builder(context.getString(R.string.walk_title), text)
        }

        /** Notification buttons — work with the app closed (FR-054). */
        private val actionLock = Mutex()

        /** One at a time: two quick taps can't log twice (review L2). */
        suspend fun onAction(action: String, intent: Intent) = actionLock.withLock {
            when (action) {
                ACTION_MICRO_DONE, ACTION_MICRO_SKIP -> {
                    intent.getStringExtra(EXTRA_ID)?.let {
                        movement.logMicro(
                            it,
                            if (action ==
                                ACTION_MICRO_DONE
                            ) {
                                MicroStatus.DONE
                            } else {
                                MicroStatus.SKIPPED
                            },
                        )
                    }
                    cancel(MovementKind.MICRO)
                }
                ACTION_MICRO_LATER -> {
                    cancel(MovementKind.MICRO)
                    armIn(MovementKind.MICRO_LATER)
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
                    armIn(MovementKind.WORKOUT_LATER)
                }
            }
        }

        private fun cancel(kind: MovementKind) = NotificationManagerCompat.from(context).cancel(notificationId(kind))

        /** "Later" in 30 min — moved to the end of quiet hours when it would land inside them (QA C4-3). */
        private suspend fun armIn(kind: MovementKind) {
            val stamp = clock.stamp()
            val minute = LogicalDay.minuteOfDay(stamp.epochMillis, stamp.tzOffsetMin)
            val target = ReminderRules.snoozeUntil(
                minute,
                ReminderRepository.SNOOZE_MIN,
                reminders.quietHours(),
            )
            val today = Instant.ofEpochMilli(stamp.epochMillis).atZone(clock.zone()).toLocalDate()
            arm(kind, at(today.plusDays((target / MINUTES_PER_DAY).toLong()), target % MINUTES_PER_DAY))
        }

        private fun builder(title: String, text: String, channel: String = CHANNEL) =
            NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_kalil).setContentTitle(title).setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open()).setAutoCancel(true).setOnlyAlertOnce(true)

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

        /** Wall clock: 19:00 stays 19:00 across a daylight-saving change. */
        private fun at(day: LocalDate, minute: Int): Long =
            day.atTime(LocalTime.of(minute / HOUR, minute % HOUR)).atZone(clock.zone()).toInstant().toEpochMilli()

        private fun arm(kind: MovementKind, at: Long?) {
            val pi = alarmIntent(kind)
            if (at == null) {
                alarms.cancel(pi)
                return
            }
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
            if (exact) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        }

        private fun alarmIntent(kind: MovementKind) = PendingIntent.getBroadcast(
            context,
            REQUEST + kind.ordinal,
            Intent(context, MovementReceiver::class.java).setAction(ACTION_FIRE).putExtra(EXTRA_KIND, kind.name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun action(name: String, request: Int = 0, extras: Intent.() -> Unit = {}) = PendingIntent.getBroadcast(
            context,
            ACTION_REQUEST + name.hashCode().mod(ACTION_SPREAD) + request,
            Intent(context, MovementReceiver::class.java).setAction(name).apply(extras),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun micro(name: String, id: String) = action(name) { putExtra(EXTRA_ID, id) }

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
            Intent(context, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
            PendingIntent.FLAG_IMMUTABLE,
        )

        companion object {
            /** Workouts, the evening nudge and walks (the id from before DR-B09, kept). */
            const val CHANNEL = "movement"

            /** Micro-workout prompts (DR-B09). */
            const val CHANNEL_MICRO = "micro"
            const val ACTION_FIRE = "app.kalil.MOVEMENT_ALARM"
            const val ACTION_MICRO_DONE = "app.kalil.MICRO_DONE"
            const val ACTION_MICRO_LATER = "app.kalil.MICRO_LATER"
            const val ACTION_MICRO_SKIP = "app.kalil.MICRO_SKIP"
            const val ACTION_WORKOUT_DONE = "app.kalil.WORKOUT_DONE"
            const val ACTION_WORKOUT_LATER = "app.kalil.WORKOUT_LATER"
            const val EXTRA_KIND = "kind"
            const val EXTRA_ID = "id"
            const val EXTRA_TYPE = "type"
            const val EXTRA_MIN = "min"
            private const val TAG = "KalilMovement"

            /** Own ranges: fasting uses 7300+, reminders and Claude theirs (review H1). */
            private const val REQUEST = 7600
            private const val ACTION_REQUEST = 7700
            private const val ACTION_SPREAD = 90
            private const val DAYS_AHEAD = 7
            private const val HOUR = 60
            private const val MINUTES_PER_DAY = 24 * 60

            /** "Even 15 minutes counts": the nudge's Done logs 15 minutes. */
            private const val NUDGE_MIN = 15

            fun notificationId(kind: MovementKind) = REQUEST + when (kind) {
                MovementKind.MICRO_LATER -> MovementKind.MICRO.ordinal
                MovementKind.WORKOUT_LATER -> MovementKind.WORKOUT.ordinal
                else -> kind.ordinal
            }
        }
    }

private val movementScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

@AndroidEntryPoint
class MovementReceiver : BroadcastReceiver() {
    @Inject lateinit var alarms: MovementAlarms

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        movementScope.launch {
            try {
                runCatching {
                    when (val action = intent.action) {
                        MovementAlarms.ACTION_FIRE -> intent.getStringExtra(MovementAlarms.EXTRA_KIND)
                            ?.let { k -> MovementKind.entries.firstOrNull { it.name == k } }?.let { alarms.fire(it) }
                        null -> Unit
                        else -> if (action.startsWith(
                                "app.kalil.",
                            )
                        ) {
                            alarms.onAction(action, intent)
                        } else {
                            alarms.rescheduleAll()
                        }
                    }
                }.onFailure { app.kalil.util.KLog.w("KalilMovement", "movement alarm failed", it) }
            } finally {
                pending.finish()
            }
        }
    }
}
