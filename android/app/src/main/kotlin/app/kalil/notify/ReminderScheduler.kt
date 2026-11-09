package app.kalil.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import app.kalil.MainActivity
import app.kalil.R
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import app.kalil.core.reminders.DayFacts
import app.kalil.core.reminders.Fire
import app.kalil.core.reminders.ReminderRules
import app.kalil.core.reminders.ReminderSchedule
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Notifications allowed (Android 13+ permission + not blocked in system settings). */
fun canNotify(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        (
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )

/**
 * Habit reminders (T063, US3): one alarm per type at the next time [ReminderRules] allows
 * (exact when possible, inexact fallback), re-armed after every firing, boot and app update.
 * At firing time the reminder is only shown if still relevant (goal met / meal logged → skip).
 * Habit reminders are never counted against Claude's hourly limit.
 */
@Singleton
class ReminderScheduler
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val db: KalilDatabase,
        private val reminders: ReminderRepository,
        private val clock: DayClock,
    ) {
        private val lock = Mutex()
        private val alarms get() = context.getSystemService(AlarmManager::class.java)

        fun createChannels() {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                channel(CHANNEL_WATER, R.string.channel_water, NotificationManager.IMPORTANCE_DEFAULT),
            )
            nm.createNotificationChannel(
                channel(CHANNEL_MEALS, R.string.channel_meals, NotificationManager.IMPORTANCE_DEFAULT),
            )
            nm.createNotificationChannel(
                channel(CHANNEL_WEIGH, R.string.channel_weigh, NotificationManager.IMPORTANCE_LOW),
            )
        }

        private fun channel(id: String, name: Int, importance: Int) = NotificationChannel(
            id,
            context.getString(name),
            importance,
        )

        /** Re-arms every reminder from now. Disabled ones are cancelled. */
        suspend fun rescheduleAll() = lock.withLock { rescheduleLocked() }

        /**
         * One clock reading for the whole pass (no day skipped at 23:59:59). A pending snooze wins if it
         * comes first (review M1); a schedule that passed without firing is recorded as missed before it
         * is overwritten (review M3).
         */
        private suspend fun rescheduleLocked() {
            val stamp = clock.stamp()
            val now = stamp.epochMillis
            val minute = LogicalDay.minuteOfDay(now, stamp.tzOffsetMin)
            val today = Instant.ofEpochMilli(now).atZone(clock.zone()).toLocalDate()
            for (setting in reminders.all()) {
                val type = setting.type
                val log = ReminderLog.read(context, type)
                if (ReminderRules.missed(
                        log.scheduledAt,
                        log.firedAt,
                        now,
                    )
                ) {
                    ReminderLog.missed(context, type, log.scheduledAt!!)
                }
                val regular = if (setting.enabled) next(setting, minute) else null
                val regularAt = regular?.let { at(today, it.minute) }
                val snoozeAt = log.snoozedUntil?.takeIf { it > now && setting.enabled }
                when {
                    snoozeAt != null && (regularAt == null || snoozeAt <= regularAt) ->
                        set(type, Fire(0, log.snoozedSlot), snoozeAt, snoozed = true)
                    regular != null && regularAt != null -> set(type, regular, regularAt)
                    else -> cancel(type)
                }
            }
        }

        private suspend fun next(s: ReminderSetting, minute: Int): Fire? {
            // Meal reminders follow the owner's meal windows.
            val meals = if (s.type == ReminderType.MEAL) ReminderSchedule.Meals(reminders.mealWindows()) else null
            val schedule = meals ?: s.schedule
            return schedule?.let { ReminderRules.next(it, minute, s.quiet) }
        }

        /** The alarm went off: show it if still relevant, then arm the next one. */
        suspend fun fire(type: ReminderType, slot: MealSlot?) {
            val setting = reminders.all().firstOrNull { it.type == type }
            val minute = minuteNow()
            val active = setting?.takeIf { it.enabled && !it.quiet.contains(minute) }
            // Life modes (FR-D09): Sick/Break keep water only; Travel drops meal-window nags.
            val allowed = app.kalil.lifemode.LifeModeRepository(db, clock).effects().allows(type)
            if (active != null && allowed && ReminderRules.shouldShow(type, slot, facts())) post(type, slot)
            ReminderLog.fired(context, type, clock.nowMillis())
            rescheduleAll()
        }

        /** "Later": once more after [ReminderRepository.SNOOZE_MIN], respecting quiet hours; survives re-arms. */
        suspend fun snooze(type: ReminderType, slot: MealSlot?) = lock.withLock {
            NotificationManagerCompat.from(context).cancel(notificationId(type))
            val stamp = clock.stamp()
            val today = Instant.ofEpochMilli(stamp.epochMillis).atZone(clock.zone()).toLocalDate()
            val until = ReminderRules.snoozeUntil(
                LogicalDay.minuteOfDay(stamp.epochMillis, stamp.tzOffsetMin),
                ReminderRepository.SNOOZE_MIN,
                reminders.quietHours(),
            )
            ReminderLog.snooze(context, type, at(today, until), slot)
            rescheduleLocked()
        }

        suspend fun facts(): DayFacts {
            val s = clock.stamp()
            val profile = db.profileDao().get()
            val water = db.waterEntryDao().observeTotal(s.logicalDay).first()
            // A meal snapped and waiting for AI is still logged — no "did you eat?" for it (QA C1-1).
            val counted = db.foodEntryDao().all().filter { it.deletedAt == null && it.logicalDay == s.logicalDay }
            return DayFacts(
                waterMl = water,
                waterGoalMl = profile?.waterGoalMl ?: 0,
                loggedSlots = counted.map { it.mealSlot }.toSet(),
                weighedToday = db.weightEntryDao().forDay(s.logicalDay)?.takeIf { it.deletedAt == null } != null,
            )
        }

        private suspend fun minuteNow(): Int = clock.stamp().let {
            LogicalDay.minuteOfDay(it.epochMillis, it.tzOffsetMin)
        }

        /**
         * Minute of the calendar day (≥ 1440 = tomorrow) → epoch millis, on the wall clock: 07:30 stays
         * 07:30 across a daylight-saving change (review M2).
         */
        private fun at(today: java.time.LocalDate, minute: Int): Long {
            val time = java.time.LocalTime.of(Math.floorMod(minute, DAY) / HOUR, Math.floorMod(minute, HOUR))
            return today.plusDays(
                Math.floorDiv(minute, DAY).toLong(),
            ).atTime(time).atZone(clock.zone()).toInstant().toEpochMilli()
        }

        private fun set(type: ReminderType, fire: Fire, at: Long, snoozed: Boolean = false) {
            val pi = alarmIntent(type, fire.slot)
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
            if (exact) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
            ReminderLog.scheduled(context, type, at, snoozed)
        }

        private fun cancel(type: ReminderType) {
            alarms.cancel(alarmIntent(type, null))
            ReminderLog.cancelled(context, type) // off → never reported as "didn't arrive"
        }

        private fun alarmIntent(type: ReminderType, slot: MealSlot?): PendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_BASE + type.ordinal,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE)
                .putExtra(EXTRA_TYPE, type.name).putExtra(EXTRA_SLOT, slot?.name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        private suspend fun post(type: ReminderType, slot: MealSlot?) {
            if (!canNotify(context)) return
            val b = when (type) {
                ReminderType.WATER -> water()
                ReminderType.MEAL -> meal(slot ?: return)
                ReminderType.WEIGH_IN -> weighIn()
                else -> return
            }
            b.setSmallIcon(R.drawable.ic_stat_kalil).setAutoCancel(true).setOnlyAlertOnce(true)
                .addAction(0, context.getString(R.string.reminder_later), action(ACTION_SNOOZE, type, slot))
            NotificationManagerCompat.from(context).notify(notificationId(type), b.build())
        }

        private suspend fun water(): NotificationCompat.Builder {
            val f = facts()
            return NotificationCompat.Builder(context, CHANNEL_WATER)
                // 002 T226: water accent + today's progress (the text already says "1,250 / 2,500 ml").
                .setColor(context.getColor(R.color.data_water))
                .apply {
                    if (f.waterGoalMl >
                        0
                    ) {
                        setProgress(f.waterGoalMl, f.waterMl.coerceIn(0, f.waterGoalMl), false)
                    }
                }
                .setContentTitle(context.getString(R.string.reminder_water_title))
                .setContentText(
                    context.getString(
                        R.string.reminder_water_text,
                        app.kalil.widget.num(f.waterMl),
                        app.kalil.widget.num(f.waterGoalMl),
                    ),
                )
                .setContentIntent(open())
                .addAction(
                    0,
                    context.getString(R.string.reminder_add_ml, app.kalil.widget.num(SMALL_ML)),
                    water(SMALL_ML),
                )
                .addAction(
                    0,
                    context.getString(R.string.reminder_add_ml, app.kalil.widget.num(LARGE_ML)),
                    water(LARGE_ML),
                )
        }

        private fun meal(slot: MealSlot): NotificationCompat.Builder = NotificationCompat.Builder(
            context,
            CHANNEL_MEALS,
        )
            .setContentTitle(context.getString(R.string.reminder_meal_title, context.getString(slotName(slot))))
            .setContentText(context.getString(R.string.reminder_meal_text))
            .setContentIntent(open())
            .addAction(0, context.getString(R.string.reminder_snap), snap(slot))

        /**
         * 003 T320 (U-D-08): the reply is answered in the same notification — "Saved: 92.4 kg" (it leaves by itself),
         * or why it wasn't saved, with the reply box again.
         */
        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        fun answerWeighIn(reply: app.kalil.core.reminders.WeighInReply.Result) {
            val nm = NotificationManagerCompat.from(context)
            val id = notificationId(ReminderType.WEIGH_IN)
            if (!canNotify(context)) return nm.cancel(id)
            val b = when (reply) {
                is app.kalil.core.reminders.WeighInReply.Result.Saved ->
                    NotificationCompat.Builder(context, CHANNEL_WEIGH)
                        .setContentTitle(context.getString(R.string.weigh_saved, "\u2068${kg(reply.kg)}\u2069"))
                        .setContentIntent(open())
                        .setTimeoutAfter(ANSWER_TIMEOUT_MS)
                app.kalil.core.reminders.WeighInReply.Result.NotANumber ->
                    weighIn().setContentText(context.getString(R.string.weigh_not_number))
                is app.kalil.core.reminders.WeighInReply.Result.Unusual ->
                    NotificationCompat.Builder(context, CHANNEL_WEIGH)
                        .setContentTitle(
                            context.getString(
                                R.string.weigh_unusual,
                                "\u2068${kg(reply.kg)}\u2069",
                                "\u2068${kg(reply.previousKg)}\u2069",
                            ),
                        )
                        .setContentText(context.getString(R.string.weigh_unusual_text))
                        .setContentIntent(openWeightDialog())
                app.kalil.core.reminders.WeighInReply.Result.OutOfRange ->
                    weighIn().setContentText(
                        context.getString(
                            R.string.weigh_out_of_range,
                            app.kalil.core.reminders.WeighInReply.MIN_KG,
                            app.kalil.core.reminders.WeighInReply.MAX_KG,
                        ),
                    )
            }
            b.setSmallIcon(R.drawable.ic_stat_kalil).setAutoCancel(true).setOnlyAlertOnce(true).setSilent(true)
            nm.notify(id, b.build())
        }

        /** The +250/+500 action says what it saved and where today stands, then leaves by itself (re-audit R-08). */
        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        suspend fun answerWater(ml: Int) {
            val nm = NotificationManagerCompat.from(context)
            val id = notificationId(ReminderType.WATER)
            if (!canNotify(context)) return nm.cancel(id)
            val f = facts()
            val n = NotificationCompat.Builder(context, CHANNEL_WATER)
                .setSmallIcon(R.drawable.ic_stat_kalil)
                .setColor(context.getColor(R.color.data_water))
                .setContentTitle(
                    context.getString(
                        R.string.water_saved,
                        app.kalil.widget.num(ml),
                        app.kalil.widget.num(f.waterMl),
                        app.kalil.widget.num(f.waterGoalMl),
                    ),
                )
                .setContentIntent(open())
                .setAutoCancel(true).setOnlyAlertOnce(true).setSilent(true)
                .setTimeoutAfter(ANSWER_TIMEOUT_MS)
                .build()
            nm.notify(id, n)
        }

        private fun kg(value: Double): String =
            java.text.NumberFormat.getNumberInstance(java.util.Locale.ROOT).apply {
                maximumFractionDigits = 1
                minimumFractionDigits = 1
            }.format(value)

        private fun weighIn(): NotificationCompat.Builder {
            val input = RemoteInput.Builder(
                EXTRA_WEIGHT,
            ).setLabel(context.getString(R.string.reminder_weight_hint)).build()
            val log = NotificationCompat.Action.Builder(
                0,
                context.getString(R.string.reminder_log_weight),
                action(ACTION_WEIGHT, ReminderType.WEIGH_IN, null, mutable = true),
            )
                .addRemoteInput(input).build()
            return NotificationCompat.Builder(context, CHANNEL_WEIGH)
                .setContentTitle(context.getString(R.string.reminder_weigh_title))
                .setContentText(context.getString(R.string.reminder_weigh_text))
                .setContentIntent(open())
                .addAction(log)
        }

        private fun open(): PendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            Intent(context, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
            PendingIntent.FLAG_IMMUTABLE,
        )

        /** A-05: an unusual weigh-in reply opens the app's weight dialog, where he confirms or fixes it. */
        private fun openWeightDialog(): PendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_OPEN + 1,
            Intent(context, MainActivity::class.java).setAction(app.kalil.widget.ACTION_LOG_WEIGHT).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
            PendingIntent.FLAG_IMMUTABLE,
        )

        /** "📷 Snap" opens the camera flow for that meal. */
        private fun snap(slot: MealSlot): PendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_SNAP + slot.ordinal,
            Intent(context, MainActivity::class.java).setAction(ACTION_SNAP).putExtra(EXTRA_SLOT, slot.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun water(ml: Int) = PendingIntent.getBroadcast(
            context,
            REQUEST_WATER + ml,
            Intent(context, ReminderActionReceiver::class.java).setAction(ACTION_WATER).putExtra(EXTRA_ML, ml),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        /** RemoteInput needs a mutable PendingIntent (explicit component, so it stays safe). */
        private fun action(
            action: String,
            type: ReminderType,
            slot: MealSlot?,
            mutable: Boolean = false,
        ) = PendingIntent.getBroadcast(
            context,
            (action + type.name).hashCode(),
            Intent(context, ReminderActionReceiver::class.java).setAction(action)
                .putExtra(EXTRA_TYPE, type.name).putExtra(EXTRA_SLOT, slot?.name),
            (if (mutable) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE) or
                PendingIntent.FLAG_UPDATE_CURRENT,
        )

        companion object {
            const val CHANNEL_WATER = "water"
            const val CHANNEL_MEALS = "meals"
            const val CHANNEL_WEIGH = "weigh"
            const val ACTION_FIRE = "app.kalil.REMINDER_FIRE"
            const val ACTION_WATER = "app.kalil.REMINDER_WATER"
            const val ACTION_SNOOZE = "app.kalil.REMINDER_SNOOZE"
            const val ACTION_WEIGHT = "app.kalil.REMINDER_WEIGHT"
            private const val ANSWER_TIMEOUT_MS = 8_000L
            const val ACTION_SNAP = "app.kalil.SNAP_MEAL"
            const val EXTRA_TYPE = "type"
            const val EXTRA_SLOT = "slot"
            const val EXTRA_ML = "ml"
            const val EXTRA_WEIGHT = "weightKg"
            const val SMALL_ML = 250
            const val LARGE_ML = 500
            private const val REQUEST_BASE = 5100
            private const val DAY = 24 * 60
            private const val HOUR = 60
            private const val REQUEST_OPEN = 5200
            private const val REQUEST_SNAP = 5300
            private const val REQUEST_WATER = 6000

            fun notificationId(type: ReminderType) = REQUEST_BASE + type.ordinal

            fun slotName(slot: MealSlot) = when (slot) {
                MealSlot.BREAKFAST -> R.string.slot_breakfast
                MealSlot.LUNCH -> R.string.slot_lunch
                MealSlot.DINNER -> R.string.slot_dinner
                MealSlot.SNACK -> R.string.slot_snack
                else -> R.string.slot_other
            }
        }
    }
