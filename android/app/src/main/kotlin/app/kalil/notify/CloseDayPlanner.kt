package app.kalil.notify

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.kalil.MainActivity
import app.kalil.R
import app.kalil.core.day.CloseDay
import app.kalil.core.day.CloseDayAction
import app.kalil.core.day.CloseDayNote
import app.kalil.core.day.KnownMeal
import app.kalil.core.day.Size
import app.kalil.core.food.CopyPlan
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.AlarmPlan
import app.kalil.core.notify.ChannelInput
import app.kalil.core.notify.Due
import app.kalil.core.notify.NotificationKind
import app.kalil.core.reminders.ReminderSchedule
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.EstimateRequest
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.day.CloseDayData
import app.kalil.day.CloseDaySource
import app.kalil.day.KnownOption
import app.kalil.diagnostics.InternalIntents
import app.kalil.food.LibraryRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 008 FR-E10, FR-E11, A-6, A-9 (D-74): the evening check — the one planner of [AlarmChannel.CLOSE_DAY]. Once per
 * logical day at the close-day minute (30 min before quiet hours when the setting falls inside them), re-checked when
 * it fires: posted only while a meal is open or a photo waits and the day has no state. Its actions write through the
 * one writers and answer „נרשם · בטל“ / „סומן · בטל“ (Undo by ids or slots, nothing in memory). Any day write
 * re-checks it (the coordinator recomputes): a closed or answered day takes the notification away.
 */
@Singleton
class CloseDayPlanner
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val db: KalilDatabase,
        private val reminders: ReminderRepository,
        private val clock: DayClock,
        private val source: CloseDaySource,
        private val food: FoodRepository,
        private val days: DayStatusRepository,
        private val library: LibraryRepository,
        private val coordinator: AlarmCoordinator = AlarmCoordinator.local(context, db, clock),
    ) : AlarmPlanner {
        init {
            coordinator.attach(this)
        }

        override val channels = setOf(AlarmChannel.CLOSE_DAY)

        private suspend fun setting() = reminders.all().firstOrNull { it.type == ReminderType.CLOSE_DAY && it.enabled }

        override suspend fun inputs(ctx: PlanContext): List<ChannelInput> {
            val note = note(source.read(clock.today()))
            // Any write that answered the day (a state, nothing open or waiting) takes the question away.
            if (note == null) NotificationManagerCompat.from(context).cancel(ID)
            val s = setting() ?: return emptyList()
            val at = reminders.closeDayMinute() ?: return emptyList()
            val next = AlarmPlan.nextFire(ReminderSchedule.Daily(at), ctx.now, ctx.zone, s.quiet)
            return listOf(
                ChannelInput(
                    AlarmChannel.CLOSE_DAY,
                    next?.let { Due.At(it.at) },
                    conditionHolds =
                        note != null,
                ),
            )
        }

        override suspend fun fire(channel: AlarmChannel, ctx: FireContext) {
            show()
        }

        /** Posts the evening check now if it still matters (G17: re-checked at fire). True = posted. */
        suspend fun show(): Boolean {
            setting() ?: return false
            val data = source.read(clock.today())
            val note = note(data) ?: return false
            val posted = coordinator.post(NotificationKind.CLOSE_DAY, ID) { silent -> build(data, note, silent) }
            if (posted) coordinator.ledger.nudged(AlarmChannel.CLOSE_DAY, clock.nowMillis())
            return posted
        }

        private fun note(d: CloseDayData): CloseDayNote? = CloseDay.notification(
            d.reading.open,
            d.pending.size,
            d.reading.state != null,
            d.open.singleOrNull()?.known?.let { k ->
                when (k) {
                    is KnownOption.Yesterday -> KnownMeal.Yesterday(k.kcal)
                    is KnownOption.Usual -> KnownMeal.Usual(k.foodId)
                }
            },
        )

        private fun build(d: CloseDayData, note: CloseDayNote, silent: Boolean): android.app.Notification {
            val firing = UUID.randomUUID().toString()
            val slot = d.open.singleOrNull()?.slot
            val b = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_MEALS)
                .setSmallIcon(R.drawable.ic_stat_kalil)
                .setContentTitle(context.getString(R.string.close_day_notification_title))
                .setContentText(summary(d))
                .setContentIntent(openSheet(d.day))
                .setAutoCancel(true)
                .setSilent(silent)
            // F1-22 (H2-7, H5-4): each action carries the day it asks about (a tap after 04:00 is still that day).
            val act = { name: String, s: MealSlot? -> action(name, s, firing, d.day) }
            note.actions.forEach { a ->
                val (label, intent) = when (a) {
                    CloseDayAction.KNOWN -> knownLabel(d) to act(ACTION_KNOWN, slot)
                    CloseDayAction.ESTIMATE_REGULAR ->
                        context.getString(R.string.close_day_action_regular) to act(ACTION_REGULAR, slot)
                    CloseDayAction.SKIP_ONE ->
                        context.getString(R.string.close_day_didnt_eat) to act(ACTION_SKIP, slot)
                    CloseDayAction.OPEN_SHEET -> context.getString(R.string.close_day_title_today) to openSheet(d.day)
                    CloseDayAction.SKIP_ALL ->
                        context.getString(R.string.close_day_action_skip_rest) to act(ACTION_SKIP_ALL, null)
                    CloseDayAction.LATER -> context.getString(R.string.reminder_later) to
                        act(ACTION_LATER, null)
                }
                b.addAction(0, label, intent)
            }
            return b.build()
        }

        /** „חסר: צהריים, ערב · תמונה אחת ממתינה“. */
        private fun summary(d: CloseDayData): String = buildList {
            if (d.open.isNotEmpty()) {
                val names = d.open.joinToString(", ") { context.getString(ReminderScheduler.slotName(it.slot)) }
                add(context.getString(R.string.close_day_missing, names))
            }
            if (d.pending.isNotEmpty()) {
                add(context.resources.getQuantityString(R.plurals.close_day_photos, d.pending.size, d.pending.size))
            }
        }.joinToString(" · ")

        private fun knownLabel(d: CloseDayData): String = when (val k = d.open.singleOrNull()?.known) {
            is KnownOption.Yesterday -> context.getString(
                R.string.close_day_same_yesterday,
                app.kalil.widget.num(k.kcal),
            )
            is KnownOption.Usual -> context.getString(
                R.string.close_day_usual,
                app.kalil.ui.components.isolate(k.name),
                app.kalil.widget.num(k.kcal),
            )
            null -> ""
        }

        // ---- the actions (ReminderActionReceiver) -------------------------------------------------------------------

        /**
         * A tap on one of the question's actions, or on the answer's Undo. F1-22: on the day the question was posted
         * for ([EXTRA_DAY]; a question posted before 1.9.1 has none: today).
         */
        suspend fun handle(intent: Intent) {
            val firing = intent.getStringExtra(ReminderScheduler.EXTRA_ACTION_ID).orEmpty()
            val slot = intent.getStringExtra(ReminderScheduler.EXTRA_SLOT)
                ?.let { s -> MealSlot.entries.firstOrNull { it.name == s } }
            val day = intent.getStringExtra(EXTRA_DAY)
            when (intent.action) {
                ACTION_KNOWN -> slot?.let { known(it, firing, day) }
                ACTION_REGULAR -> slot?.let { regular(it, firing, day) }
                ACTION_SKIP -> slot?.let { skip(it, day) }
                ACTION_SKIP_ALL -> skip(null, day)
                ACTION_LATER -> later()
                ACTION_UNDO -> undo(intent)
            }
        }

        /** FR-E10: the known meal for the one open [slot], once per firing; the answer carries its ids. */
        suspend fun known(slot: MealSlot, firing: String, onDay: String? = null) {
            val day = onDay ?: clock.today()
            val option = source.read(day).open.firstOrNull { it.slot == slot }?.known ?: return cancel()
            val ids = when (option) {
                is KnownOption.Yesterday ->
                    food.copyOnce(
                        firing,
                        option.entryIds,
                        CopyPlan.Target(LocalDate.parse(day), slot, at = source.eatenAt(day, slot)),
                    )?.newIds
                is KnownOption.Usual -> {
                    val id = idFor(firing)
                    val out = library.quickLog(
                        option.foodId,
                        slot,
                        entryId = id,
                        day = day,
                        eatenAt = source.eatenAt(day, slot),
                    )
                    listOf(id).takeIf { out is LogOutcome.Logged }
                }
            }.orEmpty()
            if (ids.isNotEmpty()) {
                answer(context.getString(R.string.snack_close_logged, meal(slot)), undoFood(ids, createdBy(ids)), day)
            }
        }

        /** „בערך: רגילה“: his regular size for [slot] as an estimate (A-2: at the window's middle), once per firing. */
        suspend fun regular(slot: MealSlot, firing: String, onDay: String? = null) {
            val day = onDay ?: clock.today()
            val chip = source.read(day).open.firstOrNull { it.slot == slot }?.sizes
                ?.firstOrNull { it.size == Size.REGULAR } ?: return cancel()
            val name = context.getString(
                R.string.estimate_name,
                meal(slot),
                context.getString(R.string.size_regular_word),
            )
            val out = food.logEstimate(
                EstimateRequest(
                    slot,
                    chip.kcal.toDouble(),
                    name,
                    day = day,
                    eatenAt = source.eatenAt(day, slot),
                    entryId = idFor(firing),
                ),
            )
            if (out is LogOutcome.Logged) {
                val text = context.getString(
                    R.string.snack_close_logged_size,
                    meal(slot),
                    context.getString(R.string.size_regular),
                )
                answer(text, undoFood(listOf(out.entryId), createdBy(listOf(out.entryId))), day)
            }
        }

        /** „לא אכלתי“ (one meal) or „לא אכלתי יותר“ (every open meal; photos stay pending). Undo = unskip those. */
        suspend fun skip(slot: MealSlot?, onDay: String? = null) {
            val day = onDay ?: clock.today()
            val open = source.read(day).open.map { it.slot }
            val slots = (slot?.let { setOf(it) } ?: open.toSet()).intersect(open.toSet())
            if (slots.isEmpty()) return cancel()
            val (_, group) = food.changes.changeWithGroup { days.skip(day, slots) }
            answer(
                context.getString(R.string.snack_close_skipped, slots.joinToString(", ") { meal(it) }),
                undoSkip(day, slots, group),
                day,
            )
        }

        /** „אחר כך“: once more in 30 min on the same logical day (the gate's snooze, SM-T-03). */
        suspend fun later() {
            NotificationManagerCompat.from(context).cancel(ID)
            coordinator.snooze(AlarmChannel.CLOSE_DAY, minutes = CloseDay.LATER_MIN)
        }

        /** B7: the inverse of what an answer wrote — idempotent. */
        suspend fun undo(intent: Intent) {
            val ids = intent.getStringExtra(EXTRA_IDS)?.split(SEPARATOR)?.filter { it.isNotBlank() }.orEmpty()
            val day = intent.getStringExtra(EXTRA_DAY)
            val slots = intent.getStringExtra(EXTRA_SLOTS)?.split(SEPARATOR)
                ?.mapNotNull { n -> MealSlot.entries.firstOrNull { it.name == n } }?.toSet().orEmpty()
            // 011 review R6: the change the answer made is reverted (never a later one); an answer posted before 1.9
            // carries no group and takes the old inverse.
            food.changes.undoNotification(intent.getStringExtra(app.kalil.data.journal.ChangeWriter.EXTRA_GROUP)) {
                if (ids.isNotEmpty()) food.undo(app.kalil.food.UndoEvent.Copied(ids))
                if (day != null && slots.isNotEmpty()) days.unskip(day, slots)
            }
            NotificationManagerCompat.from(context).cancel(ANSWER_ID)
            coordinator.recompute()
        }

        private fun cancel() = NotificationManagerCompat.from(context).cancel(ID)

        private fun meal(slot: MealSlot) = context.getString(ReminderScheduler.slotName(slot))

        private fun idFor(firing: String) = UUID.nameUUIDFromBytes("close-day:$firing".toByteArray()).toString()

        /** The answer replaces the question (its own id: a re-check that cancels the question keeps the Undo). */
        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        private fun answer(text: String, undo: PendingIntent, day: String) {
            val nm = NotificationManagerCompat.from(context)
            nm.cancel(ID)
            if (!canNotify(context)) return
            val b = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_MEALS)
                .setSmallIcon(R.drawable.ic_stat_kalil)
                .setContentTitle(text)
                .setContentIntent(openSheet(day))
                .setAutoCancel(true).setOnlyAlertOnce(true).setSilent(true)
                .setTimeoutAfter(ReminderScheduler.UNDO_ANSWER_TIMEOUT_MS)
                .addAction(0, context.getString(R.string.action_undo), undo)
            nm.notify(ANSWER_ID, b.build())
        }

        private suspend fun createdBy(ids: List<String>) =
            ids.firstOrNull()?.let { food.changes.createdBy(app.kalil.core.journal.JournalTables.FOOD_ENTRY, it) }

        private fun undoFood(ids: List<String>, group: String?) = undoIntent(
            Intent().putExtra(EXTRA_IDS, ids.joinToString(SEPARATOR))
                .putExtra(app.kalil.data.journal.ChangeWriter.EXTRA_GROUP, group),
        )

        private fun undoSkip(day: String, slots: Set<MealSlot>, group: String?) = undoIntent(
            Intent().putExtra(EXTRA_DAY, day).putExtra(EXTRA_SLOTS, slots.joinToString(SEPARATOR) { it.name })
                .putExtra(app.kalil.data.journal.ChangeWriter.EXTRA_GROUP, group),
        )

        private fun undoIntent(extras: Intent) = PendingIntent.getBroadcast(
            context,
            REQUEST_UNDO,
            Intent(context, ReminderActionReceiver::class.java).setAction(ACTION_UNDO).putExtras(extras),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun action(action: String, slot: MealSlot?, firing: String, day: String) = PendingIntent.getBroadcast(
            context,
            REQUEST_ACTION + ACTIONS.indexOf(action),
            Intent(context, ReminderActionReceiver::class.java).setAction(action)
                .putExtra(ReminderScheduler.EXTRA_SLOT, slot?.name)
                .putExtra(EXTRA_DAY, day)
                .putExtra(ReminderScheduler.EXTRA_ACTION_ID, firing),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        /** FR-E04: a tap (or „לסגור את היום“) opens Today with the sheet for [day]. */
        private fun openSheet(day: String): PendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            InternalIntents.stamp(
                context,
                Intent(context, MainActivity::class.java).setAction(ACTION_OPEN).putExtra(EXTRA_DAY, day),
            )
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        companion object {
            const val ACTION_OPEN = "app.kalil.CLOSE_DAY"
            const val ACTION_KNOWN = "app.kalil.CLOSE_DAY_KNOWN"
            const val ACTION_REGULAR = "app.kalil.CLOSE_DAY_REGULAR"
            const val ACTION_SKIP = "app.kalil.CLOSE_DAY_SKIP"
            const val ACTION_SKIP_ALL = "app.kalil.CLOSE_DAY_SKIP_ALL"
            const val ACTION_LATER = "app.kalil.CLOSE_DAY_LATER"
            const val ACTION_UNDO = "app.kalil.CLOSE_DAY_UNDO"
            val ACTIONS = listOf(ACTION_KNOWN, ACTION_REGULAR, ACTION_SKIP, ACTION_SKIP_ALL, ACTION_LATER)
            const val EXTRA_DAY = "day"
            const val EXTRA_IDS = "ids"
            const val EXTRA_SLOTS = "slots"
            private const val SEPARATOR = ","

            /** The question and its answer (separate ids, so a re-check never takes the Undo away). */
            val ID = ReminderScheduler.notificationId(ReminderType.CLOSE_DAY)
            const val ANSWER_ID = 5160
            private const val REQUEST_ACTION = 6300
            private const val REQUEST_UNDO = 6320
            private const val REQUEST_OPEN = 6330

            /** BUG-182 (FR-L52, A-21): the sheet's day only from Kalil's own notification, and only a real date. */
            fun requestedDay(context: Context, intent: Intent): String? =
                validDay(intent.getStringExtra(EXTRA_DAY))?.takeIf { InternalIntents.trusted(context, intent) }

            fun validDay(day: String?): String? = day?.takeIf { runCatching { LocalDate.parse(it) }.isSuccess }
        }
    }
