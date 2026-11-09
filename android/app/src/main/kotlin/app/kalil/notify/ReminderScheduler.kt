package app.kalil.notify

import android.Manifest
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
import app.kalil.core.food.DrinkCatalog
import app.kalil.core.model.MealSlot
import app.kalil.core.model.NotificationIntensity
import app.kalil.core.model.ReminderType
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.AlarmPlan
import app.kalil.core.notify.ChannelInput
import app.kalil.core.notify.Due
import app.kalil.core.notify.NotificationIntensityRules
import app.kalil.core.notify.NotificationKind
import app.kalil.core.reminders.DayFacts
import app.kalil.core.reminders.ReminderRules
import app.kalil.core.reminders.ReminderSchedule
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId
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
 * Habit reminders (T063, US3) — a pure planner since T446b: for water, meals and the weigh-in it says when each
 * should go off next from saved state ([AlarmPlan.nextFire], quiet hours skipped, water spaced by intensity —
 * DR-02); [AlarmCoordinator] arms them. When one goes off it is shown only if still relevant (goal met / meal
 * logged → skip), and only through the gate (T447a). Habit reminders are never counted against Claude's limit.
 */
@Singleton
class ReminderScheduler
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val db: KalilDatabase,
        private val reminders: ReminderRepository,
        private val clock: DayClock,
        private val coordinator: AlarmCoordinator = AlarmCoordinator.local(context, db, clock),
        /** T414e: his cups (the usual two are the actions); none = the default cups (a scheduler built in a test). */
        private val settings: app.kalil.data.settings.SettingsStore? = null,
    ) : AlarmPlanner {
        init {
            coordinator.attach(this)
        }

        override val channels = setOf(AlarmChannel.WATER, AlarmChannel.MEAL, AlarmChannel.WEIGH_IN)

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

        /** Re-arms every alarm from saved state (settings changed, app start…). */
        suspend fun rescheduleAll() = coordinator.recompute()

        /** A type that is off has no input at all, so its alarm and any "Later" are cancelled. */
        override suspend fun inputs(ctx: PlanContext): List<ChannelInput> {
            val facts = facts()
            val intensity = coordinator.intensity()
            return reminders.all().filter { it.enabled }.mapNotNull { s ->
                val schedule = schedule(s, intensity) ?: return@mapNotNull null
                val channel = channelOf(s.type) ?: return@mapNotNull null
                val next = AlarmPlan.nextFire(schedule, ctx.now, ctx.zone, s.quiet)
                // G17: a catch-up only while it still matters (the meal of that missed reminder still unlogged…).
                val slot = ctx.ledger.entries[channel.name]?.scheduledAt?.let { slotAt(schedule, it, ctx.zone) }
                val holds = ReminderRules.shouldShow(s.type, slot, facts)
                ChannelInput(channel, next?.let { Due.At(it.at) }, conditionHolds = holds)
            }
        }

        private suspend fun schedule(s: ReminderSetting, intensity: NotificationIntensity): ReminderSchedule? =
            when (s.type) {
                // Meal reminders follow the owner's meal windows.
                ReminderType.MEAL -> ReminderSchedule.Meals(reminders.mealWindows())
                // DR-02: Calm / Normal space the water reminders out.
                ReminderType.WATER -> (s.schedule as? ReminderSchedule.Interval)?.let {
                    it.copy(everyMin = NotificationIntensityRules.waterIntervalMin(it.everyMin, intensity))
                } ?: s.schedule
                else -> s.schedule
            }

        /** Which meal a reminder due at [at] was for (the slot isn't stored: it follows from the windows). */
        private fun slotAt(schedule: ReminderSchedule, at: Long, zone: ZoneId): MealSlot? {
            val meals = schedule as? ReminderSchedule.Meals ?: return null
            val local = Instant.ofEpochMilli(at).atZone(zone)
            val minute = local.hour * HOUR + local.minute
            return meals.windows.firstOrNull { Math.floorMod(it.endMin + ReminderRules.MEAL_GRACE_MIN, DAY) == minute }
                ?.slot
        }

        override suspend fun fire(channel: AlarmChannel, ctx: FireContext) {
            val type = typeOf(channel) ?: return
            val slot = if (type == ReminderType.MEAL) {
                ctx.snoozeExtra?.let { e -> MealSlot.entries.firstOrNull { it.name == e } }
                    ?: slotAt(ReminderSchedule.Meals(reminders.mealWindows()), ctx.dueAt, clock.zone())
            } else {
                null
            }
            show(type, slot)
        }

        /** The alarm for [type] goes off now ([slot] for a meal): shown if still relevant, then everything re-arms. */
        suspend fun fire(type: ReminderType, slot: MealSlot?) {
            val channel = channelOf(type) ?: return
            val now = clock.nowMillis()
            coordinator.fireNow(channel, FireContext(now, now, slot?.name))
        }

        private suspend fun show(type: ReminderType, slot: MealSlot?) {
            reminders.all().firstOrNull { it.type == type }?.takeIf { it.enabled } ?: return
            if (!ReminderRules.shouldShow(type, slot, facts())) return
            val b = when (type) {
                ReminderType.WATER -> water()
                ReminderType.MEAL -> meal(slot ?: return)
                ReminderType.WEIGH_IN -> weighIn()
                else -> return
            }
            // SM-T-04: a new firing alerts (no OnlyAlertOnce); each meal has its own id, so dinner never silently
            // replaces a lunch reminder that is still in the shade.
            b.setSmallIcon(R.drawable.ic_stat_kalil).setAutoCancel(true)
                .addAction(0, context.getString(R.string.reminder_later), action(ACTION_SNOOZE, type, slot))
            coordinator.post(kindOf(type), notificationId(type, slot)) { silent -> b.setSilent(silent).build() }
        }

        /**
         * "Later": once more after [ReminderRepository.SNOOZE_MIN], moved past quiet hours, persisted with its
         * logical day — it survives reboots (SM-T-10) and is dropped when that day ends (SM-T-03).
         */
        suspend fun snooze(type: ReminderType, slot: MealSlot?) {
            NotificationManagerCompat.from(context).cancel(notificationId(type, slot))
            coordinator.snooze(channelOf(type) ?: return, slot?.name)
        }

        suspend fun facts(): DayFacts {
            val s = clock.stamp()
            val profile = db.profileDao().get()
            val water = db.waterEntryDao().observeTotal(s.logicalDay).first()
            // A meal snapped and waiting for AI is still logged — no "did you eat?" for it (QA C1-1). A planned entry
            // (later than now, G19) counts only once its time has come (B8).
            val counted = db.foodEntryDao().all().filter {
                it.deletedAt == null && it.logicalDay == s.logicalDay && it.loggedAt <= s.epochMillis
            }
            return DayFacts(
                waterMl = water,
                waterGoalMl = profile?.waterGoalMl ?: 0,
                loggedSlots = counted.map { it.mealSlot }.toSet(),
                weighedToday = db.weightEntryDao().forDay(s.logicalDay)?.takeIf { it.deletedAt == null } != null,
            )
        }

        private suspend fun water(): NotificationCompat.Builder {
            val f = facts()
            // NEW-13: one id per firing in both actions — the first cup tapped saves, a repeat adds nothing.
            val firing = java.util.UUID.randomUUID().toString()
            // T414e (US-L7): his two most-used cups as the one-tap actions.
            val cups = usualCups(db, settings?.cups(), clock.nowMillis())
            return NotificationCompat.Builder(context, CHANNEL_WATER)
                // 002 T226: water accent + today's progress (the text already says "1,250 / 2,500 ml").
                .setColor(context.getColor(R.color.data_water))
                .apply {
                    if (f.waterGoalMl > 0) setProgress(f.waterGoalMl, f.waterMl.coerceIn(0, f.waterGoalMl), false)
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
                .apply {
                    cups.forEachIndexed { i, cup -> addAction(0, cupLabel(cup), water(cup, i, firing)) }
                }
        }

        /** "+250 ml" for water; "Coffee +200 ml" for any other drink (his own cup name first). */
        private fun cupLabel(cup: app.kalil.core.food.Cup): String = if (cup.drink == DrinkCatalog.WATER &&
            cup.name.isBlank()
        ) {
            context.getString(R.string.reminder_add_ml, app.kalil.widget.num(cup.ml))
        } else {
            val name = cup.name.ifBlank { context.getString(app.kalil.ui.today.drinkNameRes(cup.drink)) }
            context.getString(R.string.reminder_add_cup, app.kalil.widget.num(cup.ml), name)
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
         * or why it wasn't saved, with the reply box again. An in-place update: OnlyAlertOnce, silent.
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

        /**
         * The +250/+500 action says what it saved and where today stands, then leaves by itself (re-audit R-08). Its
         * Undo carries the row id and kind (B7): the receiver reverses exactly that entry, even after process death.
         */
        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        suspend fun answerWater(ml: Int, entryId: String? = null, drink: String = DrinkCatalog.WATER) {
            val nm = NotificationManagerCompat.from(context)
            val id = notificationId(ReminderType.WATER)
            if (!canNotify(context)) return nm.cancel(id)
            val f = facts()
            val numbers = arrayOf(
                app.kalil.widget.num(ml),
                app.kalil.widget.num(f.waterMl),
                app.kalil.widget.num(f.waterGoalMl),
            )
            // T414e: "✓ 200 ml coffee saved · today …" with Undo (נשמר · בטל).
            val title = if (DrinkCatalog.code(drink) == DrinkCatalog.WATER) {
                context.getString(R.string.water_saved, *numbers)
            } else {
                val name = context.getString(app.kalil.ui.today.drinkNameRes(drink))
                context.getString(R.string.drink_saved, *numbers, name)
            }
            val b = NotificationCompat.Builder(context, CHANNEL_WATER)
                .setSmallIcon(R.drawable.ic_stat_kalil)
                .setColor(context.getColor(R.color.data_water))
                .setContentTitle(title)
                .setContentIntent(open())
                .setAutoCancel(true).setOnlyAlertOnce(true).setSilent(true)
                .setTimeoutAfter(ANSWER_TIMEOUT_MS)
            entryId?.let { b.addAction(0, context.getString(R.string.action_undo), undo(UNDO_WATER, it)) }
            nm.notify(id, b.build())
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

        private fun water(cup: app.kalil.core.food.Cup, index: Int, firing: String) = PendingIntent.getBroadcast(
            context,
            REQUEST_WATER + index,
            Intent(context, ReminderActionReceiver::class.java).setAction(ACTION_WATER).putExtra(EXTRA_ML, cup.ml)
                .putExtra(EXTRA_DRINK, cup.drink).putExtra(EXTRA_ACTION_ID, firing),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        /** B7: the row and its kind travel in the intent — the inverse needs nothing in memory. */
        private fun undo(kind: String, rowId: String) = PendingIntent.getBroadcast(
            context,
            REQUEST_UNDO,
            Intent(context, ReminderActionReceiver::class.java).setAction(ACTION_UNDO)
                .putExtra(EXTRA_UNDO_KIND, kind).putExtra(EXTRA_UNDO_ID, rowId),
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
            (action + type.name + slot?.name.orEmpty()).hashCode(),
            Intent(context, ReminderActionReceiver::class.java).setAction(action)
                .putExtra(EXTRA_TYPE, type.name).putExtra(EXTRA_SLOT, slot?.name),
            (if (mutable) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE) or
                PendingIntent.FLAG_UPDATE_CURRENT,
        )

        companion object {
            const val CHANNEL_WATER = "water"
            const val CHANNEL_MEALS = "meals"
            const val CHANNEL_WEIGH = "weigh"
            const val ACTION_WATER = "app.kalil.REMINDER_WATER"
            const val ACTION_SNOOZE = "app.kalil.REMINDER_SNOOZE"
            const val ACTION_WEIGHT = "app.kalil.REMINDER_WEIGHT"
            const val ACTION_UNDO = "app.kalil.REMINDER_UNDO"
            private const val ANSWER_TIMEOUT_MS = 8_000L
            const val ACTION_SNAP = "app.kalil.SNAP_MEAL"
            const val EXTRA_TYPE = "type"
            const val EXTRA_SLOT = "slot"
            const val EXTRA_ML = "ml"

            /** T414e: the cup's drink code (absent = water, as 1.3's +250 / +500 and the fasting card's +250). */
            const val EXTRA_DRINK = "drink"
            const val EXTRA_WEIGHT = "weightKg"
            const val EXTRA_UNDO_KIND = "undoKind"
            const val EXTRA_UNDO_ID = "undoId"

            /** NEW-13: the reminder firing a +250 / +500 action belongs to (water is added once per firing). */
            const val EXTRA_ACTION_ID = "actionId"
            const val UNDO_WATER = "WATER"
            const val SMALL_ML = 250
            const val LARGE_ML = 500
            private const val NOTIFICATION_BASE = 5100
            private const val MEAL_NOTIFICATION_BASE = 5150
            private const val DAY = 24 * 60
            private const val HOUR = 60
            private const val REQUEST_OPEN = 5200
            private const val REQUEST_SNAP = 5300
            private const val REQUEST_UNDO = 5400
            private const val REQUEST_WATER = 6000

            /** SM-T-04 (T447c): one id per type, and one per meal slot — a new meal reminder never replaces another. */
            fun notificationId(type: ReminderType, slot: MealSlot? = null) =
                if (type == ReminderType.MEAL && slot != null) {
                    MEAL_NOTIFICATION_BASE + slot.ordinal
                } else {
                    NOTIFICATION_BASE + type.ordinal
                }

            fun channelOf(type: ReminderType): AlarmChannel? = when (type) {
                ReminderType.WATER -> AlarmChannel.WATER
                ReminderType.MEAL -> AlarmChannel.MEAL
                ReminderType.WEIGH_IN -> AlarmChannel.WEIGH_IN
                else -> null
            }

            fun typeOf(channel: AlarmChannel): ReminderType? = when (channel) {
                AlarmChannel.WATER -> ReminderType.WATER
                AlarmChannel.MEAL -> ReminderType.MEAL
                AlarmChannel.WEIGH_IN -> ReminderType.WEIGH_IN
                else -> null
            }

            fun kindOf(type: ReminderType): NotificationKind = when (type) {
                ReminderType.MEAL -> NotificationKind.MEAL
                ReminderType.WEIGH_IN -> NotificationKind.WEIGH_IN
                ReminderType.WORKOUT, ReminderType.WALK -> NotificationKind.MOVEMENT
                ReminderType.WATER -> NotificationKind.WATER
            }

            fun slotName(slot: MealSlot) = when (slot) {
                MealSlot.BREAKFAST -> R.string.slot_breakfast
                MealSlot.LUNCH -> R.string.slot_lunch
                MealSlot.DINNER -> R.string.slot_dinner
                MealSlot.SNACK -> R.string.slot_snack
                else -> R.string.slot_other
            }
        }
    }
