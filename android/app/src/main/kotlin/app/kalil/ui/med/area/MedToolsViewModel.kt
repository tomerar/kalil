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
import app.kalil.data.entity.MedicationEntity
import app.kalil.data.repo.DayClock
import app.kalil.med.MedicationRepository
import app.kalil.med.SideEffectWrites
import app.kalil.med.enabledSites
import app.kalil.med.mark
import app.kalil.med.plan
import app.kalil.med.schedules
import app.kalil.med.suggestSite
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
) {
    /** FR-MA95: the mark sheet for a History line — its due (an extra: its own time), floored a week before it. */
    fun sheetFor(med: MedicationEntity, line: HistoryLine): MarkSheetUi {
        val target = line.due ?: app.kalil.core.med.DueDose(med.id, line.day, line.at)
        val lastSite = doses.filter { it.medicationId == med.id && it.site != null && it.id != line.mark?.id }
            .maxByOrNull { it.takenAt ?: 0L }?.site
        return MarkSheetUi(
            med = med,
            target = target,
            late = true,
            floor = target.at - WEEK_MILLIS,
            suggested = suggestSite(med, doses)?.site.takeIf { med.form == MedForm.INJECTION },
            lastSite = lastSite,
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
            ) { (settings, meds, doses), effects, hungers ->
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
                )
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
            val ordered = meds.sortedWith(compareBy({ it.endedDay != null }, { it.sortOrder }))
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

        /** The clock's now, read when the mark sheet opens. */
        fun now(): Long = clock.nowMillis()

        fun removeSymptom(id: String) {
            viewModelScope.launch { repo.removeSymptom(id) }
        }

        private companion object {
            const val STOP_MS = 5_000L
            const val LAST_SITES = 8
        }
    }

private const val WEEK_MILLIS = 7 * 86_400_000L
