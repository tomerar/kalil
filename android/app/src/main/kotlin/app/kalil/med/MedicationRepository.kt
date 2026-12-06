package app.kalil.med

import androidx.room.withTransaction
import app.kalil.core.journal.Area
import app.kalil.core.med.DoseChange
import app.kalil.core.med.DoseChanges
import app.kalil.core.med.DoseIds
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.DueDose
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTaskKind
import app.kalil.core.med.OffRange
import app.kalil.core.med.ScheduleTimeline
import app.kalil.core.med.Severity
import app.kalil.core.med.SitesOff
import app.kalil.core.med.Symptom
import app.kalil.core.model.Versioned
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedSettingsEntity
import app.kalil.data.entity.MedSideEffectEntity
import app.kalil.data.entity.MedTaskEntity
import app.kalil.data.entity.MedicationEntity
import app.kalil.data.journal.ChangeHint
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.journal.record
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.WriteClock
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Every text the user typed into the module, in memory (009 A-7, FR-RX54, R7): medication names, dose texts and their
 * changes, instructions, leaflet links, dose and side-effect notes, task titles and notes. The crash handler masks them
 * without a Room read. Kept current by every module write and by [ModuleState]; also kept in a small device-local file
 * ([attach], `noBackupFilesDir`, never in a backup) that is read synchronously at app start, so a crash before the
 * first Room read is masked too.
 */
object MedNames {
    @Volatile var current: Set<String> = emptySet()
        private set

    @Volatile private var store: java.io.File? = null

    /** The device-local list's name in `noBackupFilesDir`. */
    const val FILE = "med-names.json"

    private val codec = ListSerializer(String.serializer())

    /** App start (before the crash handler is needed): the list saved by the last run. */
    fun attach(file: java.io.File) {
        store = file
        if (current.isEmpty()) current = read(file)
    }

    /** What the crash handler masks: the live set, or — before it was filled — the saved list. */
    fun forCrash(): Set<String> = current.ifEmpty { store?.let(::read).orEmpty() }

    fun update(texts: Set<String>) {
        val changed = texts != current
        current = texts
        val f = store ?: return
        runCatching {
            when {
                texts.isEmpty() -> f.delete()
                changed || !f.exists() -> {
                    val tmp = java.io.File(f.path + ".tmp")
                    tmp.writeText(Json.encodeToString(codec, texts.sorted()))
                    tmp.renameTo(f)
                }
            }
        }
    }

    /** The texts of the live rows (≥ 2 characters; Redaction matches them whole-word, case-insensitive). */
    fun of(
        meds: List<MedicationEntity>,
        doses: List<MedDoseEntity> = emptyList(),
        effects: List<MedSideEffectEntity> = emptyList(),
        tasks: List<MedTaskEntity> = emptyList(),
    ): Set<String> {
        val texts = meds.filter { it.deletedAt == null }.flatMap { m ->
            listOfNotNull(m.name, m.doseText, m.instructions, m.leafletUrl) +
                DoseChanges.decode(m.doseChangesJson).map { it.text }
        } + doses.filter { it.deletedAt == null }.flatMap { listOfNotNull(it.note, it.doseText) } +
            effects.filter { it.deletedAt == null }.mapNotNull { it.note } +
            tasks.filter { it.deletedAt == null }.flatMap { listOfNotNull(it.title, it.note) }
        return texts.map { it.trim() }.filter { it.length >= 2 }.toSet()
    }

    /** Tests: a new process (the in-memory set gone, the saved list kept). */
    @androidx.annotation.VisibleForTesting
    internal fun forgetForTest() {
        current = emptySet()
    }

    /** Tests: back to the start state (no saved list, nothing in memory). */
    @androidx.annotation.VisibleForTesting
    internal fun resetForTest() {
        store = null
        current = emptySet()
    }

    private fun read(file: java.io.File): Set<String> = runCatching {
        if (file.isFile) Json.decodeFromString(codec, file.readText()).toSet() else emptySet()
    }.getOrDefault(emptySet())
}

/** What a medication form saves (FR-RX10). [doseText] is his own words; Kalil checks only its length. */
data class MedDraft(
    val name: String,
    val form: MedForm,
    val schedule: MedSchedule,
    val weekday: Int?,
    val timeMin: Int?,
    val doseText: String,
    val instructions: String? = null,
    val leafletUrl: String? = null,
    val startDay: String? = null,
    val sitesOff: Set<InjectionSite> = SitesOff.DEFAULT_OFF,
    val reminderOn: Boolean = true,
)

/** The way back from one write (P9): the rows as they were (null = the row didn't exist → tombstone it). */
sealed interface MedUndo {
    data class Rows(
        val settings: MedSettingsEntity? = null,
        val settingsTouched: Boolean = false,
        val medications: Map<String, MedicationEntity?> = emptyMap(),
        val doses: Map<String, MedDoseEntity?> = emptyMap(),
        val sideEffects: Map<String, MedSideEffectEntity?> = emptyMap(),
        val tasks: Map<String, MedTaskEntity?> = emptyMap(),
        /**
         * F1-17 (H1-9): each module row's `updatedAt` as this write left it (null = no row) — the Undo puts the rows
         * back only while they are still so (FR-H41); the switch's settings are not compared.
         */
        val written: Map<String, Long?> = emptyMap(),
    ) : MedUndo
}

/** An answer's outcome: written (with its Undo) or refused because the due already has a row (FR-RX13, R52). */
sealed interface DoseWrite {
    data class Written(val id: String, val undo: MedUndo) : DoseWrite

    data class AlreadyMarked(val row: MedDoseEntity) : DoseWrite
}

/** Saving a medication: refused at the limit of 5 live ones (FR-RX10). */
sealed interface MedSave {
    data class Saved(val id: String, val undo: MedUndo) : MedSave

    data object TooMany : MedSave
}

/** A-10: one stretch the module was off, as stored in `med_settings.offRangesJson`. */
@Serializable
data class OffRangeRow(val from: Long, val to: Long? = null)

/**
 * 009 T561c (plan §4): the ONE writer of the module's five tables. Every write is stamped by the [WriteClock] (B1),
 * runs in one Room transaction, is idempotent by id (a scheduled answer's id is the due date, A-2) and returns an Undo
 * (P9). Like every repository it never takes `DataMutex` (a restore holds it; B5 lock order) — a restore's
 * high-water check sees these writes.
 */
@Suppress("TooManyFunctions") // the one writer of five tables (plan §4): one function per write
@Singleton
class MedicationRepository
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
        private val stamps: WriteClock = WriteClock.forDatabase(clock, db),
        /** 011 T603: a dose, symptom or task write is one journaled change (D-80: its summary names only the med). */
        private val changes: ChangeWriter = ChangeWriter.forDatabase(db, clock),
    ) {
        /**
         * 011 review R6: a notification answer's Undo — [group] (the change the answer made) is reverted, never a
         * later edit; an answer posted before 1.9 carries none and takes [legacy], the old inverse.
         */
        suspend fun undoNotification(group: String?, legacy: suspend () -> Unit) =
            changes.undoNotification(group, legacy)

        init {
            // 011 review R2: a medication revert from any surface refreshes the crash mask (R7).
            val step: suspend () -> Unit = { refreshNames() }
            changes.onRevert(NAMES_HOOK) { area -> step.takeIf { area == Area.MED } }
        }

        /** D-80: the only medication text a change summary may hold. */
        private suspend fun medNames(medicationId: String?): List<String> =
            listOfNotNull(medicationId?.let { db.medicationDao().get(it)?.name?.takeIf(String::isNotEmpty) })

        // ---- reads ---------------------------------------------------------------------------------------------

        suspend fun settings(): MedSettingsEntity? = db.medSettingsDao().get()

        fun observeSettings(): Flow<MedSettingsEntity?> = db.medSettingsDao().observe()

        suspend fun medications(): List<MedicationEntity> = db.medicationDao().live()

        fun observeMedications(): Flow<List<MedicationEntity>> = db.medicationDao().observeLive()

        suspend fun doses(): List<MedDoseEntity> = db.medDoseDao().live()

        fun observeDoses(): Flow<List<MedDoseEntity>> = db.medDoseDao().observeLive()

        suspend fun sideEffectsSince(day: String): List<MedSideEffectEntity> = db.medSideEffectDao().since(day)

        fun observeSideEffectsSince(day: String): Flow<List<MedSideEffectEntity>> =
            db.medSideEffectDao().observeSince(day)

        suspend fun tasks(): List<MedTaskEntity> = db.medTaskDao().live()

        fun observeTasks(): Flow<List<MedTaskEntity>> = db.medTaskDao().observeLive()

        /** A-10: the stretches the module was off. */
        fun offRanges(settings: MedSettingsEntity?): List<OffRange> =
            decodeRanges(settings?.offRangesJson).map { OffRange(it.from, it.to) }

        /** R7: the crash handler's mask set from the live module rows. */
        suspend fun refreshNames() {
            MedNames.update(
                MedNames.of(
                    db.medicationDao().live(),
                    db.medDoseDao().live(),
                    db.medSideEffectDao().all(),
                    db.medTaskDao().live(),
                ),
            )
        }

        // ---- the switch ----------------------------------------------------------------------------------------

        /**
         * On or off (FR-RX04, RX05, A-10): off appends an open off range, on closes it. Never deletes anything.
         * Returns the Undo (the snackbar's „בטל“).
         */
        suspend fun setEnabled(on: Boolean): MedUndo = db.withTransaction {
            val old = db.medSettingsDao().all().firstOrNull()
            val live = old?.takeIf { it.deletedAt == null }
            if (live != null && live.enabled == on) return@withTransaction undoOf()
            val now = clock.nowMillis()
            val at = stamps.stamp(old?.updatedAt ?: Long.MIN_VALUE)
            val ranges = decodeRanges(live?.offRangesJson)
            val nextRanges = when {
                !on -> ranges.filter { it.to != null } + OffRangeRow(now, null)
                else -> ranges.map { if (it.to == null) it.copy(to = now) else it }
            }
            val row = (live ?: MedSettingsEntity(createdAt = now, updatedAt = at, enabled = on)).copy(
                updatedAt = at,
                deletedAt = null,
                enabled = on,
                enabledAt = if (on) live?.enabledAt ?: now else live?.enabledAt,
                offRangesJson = encodeRanges(nextRanges),
            )
            db.medSettingsDao().upsert(row)
            undoOf(settings = old, settingsTouched = true)
        }

        /** The intro statement was read (FR-RX03): shown once, again only from the module's ⋮. */
        suspend fun markIntroSeen() = updateSettings { it.copy(introSeenAt = it.introSeenAt ?: clock.nowMillis()) }

        /** D9-05: the summary offers already made (`week4`, `task:<id>`), from `med_settings.summaryOffers`. */
        suspend fun summaryOffers(): Set<String> =
            settings()?.summaryOffers.orEmpty().split(',').filter { it.isNotBlank() }.toSet()

        /** D9-05 (NC-6): an offer was made — stored in `med_settings`, so it travels with the backup (once is once). */
        suspend fun addSummaryOffer(key: String) = updateSettings { s ->
            val offers = s.summaryOffers.split(',').filter { it.isNotBlank() }.toSet()
            if (key in offers) s else s.copy(summaryOffers = (offers + key).sorted().joinToString(","))
        }

        /** D9-05 (FR-RX44): a summary was shared — the next one starts at [to]. */
        suspend fun markSummaryShared(to: String) = updateSettings { it.copy(lastSummaryTo = to) }

        /** The visit summary's offers made (NC-6) and the last shared range end. */
        suspend fun updateSettings(change: (MedSettingsEntity) -> MedSettingsEntity) = db.withTransaction {
            val old = db.medSettingsDao().get() ?: return@withTransaction
            db.medSettingsDao().upsert(change(old).copy(updatedAt = stamps.stamp(old.updatedAt)))
        }

        // ---- medications ---------------------------------------------------------------------------------------

        /**
         * A new medication ([id] null) or an edit. A changed dose text records a timeline entry from today (FR-RX11);
         * the slot of a new one is the lowest free among live, not ended ones (stable notification ids, E3).
         */
        suspend fun saveMedication(draft: MedDraft, id: String? = null): MedSave = db.withTransaction {
            val all = db.medicationDao().live()
            val old = id?.let { db.medicationDao().get(it) }
            val active = all.filter { it.endedDay == null && it.id != id }
            if (old == null && active.size >= MAX_ACTIVE) return@withTransaction MedSave.TooMany
            val today = clock.today()
            val base = old ?: MedicationEntity(
                id = UUID.randomUUID().toString(),
                createdAt = clock.nowMillis(),
                updatedAt = Long.MIN_VALUE,
                name = "",
                form = draft.form,
                schedule = draft.schedule,
                doseText = "",
                startDay = draft.startDay ?: today,
                reminderOn = true,
                notifSlot = (0 until MAX_ACTIVE).first { s -> active.none { it.notifSlot == s } },
                sortOrder = (all.maxOfOrNull { it.sortOrder } ?: -1) + 1,
            )
            val texts = old?.let { doseTimeline(it, draft, today) } ?: firstTimeline(draft, today)
            val draftRow = applyDraft(base, draft, texts, emptyList())
            // 010 FR-L44 (A-12): a changed weekday, time or schedule is a schedule row (the old plan kept for the past)
            val schedules = old?.let {
                ScheduleTimeline.append(
                    DoseChanges.decodeSchedules(it.doseChangesJson),
                    it.plan(),
                    draftRow.plan(),
                    LocalDate.parse(today),
                    // QA F55 E1: today's due already answered → it stays under the old plan.
                    keepToday = db.medDoseDao().live().any { d ->
                        d.id ==
                            DoseIds.scheduled(it.id, LocalDate.parse(today))
                    },
                )
            }.orEmpty()
            val row = draftRow.copy(
                doseChangesJson = DoseChanges.encode(texts, schedules),
                updatedAt = stamps.stamp(base.updatedAt),
            )
            db.medicationDao().upsert(row)
            refreshNames()
            MedSave.Saved(row.id, undoOf(medications = mapOf(row.id to old)))
        }

        private fun firstTimeline(draft: MedDraft, today: String) =
            listOf(DoseChange(LocalDate.parse(draft.startDay ?: today), draft.doseText.trim()))

        /** FR-RX11: a changed dose text starts an entry from today (a second change today replaces it). */
        private fun doseTimeline(old: MedicationEntity, draft: MedDraft, today: String): List<DoseChange> {
            val list = DoseChanges.decode(old.doseChangesJson)
            val text = draft.doseText.trim()
            if (old.doseText.trim() == text) return list
            val day = LocalDate.parse(today)
            return list.filterNot { it.fromDay == day } + DoseChange(day, text)
        }

        private fun applyDraft(
            base: MedicationEntity,
            draft: MedDraft,
            changes: List<DoseChange>,
            schedules: List<app.kalil.core.med.ScheduleChange>,
        ) = base.copy(
            name = draft.name.trim().take(NAME_MAX),
            form = draft.form,
            schedule = draft.schedule,
            weekday = draft.weekday.takeIf { draft.schedule == MedSchedule.WEEKLY },
            timeMin = draft.timeMin.takeIf { draft.schedule != MedSchedule.NONE },
            doseText = draft.doseText.trim().take(DOSE_MAX),
            doseChangesJson = DoseChanges.encode(changes, schedules),
            instructions = draft.instructions?.trim()?.take(INSTRUCTIONS_MAX)?.takeIf { it.isNotEmpty() },
            leafletUrl = draft.leafletUrl?.trim()?.takeIf { it.isNotEmpty() },
            startDay = draft.startDay ?: base.startDay,
            sitesOff = SitesOff.encode(draft.sitesOff),
            reminderOn = draft.reminderOn && draft.schedule != MedSchedule.NONE,
        )

        /** „הסתיים“: kept in history, no more reminders (FR-RX10). */
        suspend fun endMedication(id: String): MedUndo = db.withTransaction {
            val old =
                db.medicationDao().get(id)?.takeIf { it.deletedAt == null } ?: return@withTransaction undoOf()
            db.medicationDao().upsert(old.copy(endedDay = clock.today(), updatedAt = stamps.stamp(old.updatedAt)))
            undoOf(medications = mapOf(id to old))
        }

        // ---- doses ---------------------------------------------------------------------------------------------

        /**
         * One answer per due (FR-RX13, A-2): the id is the due date, so a second answer — the card after the
         * notification, another device's row after a merge — is refused with the row it found.
         */
        suspend fun answer(
            medicationId: String,
            dueDate: LocalDate,
            dueAt: Long?,
            status: DoseStatus,
            takenAt: Long? = null,
            site: InjectionSite? = null,
        ): DoseWrite =
            changes.record(
                ChangeHint(area = Area.MED, namesOf = {
                    medNames(medicationId)
                }),
            ) { answerNow(medicationId, dueDate, dueAt, status, takenAt, site) }

        private suspend fun answerNow(
            medicationId: String,
            dueDate: LocalDate,
            dueAt: Long?,
            status: DoseStatus,
            takenAt: Long? = null,
            site: InjectionSite? = null,
        ): DoseWrite = db.withTransaction {
            val id = DoseIds.scheduled(medicationId, dueDate)
            val old = db.medDoseDao().get(id)
            if (old != null && old.deletedAt == null) return@withTransaction DoseWrite.AlreadyMarked(old)
            val med = db.medicationDao().get(medicationId)
            val now = clock.nowMillis()
            val at = stamps.stamp(old?.updatedAt ?: Long.MIN_VALUE)
            val taken = if (status == DoseStatus.TAKEN) takenAt ?: now else null
            val row = MedDoseEntity(
                id = id,
                createdAt = old?.createdAt ?: now,
                updatedAt = at,
                medicationId = medicationId,
                logicalDay = clock.stamp(taken ?: now).logicalDay,
                dueAt = dueAt,
                takenAt = taken,
                status = status,
                doseText = med?.doseText.orEmpty(),
                site = site.takeIf { status == DoseStatus.TAKEN && med?.form == MedForm.INJECTION },
            )
            db.medDoseDao().upsert(row)
            DoseWrite.Written(id, undoOf(doses = mapOf(id to old)))
        }

        /**
         * 010 T585 (FR-L42, A-11): "yes, I took it" for a due asked about when the medication was added (or from
         * „רשום מנה שלקחתי“). A due before the start day moves the start day (and the first dose-text entry) back to
         * it in the same transaction, so the answer counts as that due, never as an extra; one Undo restores both.
         */
        suspend fun answerFirst(medicationId: String, due: DueDose, takenAt: Long): DoseWrite =
            changes.record(
                ChangeHint(area = Area.MED, namesOf = {
                    medNames(medicationId)
                }),
            ) { answerFirstNow(medicationId, due, takenAt) }

        private suspend fun answerFirstNow(medicationId: String, due: DueDose, takenAt: Long): DoseWrite =
            db.withTransaction {
                db.medDoseDao().get(due.id)?.takeIf { it.deletedAt == null }?.let {
                    return@withTransaction DoseWrite.AlreadyMarked(it)
                }
                val med = db.medicationDao().get(medicationId)?.takeIf { it.deletedAt == null }
                val oldStart = med?.startDay?.let(LocalDate::parse)
                if (med != null && oldStart != null && due.date.isBefore(oldStart)) {
                    val changes = DoseChanges.decode(med.doseChangesJson)
                        .map { if (it.fromDay == oldStart) it.copy(fromDay = due.date) else it }
                    db.medicationDao().upsert(
                        med.copy(
                            startDay = due.date.toString(),
                            doseChangesJson = DoseChanges.withTexts(med.doseChangesJson, changes),
                            updatedAt = stamps.stamp(med.updatedAt),
                        ),
                    )
                }
                val moved = med?.takeIf { oldStart != null && due.date.isBefore(oldStart) }
                val taken = takenAt.coerceAtMost(clock.nowMillis())
                when (val w = answer(medicationId, due.date, due.at, DoseStatus.TAKEN, taken)) {
                    is DoseWrite.Written -> moved?.let {
                        val doses = (w.undo as MedUndo.Rows).doses
                        w.copy(undo = undoOf(doses = doses, medications = mapOf(medicationId to it)))
                    } ?: w
                    is DoseWrite.AlreadyMarked -> w
                }
            }

        /** „רשום מנה נוספת“ (FR-RX13): an unscheduled log; [id] makes a retried tap idempotent. */
        suspend fun logExtra(
            medicationId: String,
            takenAt: Long,
            site: InjectionSite?,
            id: String = UUID.randomUUID().toString(),
        ): DoseWrite =
            changes.record(
                ChangeHint(area = Area.MED, namesOf = {
                    medNames(medicationId)
                }),
            ) { logExtraNow(medicationId, takenAt, site, id) }

        private suspend fun logExtraNow(
            medicationId: String,
            takenAt: Long,
            site: InjectionSite?,
            id: String = UUID.randomUUID().toString(),
        ): DoseWrite = db.withTransaction {
            db.medDoseDao().get(id)?.takeIf { it.deletedAt == null }?.let {
                return@withTransaction DoseWrite.AlreadyMarked(it)
            }
            val med = db.medicationDao().get(medicationId)
            val row = MedDoseEntity(
                id = id,
                createdAt = clock.nowMillis(),
                updatedAt = stamps.stamp(),
                medicationId = medicationId,
                logicalDay = clock.stamp(takenAt).logicalDay,
                takenAt = takenAt,
                status = DoseStatus.TAKEN,
                doseText = med?.doseText.orEmpty(),
                site = site.takeIf { med?.form == MedForm.INJECTION },
            )
            db.medDoseDao().upsert(row)
            DoseWrite.Written(id, undoOf(doses = mapOf(id to null)))
        }

        /**
         * FR-RX13 (D9-07): the edit sheet — a TAKEN dose's time (never in the future) and an optional note. The row
         * keeps its id, so it still answers its due (A-2). Returns the Undo.
         */
        suspend fun editDose(id: String, takenAt: Long?, note: String?): MedUndo =
            changes.record(
                ChangeHint(area = Area.MED, namesOf = {
                    medNames(db.medDoseDao().get(id)?.medicationId)
                }),
            ) { editDoseNow(id, takenAt, note) }

        private suspend fun editDoseNow(id: String, takenAt: Long?, note: String?): MedUndo = db.withTransaction {
            val old = db.medDoseDao().get(id)?.takeIf { it.deletedAt == null } ?: return@withTransaction undoOf()
            val taken = if (old.status == DoseStatus.TAKEN) {
                (takenAt ?: old.takenAt)?.coerceAtMost(clock.nowMillis())
            } else {
                old.takenAt
            }
            val row = old.copy(
                updatedAt = stamps.stamp(old.updatedAt),
                takenAt = taken,
                logicalDay = if (taken != null &&
                    taken != old.takenAt
                ) {
                    clock.stamp(taken).logicalDay
                } else {
                    old.logicalDay
                },
                note = note?.trim()?.take(NOTE_MAX)?.takeIf { it.isNotEmpty() },
            )
            db.medDoseDao().upsert(row)
            refreshNames()
            undoOf(doses = mapOf(id to old))
        }

        // ---- side effects --------------------------------------------------------------------------------------

        /**
         * A chip (FR-RX30, RX31): one row per symptom per day (`se-<day>-<SYMPTOM>`), OTHER a new row each time. A
         * second chip the same day keeps the higher severity unless [exact] (the edit sheet sets it as chosen).
         */
        suspend fun logSymptom(
            symptom: Symptom,
            severity: Severity,
            note: String? = null,
            day: String? = null,
            exact: Boolean = false,
        ): Pair<String, MedUndo> =
            changes.record(ChangeHint(area = Area.MED)) { logSymptomNow(symptom, severity, note, day, exact) }

        private suspend fun logSymptomNow(
            symptom: Symptom,
            severity: Severity,
            note: String? = null,
            day: String? = null,
            exact: Boolean = false,
        ): Pair<String, MedUndo> = db.withTransaction {
            val logicalDay = day ?: clock.today()
            val id = if (symptom == Symptom.OTHER) UUID.randomUUID().toString() else "se-$logicalDay-${symptom.name}"
            val old = db.medSideEffectDao().get(id)
            val live = old?.takeIf { it.deletedAt == null }
            val kept = if (live != null &&
                !exact &&
                live.severity.ordinal > severity.ordinal
            ) {
                live.severity
            } else {
                severity
            }
            val now = clock.nowMillis()
            val row = MedSideEffectEntity(
                id = id,
                createdAt = old?.createdAt ?: now,
                updatedAt = stamps.stamp(old?.updatedAt ?: Long.MIN_VALUE),
                logicalDay = logicalDay,
                loggedAt = now,
                symptom = symptom,
                severity = kept,
                note = note?.trim()?.takeIf { it.isNotEmpty() } ?: live?.note,
            )
            db.medSideEffectDao().upsert(row)
            refreshNames()
            id to undoOf(sideEffects = mapOf(id to old))
        }

        // ---- tasks ---------------------------------------------------------------------------------------------

        /** A new task or an edit (FR-RX60, RX61). */
        suspend fun saveTask(task: MedTaskEntity): MedUndo =
            changes.record(ChangeHint(area = Area.MED)) { saveTaskNow(task) }

        private suspend fun saveTaskNow(task: MedTaskEntity): MedUndo = db.withTransaction {
            val old = db.medTaskDao().get(task.id)
            val now = clock.nowMillis()
            db.medTaskDao().upsert(
                task.copy(
                    createdAt = old?.createdAt ?: now,
                    updatedAt = stamps.stamp(old?.updatedAt ?: Long.MIN_VALUE),
                ),
            )
            refreshNames()
            undoOf(tasks = mapOf(task.id to old))
        }

        /** A new task row with defaults (2 taps: kind › save). */
        fun newTask(kind: MedTaskKind, dueDay: String? = null): MedTaskEntity =
            MedTaskEntity(UUID.randomUUID().toString(), 0, 0, kind = kind, dueDay = dueDay)

        /** FR-RX62: the next one of a repeating dated task (open, the date moved by its months), or null. */
        fun nextRepeat(task: MedTaskEntity): MedTaskEntity? {
            val months = task.repeatMonths ?: return null
            val day = task.dueDay ?: return null
            return task.copy(
                id = UUID.randomUUID().toString(),
                dueDay = app.kalil.core.med.MedTasks.repeat(java.time.LocalDate.parse(day), months).toString(),
                doneAt = null,
            )
        }

        /**
         * Done or open again (FR-RX62, RX63). Done on a repeating dated task also creates the next one ([next] from
         * `MedTasks.repeat`); the Undo removes both changes.
         */
        suspend fun setDone(id: String, done: Boolean, next: MedTaskEntity? = null): MedUndo =
            changes.record(ChangeHint(area = Area.MED)) { setDoneNow(id, done, next) }

        private suspend fun setDoneNow(id: String, done: Boolean, next: MedTaskEntity? = null): MedUndo =
            db.withTransaction {
                val old =
                    db.medTaskDao().get(id)?.takeIf { it.deletedAt == null } ?: return@withTransaction undoOf()
                // 010 FR-L45: already in the asked state (a 2nd „בוצע“ from the notification) → nothing, no 2nd repeat.
                if ((old.doneAt != null) == done) return@withTransaction undoOf()
                val at = stamps.stamp(old.updatedAt)
                db.medTaskDao().upsert(old.copy(doneAt = if (done) clock.nowMillis() else null, updatedAt = at))
                val created = next?.takeIf { done }?.copy(createdAt = clock.nowMillis(), updatedAt = at)
                created?.let { db.medTaskDao().upsert(it) }
                undoOf(tasks = mapOf(id to old) + (created?.let { mapOf(it.id to null) } ?: emptyMap()))
            }

        // ---- delete (FR-RX06, A-8) ----------------------------------------------------------------------------

        /**
         * „מחק את נתוני הליווי“: every module row becomes a tombstone with its text blanked (merges still see the
         * deletion; no later backup carries the words), and the module is off. Not undoable (the two-step confirm).
         */
        suspend fun deleteAll() = db.withTransaction {
            db.medicationDao().all().filter { it.deletedAt == null || it.name.isNotEmpty() }.forEach {
                val at = stamps.stamp(it.updatedAt)
                db.medicationDao().upsert(
                    it.copy(
                        updatedAt = at,
                        deletedAt = it.deletedAt ?: at,
                        name = "",
                        doseText = "",
                        doseChangesJson = "[]",
                        instructions = null,
                        leafletUrl = null,
                    ),
                )
            }
            db.medDoseDao().all().forEach {
                val at = stamps.stamp(it.updatedAt)
                db.medDoseDao().upsert(
                    it.copy(updatedAt = at, deletedAt = it.deletedAt ?: at, doseText = "", site = null, note = null),
                )
            }
            db.medSideEffectDao().all().forEach {
                val at = stamps.stamp(it.updatedAt)
                db.medSideEffectDao().upsert(it.copy(updatedAt = at, deletedAt = it.deletedAt ?: at, note = null))
            }
            db.medTaskDao().all().forEach {
                val at = stamps.stamp(it.updatedAt)
                db.medTaskDao().upsert(
                    it.copy(updatedAt = at, deletedAt = it.deletedAt ?: at, title = null, note = null),
                )
            }
            db.medSettingsDao().all().forEach {
                val at = stamps.stamp(it.updatedAt)
                db.medSettingsDao().upsert(it.copy(updatedAt = at, deletedAt = at, enabled = false))
            }
            // 011 A-6 (D-79, D-80): the change history keeps no medication rows or names after the delete.
            db.changeJournalDao().deleteMedGroups()
            MedNames.update(emptySet())
        }

        // ---- undo ----------------------------------------------------------------------------------------------

        /**
         * 010 A-20: the rows an undo puts back, with a reactivated medication's notification slot re-checked — a live
         * one holding it → the lowest free slot; 5 already active → left out (it stays ended).
         */
        private suspend fun reactivatedSlots(
            medications: Map<String, MedicationEntity?>,
        ): Map<String, MedicationEntity?> = medications.mapNotNull { (id, before) ->
            val reactivated = before != null &&
                before.deletedAt == null &&
                before.endedDay == null &&
                db.medicationDao().get(id)?.endedDay != null
            if (!reactivated) return@mapNotNull id to before
            val others = db.medicationDao().live().filter { it.endedDay == null && it.id != id }
            when {
                others.size >= MAX_ACTIVE -> null
                others.any { it.notifSlot == before!!.notifSlot } -> id to before!!.copy(
                    notifSlot = (0 until MAX_ACTIVE).first { s -> others.none { it.notifSlot == s } },
                )
                else -> id to before
            }
        }.toMap()

        /**
         * P9: puts every row back as it was (a row that didn't exist becomes a tombstone). Idempotent. 010 A-20: a
         * medication that comes back active re-checks its notification slot — a live one holding it → the lowest free
         * slot; 5 already active → it stays ended. Returns false when a medication stayed ended (the screen says so).
         * F1-17: a row changed since the write (his later edit) → nothing is written (true: nothing to say).
         */
        suspend fun undo(token: MedUndo): Boolean =
            changes.record(ChangeHint(area = Area.MED)) { undoNow(token) }

        private suspend fun undoNow(token: MedUndo): Boolean = db.withTransaction {
            val given = token as MedUndo.Rows
            // F1-17 (H1-9): a row changed since this write (his later edit) — nothing is written, the edit stays.
            // F1-58 (BUG-092): a legacy token (a 1.8.x / 1.9.0 notification's Undo, built by the receiver, never
            // sealed) has no stamps — it takes the old inverse unchecked, as before 1.9.1.
            if (given.written.isNotEmpty() && given.stamps() != given.written) return@withTransaction true
            val meds = reactivatedSlots(given.medications)
            val keptEnded = meds.size < given.medications.size
            val rows = given.copy(medications = meds)
            if (rows.settingsTouched) {
                val dao = db.medSettingsDao()
                putBack(mapOf(MedSettingsEntity.ID to rows.settings), { dao.all().firstOrNull() }, { dao.upsert(it) }) {
                    r,
                    at,
                    del,
                    ->
                    r.copy(updatedAt = at, deletedAt = del)
                }
            }
            db.medicationDao().let { dao ->
                putBack(rows.medications, { dao.get(it) }, { dao.upsert(it) }) { r, at, del ->
                    r.copy(updatedAt = at, deletedAt = del)
                }
            }
            db.medDoseDao().let { dao ->
                putBack(rows.doses, {
                    dao.get(it)
                }, { dao.upsert(it) }) { r, at, del -> r.copy(updatedAt = at, deletedAt = del) }
            }
            db.medSideEffectDao().let { dao ->
                putBack(rows.sideEffects, { dao.get(it) }, { dao.upsert(it) }) { r, at, del ->
                    r.copy(updatedAt = at, deletedAt = del)
                }
            }
            db.medTaskDao().let { dao ->
                putBack(rows.tasks, {
                    dao.get(it)
                }, { dao.upsert(it) }) { r, at, del -> r.copy(updatedAt = at, deletedAt = del) }
            }
            refreshNames()
            !keptEnded
        }

        /** F1-17: each module row of [this] with its `updatedAt` now (null = no row). */
        private suspend fun MedUndo.Rows.stamps(): Map<String, Long?> =
            medications.keys.associateWith { db.medicationDao().get(it)?.updatedAt } +
                doses.keys.associateWith { db.medDoseDao().get(it)?.updatedAt } +
                sideEffects.keys.associateWith { db.medSideEffectDao().get(it)?.updatedAt } +
                tasks.keys.associateWith { db.medTaskDao().get(it)?.updatedAt }

        /**
         * F1-17: the Undo of a write — the rows as they were, sealed with their stamps as the write left them. Every
         * Undo the repository hands out is made here (F1-58: an unsealed one is a pre-1.9.1 notification's).
         */
        @Suppress("LongParameterList") // the five tables' rows, as MedUndo.Rows holds them
        private suspend fun undoOf(
            settings: MedSettingsEntity? = null,
            settingsTouched: Boolean = false,
            medications: Map<String, MedicationEntity?> = emptyMap(),
            doses: Map<String, MedDoseEntity?> = emptyMap(),
            sideEffects: Map<String, MedSideEffectEntity?> = emptyMap(),
            tasks: Map<String, MedTaskEntity?> = emptyMap(),
        ): MedUndo.Rows = MedUndo.Rows(settings, settingsTouched, medications, doses, sideEffects, tasks).let {
            it.copy(written = it.stamps())
        }

        /** Each row back as it was ([before] null → the current row becomes a tombstone), stamped after both. */
        private suspend fun <T : Versioned> putBack(
            rows: Map<String, T?>,
            get: suspend (String) -> T?,
            put: suspend (T) -> Unit,
            restamp: (T, Long, Long?) -> T,
        ) {
            rows.forEach { (id, before) ->
                val current = get(id)
                val at = stamps.stamp(current?.updatedAt ?: Long.MIN_VALUE, before?.updatedAt ?: Long.MIN_VALUE)
                when {
                    before != null -> put(restamp(before, at, before.deletedAt))
                    current != null -> put(restamp(current, at, at))
                }
            }
        }

        companion object {
            private const val NAMES_HOOK = "medNames"
            const val MAX_ACTIVE = 5
            const val NAME_MAX = 60
            const val DOSE_MAX = 40
            const val INSTRUCTIONS_MAX = 120
            const val NOTE_MAX = 200

            private val json = Json { ignoreUnknownKeys = true }

            fun decodeRanges(text: String?): List<OffRangeRow> = text?.let {
                runCatching { json.decodeFromString(ListSerializer(OffRangeRow.serializer()), it) }.getOrNull()
            }.orEmpty()

            fun encodeRanges(ranges: List<OffRangeRow>): String =
                json.encodeToString(ListSerializer(OffRangeRow.serializer()), ranges)
        }
    }
