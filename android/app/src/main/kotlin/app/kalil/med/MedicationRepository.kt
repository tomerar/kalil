package app.kalil.med

import androidx.room.withTransaction
import app.kalil.core.journal.Area
import app.kalil.core.med.DoseChange
import app.kalil.core.med.DoseChanges
import app.kalil.core.med.DoseIds
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.DueDose
import app.kalil.core.med.Ingredient
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTaskKind
import app.kalil.core.med.OffRange
import app.kalil.core.med.ScheduleChange
import app.kalil.core.med.ScheduleTimeline
import app.kalil.core.med.Severity
import app.kalil.core.med.SitesOff
import app.kalil.core.med.Symptom
import app.kalil.core.model.Versioned
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedHungerEntity
import app.kalil.data.entity.MedSettingsEntity
import app.kalil.data.entity.MedSideEffectEntity
import app.kalil.data.entity.MedTaskEntity
import app.kalil.data.entity.MedicationEntity
import app.kalil.data.journal.ChangeHint
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.journal.record
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.WriteClock
import app.kalil.util.KLog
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
    /** 016 FR-MA102: the active ingredient (null = „אחר / לא יודע“); used only for the estimated level. */
    val ingredient: Ingredient? = null,
    /** 016 FR-MA104: the mg number, > 0 and < 1,000 (never parsed from [doseText], D-80). */
    val doseMg: Double? = null,
    /** 016 FR-MA50: the evening-before notice and its time (minutes from midnight). */
    val eveOn: Boolean = true,
    val eveMin: Int = MedicationEntity.DEFAULT_EVE_MIN,
    /** 016 FR-MA63: doses in a pen / pack (null = not counting) and, when typed, how many are left now. */
    val supplyPerPack: Int? = null,
    val supplyLeft: Int? = null,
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
@Suppress("TooManyFunctions", "LargeClass") // the one writer of the module's tables (plan §4): one function per write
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
         * A new medication ([id] null) or an edit, as one journaled change (016 FR-MA122). A changed dose text, mg or
         * ingredient records a timeline entry from today (FR-RX11, FR-MA106); a first mg or ingredient with the text
         * unchanged fills every entry with that text (A-29, A-30). A changed weekday, time or schedule starts the new
         * plan at its first due after both now and the latest answered due (A-5, A-23). The slot of a new one is the
         * lowest free among live, not ended ones (stable notification ids, E3).
         */
        suspend fun saveMedication(draft: MedDraft, id: String? = null): MedSave =
            changes.record(
                ChangeHint(area = Area.MED, namesOf = {
                    listOfNotNull(guard(draft.name.trim(), NAME_MAX, "name").takeIf(String::isNotEmpty))
                }),
            ) { saveMedicationNow(draft, id) }

        private suspend fun saveMedicationNow(draft: MedDraft, id: String?): MedSave = db.withTransaction {
            val all = db.medicationDao().live()
            val old = id?.let { db.medicationDao().get(it) }
            val active = all.filter { it.endedDay == null && it.id != id }
            if (old == null && active.size >= MAX_ACTIVE) return@withTransaction MedSave.TooMany
            val today = LocalDate.parse(clock.today())
            val now = clock.nowMillis()
            val base = old ?: MedicationEntity(
                id = UUID.randomUUID().toString(),
                createdAt = now,
                updatedAt = Long.MIN_VALUE,
                name = "",
                form = draft.form,
                schedule = draft.schedule,
                doseText = "",
                startDay = draft.startDay ?: today.toString(),
                reminderOn = true,
                notifSlot = (0 until MAX_ACTIVE).first { s -> active.none { it.notifSlot == s } },
                sortOrder = (all.maxOfOrNull { it.sortOrder } ?: -1) + 1,
            )
            val texts = old?.let { doseTimeline(it, draft, today) } ?: firstTimeline(draft, today)
            val draftRow = applyDraft(base, draft, texts, emptyList(), now)
            val schedules = old?.let { scheduleRows(it, draftRow, today, now) }.orEmpty()
            val row = draftRow.copy(
                doseChangesJson = DoseChanges.encode(texts, schedules),
                updatedAt = stamps.stamp(base.updatedAt),
            )
            db.medicationDao().upsert(row)
            refreshNames()
            MedSave.Saved(row.id, undoOf(medications = mapOf(row.id to old)))
        }

        /**
         * 016 A-5 / A-23: the schedule rows after saving [new] over [old]. As-needed (NONE) keeps the 1.8.1 rule
         * (FR-L44, F55 E1). A dosing plan starts at [ScheduleTimeline.startOf] — after now and at least a week after
         * the latest answered due (a day for daily) — with nothing due between (a NONE row), computed once, here.
         */
        private suspend fun scheduleRows(
            old: MedicationEntity,
            new: MedicationEntity,
            today: LocalDate,
            now: Long,
        ): List<ScheduleChange> {
            val existing = DoseChanges.decodeSchedules(old.doseChangesJson)
            val oldPlan = old.plan()
            val newPlan = new.plan()
            val same = oldPlan.schedule == newPlan.schedule &&
                oldPlan.weekday == newPlan.weekday &&
                oldPlan.timeMin == newPlan.timeMin
            if (same) return existing
            val doses = db.medDoseDao().live().filter { it.medicationId == old.id }
            val answered = doses.mapNotNull { DoseIds.dueDate(it.id, old.id) }.maxOrNull()
            if (newPlan.schedule == MedSchedule.NONE) {
                val keepToday = doses.any { it.id == DoseIds.scheduled(old.id, today) } // QA F55 E1
                return ScheduleTimeline.append(existing, oldPlan, newPlan, today, keepToday)
            }
            // No past yet (starts today or later, nothing answered): the plan simply is the new one.
            if (existing.isEmpty() && answered == null && !oldPlan.startDay.isBefore(today)) return existing
            val from = ScheduleTimeline.startOf(newPlan, answered, now, clock.zone(), clock.dayStartHour()) ?: today
            val gapFrom = minOf(from, maxOf(today, answered?.plusDays(1) ?: today))
            return ScheduleTimeline.change(existing, oldPlan, newPlan, gapFrom, from)
        }

        /**
         * 016 A-5: the form's line before saving — the day a weekly plan change starts when an answered dose pushes it
         * past the new plan's first due („המנה של השבוע כבר סומנה. היום החדש מתחיל מ…“). Null when nothing moves: a
         * new medication, the same plan, not weekly, or nothing answered that holds it back. Reads only.
         */
        suspend fun planStartPreview(id: String, draft: MedDraft): LocalDate? {
            val old = db.medicationDao().get(id)?.takeIf { it.deletedAt == null } ?: return null
            val oldPlan = old.plan()
            val newPlan = old.copy(schedule = draft.schedule, weekday = draft.weekday, timeMin = draft.timeMin).plan()
            val moved = draft.schedule == MedSchedule.WEEKLY &&
                (
                    oldPlan.schedule != newPlan.schedule ||
                        oldPlan.weekday != newPlan.weekday ||
                        oldPlan.timeMin != newPlan.timeMin
                )
            if (!moved) return null
            val answered = db.medDoseDao().live().filter { it.medicationId == id }
                .mapNotNull { DoseIds.dueDate(it.id, id) }.maxOrNull() ?: return null
            val now = clock.nowMillis()
            val zone = clock.zone()
            val dsh = clock.dayStartHour()
            val held = ScheduleTimeline.startOf(newPlan, answered, now, zone, dsh)
            return held?.takeIf { it != ScheduleTimeline.startOf(newPlan, null, now, zone, dsh) }
        }

        private fun firstTimeline(draft: MedDraft, today: LocalDate) = listOf(
            DoseChange(
                draft.startDay?.let(LocalDate::parse) ?: today,
                guard(draft.doseText.trim(), DOSE_MAX, "dose"),
                validMg(draft.doseMg),
                draft.ingredient,
            ),
        )

        /**
         * FR-RX11, FR-MA106: a changed dose text, mg or ingredient starts an entry from today (a second change today
         * replaces it). A-29 / A-30: a first mg or ingredient with the text unchanged fills every entry with that
         * text, so a late mark for an earlier due snapshots it too.
         */
        private fun doseTimeline(old: MedicationEntity, draft: MedDraft, day: LocalDate): List<DoseChange> {
            val list = DoseChanges.decode(old.doseChangesJson)
            val text = guard(draft.doseText.trim(), DOSE_MAX, "dose")
            val mg = validMg(draft.doseMg)
            val ing = draft.ingredient
            val changed = old.doseText.trim() != text ||
                (old.doseMg != null && old.doseMg != mg) ||
                (old.ingredient != null && old.ingredient != ing)
            if (changed) return list.filterNot { it.fromDay == day } + DoseChange(day, text, mg, ing)
            return list.map {
                if (it.text ==
                    text
                ) {
                    it.copy(mg = it.mg ?: mg, ingredient = it.ingredient ?: ing)
                } else {
                    it
                }
            }
        }

        private fun applyDraft(
            base: MedicationEntity,
            draft: MedDraft,
            changes: List<DoseChange>,
            schedules: List<ScheduleChange>,
            now: Long,
        ): MedicationEntity {
            val perPack = draft.supplyPerPack?.takeIf { it in 1..SUPPLY_MAX }
            val typedLeft = draft.supplyLeft?.coerceIn(0, SUPPLY_MAX)
            return base.copy(
                name = guard(draft.name.trim(), NAME_MAX, "name"),
                form = draft.form,
                schedule = draft.schedule,
                weekday = draft.weekday.takeIf { draft.schedule == MedSchedule.WEEKLY },
                timeMin = draft.timeMin.takeIf { draft.schedule != MedSchedule.NONE },
                doseText = guard(draft.doseText.trim(), DOSE_MAX, "dose"),
                doseChangesJson = DoseChanges.encode(changes, schedules),
                instructions = draft.instructions?.trim()?.let { guard(it, INSTRUCTIONS_MAX, "instructions") }
                    ?.takeIf { it.isNotEmpty() },
                leafletUrl = draft.leafletUrl?.trim()?.takeIf { it.isNotEmpty() },
                startDay = draft.startDay ?: base.startDay,
                sitesOff = SitesOff.encode(draft.sitesOff),
                reminderOn = draft.reminderOn && draft.schedule != MedSchedule.NONE,
                ingredient = draft.ingredient,
                doseMg = validMg(draft.doseMg),
                eveOn = draft.eveOn,
                eveMin = draft.eveMin.coerceIn(0, MINUTES_PER_DAY - 1),
                supplyPerPack = perPack,
                // FR-MA63: a typed count starts a new count now; not counting clears it.
                supplyCount = if (perPack == null) null else typedLeft ?: base.supplyCount,
                supplySetAt = when {
                    perPack == null -> null
                    typedLeft != null -> now
                    else -> base.supplySetAt
                },
            )
        }

        /** „הסתיים“: kept in history, no more reminders (FR-RX10); journaled (016 FR-MA122). */
        suspend fun endMedication(id: String): MedUndo =
            changes.record(ChangeHint(area = Area.MED, namesOf = { medNames(id) })) {
                db.withTransaction {
                    val old =
                        db.medicationDao().get(id)?.takeIf { it.deletedAt == null } ?: return@withTransaction undoOf()
                    db.medicationDao().upsert(
                        old.copy(endedDay = clock.today(), updatedAt = stamps.stamp(old.updatedAt)),
                    )
                    undoOf(medications = mapOf(id to old))
                }
            }

        /**
         * 016 T734a (FR-MA94 row 2): Tools › „מקומות הזרקה“ — the sites he uses (arms included). Journaled; never
         * every site off (the switches keep one on).
         */
        suspend fun setSitesOff(medicationId: String, off: Set<InjectionSite>): MedUndo =
            changes.record(ChangeHint(area = Area.MED, namesOf = { medNames(medicationId) })) {
                db.withTransaction {
                    val old = db.medicationDao().get(medicationId)?.takeIf { it.deletedAt == null }
                        ?: return@withTransaction undoOf()
                    val text = SitesOff.encode(off)
                    if (old.sitesOff == text || off.containsAll(InjectionSite.entries)) return@withTransaction undoOf()
                    db.medicationDao().upsert(old.copy(sitesOff = text, updatedAt = stamps.stamp(old.updatedAt)))
                    undoOf(medications = mapOf(medicationId to old))
                }
            }

        /**
         * 016 T734b (FR-MA94 row 8): Tools › „תזכורות“ — the dose reminder on/off and the evening-before notice on/off
         * and its time. The dose time itself is the schedule (the form, A-5). Journaled; nothing when unchanged.
         */
        suspend fun setReminders(medicationId: String, reminderOn: Boolean, eveOn: Boolean, eveMin: Int): MedUndo =
            changes.record(ChangeHint(area = Area.MED, namesOf = { medNames(medicationId) })) {
                db.withTransaction {
                    val old = db.medicationDao().get(medicationId)?.takeIf { it.deletedAt == null }
                        ?: return@withTransaction undoOf()
                    val row = old.copy(
                        reminderOn = reminderOn,
                        eveOn = eveOn,
                        eveMin = eveMin.coerceIn(0, MINUTES_PER_DAY - 1),
                    )
                    if (row == old) return@withTransaction undoOf()
                    db.medicationDao().upsert(row.copy(updatedAt = stamps.stamp(old.updatedAt)))
                    undoOf(medications = mapOf(medicationId to old))
                }
            }

        /**
         * 016 T734b (FR-MA94 row 7): „התרופות שלי“ — move an active medication one place up or down (the order the area
         * shows its rows in). Both rows are journaled in one change; nothing at either end.
         */
        suspend fun moveMedication(medicationId: String, up: Boolean): MedUndo =
            changes.record(ChangeHint(area = Area.MED, namesOf = { medNames(medicationId) })) {
                db.withTransaction {
                    val active = db.medicationDao().all()
                        .filter { it.deletedAt == null && it.endedDay == null }
                        .sortedWith(compareBy({ it.sortOrder }, { it.createdAt }))
                    val i = active.indexOfFirst { it.id == medicationId }
                    val j = if (up) i - 1 else i + 1
                    if (i < 0 || j !in active.indices) return@withTransaction undoOf()
                    // Renumber the whole list so equal sort orders (older rows) still swap cleanly.
                    val order = active.toMutableList().apply { add(j, removeAt(i)) }
                    val olds = order.mapIndexedNotNull { n, m ->
                        m.takeIf { it.sortOrder != n }?.also {
                            db.medicationDao().upsert(it.copy(sortOrder = n, updatedAt = stamps.stamp(it.updatedAt)))
                        }
                    }
                    undoOf(medications = olds.associateBy { it.id })
                }
            }

        // ---- supply (016 FR-MA63, FR-MA64) --------------------------------------------------------------------

        /**
         * FR-MA63: start counting ([perPack]), correct „יש לי עכשיו X מנות“ ([left], from now), or stop ([perPack]
         * null). Journaled.
         */
        suspend fun setSupply(medicationId: String, perPack: Int?, left: Int?): MedUndo =
            // Review R-2: a typed count is a correction — its line is „יש לי עכשיו …“, never „נוספו …“.
            changes.record(
                ChangeHint(area = Area.MED, namesOf = {
                    medNames(medicationId)
                }, adjust = { it.copy(medValue = null) }),
            ) {
                db.withTransaction {
                    val old = db.medicationDao().get(medicationId)?.takeIf { it.deletedAt == null }
                        ?: return@withTransaction undoOf()
                    val pack = perPack?.takeIf { it in 1..SUPPLY_MAX }
                    val row = old.copy(
                        supplyPerPack = pack,
                        supplyCount = if (pack == null) null else left?.coerceIn(0, SUPPLY_MAX) ?: old.supplyCount,
                        supplySetAt = if (pack ==
                            null
                        ) {
                            null
                        } else if (left != null) {
                            clock.nowMillis()
                        } else {
                            old.supplySetAt
                        },
                    )
                    if (row == old) return@withTransaction undoOf()
                    db.medicationDao().upsert(row.copy(updatedAt = stamps.stamp(old.updatedAt)))
                    undoOf(medications = mapOf(medicationId to old))
                }
            }

        /**
         * FR-MA64 „קניתי עט“: count = max(left, 0) + per pack, from now (owner round 6: added to what is left).
         * Journaled; nothing when the medication isn't counting.
         */
        suspend fun boughtPack(medicationId: String): MedUndo {
            // Review R-2: the bar says what the pen added (now − what was left), not now − the old stored count.
            var added: Int? = null
            val hint = ChangeHint(
                area = Area.MED,
                namesOf = { medNames(medicationId) },
                adjust = { s -> added?.let { s.copy(medValue = it) } ?: s },
            )
            return changes.record(hint) {
                db.withTransaction {
                    val old = db.medicationDao().get(medicationId)?.takeIf { it.deletedAt == null }
                        ?: return@withTransaction undoOf()
                    val pack = old.supplyPerPack ?: return@withTransaction undoOf()
                    val left = maxOf(supplyLeft(old) ?: 0, 0)
                    val now = (left + pack).coerceAtMost(SUPPLY_MAX)
                    added = now - left
                    db.medicationDao().upsert(
                        old.copy(
                            supplyCount = now,
                            supplySetAt = clock.nowMillis(),
                            updatedAt = stamps.stamp(old.updatedAt),
                        ),
                    )
                    undoOf(medications = mapOf(medicationId to old))
                }
            }
        }

        /**
         * FR-MA63: what is left = the count − the TAKEN doses (scheduled and extra) taken since it was set; derived,
         * never stored (an undone mark gives it back). Null when not counting. May be below 0 (shown as 0).
         */
        suspend fun supplyLeft(med: MedicationEntity): Int? {
            val count = med.supplyCount ?: return null
            val since = med.supplySetAt ?: return count
            return count - db.medDoseDao().live().count {
                it.medicationId == med.id && it.status == DoseStatus.TAKEN && (it.takenAt ?: Long.MIN_VALUE) >= since
            }
        }

        // ---- the mg backfill (016 FR-MA105) --------------------------------------------------------------------

        /**
         * FR-MA105 „כן“: [mg] on every TAKEN mark of [medicationId] whose dose-text snapshot is exactly [text] and that
         * has no mg yet — his own confirmation, never parsing (D-80). One journaled change; returns how many.
         */
        suspend fun backfillMg(medicationId: String, text: String, mg: Double): Int =
            changes.record(ChangeHint(area = Area.MED, namesOf = { medNames(medicationId) })) {
                db.withTransaction {
                    val value = validMg(mg) ?: return@withTransaction 0
                    val rows = pastWithoutMg(medicationId, text)
                    rows.forEach {
                        db.medDoseDao().upsert(it.copy(doseMg = value, updatedAt = stamps.stamp(it.updatedAt)))
                    }
                    rows.size
                }
            }

        /** FR-MA105: the marks the backfill question counts (the same rows [backfillMg] writes). */
        suspend fun pastWithoutMg(medicationId: String, text: String): List<MedDoseEntity> =
            db.medDoseDao().live().filter {
                it.medicationId == medicationId &&
                    it.status == DoseStatus.TAKEN &&
                    it.doseMg == null &&
                    it.doseText == text
            }

        // ---- hunger (016 FR-MA80) ------------------------------------------------------------------------------

        suspend fun hungers(): List<MedHungerEntity> = db.medHungerDao().live()

        fun observeHungers(): Flow<List<MedHungerEntity>> = db.medHungerDao().observeLive()

        /** FR-MA80: one hunger value 0–10 per logical day (`hunger-<day>`, replaced). Journaled. */
        suspend fun saveHunger(day: String, value: Int) {
            changes.record(ChangeHint(area = Area.MED)) { saveHungerNow(day, value) }
        }

        private suspend fun saveHungerNow(day: String, value: Int) =
            db.withTransaction {
                val id = MedHungerEntity.idOf(day)
                val old = db.medHungerDao().get(id)
                val v = value.coerceIn(0, HUNGER_MAX)
                if (old != null && old.deletedAt == null && old.value == v) return@withTransaction
                val now = clock.nowMillis()
                db.medHungerDao().upsert(
                    MedHungerEntity(
                        id = id,
                        createdAt = old?.createdAt ?: now,
                        updatedAt = stamps.stamp(old?.updatedAt ?: Long.MIN_VALUE),
                        deletedAt = null,
                        logicalDay = day,
                        value = v,
                    ),
                )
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
            val amount = med?.doseOn(dueDate)
            val row = MedDoseEntity(
                id = id,
                createdAt = old?.createdAt ?: now,
                updatedAt = at,
                medicationId = medicationId,
                logicalDay = clock.stamp(taken ?: now).logicalDay,
                dueAt = dueAt,
                takenAt = taken,
                status = status,
                doseText = amount?.text.orEmpty(),
                site = site.takeIf { status == DoseStatus.TAKEN && med?.form == MedForm.INJECTION },
                doseMg = amount?.mg.takeIf { status == DoseStatus.TAKEN },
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

        private suspend fun answerFirstNow(
            medicationId: String,
            due: DueDose,
            takenAt: Long,
            site: InjectionSite? = null,
        ): DoseWrite =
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
                when (val w = answer(medicationId, due.date, due.at, DoseStatus.TAKEN, taken, site)) {
                    is DoseWrite.Written -> moved?.let {
                        val doses = (w.undo as MedUndo.Rows).doses
                        w.copy(undo = undoOf(doses = doses, medications = mapOf(medicationId to it)))
                    } ?: w
                    is DoseWrite.AlreadyMarked -> w
                }
            }

        /**
         * 016 FR-MA40 (A-16): the area's one entry for a mark — „נלקח“ / „לא לקחתי“ for [due], the hero's target.
         * Refused with the row it found when the due is already answered ([DoseWrite.AlreadyMarked]; the UI then opens
         * the History sheet). The time is never in the future and never more than [WEEK_BACK_DAYS] before the due
         * (A-17's floor; the picker also keeps the previous dose's time). A due before the start day moves the start
         * day back, as [answerFirst]. The mark snapshots the amount in effect on the due's date (A-17).
         */
        suspend fun answerDue(
            medicationId: String,
            due: DueDose,
            status: DoseStatus,
            takenAt: Long? = null,
            site: InjectionSite? = null,
        ): DoseWrite =
            changes.record(ChangeHint(area = Area.MED, namesOf = { medNames(medicationId) })) {
                db.withTransaction {
                    val now = clock.nowMillis()
                    val taken = (takenAt ?: now).coerceAtMost(now)
                        .coerceAtLeast(minOf(now, due.at - WEEK_BACK_DAYS * DAY_MILLIS))
                    val med = db.medicationDao().get(medicationId)?.takeIf { it.deletedAt == null }
                    val beforeStart = med != null && due.date.isBefore(LocalDate.parse(med.startDay))
                    when {
                        status == DoseStatus.TAKEN && beforeStart -> answerFirstNow(medicationId, due, taken, site)
                        else -> answerNow(medicationId, due.date, due.at, status, taken, site)
                    }
                }
            }

        /**
         * 016 A-28: a History correction — TAKEN ↔ SKIPPED (SKIPPED clears the time, the site and the mg), a time
         * (never in the future, never more than [WEEK_BACK_DAYS] before its due) or a site (an injection only). The row
         * keeps its id, so it still answers its due; it never moves the schedule. Journaled; returns the Undo.
         */
        suspend fun correctDose(
            id: String,
            status: DoseStatus,
            takenAt: Long? = null,
            site: InjectionSite? = null,
        ): MedUndo =
            changes.record(
                ChangeHint(area = Area.MED, namesOf = { medNames(db.medDoseDao().get(id)?.medicationId) }),
            ) {
                db.withTransaction {
                    val old = db.medDoseDao().get(id)?.takeIf { it.deletedAt == null }
                        ?: return@withTransaction undoOf()
                    val row = corrected(old, db.medicationDao().get(old.medicationId), status, takenAt, site)
                    if (row == old) return@withTransaction undoOf()
                    db.medDoseDao().upsert(row.copy(updatedAt = stamps.stamp(old.updatedAt)))
                    undoOf(doses = mapOf(id to old))
                }
            }

        /** A-28: [old] as corrected — the time within its floor, the site for an injection, the mg of its due. */
        private suspend fun corrected(
            old: MedDoseEntity,
            med: MedicationEntity?,
            status: DoseStatus,
            takenAt: Long?,
            site: InjectionSite?,
        ): MedDoseEntity {
            if (status != DoseStatus.TAKEN) {
                return old.copy(status = status, takenAt = null, site = null, doseMg = null)
            }
            val now = clock.nowMillis()
            val floor = old.dueAt?.let { it - WEEK_BACK_DAYS * DAY_MILLIS } ?: Long.MIN_VALUE
            val taken = (takenAt ?: old.takenAt ?: old.dueAt ?: now).coerceAtMost(now).coerceAtLeast(minOf(floor, now))
            val keptSite = old.site.takeIf { old.status == DoseStatus.TAKEN }
            val dueDate = DoseIds.dueDate(old.id, old.medicationId) ?: LocalDate.parse(old.logicalDay)
            return old.copy(
                status = status,
                takenAt = taken,
                site = (site ?: keptSite).takeIf { med?.form == MedForm.INJECTION },
                doseMg = old.doseMg ?: med?.doseOn(dueDate)?.mg,
                logicalDay = clock.stamp(taken).logicalDay,
            )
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
            val day = clock.stamp(takenAt).logicalDay
            val amount = med?.doseOn(LocalDate.parse(day))
            val row = MedDoseEntity(
                id = id,
                createdAt = clock.nowMillis(),
                updatedAt = stamps.stamp(),
                medicationId = medicationId,
                logicalDay = day,
                takenAt = takenAt,
                status = DoseStatus.TAKEN,
                doseText = amount?.text.orEmpty(),
                site = site.takeIf { med?.form == MedForm.INJECTION },
                doseMg = amount?.mg,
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

        /**
         * 1.9.8 T738 (BUG-211): an extra dose („נוספת“) removed from History — a tombstone, journaled, the bar's Undo
         * brings it back. Only an unscheduled log: a scheduled answer is corrected to „לא נלקח“ instead.
         */
        suspend fun removeExtraDose(id: String): MedUndo =
            changes.record(ChangeHint(area = Area.MED)) {
                db.withTransaction {
                    val old = db.medDoseDao().get(id)
                        ?.takeIf { it.deletedAt == null && DoseIds.dueDate(it.id, it.medicationId) == null }
                        ?: return@withTransaction undoOf()
                    db.medDoseDao().upsert(
                        old.copy(updatedAt = stamps.stamp(old.updatedAt), deletedAt = clock.nowMillis()),
                    )
                    undoOf(doses = mapOf(id to old))
                }
            }

        /** 016 T734a (FR-MA94 row 3): a day's symptom removed in Tools — kept as a tombstone, journaled, undoable. */
        suspend fun removeSymptom(id: String): MedUndo =
            changes.record(ChangeHint(area = Area.MED)) {
                db.withTransaction {
                    val old = db.medSideEffectDao().get(id)?.takeIf { it.deletedAt == null }
                        ?: return@withTransaction undoOf()
                    db.medSideEffectDao().upsert(
                        old.copy(updatedAt = stamps.stamp(old.updatedAt), deletedAt = clock.nowMillis()),
                    )
                    refreshNames()
                    undoOf(sideEffects = mapOf(id to old))
                }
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

        /**
         * 016 T734b (FR-MA94 row 5, gaps G-13): delete a task — a tombstone (merges see the deletion), its text blanked
         * only by „מחק את נתוני הליווי“. Journaled; the bar's Undo brings it back.
         */
        suspend fun deleteTask(id: String): MedUndo =
            changes.record(ChangeHint(area = Area.MED)) {
                db.withTransaction {
                    val old =
                        db.medTaskDao().get(id)?.takeIf { it.deletedAt == null } ?: return@withTransaction undoOf()
                    val now = clock.nowMillis()
                    db.medTaskDao().upsert(old.copy(deletedAt = now, updatedAt = stamps.stamp(old.updatedAt)))
                    refreshNames()
                    undoOf(tasks = mapOf(id to old))
                }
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
            db.medicationDao().all().filter {
                it.deletedAt == null || it.name.isNotEmpty() || it.hasModuleNumbers()
            }.forEach {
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
                        // 016 A-9: the numbers he typed go too.
                        ingredient = null,
                        doseMg = null,
                        supplyPerPack = null,
                        supplyCount = null,
                        supplySetAt = null,
                    ),
                )
            }
            db.medDoseDao().all().forEach {
                val at = stamps.stamp(it.updatedAt)
                db.medDoseDao().upsert(
                    it.copy(
                        updatedAt = at,
                        deletedAt = it.deletedAt ?: at,
                        doseText = "",
                        site = null,
                        note = null,
                        doseMg = null,
                    ),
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
            db.medHungerDao().all().forEach {
                val at = stamps.stamp(it.updatedAt)
                db.medHungerDao().upsert(it.copy(updatedAt = at, deletedAt = it.deletedAt ?: at, value = 0))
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

            /** 016 FR-MA103: was 120 (cut silently); the form shows the limit, [guard] is the last line only. */
            const val INSTRUCTIONS_MAX = 1000
            const val NOTE_MAX = 200

            /** 016 FR-MA63: doses in a pack and the count, both kept within reason. */
            const val SUPPLY_MAX = 999

            /** 016 FR-MA80: hunger 0–10. */
            const val HUNGER_MAX = 10

            /** 016 A-17: a mark's time is never more than this before its due (one rule: `MarkTime`). */
            const val WEEK_BACK_DAYS = app.kalil.core.med.MarkTime.WEEK_BACK_DAYS
            private const val DAY_MILLIS = 86_400_000L
            private const val MINUTES_PER_DAY = 24 * 60
            private const val TAG = "MedicationRepository"

            /**
             * 016 FR-MA103: how many times [guard] cut a text — the UI stops input at each limit, so a test proves this
             * stays 0 (the cut is a last line, never a silent rule).
             */
            @Volatile var guardHits: Int = 0
                private set

            /** The last guard: cuts [text] to [max] and logs the field (never its words, D-80). */
            internal fun guard(text: String, max: Int, field: String): String {
                if (text.length <= max) return text
                guardHits++
                KLog.w(TAG, "cut $field at $max (the form should have stopped it)")
                return text.take(max)
            }

            internal fun resetGuardForTest() {
                guardHits = 0
            }

            /** FR-MA104: > 0 and < 1,000, else none. */
            fun validMg(mg: Double?): Double? = mg?.takeIf { it > 0 && it < DoseChanges.MG_LIMIT && !it.isNaN() }

            private fun MedicationEntity.hasModuleNumbers() =
                ingredient != null ||
                    doseMg != null ||
                    supplyPerPack != null ||
                    supplyCount != null ||
                    supplySetAt != null

            private val json = Json { ignoreUnknownKeys = true }

            fun decodeRanges(text: String?): List<OffRangeRow> = text?.let {
                runCatching { json.decodeFromString(ListSerializer(OffRangeRow.serializer()), it) }.getOrNull()
            }.orEmpty()

            fun encodeRanges(ranges: List<OffRangeRow>): String =
                json.encodeToString(ListSerializer(OffRangeRow.serializer()), ranges)
        }
    }
