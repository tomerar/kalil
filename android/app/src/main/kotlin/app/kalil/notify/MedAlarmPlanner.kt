package app.kalil.notify

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.kalil.R
import app.kalil.core.med.DueDose
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedReminderInput
import app.kalil.core.med.MedReminderPlan
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTaskKind
import app.kalil.core.med.MedTasks
import app.kalil.core.med.MedWeek
import app.kalil.core.med.ModuleEntry
import app.kalil.core.med.ModuleGate
import app.kalil.core.med.PlannedReminder
import app.kalil.core.med.ReminderKind
import app.kalil.core.med.Supply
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
import app.kalil.med.doseOn
import app.kalil.med.mark
import app.kalil.med.plan
import app.kalil.med.schedules
import app.kalil.med.suggestSite
import app.kalil.ui.components.isolate
import app.kalil.ui.navigation.MedLinks
import app.kalil.ui.navigation.MedTarget
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * 009 T563 + 016 T728 (FR-MA50…MA60, A-10, A-11, A-24…A-26; plan §5): the one planner of the module's four channels.
 * Nothing is armed while the module is off. The plan itself is `:core` [MedReminderPlan] — per reminding medication
 * the evening-before notice (quiet channel, silent), the dose (rings in quiet hours, D-82) and at most one follow-up
 * (same id, replaces the dose; never at or after 22:00, before the morning edge or inside quiet hours). One alarm per
 * channel — the earliest — and `fire` posts every reminder planned for that minute, re-checked at fire (answered or
 * past its asking time → nothing). Every post is lock-screen private with a neutral public version, and stays off a
 * paired watch (A-20).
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

        override val channels =
            setOf(AlarmChannel.MED_DOSE, AlarmChannel.MED_FOLLOW_UP, AlarmChannel.MED_EVE, AlarmChannel.MED_TASK)

        private suspend fun on() =
            ModuleGate.visible(ModuleEntry.NOTIFICATIONS, db.medSettingsDao().get()?.enabled == true)

        /** Live, not ended, reminding medications (a NONE schedule has no due). */
        private suspend fun reminding(): List<MedicationEntity> = repo.medications().filter {
            it.endedDay == null && it.reminderOn && it.schedule != MedSchedule.NONE
        }

        /** The `:core` plan as of [now] for every reminding medication. */
        private suspend fun planAt(now: Long, meds: List<MedicationEntity>): List<PlannedReminder> =
            MedReminderPlan.plan(
                meds.map { MedReminderInput(it.plan(), it.schedules(), it.reminderOn, it.eveOn, it.eveMin) },
                repo.doses().map { it.mark() },
                repo.offRanges(repo.settings()),
                reminders.quietHours(),
                now,
                clock.zone(),
                clock.dayStartHour(),
            )

        override suspend fun inputs(ctx: PlanContext): List<ChannelInput> {
            if (!on()) {
                cancelAll()
                return emptyList()
            }
            upgradeOnce()
            val plan = planAt(ctx.now, reminding())

            fun first(kind: ReminderKind) =
                plan.filter { it.kind == kind && it.at > ctx.now }.minOfOrNull { it.at }?.let { Due.At(it) }
            // A-11: no MED_DOSE snooze any more — „אחר כך“ only cancels; the follow-up is the one second ring.
            return listOf(
                ChannelInput(AlarmChannel.MED_DOSE, first(ReminderKind.DOSE)),
                ChannelInput(AlarmChannel.MED_FOLLOW_UP, first(ReminderKind.FOLLOW)),
                ChannelInput(AlarmChannel.MED_EVE, first(ReminderKind.EVE)),
                ChannelInput(
                    AlarmChannel.MED_TASK,
                    taskTimes(ctx.now).values.filter { it > ctx.now }.minOrNull()
                        ?.let { Due.At(it) },
                ),
            )
        }

        /**
         * Plan §5.5 (A-11, risk R89): once, on the first plan of 1.9.7 — the 1.9.6 „אחר כך“ snoozes leave the ledger
         * and every dose, evening and answer notification is cleared; the plan then re-arms what is still due.
         */
        private fun upgradeOnce() {
            if (coordinator.ledger.read().medPlan >= MED_PLAN_VERSION) return
            coordinator.ledger.update { s ->
                s.copy(
                    snoozes = s.snoozes.filterKeys {
                        AlarmLedger.snoozeChannel(it) != AlarmChannel.MED_DOSE.name
                    },
                    medPlan = MED_PLAN_VERSION,
                )
            }
            val nm = NotificationManagerCompat.from(context)
            for (slot in 0 until MedicationRepository.MAX_ACTIVE) {
                nm.cancel(doseId(slot))
                nm.cancel(eveId(slot))
                nm.cancel(answerId(slot))
            }
        }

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
                AlarmChannel.MED_DOSE -> fireReminders(ReminderKind.DOSE, ctx)
                AlarmChannel.MED_FOLLOW_UP -> fireReminders(ReminderKind.FOLLOW, ctx)
                AlarmChannel.MED_EVE -> fireReminders(ReminderKind.EVE, ctx)
                AlarmChannel.MED_TASK -> fireTasks(ctx)
                else -> Unit
            }
        }

        /**
         * A-3: one post per medication planned at the minute the alarm was armed for. The plan is read as it stood just
         * before that minute, then re-checked now: an answered due, or one past its asking time (A-25: a catch-up after
         * the phone was off), posts nothing. The 1.9.6 snooze extra is ignored (A-11).
         */
        private suspend fun fireReminders(kind: ReminderKind, ctx: FireContext) {
            val meds = reminding().associateBy { it.id }
            planAt(ctx.dueAt - MINUTE, meds.values.toList())
                .filter { it.kind == kind && abs(it.at - ctx.dueAt) < MINUTE }
                .forEach { r ->
                    val m = meds[r.medicationId] ?: return@forEach
                    if (!unanswered(r.due) || ctx.now >= (r.until ?: Long.MAX_VALUE)) return@forEach
                    if (kind == ReminderKind.FOLLOW && !followStillAllowed(ctx.now)) return@forEach
                    when (kind) {
                        ReminderKind.EVE -> postEve(m, r)
                        ReminderKind.DOSE, ReminderKind.FOLLOW -> postDose(m, r, ctx.now)
                    }
                }
        }

        /**
         * FR-MA56 (review R-4): a follow-up delivered late (Doze, inexact alarms, a catch-up) is re-checked at the
         * minute it fires — never at or after 22:00, never in quiet hours or a stretch the module was off.
         */
        private suspend fun followStillAllowed(now: Long): Boolean =
            MedReminderPlan.followAllowed(now, reminders.quietHours(), repo.offRanges(repo.settings()), clock.zone())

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

        private fun hhmm(at: Long): String =
            Instant.ofEpochMilli(at).atZone(clock.zone()).format(DateTimeFormatter.ofPattern("HH:mm"))

        private fun site(m: MedicationEntity, doses: List<MedDoseEntity>) =
            if (m.form == MedForm.INJECTION) suggestSite(m, doses)?.site else null

        /**
         * FR-MA51 (A-24, A-36): „מחר: {name} {dose} · {time}“ („הלילה“ for a dose before the day start), the suggested
         * site and, weekly, the supply line computed now. Silent on its own low channel; no buttons; times out at the
         * due.
         */
        private suspend fun postEve(m: MedicationEntity, r: PlannedReminder) {
            val doses = repo.doses()
            val time = Instant.ofEpochMilli(r.due.at).atZone(clock.zone())
            val night = time.hour < clock.dayStartHour()
            val dose = m.doseOn(r.due.date).text
            val title = context.getString(
                if (night) R.string.medx_n_eve_title_night else R.string.medx_n_eve_title,
                isolate(m.name),
                isolate(dose),
                hhmm(r.due.at),
            )
            // A-15 (drift D16-05): the pen words for an injection, the pack words (as the area's line) otherwise.
            val supply = repo.supplyLeft(m)?.let { Supply.eveLine(it) }?.let {
                when {
                    m.form == MedForm.INJECTION ->
                        context.getString(if (it == 1) R.string.medx_n_eve_supply1 else R.string.medx_n_eve_supply0)
                    it == 0 -> context.getString(R.string.medx_supply_pill_0)
                    else -> context.resources.getQuantityString(R.plurals.medx_supply_pill_n, it, it)
                }
            }
            val text = listOfNotNull(
                site(m, doses)?.let { context.getString(R.string.medx_n_eve_text, context.getString(siteName(it))) },
                supply,
            ).joinToString("\n")
            coordinator.post(NotificationKind.MEDICATION_EVE, eveId(m.notifSlot)) { _ ->
                base(QUIET_CHANNEL, title, text, silent = true, due = r.due)
                    .setContentIntent(open(MedTarget.AREA))
                    .setTimeoutAfter((r.due.at - clock.nowMillis()).coerceAtLeast(MINUTE))
                    .build()
            }
        }

        /**
         * FR-MA52, MA55, MA56 (A-25, A-26): the dose — „{name} {dose} · {time}“, the weekly shot's site or the pill
         * line, the previous dose's late mark as a fact, „זו התזכורת היחידה היום.“ when no follow-up comes, and his
         * instructions; „נלקח · אחר כך · לא לקחתי“. The follow-up replaces it (same id): „{name} · עוד לא סומן היום“
         * with „נלקח · לא לקחתי“. Posting it clears the evening notice; both time out when the dose can't be marked.
         */
        @android.annotation.SuppressLint("MissingPermission")
        private suspend fun postDose(m: MedicationEntity, r: PlannedReminder, now: Long) {
            val follow = r.kind == ReminderKind.FOLLOW
            val doses = repo.doses()
            val site = site(m, doses)
            val dose = m.doseOn(r.due.date).text
            val title = if (follow) {
                context.getString(R.string.medx_n_follow_title, isolate(m.name))
            } else {
                context.getString(R.string.medx_n_dose_title, isolate(m.name), isolate(dose), hhmm(r.due.at))
            }
            val lines = if (follow) {
                listOf(context.getString(R.string.medx_n_follow_text))
            } else {
                listOfNotNull(
                    doseLine(m, site),
                    previousLate(m, doses, r.due, now),
                    context.getString(R.string.medx_n_only_one).takeIf { r.onlyOne },
                    m.instructions?.takeIf { it.isNotBlank() }?.let(::isolate),
                )
            }
            NotificationManagerCompat.from(context).cancel(eveId(m.notifSlot)) // A-25: the dose replaces the eve
            coordinator.post(NotificationKind.MEDICATION, doseId(m.notifSlot), ringsInQuiet = !follow) { silent ->
                val b = base(ModuleState.CHANNEL, title, lines.joinToString("\n"), silent, r.due)
                    .setContentIntent(open(MedTarget.AREA))
                r.until?.let { b.setTimeoutAfter((it - now).coerceAtLeast(MINUTE)) }
                // 1.9.8 BUG-208: „נלקח“ records the suggested site, so its button says which one.
                b.addAction(
                    0,
                    site?.let { context.getString(R.string.medx_action_taken_site, context.getString(siteName(it))) }
                        ?: context.getString(R.string.med_action_taken),
                    MedActionReceiver.taken(context, m, r.due, site),
                )
                if (!follow) {
                    b.addAction(0, context.getString(R.string.medx_action_later), MedActionReceiver.later(context, m))
                }
                b.addAction(
                    0,
                    context.getString(R.string.medx_action_skip),
                    MedActionReceiver.skip(context, m, r.due),
                )
                b.build()
            }
        }

        private fun doseLine(m: MedicationEntity, site: app.kalil.core.med.InjectionSite?): String? = when {
            m.form == MedForm.PILL -> context.getString(R.string.medx_n_dose_pill)
            site != null && m.schedule == MedSchedule.WEEKLY ->
                context.getString(R.string.medx_n_dose_shot, context.getString(siteName(site)))
            // A-15 (drift D16-05): a daily injection says „הגיע הזמן לזריקה“.
            m.form == MedForm.INJECTION && m.schedule == MedSchedule.DAILY -> site?.let {
                context.getString(R.string.medx_n_dose_shot_daily, context.getString(siteName(it)))
            } ?: context.getString(R.string.medx_n_dose_shot_daily_nosite)
            site != null -> context.getString(R.string.medx_n_eve_text, context.getString(siteName(site)))
            else -> null
        }

        /** A-26: the previous dose's TAKEN mark when it came after its due's logical day — the fact only, no advice. */
        private suspend fun previousLate(
            m: MedicationEntity,
            doses: List<MedDoseEntity>,
            due: DueDose,
            now: Long,
        ): String? {
            val state = MedWeek.state(
                m.plan(),
                m.schedules(),
                doses.map { it.mark() },
                repo.offRanges(repo.settings()),
                m.eveMin,
                maxOf(now, due.at),
                clock.zone(),
                clock.dayStartHour(),
            )
            val late = state.previousLate?.takeIf { state.dose?.date == due.date }?.takenAt ?: return null
            val at = Instant.ofEpochMilli(late).atZone(clock.zone())
            val day = at.format(DateTimeFormatter.ofPattern("EEEE", locale()))
            return context.getString(R.string.medx_prev_late, day, hhmm(late))
        }

        private fun locale(): Locale = context.resources.configuration.locales[0]

        private fun buildTask(t: MedTaskEntity, silent: Boolean, today: String, prepare: Boolean): Notification {
            val kind = context.getString(taskKindName(t.kind))
            val name = t.title?.takeIf { it.isNotBlank() }?.let { "$kind · ${isolate(it)}" } ?: kind
            val day = t.dueDay.orEmpty()
            val text = if (day == today) {
                context.getString(R.string.med_task_today, name)
            } else {
                // FR-MA59 (gaps G-12): the date in words, never ISO.
                context.getString(R.string.medx_task_on, name, dateWords(LocalDate.parse(day), locale()))
            }
            val b = base(ModuleState.CHANNEL, context.getString(R.string.med_task_notif_title), text, silent, null)
                .setContentIntent(open(MedTarget.TOOLS_TASKS))
            b.addAction(0, context.getString(R.string.med_action_done), MedActionReceiver.taskDone(context, t.id))
            b.addAction(
                0,
                context.getString(R.string.med_action_tomorrow),
                MedActionReceiver.taskTomorrow(context, t.id),
            )
            // FR-RX46 (NC-6 (a)): the day before a follow-up or a dietitian visit, „הכן סיכום“ opens the summary.
            if (prepare) b.addAction(0, context.getString(R.string.med_task_prepare), open(MedTarget.TOOLS_SUMMARY))
            return b.build()
        }

        /**
         * FR-RX16: private on the lock screen, with a public version that says nothing. 013 A-27 (P13): both carry the
         * plain glyph, never the bubble's face. A-20: never bridged to a paired watch. [due] rides along so a mark
         * anywhere can clear the notice (A-11, FR-MA57).
         */
        private fun base(
            channel: String,
            title: String,
            text: String,
            silent: Boolean,
            due: DueDose?,
        ): NotificationCompat.Builder {
            val public = NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_plain)
                .setContentTitle(context.getString(R.string.med_notif_public))
                .build()
            val b = NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_plain)
                .setContentTitle(title)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(public)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setLocalOnly(true)
                .setAutoCancel(true)
                .setSilent(silent)
            if (text.isNotEmpty()) b.setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
            due?.let { b.addExtras(android.os.Bundle().apply { putString(EXTRA_DUE_ID, it.id) }) }
            return b
        }

        /** 016 FR-MA03 (A-12): every module notification opens the area (or its Tools place), never Today. */
        private fun open(target: MedTarget): PendingIntent = MedLinks.pending(context, target)

        /** Module off (or deleted): no module notification stays on screen. */
        fun cancelAll() {
            val nm = NotificationManagerCompat.from(context)
            for (slot in 0 until MedicationRepository.MAX_ACTIVE) {
                nm.cancel(doseId(slot))
                nm.cancel(eveId(slot))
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
            const val DEFAULT_TASK_MIN = 9 * 60

            /** Plan §5.5: the ledger's `medPlan` — 1 = the 1.9.7 plan (snoozes gone, notifications re-posted). */
            const val MED_PLAN_VERSION = 1

            /** FR-MA51: the evening notice's own low channel (silent, no heads-up), lives and goes with the module. */
            const val QUIET_CHANNEL = "medication_quiet"

            /** The due a dose, follow-up or evening notice is about (A-11: a mark anywhere clears it). */
            const val EXTRA_DUE_ID = "app.kalil.med.dueId"

            /**
             * Plan §5 (checked free in 1.7.0): 8100–8104 dose (and its follow-up), 8110–8114 its answer, 8120–8124 the
             * evening notice (FR-MA60), 8150 tasks — every task under its own notification tag (R3).
             */
            const val DOSE_BASE = 8100
            const val ANSWER_BASE = 8110
            const val EVE_BASE = 8120
            const val TASK_ID = 8150
            private const val TASK_TAG = "med-task:"

            fun doseId(slot: Int) = DOSE_BASE + slot

            fun answerId(slot: Int) = ANSWER_BASE + slot

            fun eveId(slot: Int) = EVE_BASE + slot

            fun taskTag(id: String) = TASK_TAG + id

            fun taskOffer(id: String) = "task:$id"

            /** FR-MA59: „יום ג׳, 16 בדצמבר“ / "Tue, 16 December". */
            fun dateWords(day: LocalDate, locale: Locale): String {
                val hebrew = locale.language == "he" || locale.language == "iw" // CLDR's month has no „ב“
                return day.format(DateTimeFormatter.ofPattern(if (hebrew) "EEE, d 'ב'MMMM" else "EEE, d MMMM", locale))
            }

            /**
             * FR-MA57 (A-11): a mark anywhere — the area, a notification, another device, a restore — clears the dose,
             * follow-up and evening notices of a due that now has a row ([answered] = the live dose row ids).
             */
            fun clearAnswered(context: Context, answered: Set<String>) {
                val nm = NotificationManagerCompat.from(context)
                val ids = (0 until MedicationRepository.MAX_ACTIVE).flatMap { listOf(doseId(it), eveId(it)) }.toSet()
                runCatching { nm.activeNotifications }.getOrDefault(emptyList())
                    .filter { it.id in ids && it.notification.extras.getString(EXTRA_DUE_ID) in answered }
                    .forEach { nm.cancel(it.tag, it.id) }
            }

            /**
             * Review R-5: a posted dose, follow-up or evening notice whose medication was ended, deleted, had that
             * reminder turned off, or no longer has that due (a new weekday or schedule) is taken down at once — it
             * must not offer „נלקח“ for a dose that is no longer asked about.
             */
            fun clearStale(context: Context, meds: List<app.kalil.data.entity.MedicationEntity>) {
                val nm = NotificationManagerCompat.from(context)
                val doseIds = (0 until MedicationRepository.MAX_ACTIVE).map { doseId(it) }.toSet()
                val eveIds = (0 until MedicationRepository.MAX_ACTIVE).map { eveId(it) }.toSet()
                val live = meds.filter { it.deletedAt == null && it.endedDay == null }
                runCatching { nm.activeNotifications }.getOrDefault(emptyList())
                    .filter { it.id in doseIds || it.id in eveIds }
                    .filterNot { posted ->
                        val due = posted.notification.extras.getString(EXTRA_DUE_ID) ?: return@filterNot true
                        live.any { m ->
                            val date = app.kalil.core.med.DoseIds.dueDate(due, m.id) ?: return@any false
                            val wanted = if (posted.id in eveIds) m.eveOn else m.reminderOn
                            wanted && app.kalil.core.med.DoseSchedule.isDueDate(m.plan(), date)
                        }
                    }
                    .forEach { nm.cancel(it.tag, it.id) }
            }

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
