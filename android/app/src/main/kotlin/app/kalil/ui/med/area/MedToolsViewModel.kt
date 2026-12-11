package app.kalil.ui.med.area

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.HistoryLine
import app.kalil.core.med.HistoryWeek
import app.kalil.core.med.HungerWeek
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedHistory
import app.kalil.core.med.MedHunger
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedWeek
import app.kalil.core.med.Severity
import app.kalil.core.med.SitesOff
import app.kalil.core.med.Symptom
import app.kalil.core.med.SymptomDay
import app.kalil.core.med.SymptomDays
import app.kalil.core.med.SymptomEntry
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedSideEffectEntity
import app.kalil.data.entity.MedTaskEntity
import app.kalil.data.entity.MedicationEntity
import app.kalil.data.repo.DayClock
import app.kalil.med.MedDeviceEffects
import app.kalil.med.MedicationRepository
import app.kalil.med.SideEffectWrites
import app.kalil.med.enabledSites
import app.kalil.med.mark
import app.kalil.med.plan
import app.kalil.med.schedules
import app.kalil.med.suggestSite
import app.kalil.ui.med.TaskDraft
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** One medication's History (FR-MA94 row 1): its weeks, newest first. */
data class HistoryMedUi(val med: MedicationEntity, val weeks: List<HistoryWeek>)

/** One injection's sites (FR-MA94 row 2): the next in the rotation, the last 8 with their days, the ones he uses. */
data class SitesUi(
    val med: MedicationEntity,
    val suggested: InjectionSite?,
    val last: List<Pair<LocalDate, InjectionSite>>,
    val enabled: Set<InjectionSite>,
)

/** 016 T734a (FR-MA94, MA95): Tools' data — History, sites, symptoms and hunger. Read only; writes go to the repo. */
data class MedToolsUi(
    val loaded: Boolean = false,
    val on: Boolean = false,
    val today: LocalDate = NO_DAY,
    val now: Long = 0L,
    val zone: ZoneId = ZoneId.of("UTC"),
    /** „{n} סומנו“: his answered doses (taken or not), extras included. */
    val marked: Int = 0,
    val history: List<HistoryMedUi> = emptyList(),
    val sites: List<SitesUi> = emptyList(),
    val symptoms: List<SymptomDay> = emptyList(),
    /** The live rows of the last 28 days (a day's sheet shows and edits them). */
    val symptomRows: List<MedSideEffectEntity> = emptyList(),
    val hunger: List<HungerWeek> = emptyList(),
    val doses: List<MedDoseEntity> = emptyList(),
    /** T734b (rows 5, 7, 8): his tasks; every live medication, the active ones in their order, then the ended. */
    val tasks: List<MedTaskEntity> = emptyList(),
    val meds: List<MedicationEntity> = emptyList(),
    /** FR-MA63: what is left now, per counting medication (derived, never stored). */
    val supplyLeft: Map<String, Int> = emptyMap(),
) {
    val active: List<MedicationEntity> get() = meds.filter { it.endedDay == null }
    val ended: List<MedicationEntity> get() = meds.filter { it.endedDay != null }

    /**
     * FR-MA95: the mark sheet for a History line — its due (an extra: its own time). A-17 floor (review R-6): at
     * most 6 days before it and after the previous answered dose of this medication — the repository's own rule.
     */
    fun sheetFor(med: MedicationEntity, line: HistoryLine): MarkSheetUi {
        val target = line.due ?: app.kalil.core.med.DueDose(med.id, line.day, line.at)
        val kept = line.mark?.takeIf { it.status == DoseStatus.TAKEN && it.takenAt != null }
        val lastSite = doses.filter { it.medicationId == med.id && it.site != null && it.id != line.mark?.id }
            .maxByOrNull { it.takenAt ?: 0L }?.site
        return MarkSheetUi(
            med = med,
            target = target,
            late = true,
            floor = app.kalil.core.med.MarkTime.floor(
                target,
                doses.filter { it.medicationId == med.id && it.id != line.mark?.id }
                    .mapNotNull { it.takenAt }.filter { it < target.at }.maxOrNull(),
            ),
            // BUG-207: a dose already taken keeps its own time and site; „מוצע“ (the rotation's next) is not offered
            // for a correction — it describes the next dose, not this one.
            suggested = suggestSite(med, doses)?.site.takeIf { med.form == MedForm.INJECTION && kept == null },
            lastSite = lastSite,
            keepAt = kept?.takenAt,
            keepSite = kept?.site.takeIf { med.form == MedForm.INJECTION },
        )
    }
}

/** What Tools asks the screen to show once (the help card after a red flag logged for today, 1.8 FR-RX34). */
sealed interface MedToolsEvent {
    data object OpenHelp : MedToolsEvent
}

@HiltViewModel
class MedToolsViewModel
    @Inject
    constructor(
        private val repo: MedicationRepository,
        private val clock: DayClock,
        private val symptoms: SideEffectWrites,
        private val device: MedDeviceEffects,
    ) : ViewModel() {
        private val resumed = MutableStateFlow(0)
        private val _events = MutableSharedFlow<MedToolsEvent>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
        val events: SharedFlow<MedToolsEvent> = _events

        /** Re-read on resume (History's „עוד פתוח“ and the 28 days move with the clock). */
        fun refresh() {
            resumed.value += 1
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        val ui: StateFlow<MedToolsUi> = resumed.flatMapLatest {
            val today = LocalDate.parse(clock.today())
            combine(
                combine(repo.observeSettings(), repo.observeMedications(), repo.observeDoses(), ::Triple),
                repo.observeSideEffectsSince(today.minusDays(SymptomDays.DAYS - 1).toString()),
                repo.observeHungers(),
                repo.observeTasks(),
            ) { (settings, meds, doses), effects, hungers, tasks ->
                if (settings?.enabled != true) return@combine MedToolsUi(loaded = true)
                build(
                    meds,
                    doses,
                    repo.offRanges(settings),
                    effects,
                    hungers.associate {
                        LocalDate.parse(it.logicalDay) to it.value
                    },
                    today,
                ).copy(tasks = tasks)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), MedToolsUi())

        @Suppress("LongParameterList")
        private suspend fun build(
            meds: List<MedicationEntity>,
            doses: List<MedDoseEntity>,
            off: List<app.kalil.core.med.OffRange>,
            effects: List<MedSideEffectEntity>,
            hungers: Map<LocalDate, Int>,
            today: LocalDate,
        ): MedToolsUi {
            val now = clock.nowMillis()
            val zone = clock.zone()
            val dsh = clock.dayStartHour()
            val live = doses.filter { it.deletedAt == null }
            val ordered = meds.sortedWith(compareBy({ it.endedDay != null }, { it.sortOrder }, { it.createdAt }))
            return MedToolsUi(
                loaded = true,
                on = true,
                today = today,
                now = now,
                zone = zone,
                marked = live.count { it.status != null },
                history = ordered.mapNotNull { med -> historyOf(med, live, off, now, zone, dsh) },
                sites = ordered.filter { it.form == MedForm.INJECTION && it.endedDay == null }.map { med ->
                    SitesUi(
                        med = med,
                        suggested = suggestSite(med, live)?.site,
                        last = live.filter { it.medicationId == med.id && it.site != null }
                            .filter { it.status == DoseStatus.TAKEN && it.takenAt != null }
                            .sortedByDescending { it.takenAt }
                            .take(LAST_SITES)
                            .map { LogicalDay.of(it.takenAt!!, zone, dsh) to it.site!! },
                        enabled = med.enabledSites(),
                    )
                },
                symptoms = SymptomDays.of(
                    effects.map { SymptomEntry(it.id, LocalDate.parse(it.logicalDay), it.symptom, it.severity) },
                    today,
                ),
                symptomRows = effects,
                hunger = MedHunger.weeks(hungers),
                doses = live,
                meds = ordered,
                supplyLeft = ordered.mapNotNull { med ->
                    val count = med.supplyCount ?: return@mapNotNull null
                    val taken = live.filter { it.medicationId == med.id && it.status == DoseStatus.TAKEN }
                        .mapNotNull { it.takenAt }
                    med.id to app.kalil.core.med.Supply.left(count, med.supplySetAt, taken)
                }.toMap(),
            )
        }

        @Suppress("LongParameterList")
        private fun historyOf(
            med: MedicationEntity,
            live: List<MedDoseEntity>,
            off: List<app.kalil.core.med.OffRange>,
            now: Long,
            zone: ZoneId,
            dsh: Int,
        ): HistoryMedUi? {
            val marks = live.filter { it.medicationId == med.id }.map { it.mark() }
            val scheduled = med.schedule != MedSchedule.NONE || med.schedules().any { it.schedule != MedSchedule.NONE }
            val rows = if (scheduled) {
                MedWeek.history(med.plan(), med.schedules(), marks, off, med.eveMin, now, zone, dsh)
            } else {
                emptyList()
            }
            val answering = rows.mapNotNull { it.mark?.id }.toSet()
            val extras = marks.filter { it.id !in answering && it.status == DoseStatus.TAKEN }
            val weeks = MedHistory.weeks(rows, extras, med.schedules(), zone, dsh)
            return HistoryMedUi(med, weeks).takeIf { weeks.isNotEmpty() }
        }

        /**
         * FR-MA95: answer or correct a History line — a due with nothing written gets an answer (`answerDue`), a
         * written one is corrected in place (`correctDose`, same id). Journaled; never moves the schedule.
         */
        fun answer(med: MedicationEntity, line: HistoryLine, status: DoseStatus, at: Long?, site: InjectionSite?) {
            viewModelScope.launch {
                val mark = line.mark
                val due = line.due
                when {
                    mark != null -> repo.correctDose(mark.id, status, at, site)
                    due != null -> repo.answerDue(med.id, due, status, at, site)
                }
            }
        }

        /** FR-MA94 row 2: a site on or off for [med] (the last one on stays on). */
        fun setSite(med: MedicationEntity, site: InjectionSite, on: Boolean) {
            val offNow = SitesOff.decode(med.sitesOff)
            val next = if (on) offNow - site else offNow + site
            if (next.containsAll(InjectionSite.entries)) return
            viewModelScope.launch { repo.setSitesOff(med.id, next) }
        }

        /**
         * FR-MA94 row 3: a symptom on [day] — today through the 1.8 write (the help card still opens by itself once
         * after a red flag, the safer choice), an earlier day exactly as chosen.
         */
        fun logSymptom(day: LocalDate, symptom: Symptom, severity: Severity, note: String?) {
            viewModelScope.launch {
                if (day.toString() == clock.today()) {
                    if (symptoms.log(symptom, severity, note).openCareCard) _events.emit(MedToolsEvent.OpenHelp)
                } else {
                    repo.logSymptom(symptom, severity, note, day = day.toString(), exact = true)
                }
            }
        }

        /** A logged symptom's severity, changed in the day's sheet (exact, as chosen). */
        fun setSeverity(row: MedSideEffectEntity, severity: Severity) {
            if (row.symptom == Symptom.OTHER || row.severity == severity) return
            viewModelScope.launch {
                repo.logSymptom(row.symptom, severity, row.note, day = row.logicalDay, exact = true)
            }
        }

        // ---- T734b: tasks, my medications, reminders (FR-MA94 rows 5, 7, 8; FR-MA97) -------------------------------

        /** Row 5: a new task ([editId] null) or the same task changed (its kind, date, reminder, repeat). Journaled. */
        fun saveTask(draft: TaskDraft, editId: String? = null) {
            viewModelScope.launch {
                val old = editId?.let { id -> ui.value.tasks.firstOrNull { it.id == id } }
                val base = old?.copy(dueDay = draft.dueDay) ?: repo.newTask(draft.kind, draft.dueDay)
                repo.saveTask(
                    base.copy(
                        title = draft.title.takeIf { it.isNotBlank() },
                        remindDaysBefore = draft.remindDaysBefore,
                        remindAtMin = draft.remindDaysBefore?.let { draft.remindAtMin },
                        repeatMonths = draft.repeatMonths,
                    ),
                )
            }
        }

        /** Row 5 (gaps G-13): delete a task (a tombstone; Undo in the bar). Its reminder notification goes too. */
        fun deleteTask(id: String) {
            viewModelScope.launch {
                repo.deleteTask(id)
                device.taskAnswered(id, true)
            }
        }

        /** Row 5 (FR-RX62/RX63, as 1.8): „בוצע“ in one tap (a repeating one creates the next), or „פתח שוב“. */
        fun setTaskDone(id: String, done: Boolean) {
            viewModelScope.launch {
                val task = ui.value.tasks.firstOrNull { it.id == id } ?: return@launch
                repo.setDone(id, done, repo.nextRepeat(task).takeIf { done })
                device.taskAnswered(id, done) // 010 FR-L45: done in the app → its reminder notification goes too
            }
        }

        /** FR-MA97: end a treatment after the one question. Journaled (A-6: a revert goes through its slot rules). */
        fun end(id: String) {
            viewModelScope.launch { repo.endMedication(id) }
        }

        /** Row 7: one place up or down among the active medications. */
        fun move(id: String, up: Boolean) {
            viewModelScope.launch { repo.moveMedication(id, up) }
        }

        /** Row 7 (FR-MA63): start, correct („יש לי עכשיו X מנות“) or stop counting. */
        fun setSupply(id: String, perPack: Int?, left: Int?) {
            viewModelScope.launch { repo.setSupply(id, perPack, left) }
        }

        /** Row 8: the dose reminder and the evening-before notice. */
        fun setReminders(med: MedicationEntity, reminderOn: Boolean, eveOn: Boolean, eveMin: Int) {
            viewModelScope.launch { repo.setReminders(med.id, reminderOn, eveOn, eveMin) }
        }

        /** The clock's now, read when the mark sheet opens. */
        fun now(): Long = clock.nowMillis()

        fun removeSymptom(id: String) {
            viewModelScope.launch { repo.removeSymptom(id) }
        }

        /** 1.9.8 T738 (BUG-211): „מחק את הרישום“ on an extra dose in History — journaled, undo in the bar. */
        fun removeExtra(id: String) {
            viewModelScope.launch { repo.removeExtraDose(id) }
        }

        private companion object {
            const val STOP_MS = 5_000L
            const val LAST_SITES = 8
        }
    }
