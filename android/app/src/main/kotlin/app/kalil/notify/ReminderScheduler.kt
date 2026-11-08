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
import java.time.ZonedDateTime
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
        suspend fun rescheduleAll() = lock.withLock {
            val minute = minuteNow()
            for (setting in reminders.all()) {
                val fire = if (setting.enabled) next(setting, minute) else null
                if (fire == null) cancel(setting.type) else set(setting.type, fire, at(fire.minute))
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
            if (active != null && ReminderRules.shouldShow(type, slot, facts())) post(type, slot)
            ReminderLog.fired(context, type, clock.nowMillis())
            rescheduleAll()
        }

        /** "Later": once more after [ReminderRepository.SNOOZE_MIN], respecting quiet hours. */
        suspend fun snooze(type: ReminderType, slot: MealSlot?) {
            NotificationManagerCompat.from(context).cancel(notificationId(type))
            val quiet = reminders.quietHours()
            val until = ReminderRules.snoozeUntil(minuteNow(), ReminderRepository.SNOOZE_MIN, quiet)
            set(type, Fire(until, slot), at(until), snoozed = true)
        }

        suspend fun facts(): DayFacts {
            val s = clock.stamp()
            val profile = db.profileDao().get()
            val water = db.waterEntryDao().observeTotal(s.logicalDay).first()
            val counted = db.foodEntryDao().all().filter { it.deletedAt == null && it.logicalDay == s.logicalDay }
                .filter {
                    it.aiStatus == app.kalil.core.model.AiStatus.NONE ||
                        it.aiStatus == app.kalil.core.model.AiStatus.CONFIRMED
                }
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

        /** Minute of the calendar day (≥ 1440 = tomorrow) → epoch millis in the owner's zone. */
        private fun at(minute: Int): Long {
            val zone = clock.zone()
            val midnight = ZonedDateTime.ofInstant(
                Instant.ofEpochMilli(clock.nowMillis()),
                zone,
            ).toLocalDate().atStartOfDay(zone)
            return midnight.plusMinutes(minute.toLong()).toInstant().toEpochMilli()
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

        private fun cancel(type: ReminderType) = alarms.cancel(alarmIntent(type, null))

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
                .setContentTitle(context.getString(R.string.reminder_water_title))
                .setContentText(context.getString(R.string.reminder_water_text, f.waterMl, f.waterGoalMl))
                .setContentIntent(open())
                .addAction(0, context.getString(R.string.reminder_add_ml, SMALL_ML), water(SMALL_ML))
                .addAction(0, context.getString(R.string.reminder_add_ml, LARGE_ML), water(LARGE_ML))
        }

        private fun meal(slot: MealSlot): NotificationCompat.Builder = NotificationCompat.Builder(
            context,
            CHANNEL_MEALS,
        )
            .setContentTitle(context.getString(R.string.reminder_meal_title, context.getString(slotName(slot))))
            .setContentText(context.getString(R.string.reminder_meal_text))
            .setContentIntent(open())
            .addAction(0, context.getString(R.string.reminder_snap), snap(slot))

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
            const val ACTION_SNAP = "app.kalil.SNAP_MEAL"
            const val EXTRA_TYPE = "type"
            const val EXTRA_SLOT = "slot"
            const val EXTRA_ML = "ml"
            const val EXTRA_WEIGHT = "weightKg"
            const val SMALL_ML = 250
            const val LARGE_ML = 500
            private const val REQUEST_BASE = 5100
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
