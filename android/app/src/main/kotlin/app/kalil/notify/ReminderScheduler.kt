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
import app.kalil.core.reminders.FluidPace
import app.kalil.core.reminders.ReminderRules
import app.kalil.core.reminders.ReminderSchedule
import app.kalil.core.reminders.SmartReminders
import app.kalil.core.reminders.WaterPaceState
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.day.skippedWithout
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
        /** 007 T527 (A-12): "log X" = the slot's top usual-now food of his; none = the 1.5.0 favorite only. */
        private val usualNow: app.kalil.food.UsualNowSource? = null,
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
            val dayStart = clock.dayStartHour()
            return reminders.all().filter { it.enabled }.mapNotNull { s ->
                val channel = channelOf(s.type) ?: return@mapNotNull null
                // T418 (G14): water follows his pace — one alarm at the next moment he is a cup behind.
                if (s.type == ReminderType.WATER && s.pace) return@mapNotNull paceInput(s, ctx, intensity, dayStart)
                val schedule = schedule(s, intensity) ?: return@mapNotNull null
                // T418 "mute today": the next regular time after the logical day ends.
                val muted = SmartReminders.isMuted(ctx.ledger.mutedDay(channel), ctx.now, ctx.zone, dayStart)
                val from = if (muted) SmartReminders.muteEnd(ctx.now, ctx.zone, dayStart) - 1 else ctx.now
                val next = AlarmPlan.nextFire(schedule, from, ctx.zone, s.quiet)
                // G17: a catch-up only while it still matters (the meal of that missed reminder still unlogged…).
                val slot = ctx.ledger.entries[channel.name]?.scheduledAt?.let { slotAt(schedule, it, ctx.zone) }
                val holds = !muted && ReminderRules.shouldShow(s.type, slot, facts)
                ChannelInput(channel, next?.let { Due.At(it.at) }, conditionHolds = holds)
            }
        }

        /** T418 (G14): the water channel in pace mode; a catch-up only while he is still behind (G17). */
        private suspend fun paceInput(
            s: ReminderSetting,
            ctx: PlanContext,
            intensity: NotificationIntensity,
            dayStart: Int,
        ): ChannelInput {
            val pace = paceState(s, ctx.ledger, intensity)
            // Behind already (now): the alarm goes off at once — an alarm is always armed after now.
            val soonest = ctx.now + ARM_SOON_MS
            val next = SmartReminders.nextWaterNudge(pace, ctx.now, ctx.zone, dayStart)?.coerceAtLeast(soonest)
            val holds = SmartReminders.waterNudgeNow(pace, ctx.now, ctx.zone, dayStart)
            return ChannelInput(AlarmChannel.WATER, next?.let { Due.At(it) }, conditionHolds = holds)
        }

        /** Today's goal and drinks, his usual cup, the nudges and mute from the ledger (all saved state). */
        private suspend fun paceState(
            s: ReminderSetting,
            ledger: LedgerState,
            intensity: NotificationIntensity,
        ): WaterPaceState {
            val f = facts()
            val now = clock.nowMillis()
            val cups = usualCups(db, settings?.cups(), now)
            val lastDrink = db.waterEntryDao().liveSince(now - LAST_DRINK_LOOKBACK_MS)
                .map { it.loggedAt }.filter { it <= now }.maxOrNull()
            return WaterPaceState(
                goalMl = f.waterGoalMl,
                drankMl = f.waterMl,
                quiet = s.quiet,
                cupMl = cups.firstOrNull()?.ml ?: FluidPace.DEFAULT_CUP_ML,
                nudges = ledger.nudges(AlarmChannel.WATER),
                mutedDay = ledger.mutedDay(AlarmChannel.WATER),
                intensity = intensity,
                lastDrinkAt = lastDrink,
            )
        }

        private suspend fun schedule(s: ReminderSetting, intensity: NotificationIntensity): ReminderSchedule? =
            when (s.type) {
                // Meal reminders follow the owner's meal windows — minus those the evening check lists (A-6).
                ReminderType.MEAL -> ReminderSchedule.Meals(armedMealWindows())
                // DR-02: Calm / Normal space the water reminders out.
                ReminderType.WATER -> (s.schedule as? ReminderSchedule.Interval)?.let {
                    it.copy(everyMin = NotificationIntensityRules.waterIntervalMin(it.everyMin, intensity))
                } ?: s.schedule
                // T496: an untouched weigh-in follows the wake-up time.
                else -> s.effectiveSchedule
            }

        /**
         * 008 A-6: while close-day is on, a meal whose reminder would fire in the hour before it (and whose window has
         * started by then) is not armed — close-day lists that meal instead, so one evening never gets two.
         */
        private suspend fun armedMealWindows(): List<app.kalil.core.reminders.MealWindow> {
            val closeAt = reminders.closeDayMinute()
            val dayStart = clock.dayStartHour()
            return reminders.mealWindows().filterNot {
                app.kalil.core.day.CloseDay.absorbs(
                    Math.floorMod(it.endMin + ReminderRules.MEAL_GRACE_MIN, DAY),
                    it.startMin,
                    closeAt,
                    dayStart,
                )
            }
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
            show(type, slot, snoozed = ctx.snoozeExtra != null)
        }

        /** The alarm for [type] goes off now ([slot] for a meal): shown if still relevant, then everything re-arms. */
        suspend fun fire(type: ReminderType, slot: MealSlot?) {
            val channel = channelOf(type) ?: return
            val now = clock.nowMillis()
            // Without a slot the coordinator fills in a passed "Later" (T418: his own Later skips the pace spacing).
            coordinator.fireNow(channel, slot?.let { FireContext(now, now, it.name) })
        }

        private suspend fun show(type: ReminderType, slot: MealSlot?, snoozed: Boolean = false) {
            val setting = reminders.all().firstOrNull { it.type == type }?.takeIf { it.enabled } ?: return
            if (!stillWanted(setting, slot, snoozed)) return
            val pace = type == ReminderType.WATER && setting.pace
            val (b, used) = when (type) {
                ReminderType.WATER -> water()
                ReminderType.MEAL -> meal(slot ?: return) to MAX_ACTIONS
                ReminderType.WEIGH_IN -> weighIn() to 1
                else -> return
            }
            // SM-T-04: a new firing alerts (no OnlyAlertOnce); each meal has its own id, so dinner never silently
            // replaces a lunch reminder that is still in the shade. The meal reminder picks its own three (T418).
            // FT2-03 (overrides FT-10): a weigh-in tap opens the weight dialog; a meal or drinks tap opens Today, where
            // he logs. Tuning is on Later's answer ("Adjust reminders").
            val tap = if (type == ReminderType.WEIGH_IN) openWeightDialog() else open()
            b.setSmallIcon(R.drawable.ic_stat_kalil).setAutoCancel(true).setContentIntent(tap)
            if (type != ReminderType.MEAL) {
                b.addAction(0, context.getString(R.string.reminder_later), later(type, slot))
                // D4-04: "Mute today" wherever Android's three actions leave room (else it is in Later's answer).
                if (used + 1 < MAX_ACTIONS) {
                    b.addAction(0, context.getString(R.string.reminder_mute_today), action(ACTION_MUTE, type, slot))
                }
            }
            coordinator.post(kindOf(type), notificationId(type, slot)) { silent ->
                b.setSilent(silent).build()
            }
            // T583 (A-5 (3)): an attempt counts even when nothing was posted (permission, channel off, the gate's
            // Drop/Hold) — the next pace nudge follows the spacing instead of re-arming at once (K-4's loop).
            if (pace) coordinator.ledger.nudged(AlarmChannel.WATER, clock.nowMillis())
        }

        /**
         * Still worth showing now: not muted today (T418), still relevant (goal not met, meal not logged…), and for
         * water by pace still behind (G14: re-checked when it fires; a "Later" he asked for skips the spacing).
         */
        private suspend fun stillWanted(setting: ReminderSetting, slot: MealSlot?, snoozed: Boolean): Boolean {
            val channel = channelOf(setting.type) ?: return false
            val pace = setting.type == ReminderType.WATER && setting.pace
            return !coordinator.mutedToday(channel) &&
                ReminderRules.shouldShow(setting.type, slot, facts()) &&
                (!pace || paceNudgeNow(setting, snoozed))
        }

        private suspend fun paceNudgeNow(setting: ReminderSetting, snoozed: Boolean): Boolean {
            val pace = paceState(setting, coordinator.ledger.read(), coordinator.intensity())
            val (now, zone, dayStart) = Triple(clock.nowMillis(), clock.zone(), clock.dayStartHour())
            return if (snoozed) {
                SmartReminders.behindNow(pace, now, zone, dayStart)
            } else {
                SmartReminders.waterNudgeNow(pace, now, zone, dayStart)
            }
        }

        private fun later(type: ReminderType, slot: MealSlot?) = action(ACTION_SNOOZE, type, slot)

        /**
         * "Later": once more after [ReminderRepository.SNOOZE_MIN], moved past quiet hours, persisted with its
         * logical day — it survives reboots (SM-T-10) and is dropped when that day ends (SM-T-03).
         */
        suspend fun snooze(type: ReminderType, slot: MealSlot?) {
            NotificationManagerCompat.from(context).cancel(notificationId(type, slot))
            // The extra marks the firing as his "Later" (water: no slot) — it comes back even inside the pace spacing.
            coordinator.snooze(channelOf(type) ?: return, slot?.name ?: SNOOZED)
            answerSnooze(type, slot)
        }

        /** T418 "mute today": this reminder type stays quiet until the logical day ends (survives a reboot). */
        suspend fun muteToday(type: ReminderType, slot: MealSlot?) {
            NotificationManagerCompat.from(context).cancel(notificationId(type, slot))
            coordinator.muteToday(channelOf(type) ?: return)
        }

        /**
         * T418: "Later" answers in place — "back at 13:30" — with "mute today" (Android shows three actions, so this
         * is where mute lives for water and full meal reminders). Silent, and it leaves by itself.
         */
        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        private fun answerSnooze(type: ReminderType, slot: MealSlot?) {
            if (!canNotify(context)) return
            val channel = channelOf(type) ?: return
            val key = AlarmLedger.snoozeKey(channel, slot?.name ?: SNOOZED) // CR-18: this meal's own "Later"
            val until = coordinator.ledger.read().snoozes[key]?.until ?: return
            val time = java.time.Instant.ofEpochMilli(until).atZone(clock.zone()).toLocalTime()
            val b = NotificationCompat.Builder(context, channelIdOf(type))
                .setSmallIcon(R.drawable.ic_stat_kalil)
                .setContentTitle(context.getString(R.string.reminder_snoozed, "\u2068${hhmm(time)}\u2069"))
                // FT3-11: the weigh-in's answer opens the weight dialog, as the reminder itself does (FT2-03).
                .setContentIntent(if (type == ReminderType.WEIGH_IN) openWeightDialog() else open())
                .setAutoCancel(true).setOnlyAlertOnce(true).setSilent(true)
                .setTimeoutAfter(SNOOZE_ANSWER_TIMEOUT_MS)
                .addAction(0, context.getString(R.string.reminder_mute_today), action(ACTION_MUTE, type, slot))
                .addAction(0, context.getString(R.string.reminder_adjust), tune(type)) // FT2-03
            NotificationManagerCompat.from(context).notify(notificationId(type, slot), b.build())
        }

        private fun hhmm(t: java.time.LocalTime) = "%02d:%02d".format(java.util.Locale.ROOT, t.hour, t.minute)

        /**
         * T418 (B7): "כמו אתמול" / a favorite logged from the meal reminder — "✓ Saved" with Undo (נשמר · בטל), the
         * Undo carrying the row ids, so it needs nothing in memory and works once however often it is tapped.
         */
        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        suspend fun answerMeal(slot: MealSlot, ids: List<String>) {
            val nm = NotificationManagerCompat.from(context)
            val id = notificationId(ReminderType.MEAL, slot)
            if (!canNotify(context)) return nm.cancel(id)
            // 011 review R6: the Undo reverts the change that logged them (its group), never a later one.
            val group = ids.firstOrNull()?.let {
                db.changeJournalDao().createdBy(app.kalil.core.journal.JournalTables.FOOD_ENTRY, it)
            }
            val undo = undo(UNDO_FOOD, ids.joinToString(IDS_SEPARATOR), slot, group)
            val b = NotificationCompat.Builder(context, CHANNEL_MEALS)
                .setSmallIcon(R.drawable.ic_stat_kalil)
                .setContentTitle(context.getString(R.string.reminder_meal_saved, context.getString(slotName(slot))))
                .setContentIntent(open())
                .setAutoCancel(true).setOnlyAlertOnce(true).setSilent(true)
                .setTimeoutAfter(UNDO_ANSWER_TIMEOUT_MS) // CR-03 (G20): an answer with Undo stays 10 min
                .addAction(0, context.getString(R.string.action_undo), undo)
            nm.notify(id, b.build())
        }

        suspend fun facts(): DayFacts {
            val s = clock.stamp()
            val profile = db.profileDao().get()
            val water = db.waterEntryDao().observeTotal(s.logicalDay).first()
            // A meal snapped and waiting for AI is still logged — no "did you eat?" for it (QA C1-1). A planned entry
            // (later than now, G19) counts only once its time has come (B8).
            // CR-09: a caloric drink's own food (the drinks diary's latte, nothing else in it) is not a meal.
            // CR2-01: a meal's plain water never makes its meal a drink; CR2-02: the same one-item rule as Today.
            val drinkFoods = db.waterEntryDao().liveOnDay(s.logicalDay)
                .mapNotNull { app.kalil.data.repo.FoodDrinkStep.ownFoodId(it) }.toSet()
            val all = db.foodEntryDao().liveOnDays(listOf(s.logicalDay))
            val live = all.map { it.mealSlot }.toSet()
            val counted = all.filter {
                it.loggedAt <= s.epochMillis &&
                    (
                        it.id !in drinkFoods ||
                            !app.kalil.data.repo.FoodDrinkStep.drinkOnly(db.foodItemDao().forEntry(it.id))
                    )
            }
            return DayFacts(
                waterMl = water,
                waterGoalMl = profile?.waterGoalMl ?: 0,
                // 008 A-4: a meal he said he didn't eat gets no "did you eat?" either.
                loggedSlots = counted.map { it.mealSlot }.toSet() +
                    db.dayStatusDao().byDay(s.logicalDay).skippedWithout(live),
                weighedToday = db.weightEntryDao().forDay(s.logicalDay)?.takeIf { it.deletedAt == null } != null,
            )
        }

        /** The water reminder and how many actions it has so far (his cups). */
        private suspend fun water(): Pair<NotificationCompat.Builder, Int> {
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
                    cups.forEachIndexed { i, cup -> addAction(0, cupLabel(context, cup), water(cup, i, firing)) }
                } to cups.size
        }

        /** FT2-03: the reminder's own settings — Settings › Reminders ("Adjust reminders" on Later's answer). */
        private fun tune(type: ReminderType): PendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_TUNE + type.ordinal,
            app.kalil.ui.navigation.SettingsLinks.intent(context, app.kalil.ui.navigation.SettingsSection.REMINDERS),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        /**
         * T418 (US-L9, DR-B10, G25): one tap logs it — "כמו אתמול", else his favorite — or "צלם ב-Claude" (only when
         * Claude is installed), Later; at most three ([SmartReminders.mealActions]). One action id per firing.
         */
        private suspend fun meal(slot: MealSlot): NotificationCompat.Builder {
            val firing = java.util.UUID.randomUUID().toString()
            val day = clock.today()
            val yesterday = yesterdayMealIds(db, clock, slot).isNotEmpty()
            // 007 T527 (FR-M19, A-12): his usual food for this meal, else the 1.5.0 favorite — never a bank basic
            val usual = usualNow?.let { runCatching { it.mine(slot, limit = 1).firstOrNull() }.getOrNull() }
            val fallback = if (usual == null) favoriteFor(db, clock, slot) else null
            // D7-06: the rule itself lives in :core (SuggestRules.notification); here only the rows it picks from
            val pick = app.kalil.core.food.search.SuggestRules.notification(usual?.id, fallback?.id)
            val favorite = listOfNotNull(usual, fallback).firstOrNull { it.id == pick }
            val claude = app.kalil.claude.ClaudeApp.installed(context)
            val b = NotificationCompat.Builder(context, CHANNEL_MEALS)
                .setContentTitle(context.getString(R.string.reminder_meal_title, context.getString(slotName(slot))))
                .setContentText(
                    context.getString(if (claude) R.string.reminder_meal_text else R.string.reminder_meal_text_app),
                )
                .setContentIntent(open())
            SmartReminders.mealActions(yesterday, favorite != null, claude).forEach { a ->
                val (label, intent) = when (a) {
                    SmartReminders.MealAction.SAME_AS_YESTERDAY ->
                        context.getString(R.string.reminder_same_as_yesterday) to
                            quickMeal(ACTION_SAME_AS_YESTERDAY, slot, firing, day)
                    SmartReminders.MealAction.LOG_FAVORITE ->
                        context.getString(R.string.reminder_log_favorite, "\u2068${favorite?.name.orEmpty()}\u2069") to
                            quickMeal(ACTION_LOG_FAVORITE, slot, firing, day, favorite?.id)
                    SmartReminders.MealAction.SNAP_IN_CLAUDE -> context.getString(R.string.reminder_snap) to snap(slot)
                    SmartReminders.MealAction.LATER ->
                        context.getString(R.string.reminder_later) to later(ReminderType.MEAL, slot)
                    SmartReminders.MealAction.MUTE_TODAY ->
                        context.getString(R.string.reminder_mute_today) to action(ACTION_MUTE, ReminderType.MEAL, slot)
                }
                b.addAction(0, label, intent)
            }
            return b
        }

        /** T418: "כמו אתמול" / favorite for [slot]; the firing's id makes it log once (B7, NEW-13). */
        private fun quickMeal(action: String, slot: MealSlot, firing: String, day: String, foodId: String? = null) =
            PendingIntent.getBroadcast(
                context,
                REQUEST_MEAL_ACTION + slot.ordinal * 2 + if (action == ACTION_LOG_FAVORITE) 1 else 0,
                Intent(context, ReminderActionReceiver::class.java).setAction(action)
                    .putExtra(EXTRA_SLOT, slot.name).putExtra(EXTRA_ACTION_ID, firing)
                    .putExtra(EXTRA_FOOD_ID, foodId).putExtra(CloseDayPlanner.EXTRA_DAY, day), // BUG-183: its own day
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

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
            val added = app.kalil.widget.num(ml)
            val today = app.kalil.widget.num(f.waterMl)
            val goal = app.kalil.widget.num(f.waterGoalMl)
            // T414e: "✓ 200 ml coffee saved · today …" with Undo (נשמר · בטל).
            val title = if (DrinkCatalog.code(drink) == DrinkCatalog.WATER) {
                context.getString(R.string.water_saved, added, today, goal)
            } else {
                val name = context.getString(app.kalil.ui.today.drinkNameRes(drink))
                context.getString(R.string.drink_saved, added, today, goal, name)
            }
            val b = NotificationCompat.Builder(context, CHANNEL_WATER)
                .setSmallIcon(R.drawable.ic_stat_kalil)
                .setColor(context.getColor(R.color.data_water))
                .setContentTitle(title)
                .setContentIntent(open())
                .setAutoCancel(true).setOnlyAlertOnce(true).setSilent(true)
                // CR-03 (G20): with Undo it stays 10 min; a plain "saved" leaves after a few seconds (R-08).
                .setTimeoutAfter(if (entryId != null) UNDO_ANSWER_TIMEOUT_MS else ANSWER_TIMEOUT_MS)
            entryId?.let {
                // 011 review R6
                val group = db.changeJournalDao().createdBy(app.kalil.core.journal.JournalTables.WATER_ENTRY, it)
                b.addAction(0, context.getString(R.string.action_undo), undo(UNDO_WATER, it, group = group))
            }
            nm.notify(id, b.build())
        }

        /** F1-21 (D-94): a cup from the widget or the tile met a closed day — not saved; the tap opens Kalil. */
        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        fun drinkNotSaved() {
            val nm = NotificationManagerCompat.from(context)
            val id = notificationId(ReminderType.WATER)
            if (!canNotify(context)) return
            val text = context.getString(R.string.drink_not_saved_day_closed)
            val b = NotificationCompat.Builder(context, CHANNEL_WATER)
                .setSmallIcon(R.drawable.ic_stat_kalil)
                .setColor(context.getColor(R.color.data_water))
                .setContentTitle(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open())
                .setAutoCancel(true).setOnlyAlertOnce(true).setSilent(true)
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
        private fun undo(kind: String, rowId: String, slot: MealSlot? = null, group: String? = null) =
            PendingIntent.getBroadcast(
                context,
                REQUEST_UNDO + (slot?.ordinal?.plus(1) ?: 0), // one per meal: two answers never share an Undo
                Intent(context, ReminderActionReceiver::class.java).setAction(ACTION_UNDO)
                    .putExtra(EXTRA_UNDO_KIND, kind).putExtra(EXTRA_UNDO_ID, rowId).putExtra(EXTRA_SLOT, slot?.name)
                    .putExtra(app.kalil.data.journal.ChangeWriter.EXTRA_GROUP, group),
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

            /** T418: the meal reminder's one-tap logs and "mute today". */
            const val ACTION_SAME_AS_YESTERDAY = "app.kalil.REMINDER_SAME_AS_YESTERDAY"
            const val ACTION_LOG_FAVORITE = "app.kalil.REMINDER_LOG_FAVORITE"
            const val ACTION_MUTE = "app.kalil.REMINDER_MUTE"
            const val EXTRA_FOOD_ID = "foodId"
            private const val SNOOZED = "LATER"

            /** T418: food rows a notification logged ("כמו אתמול", favorite), ids joined by [IDS_SEPARATOR]. */
            const val UNDO_FOOD = "FOOD"
            const val IDS_SEPARATOR = ","
            private const val SNOOZE_ANSWER_TIMEOUT_MS = 15_000L
            private const val ARM_SOON_MS = 1_000L
            private const val LAST_DRINK_LOOKBACK_MS = 60 * 60_000L
            private const val REQUEST_MEAL_ACTION = 6100
            private const val ANSWER_TIMEOUT_MS = 8_000L

            /** CR-03 (G20): a notification answer that carries Undo stays this long. */
            const val UNDO_ANSWER_TIMEOUT_MS = 10 * 60_000L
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
            private const val REQUEST_TUNE = 6200

            /** Android shows three actions on a notification. */
            private const val MAX_ACTIONS = 3

            /** SM-T-04 (T447c): one id per type, and one per meal slot — a new meal reminder never replaces another. */
            fun notificationId(type: ReminderType, slot: MealSlot? = null) =
                if (type == ReminderType.MEAL && slot != null) {
                    MEAL_NOTIFICATION_BASE + slot.ordinal
                } else {
                    NOTIFICATION_BASE + type.ordinal
                }

            fun channelIdOf(type: ReminderType): String = when (type) {
                ReminderType.MEAL, ReminderType.CLOSE_DAY -> CHANNEL_MEALS
                ReminderType.WEIGH_IN -> CHANNEL_WEIGH
                else -> CHANNEL_WATER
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
                ReminderType.CLOSE_DAY -> NotificationKind.CLOSE_DAY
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
