package app.kalil.notify

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.kalil.R
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.DueDose
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedTasks
import app.kalil.core.notify.AlarmChannel
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.MedicationEntity
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import app.kalil.med.DoseWrite
import app.kalil.med.MedUndo
import app.kalil.med.MedicationRepository
import app.kalil.med.ModuleState
import app.kalil.ui.components.isolate
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** 011 A-5: every write from a notification button is journaled with its source (FR-H47). */
private val medScope = CoroutineScope(
    SupervisorJob() + Dispatchers.Default +
        app.kalil.data.journal.ChangeSource(app.kalil.core.journal.Source.NOTIFICATION),
)

/**
 * 009 T563 (FR-RX13…RX15, RX61…RX63): the module notification buttons — „נלקח“ (the dose row with the suggested site,
 * then „נרשם · בטל“ for 10 min), „אחר כך“ (30 min, ≤ 3), „לא עכשיו“, a task's „בוצע“ / „מחר“, and the Undo by row id.
 * Every write goes through [MedicationRepository] (one writer); a second „נלקח“ for the same due is refused (R52).
 */
@AndroidEntryPoint
class MedActionReceiver : BroadcastReceiver() {
    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var clock: DayClock

    @Inject lateinit var coordinator: AlarmCoordinator

    @Inject lateinit var local: DeviceLocalStore

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        medScope.launch {
            try {
                runCatching { MedActions(context, db, clock, coordinator, local).handle(intent) }
                    .onFailure { app.kalil.util.KLog.w("KalilMed", "action failed", it) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_TAKEN = "app.kalil.MED_TAKEN"
        const val ACTION_LATER = "app.kalil.MED_LATER"
        const val ACTION_DISMISS = "app.kalil.MED_DISMISS"
        const val ACTION_UNDO = "app.kalil.MED_UNDO"
        const val ACTION_TASK_DONE = "app.kalil.MED_TASK_DONE"
        const val ACTION_TASK_TOMORROW = "app.kalil.MED_TASK_TOMORROW"
        const val ACTION_TASK_UNDO = "app.kalil.MED_TASK_UNDO"
        const val EXTRA_MED = "medicationId"
        const val EXTRA_SLOT = "slot"
        const val EXTRA_DUE_DATE = "dueDate"
        const val EXTRA_DUE_AT = "dueAt"
        const val EXTRA_SITE = "site"
        const val EXTRA_LATERS = "laters"
        const val EXTRA_ID = "rowId"
        const val EXTRA_NEXT = "nextTaskId"

        /**
         * Plan §5: request codes 8200–8299 — 8200 + slot × 10 + action for doses, 8250 + action for tasks; a task's
         * intents carry its id in the data URI, so two tasks never share a PendingIntent (R3).
         */
        private const val REQUEST_BASE = 8200
        private const val SLOT_STRIDE = 10
        private const val TASK_REQUEST_BASE = 8250
        private const val UNDO_ACTION = 3

        private fun broadcast(context: Context, code: Int, intent: Intent): PendingIntent = PendingIntent.getBroadcast(
            context,
            code,
            intent.setClass(context, MedActionReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun doseCode(slot: Int, action: Int) = REQUEST_BASE + slot * SLOT_STRIDE + action

        private fun taskCode(action: Int) = TASK_REQUEST_BASE + action

        /** R3: the task's own data URI — part of PendingIntent identity (extras are not). */
        private fun taskIntent(action: String, id: String) =
            Intent(action, android.net.Uri.fromParts(TASK_SCHEME, id, null)).putExtra(EXTRA_ID, id)

        private const val TASK_SCHEME = "kalil-med-task"

        fun taken(context: Context, m: MedicationEntity, due: DueDose, site: InjectionSite?) = broadcast(
            context,
            doseCode(m.notifSlot, 0),
            Intent(ACTION_TAKEN).putExtra(EXTRA_MED, m.id).putExtra(EXTRA_SLOT, m.notifSlot)
                .putExtra(EXTRA_DUE_DATE, due.date.toString()).putExtra(EXTRA_DUE_AT, due.at)
                .putExtra(EXTRA_SITE, site?.name),
        )

        fun later(context: Context, m: MedicationEntity, laters: Int) = broadcast(
            context,
            doseCode(m.notifSlot, 1),
            Intent(ACTION_LATER).putExtra(EXTRA_MED, m.id).putExtra(EXTRA_SLOT, m.notifSlot)
                .putExtra(EXTRA_LATERS, laters),
        )

        fun dismiss(context: Context, m: MedicationEntity) = broadcast(
            context,
            doseCode(m.notifSlot, 2),
            Intent(ACTION_DISMISS).putExtra(EXTRA_SLOT, m.notifSlot),
        )

        fun undo(context: Context, slot: Int, rowId: String, group: String? = null) = broadcast(
            context,
            doseCode(slot, UNDO_ACTION),
            Intent(ACTION_UNDO).putExtra(EXTRA_SLOT, slot).putExtra(EXTRA_ID, rowId)
                .putExtra(app.kalil.data.journal.ChangeWriter.EXTRA_GROUP, group),
        )

        fun taskDone(context: Context, id: String) = broadcast(context, taskCode(0), taskIntent(ACTION_TASK_DONE, id))

        fun taskTomorrow(context: Context, id: String) =
            broadcast(context, taskCode(1), taskIntent(ACTION_TASK_TOMORROW, id))

        fun taskUndo(context: Context, id: String, next: String?, group: String? = null) = broadcast(
            context,
            taskCode(2),
            taskIntent(ACTION_TASK_UNDO, id).putExtra(EXTRA_NEXT, next)
                .putExtra(app.kalil.data.journal.ChangeWriter.EXTRA_GROUP, group),
        )
    }
}

/** The receiver's work, callable from tests without a broadcast. */
class MedActions(
    private val context: Context,
    private val db: KalilDatabase,
    private val clock: DayClock,
    private val coordinator: AlarmCoordinator,
    private val local: DeviceLocalStore,
) {
    private val repo = MedicationRepository(db, clock)
    private val nm get() = NotificationManagerCompat.from(context)

    suspend fun handle(intent: Intent) {
        val slot = intent.getIntExtra(MedActionReceiver.EXTRA_SLOT, -1)
        val id = intent.getStringExtra(MedActionReceiver.EXTRA_ID)
        when (intent.action) {
            MedActionReceiver.ACTION_TAKEN -> taken(intent, slot)
            MedActionReceiver.ACTION_LATER -> later(intent, slot)
            MedActionReceiver.ACTION_DISMISS -> nm.cancel(MedAlarmPlanner.doseId(slot))
            MedActionReceiver.ACTION_UNDO -> id?.let { undoDose(it, slot, intent.group()) }
            MedActionReceiver.ACTION_TASK_DONE -> id?.let { taskDone(it) }
            MedActionReceiver.ACTION_TASK_TOMORROW -> id?.let { taskTomorrow(it) }
            MedActionReceiver.ACTION_TASK_UNDO -> id?.let {
                undoTask(it, intent.getStringExtra(MedActionReceiver.EXTRA_NEXT), intent.group())
            }
        }
    }

    private suspend fun later(intent: Intent, slot: Int) {
        nm.cancel(MedAlarmPlanner.doseId(slot))
        val laters = intent.getIntExtra(MedActionReceiver.EXTRA_LATERS, 0) + 1
        val med = intent.getStringExtra(MedActionReceiver.EXTRA_MED) ?: return
        coordinator.snooze(AlarmChannel.MED_DOSE, "$med:$laters", MedAlarmPlanner.LATER_MIN, false)
    }

    private fun Intent.group() = getStringExtra(app.kalil.data.journal.ChangeWriter.EXTRA_GROUP)

    /** 011 review R6: the group that wrote [id] just now (the answer's own change). */
    private suspend fun groupOf(table: String, id: String) = db.changeJournalDao().latestGroupOf(table, id)

    private suspend fun undoDose(id: String, slot: Int, group: String?) {
        // 011 review R6: revert the change the answer made; an answer from before 1.9 takes the old inverse.
        repo.undoNotification(group) { repo.undo(MedUndo.Rows(doses = mapOf(id to null))) }
        nm.cancel(MedAlarmPlanner.answerId(slot))
        coordinator.recompute()
    }

    /** „מחר“ (R2): the same time tomorrow — inside quiet hours at their end (A-4), never dropped by the gate. */
    private suspend fun taskTomorrow(id: String) {
        nm.cancel(MedAlarmPlanner.taskTag(id), MedAlarmPlanner.TASK_ID)
        val quiet = ReminderRepository(db, clock).quietHours()
        local.snoozeMedTask(id, MedTasks.tomorrow(clock.nowMillis(), clock.zone(), quiet))
        coordinator.recompute()
    }

    private suspend fun undoTask(id: String, next: String?, group: String?) {
        // 011 review R6: one revert takes back the done and the next repeat it created — exactly the answer's change;
        // an answer from before 1.9 takes the old inverse.
        repo.undoNotification(group) {
            repo.setDone(id, false)
            next?.let { repo.undo(MedUndo.Rows(tasks = mapOf(it to null))) }
        }
        nm.cancel(MedAlarmPlanner.taskTag(id), MedAlarmPlanner.TASK_ID)
    }

    /** „נלקח“ from the notification: one row per due (A-2); the suggested site for an injection. */
    private suspend fun taken(intent: Intent, slot: Int) {
        val med = intent.getStringExtra(MedActionReceiver.EXTRA_MED) ?: return
        val date = intent.getStringExtra(MedActionReceiver.EXTRA_DUE_DATE)?.let { LocalDate.parse(it) } ?: return
        val dueAt = intent.getLongExtra(MedActionReceiver.EXTRA_DUE_AT, 0L).takeIf { it > 0 }
        val site = intent.getStringExtra(MedActionReceiver.EXTRA_SITE)?.let { n ->
            InjectionSite.entries.firstOrNull { it.name == n }
        }
        nm.cancel(MedAlarmPlanner.doseId(slot))
        val text = when (val w = repo.answer(med, date, dueAt, DoseStatus.TAKEN, site = site)) {
            is DoseWrite.Written -> {
                val time = hhmm(clock.nowMillis())
                val line = site?.let { context.getString(R.string.med_answer_taken_site, time, siteName(it)) }
                    ?: context.getString(R.string.med_answer_taken, time)
                val group = groupOf(app.kalil.core.journal.JournalTables.MED_DOSE, w.id)
                answer(slot, line, MedActionReceiver.undo(context, slot, w.id, group))
                return
            }
            is DoseWrite.AlreadyMarked ->
                context.getString(R.string.med_already_marked, hhmm(w.row.takenAt ?: w.row.updatedAt))
        }
        answer(slot, text, null)
    }

    private suspend fun taskDone(id: String) {
        val task = db.medTaskDao().get(id)?.takeIf { it.deletedAt == null } ?: return
        if (task.doneAt != null) { // 010 FR-L45: a second tap (or the app first) — no second repeat, just tidy up
            nm.cancel(MedAlarmPlanner.taskTag(id), MedAlarmPlanner.TASK_ID)
            return
        }
        val next = repo.nextRepeat(task)
        repo.setDone(id, true, next)
        val group = groupOf(app.kalil.core.journal.JournalTables.MED_TASK, id)
        local.snoozeMedTask(id, null)
        val name = context.getString(MedAlarmPlanner.taskKindName(task.kind))
        val b = builder(context.getString(R.string.med_answer_done, name))
            .addAction(
                0,
                context.getString(R.string.action_undo),
                MedActionReceiver.taskUndo(context, id, next?.id, group),
            )
        if (canNotify(context)) {
            @android.annotation.SuppressLint("MissingPermission")
            nm.notify(MedAlarmPlanner.taskTag(id), MedAlarmPlanner.TASK_ID, b.build())
        }
    }

    private fun siteName(site: InjectionSite) = context.getString(MedAlarmPlanner.siteName(site))

    private suspend fun hhmm(at: Long): String =
        Instant.ofEpochMilli(at).atZone(clock.zone()).format(DateTimeFormatter.ofPattern("HH:mm"))

    @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
    private fun answer(slot: Int, text: String, undo: PendingIntent?) {
        if (!canNotify(context)) return
        val b = builder(text)
        undo?.let { b.addAction(0, context.getString(R.string.action_undo), it) }
        nm.notify(MedAlarmPlanner.answerId(slot), b.build())
    }

    /** 013 A-27 (P13): medication notifications show the plain glyph — no bubble face — main and public alike. */
    private fun builder(text: String) = NotificationCompat.Builder(context, ModuleState.CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_plain)
        .setContentTitle(isolate(text))
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setPublicVersion(
            NotificationCompat.Builder(context, ModuleState.CHANNEL).setSmallIcon(R.drawable.ic_stat_plain)
                .setContentTitle(context.getString(R.string.med_notif_public)).build(),
        )
        .setAutoCancel(true).setOnlyAlertOnce(true).setSilent(true)
        .setTimeoutAfter(ReminderScheduler.UNDO_ANSWER_TIMEOUT_MS)
}
