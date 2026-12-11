package app.kalil.ui.med.area

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.HeroKind
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.data.repo.DayClock
import app.kalil.med.DoseWrite
import app.kalil.med.MedicationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

private data class Inputs(
    val settings: app.kalil.data.entity.MedSettingsEntity?,
    val meds: List<app.kalil.data.entity.MedicationEntity>,
    val doses: List<app.kalil.data.entity.MedDoseEntity>,
    val rows: List<app.kalil.data.entity.WeightEntryEntity>,
    val flags: DeviceFlags?,
)

/** The area's device-local one-time rows: the level hint (plan §2.1) and „האזור התחדש“ (A-2). */
private data class DeviceFlags(val hintHidden: Boolean, val newSeen: Boolean)

/** FR-MA77: his weigh-ins (every stored one, as Progress's dots, O-2) and the trend, by day — never stored. */
internal class WeightByDay(
    val weighIns: Map<java.time.LocalDate, Double>,
    val trend: Map<java.time.LocalDate, Double>,
) {
    companion object {
        fun of(rows: List<app.kalil.data.entity.WeightEntryEntity>): WeightByDay {
            val live = rows.filter { it.deletedAt == null }
            val points = live.map { app.kalil.core.trend.WeightPoint(java.time.LocalDate.parse(it.logicalDay), it.kg) }
            val trend = app.kalil.core.trend.WeightTrend.compute(points, app.kalil.domain.ConfirmedWeights.days(live))
            return WeightByDay(
                weighIns = points.associate { it.day to it.kg },
                trend = trend.associate { it.day to it.trendKg },
            )
        }
    }
}

/** What an area write did, for its line (FR-MA14; the change bar's own sentence arrives with T730c). */
sealed interface MedAreaEvent {
    data class Taken(val at: Long, val site: InjectionSite?) : MedAreaEvent

    data object Skipped : MedAreaEvent

    /** A-16: another surface (a notification, another device) answered it first — nothing written. */
    data object AlreadyMarked : MedAreaEvent
}

/**
 * 016 T730b (FR-MA10…MA35, A-31, A-32): the area page — every live medication and dose row of the module, re-read at
 * the hero's next boundary, on any change and on resume ([refresh]). The one-tap writes: the DUE pill (now, with the
 * suggested site, FR-MA43), „לא לקחתי“ in LATE (FR-MA44) and a row's circle (FR-MA31). Every write goes through the
 * repository's journaled `answerDue` (P14).
 */
@HiltViewModel
class MedAreaViewModel
    @Inject
    constructor(
        private val repo: MedicationRepository,
        private val clock: DayClock,
        private val weights: app.kalil.data.repo.WeightRepository,
        private val device: app.kalil.med.MedDeviceEffects,
    ) : ViewModel() {
        private val flags = MutableStateFlow<DeviceFlags?>(null)
        private val resumed = MutableStateFlow(0)
        private val _events = MutableSharedFlow<MedAreaEvent>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
        val events: SharedFlow<MedAreaEvent> = _events

        fun refresh() {
            resumed.value += 1
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        val ui: StateFlow<MedAreaUi> = combine(
            combine(repo.observeSettings(), repo.observeMedications(), repo.observeDoses(), ::Triple),
            weights.observeAll(),
            flags,
            resumed,
        ) { (settings, meds, doses), rows, f, _ -> Inputs(settings, meds, doses, rows, f) }
            .transformLatest { inputs ->
                val (settings, meds, doses) = inputs
                val rows = inputs.rows
                if (settings?.enabled != true) {
                    emit(MedAreaUi(loaded = true, on = false))
                    return@transformLatest
                }
                val off = repo.offRanges(settings)
                val flagsNow = inputs.flags
                    ?: DeviceFlags(device.levelHintHidden(), device.areaNewSeen()).also { flags.value = it }
                val weight = WeightByDay.of(rows)
                while (true) {
                    val now = clock.nowMillis()
                    val ui = MedArea.build(
                        meds,
                        doses,
                        off,
                        now,
                        clock.zone(),
                        clock.dayStartHour(),
                        weight.weighIns,
                        weight.trend,
                        flagsNow.hintHidden,
                    ).copy(
                        introSeen = settings.introSeenAt != null,
                        areaNew = settings.introSeenAt != null && !flagsNow.newSeen,
                    )
                    emit(ui)
                    val next =
                        listOfNotNull(ui.hero?.state?.nextChangeAt) + ui.rows.mapNotNull { it.state.nextChangeAt }
                    val at = next.minOrNull() ?: break
                    delay((at - clock.nowMillis()).coerceIn(MIN_WAIT_MS, MAX_WAIT_MS))
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), MedAreaUi())

        /** FR-MA43: the DUE pill — marks the hero's dose now, with the suggested site for an injection. */
        fun markHeroNow() {
            val hero = ui.value.hero ?: return
            val due = hero.state.dose?.takeIf { hero.state.kind == HeroKind.DUE } ?: return
            write(hero.med.id, due, DoseStatus.TAKEN, hero.suggested.takeIf { hero.med.form == MedForm.INJECTION })
        }

        /** FR-MA44: „לא לקחתי“ in LATE — SKIPPED, journaled; never asks why. */
        fun skipHero() {
            val hero = ui.value.hero ?: return
            val due = hero.state.dose?.takeIf { hero.state.kind == HeroKind.LATE } ?: return
            write(hero.med.id, due, DoseStatus.SKIPPED, null)
        }

        /** FR-MA31 / FR-MA34: a row's circle — marks that medication's open dose now. */
        fun markRowNow(medicationId: String) {
            val row = ui.value.rows.firstOrNull { it.med.id == medicationId && it.markable } ?: return
            val due = row.state.dose ?: return
            write(row.med.id, due, DoseStatus.TAKEN, row.suggested.takeIf { row.med.form == MedForm.INJECTION })
        }

        /** FR-MA40…MA42: the sheet's „סיום“ — [sheet]'s target, at his time (clamped again by the repository). */
        fun markFromSheet(sheet: MarkSheetUi, takenAt: Long, site: InjectionSite?) {
            write(sheet.med.id, sheet.target, DoseStatus.TAKEN, site, takenAt)
        }

        /**
         * 016 T734d (FR-RX13, screen-map rows „מנה נוספת“ / as-needed „רשום מנה“): the mark sheet for a dose with no
         * due — chips „עכשיו“ and „שעה אחרת“ (the target is a minute ahead, so no „במועד“), the last 24 h at most.
         */
        fun extraSheet(medicationId: String): MarkSheetUi? {
            val u = ui.value
            val med = u.medications.firstOrNull { it.id == medicationId && it.endedDay == null } ?: return null
            val now = clock.nowMillis()
            val today = java.time.Instant.ofEpochMilli(now).atZone(clock.zone()).toLocalDate()
            val hero = u.hero?.takeIf { it.med.id == medicationId }
            val row = u.rows.firstOrNull { it.med.id == medicationId }
            val suggested = hero?.suggested ?: row?.suggested
            val state = hero?.state ?: row?.state
            // 1.9.8 T738 (BUG-212): a weekly dose already marked in the last six days — said, never refused.
            val weekTakenAt = listOfNotNull(state?.mark, state?.last)
                .filter { it.status == DoseStatus.TAKEN }
                .mapNotNull { it.takenAt }
                .maxOrNull()
                ?.takeIf { (hero?.schedule ?: row?.schedule) == MedSchedule.WEEKLY && now - it < WEEK_LINE_MS }
            return MarkSheetUi(
                med = med,
                target = app.kalil.core.med.DueDose(med.id, today, now + 1),
                late = false,
                floor = now - EXTRA_BACK_MS,
                suggested = suggested.takeIf { med.form == MedForm.INJECTION },
                extra = true,
                weekTakenAt = weekTakenAt,
            )
        }

        /** The extra sheet's „סיום“: an unscheduled TAKEN row at his time (journaled, undo in the bar). */
        fun logExtra(sheet: MarkSheetUi, takenAt: Long, site: InjectionSite?) {
            viewModelScope.launch {
                if (repo.logExtra(sheet.med.id, takenAt, site) is DoseWrite.Written) {
                    _events.emit(MedAreaEvent.Taken(takenAt, site))
                }
            }
        }

        /** FR-MA64 „קניתי עט“ / „קניתי חבילה“: journaled; the change bar says „נוספו … · עכשיו …“. */
        fun bought(medicationId: String) {
            viewModelScope.launch { repo.boughtPack(medicationId) }
        }

        /** The clock's now, read when a sheet opens (its chips say „עכשיו, 10:03“). */
        fun now(): Long = clock.nowMillis()

        /** plan §2.1: „הבנתי“ on the one-time level hint. */
        fun hideLevelHint() {
            flags.value = flags.value?.copy(hintHidden = true)
            viewModelScope.launch { device.hideLevelHint() }
        }

        /** A-2: „הבנתי“ on the one-time „האזור התחדש“ line. */
        fun hideAreaNew() {
            flags.value = flags.value?.copy(newSeen = true)
            viewModelScope.launch { device.markAreaNewSeen() }
        }

        /** FR-MA04: the intro's „הבנתי“ — a first open in 1.9.7 itself needs no „האזור התחדש“ line (A-2). */
        fun introSeen() {
            flags.value = flags.value?.copy(newSeen = true)
            viewModelScope.launch {
                device.markAreaNewSeen()
                repo.markIntroSeen()
            }
        }

        private fun write(
            medicationId: String,
            due: app.kalil.core.med.DueDose,
            status: DoseStatus,
            site: InjectionSite?,
            at: Long? = null,
        ) {
            viewModelScope.launch {
                val takenAt = (at ?: clock.nowMillis()).takeIf { status == DoseStatus.TAKEN }
                val event = when (repo.answerDue(medicationId, due, status, takenAt, site)) {
                    is DoseWrite.AlreadyMarked -> MedAreaEvent.AlreadyMarked
                    else -> if (takenAt != null) MedAreaEvent.Taken(takenAt, site) else MedAreaEvent.Skipped
                }
                _events.emit(event)
            }
        }

        private companion object {
            const val STOP_MS = 5_000L
            const val MIN_WAIT_MS = 1_000L
            const val MAX_WAIT_MS = 3_600_000L
            const val EXTRA_BACK_MS = 24 * 3_600_000L
            const val WEEK_LINE_MS = 6 * 24 * 3_600_000L
        }
    }
