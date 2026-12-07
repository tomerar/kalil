package app.kalil.notify

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.kalil.MainActivity
import app.kalil.R
import app.kalil.core.med.DoseSchedule
import app.kalil.core.med.DueDose
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTaskKind
import app.kalil.core.med.MedTasks
import app.kalil.core.med.ModuleEntry
import app.kalil.core.med.ModuleGate
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.ChannelInput
import app.kalil.core.notify.Due
import app.kalil.core.notify.NotificationGate
import app.kalil.core.notify.NotificationKind
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedTaskEntity
import app.kalil.data.entity.MedicationEntity
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import app.kalil.med.MedicationRepository
import app.kalil.med.ModuleState
import app.kalil.med.plan
import app.kalil.med.suggestSite
import app.kalil.ui.components.isolate
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * 009 T563 (FR-RX14…RX17, RX61; A-3, A-4, D-82): the one planner of the module's three channels. Nothing is armed
 * while the module is off. One alarm per channel — the earliest — and `fire` posts for every medication or task due at
 * that minute (each under its own id, plan §5). Every post is re-checked at fire (answered → nothing) and is
 * lock-screen private with a neutral public version (FR-RX16).
 */
@Singleton
class MedAlarmPlanner
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val db: KalilDatabase,
        private val clock: DayClock,
        private val local: DeviceLocalStore,
        private val coordinator: AlarmCoordinator = AlarmCoordinator.local(context, db, clock),
    ) : AlarmPlanner {
        private val repo = MedicationRepository(db, clock)
        private val reminders = ReminderRepository(db, clock)

        init {
            coordinator.attach(this)
        }

        override val channels = setOf(AlarmChannel.MED_DOSE, AlarmChannel.MED_FOLLOW_UP, AlarmChannel.MED_TASK)

        private suspend fun on() =
            ModuleGate.visible(ModuleEntry.NOTIFICATIONS, db.medSettingsDao().get()?.enabled == true)

        /** Live, not ended, reminding medications (a NONE schedule has no due). */
        private suspend fun reminding(): List<MedicationEntity> = repo.medications().filter {
            it.endedDay == null && it.reminderOn && it.schedule != MedSchedule.NONE
        }

        override suspend fun inputs(ctx: PlanContext): List<ChannelInput> {
            if (!on()) {
                cancelAll()
                return emptyList()
            }
            val meds = reminding()
            val doses = repo.doses()
            val dsh = clock.dayStartHour()
            val answered = doses.map { it.id }.toSet()
            // An answer made early (the card, another device, a restore — A-2) skips that due.
            val nextDue = meds.mapNotNull { m ->
                generateSequence(DoseSchedule.next(m.plan(), ctx.now, ctx.zone, dsh)) {
                    DoseSchedule.next(m.plan(), it.at, ctx.zone, dsh)
                }.take(LOOK_AHEAD).firstOrNull { it.id !in answered }?.at
            }.minOrNull()
            val snooze = ctx.ledger.nextSnooze(AlarmChannel.MED_DOSE)?.snooze()
            return listOf(
                ChannelInput(AlarmChannel.MED_DOSE, nextDue?.let { Due.At(it) }, snooze),
                ChannelInput(AlarmChannel.MED_FOLLOW_UP, followUp(meds, doses, ctx)?.let { Due.At(it) }),
                ChannelInput(
                    AlarmChannel.MED_TASK,
                    taskTimes(ctx.now).values.filter { it > ctx.now }.minOrNull()
                        ?.let { Due.At(it) },
                ),
            )
        }

        /** FR-RX15: the earliest „due + 2 h“ still ahead for a due with no answer and no „אחר כך“ past it (R4). */
        private suspend fun followUp(
            meds: List<MedicationEntity>,
            doses: List<MedDoseEntity>,
            ctx: PlanContext,
        ): Long? {
            val dsh = clock.dayStartHour()
            val answered = doses.map { it.id }.toSet()
            val off = repo.offRanges(repo.settings())
            val laters = laterUntil(ctx.ledger)
            return meds.flatMap { m ->
                val p = m.plan()
                listOfNotNull(
                    DoseSchedule.previous(p, ctx.now, ctx.zone, dsh),
                    DoseSchedule.next(p, ctx.now, ctx.zone, dsh),
                )
            }.filter { d -> d.id !in answered && off.none { it.contains(d.at) } }
                .map { it to it.at + DoseSchedule.FOLLOW_UP_AFTER_MIN * MINUTE }
                .filter { (d, at) -> at > ctx.now && !snoozedPast(laters, d.medicationId, at) }
                .minOfOrNull { it.second }
        }

        /** Each medication's pending „אחר כך“ (the ledger's MED_DOSE snooze with its extra `<id>:<count>`). */
        private fun laterUntil(ledger: LedgerState): Map<String, Long> =
            ledger.snoozesOf(AlarmChannel.MED_DOSE).values.mapNotNull { r ->
                r.extra?.substringBefore(':')?.let { it to r.until }
            }.toMap()

        /** FR-RX15 (R4): a „אחר כך“ that rings at or after the follow-up's time replaces it. */
        private fun snoozedPast(laters: Map<String, Long>, medicationId: String, followUpAt: Long) =
            laters[medicationId]?.let { it >= followUpAt } == true

        /** Open dated tasks with a reminder → when each rings (a „מחר“ moves it). */
        private suspend fun taskTimes(now: Long): Map<String, Long> {
            val quiet = reminders.quietHours()
            val snoozed = local.medTaskSnoozes()
            return repo.tasks().filter { it.doneAt == null && it.dueDay != null && it.remindDaysBefore != null }
                .associate { t ->
                    val at = MedTasks.reminderAt(
                        LocalDate.parse(t.dueDay),
                        t.remindDaysBefore ?: 0,
                        t.remindAtMin ?: DEFAULT_TASK_MIN,
                        clock.zone(),
                        quiet,
                    )
                    t.id to (snoozed[t.id]?.takeIf { it > at } ?: at)
                }.filterValues { it > now - DAY }
        }

        override suspend fun fire(channel: AlarmChannel, ctx: FireContext) {
            if (!on()) return
            when (channel) {
                AlarmChannel.MED_DOSE -> fireDose(ctx)
                AlarmChannel.MED_FOLLOW_UP -> fireFollowUp(ctx)
                AlarmChannel.MED_TASK -> fireTasks(ctx)
                else -> Unit
            }
        }

        /**
         * A-3: one post per medication due at the minute the alarm was armed for, and — when a „אחר כך“ came due with
         * it ([FireContext.snoozeExtra]) — that medication again (R1: a snooze never takes another one's dose away).
         */
        private suspend fun fireDose(ctx: FireContext) {
            val dsh = clock.dayStartHour()
            val zone = clock.zone()
            val snoozedId = ctx.snoozeExtra?.substringBefore(':')
            val laters = ctx.snoozeExtra?.substringAfter(':', "0")?.toIntOrNull() ?: 0
            reminding().forEach { m ->
                val snoozed = m.id == snoozedId
                val due = if (snoozed) {
                    DoseSchedule.previous(m.plan(), ctx.now, zone, dsh)
                } else {
                    DoseSchedule.dues(m.plan(), ctx.dueAt - MINUTE, ctx.dueAt + MINUTE, zone, dsh).firstOrNull()
                } ?: return@forEach
                if (unanswered(due)) postDose(m, due, followUp = false, laters = if (snoozed) laters else 0)
            }
        }

        private suspend fun fireFollowUp(ctx: FireContext) {
            val dsh = clock.dayStartHour()
            val zone = clock.zone()
            val dueAt = ctx.dueAt - DoseSchedule.FOLLOW_UP_AFTER_MIN * MINUTE
            val laters = laterUntil(coordinator.ledger.read())
            reminding().forEach { m ->
                val due = DoseSchedule.dues(m.plan(), dueAt - MINUTE, dueAt + MINUTE, zone, dsh).firstOrNull()
                    ?: return@forEach
                if (snoozedPast(laters, m.id, ctx.dueAt)) return@forEach // R4: the „אחר כך“ he asked for comes
                if (unanswered(due)) postDose(m, due, followUp = true, laters = MAX_LATER)
            }
        }

        private suspend fun unanswered(due: DueDose): Boolean {
            val row = db.medDoseDao().get(due.id)
            return row == null || row.deletedAt != null
        }

        /**
         * The tasks due at this minute. An alarm delivered late inside quiet hours (Doze, the phone off) is moved to
         * quiet end and re-armed — a task reminder is never dropped (D9-10, A-4).
         */
        private suspend fun fireTasks(ctx: FireContext) {
            val times = taskTimes(ctx.now)
            val today = clock.today()
            val zone = clock.zone()
            val quiet = reminders.quietHours()
            val inQuiet = NotificationGate.isQuiet(ctx.now, zone, quiet)
            repo.tasks().filter { t -> times[t.id]?.let { abs(it - ctx.dueAt) < MINUTE } == true }.forEach { t ->
                if (inQuiet) {
                    local.snoozeMedTask(t.id, NotificationGate.quietEnd(ctx.now, zone, quiet))
                    return@forEach
                }
                local.snoozeMedTask(t.id, null)
                val prepare = offersSummary(t, today)
                val posted = coordinator.post(NotificationKind.MED_TASK, TASK_ID, tag = taskTag(t.id)) { silent ->
                    buildTask(t, silent, today, prepare)
                }
                if (posted && prepare) repo.addSummaryOffer(taskOffer(t.id))
            }
        }

        /**
         * FR-RX46 (NC-6 (a), D9-08): „הכן סיכום“ only on the reminder the day before a follow-up or a dietitian visit,
         * once per task (`med_settings.summaryOffers`).
         */
        private suspend fun offersSummary(t: MedTaskEntity, today: String): Boolean {
            if (!ModuleGate.visible(ModuleEntry.SUMMARY_OFFER, on())) return false
            if (t.kind != MedTaskKind.FOLLOW_UP && t.kind != MedTaskKind.DIETITIAN) return false
            if (t.dueDay != LocalDate.parse(today).plusDays(1).toString()) return false
            return taskOffer(t.id) !in repo.summaryOffers()
        }

        @android.annotation.SuppressLint("MissingPermission")
        private suspend fun postDose(m: MedicationEntity, due: DueDose, followUp: Boolean, laters: Int) {
            val site = if (m.form == MedForm.INJECTION) suggestSite(m, repo.doses())?.site else null
            coordinator.post(NotificationKind.MEDICATION, doseId(m.notifSlot), ringsInQuiet = !followUp) { silent ->
                val title = if (followUp) {
                    context.getString(R.string.med_notif_follow_up, isolate(m.name))
                } else {
                    context.getString(R.string.med_notif_title)
                }
                val body = listOfNotNull("${isolate(m.name)} · ${isolate(m.doseText)}", m.instructions?.let(::isolate))
                    .joinToString("\n")
                val b = base(title, body, silent).setContentIntent(openToday())
                b.addAction(
                    0,
                    context.getString(R.string.med_action_taken),
                    MedActionReceiver.taken(context, m, due, site),
                )
                if (followUp) {
                    b.addAction(
                        0,
                        context.getString(R.string.med_action_not_now),
                        MedActionReceiver.dismiss(context, m),
                    )
                } else if (laters < MAX_LATER) {
                    b.addAction(
                        0,
                        context.getString(R.string.med_action_later),
                        MedActionReceiver.later(context, m, laters),
                    )
                }
                b.build()
            }
        }

        private fun buildTask(t: MedTaskEntity, silent: Boolean, today: String, prepare: Boolean): Notification {
            val kind = context.getString(taskKindName(t.kind))
            val name = t.title?.takeIf { it.isNotBlank() }?.let { "$kind · ${isolate(it)}" } ?: kind
            val day = t.dueDay.orEmpty()
            val text = if (day == today) {
                context.getString(R.string.med_task_today, name)
            } else {
                context.getString(R.string.med_task_on, name, day)
            }
            val b = base(context.getString(R.string.med_task_notif_title), text, silent).setContentIntent(openToday())
            b.addAction(0, context.getString(R.string.med_action_done), MedActionReceiver.taskDone(context, t.id))
            b.addAction(
                0,
                context.getString(R.string.med_action_tomorrow),
                MedActionReceiver.taskTomorrow(context, t.id),
            )
            // FR-RX46 (NC-6 (a)): the day before a follow-up or a dietitian visit, „הכן סיכום“ opens the summary.
            if (prepare) b.addAction(0, context.getString(R.string.med_task_prepare), openSummary())
            return b.build()
        }

        /**
         * FR-RX16: private on the lock screen, with a public version that says nothing. 013 A-27 (P13): both carry the
         * plain glyph, never the bubble's face.
         */
        private fun base(title: String, text: String, silent: Boolean): NotificationCompat.Builder {
            val public = NotificationCompat.Builder(context, ModuleState.CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_plain)
                .setContentTitle(context.getString(R.string.med_notif_public))
                .build()
            return NotificationCompat.Builder(context, ModuleState.CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_plain)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(public)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setSilent(silent)
        }

        private fun openToday(): PendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            Intent(context, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun openSummary(): PendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_SUMMARY,
            app.kalil.diagnostics.InternalIntents.stamp(
                context,
                app.kalil.ui.navigation.SettingsLinks.intent(
                    context,
                    app.kalil.ui.navigation.SettingsSection.MEDICATION,
                )
                    .putExtra(app.kalil.ui.navigation.SettingsLinks.EXTRA_MED_SUMMARY, true),
            ),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        /** Module off (or deleted): no module notification stays on screen. */
        fun cancelAll() {
            val nm = NotificationManagerCompat.from(context)
            for (slot in 0 until MedicationRepository.MAX_ACTIVE) {
                nm.cancel(doseId(slot))
                nm.cancel(answerId(slot))
            }
            // R3: each task's notification is its own tag under [TASK_ID].
            runCatching { nm.activeNotifications }.getOrDefault(emptyList())
                .filter { it.id == TASK_ID && it.tag?.startsWith(TASK_TAG) == true }
                .forEach { nm.cancel(it.tag, TASK_ID) }
        }

        companion object {
            private const val MINUTE = 60_000L
            private const val DAY = 24 * 60 * MINUTE
            private const val LOOK_AHEAD = 3
            const val MAX_LATER = 3
            const val LATER_MIN = 30
            const val DEFAULT_TASK_MIN = 9 * 60

            /**
             * Plan §5 (checked free in 1.7.0): 8100–8104 dose, 8110–8114 its answer, 8150 tasks — every task under its
             * own notification tag (R3: two tasks never share a notification).
             */
            const val DOSE_BASE = 8100
            const val ANSWER_BASE = 8110
            const val TASK_ID = 8150
            private const val TASK_TAG = "med-task:"
            const val REQUEST_OPEN = 8300
            const val REQUEST_SUMMARY = 8301

            fun doseId(slot: Int) = DOSE_BASE + slot

            fun answerId(slot: Int) = ANSWER_BASE + slot

            fun taskTag(id: String) = TASK_TAG + id

            fun taskOffer(id: String) = "task:$id"

            fun taskKindName(kind: app.kalil.core.med.MedTaskKind): Int = when (kind) {
                MedTaskKind.BLOOD_TEST -> R.string.med_task_BLOOD_TEST
                MedTaskKind.DIETITIAN -> R.string.med_task_DIETITIAN
                MedTaskKind.FOLLOW_UP -> R.string.med_task_FOLLOW_UP
                MedTaskKind.RENEWAL -> R.string.med_task_RENEWAL
                MedTaskKind.OTHER -> R.string.med_task_OTHER
            }

            fun siteName(site: app.kalil.core.med.InjectionSite): Int = when (site) {
                app.kalil.core.med.InjectionSite.ABDOMEN_R -> R.string.med_site_ABDOMEN_R
                app.kalil.core.med.InjectionSite.ABDOMEN_L -> R.string.med_site_ABDOMEN_L
                app.kalil.core.med.InjectionSite.THIGH_R -> R.string.med_site_THIGH_R
                app.kalil.core.med.InjectionSite.THIGH_L -> R.string.med_site_THIGH_L
                app.kalil.core.med.InjectionSite.ARM_R -> R.string.med_site_ARM_R
                app.kalil.core.med.InjectionSite.ARM_L -> R.string.med_site_ARM_L
            }
        }
    }
