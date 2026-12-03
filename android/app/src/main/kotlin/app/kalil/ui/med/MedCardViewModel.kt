package app.kalil.ui.med

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.DueDose
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedCard
import app.kalil.core.med.MedCardModel
import app.kalil.core.med.ModuleEntry
import app.kalil.core.med.ModuleGate
import app.kalil.core.med.SiteSuggestion
import app.kalil.core.med.TakenChoice
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedicationEntity
import app.kalil.data.repo.DayClock
import app.kalil.med.DoseWrite
import app.kalil.med.MedUndo
import app.kalil.med.MedicationRepository
import app.kalil.med.log
import app.kalil.med.mark
import app.kalil.med.plan
import app.kalil.med.suggestSite
import app.kalil.notify.MedAlarmPlanner
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** Today's medication card (009 T568); [on] false = nothing on Today (P13, the module's gate). */
data class MedCardUi(
    val on: Boolean = false,
    val model: MedCardModel = MedCardModel(emptyList(), null, noMedication = false),
    val medications: Map<String, MedicationEntity> = emptyMap(),
    /** Live dose rows by id (the answered line's time). */
    val doses: Map<String, MedDoseEntity> = emptyMap(),
    val suggestions: Map<String, SiteSuggestion> = emptyMap(),
    val now: Long = 0L,
    val zone: ZoneId = ZoneId.systemDefault(),
    val dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
    /** Today's side-effect rows (the chips in Today's sheet show their severity). */
    val todaySymptoms: List<app.kalil.data.entity.MedSideEffectEntity> = emptyList(),
    /** FR-RX25: vomiting or diarrhea logged today → the fluids line. */
    val fluids: Boolean = false,
    /** FR-RX46 (NC-6 (a)): from the first day of week 4 after a medication's start, once. */
    val week4: Boolean = false,
) {
    val today: LocalDate get() = LogicalDay.of(now, zone, dayStartHour)
}

/** 009 T570: what Today's protein and calories read now — the protein chips' input (FR-RX21). */
data class TodayIntake(
    val day: String,
    val proteinG: Int,
    val proteinTargetG: Int,
    val eatenKcal: Int,
    val targetKcal: Int,
    val showTargets: Boolean,
    val hebrew: Boolean,
)

/** 009 T570 (FR-RX21, RX23, RX24): the protein chips and the low-intake line, null = nothing to show. */
data class MedCareUi(
    val gap: app.kalil.core.med.ProteinGapResult? = null,
    val lowIntake: app.kalil.med.LowIntakeLine? = null,
)

/** What one answer tells Today: a line, with the Undo (P9), or „כבר סומן ב-18:04“ (FR-RX13). */
sealed interface MedCardEvent {
    data class Answered(val undo: MedUndo, val status: DoseStatus, val at: Long, val site: InjectionSite?) :
        MedCardEvent

    data class AlreadyMarked(val at: Long) : MedCardEvent

    data class Symptom(
        val undo: MedUndo,
        val symptom: app.kalil.core.med.Symptom,
        val severity: app.kalil.core.med.Severity,
        val note: String?,
        val openCareCard: Boolean,
    ) : MedCardEvent
}

/**
 * 009 T568 (FR-RX12, RX13, RX18; NC-8 (a), A-11): the card's state from Room and the clock, and the answers. Every
 * write goes through [MedicationRepository.answer] — one row per due, so a second „נלקח“ (the notification first,
 * a double tap, a recreated screen) is refused, never doubled.
 */
@HiltViewModel
class MedCardViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val repo: MedicationRepository,
        private val clock: DayClock,
        private val symptoms: app.kalil.med.SideEffectWrites,
        private val careSource: app.kalil.med.MedCareSource,
    ) : ViewModel() {
        /** Bumped on resume: the card's time window moves with the clock (due → unmarked → gone). */
        private val ticks = MutableStateFlow(0)

        val state: StateFlow<MedCardUi> = combine(
            repo.observeSettings(),
            repo.observeMedications(),
            repo.observeDoses(),
            ticks,
            kotlinx.coroutines.flow.flow {
                emitAll(repo.observeSideEffectsSince(LocalDate.parse(clock.today()).minusDays(1).toString()))
            },
        ) { settings, meds, doses, _, effects ->
            // P13: every card part (the card, the week-4 offer) is behind the one gate.
            if (settings == null || !ModuleGate.visible(ModuleEntry.TODAY_CARD, settings.enabled)) {
                return@combine MedCardUi()
            }
            val now = clock.nowMillis()
            val zone = clock.zone()
            val dsh = clock.dayStartHour()
            val today = LogicalDay.of(now, zone, dsh)
            val todays = effects.filter { it.logicalDay == today.toString() }
            val marks = doses.map { d -> d.mark().copy(answeredOn = LogicalDay.of(d.updatedAt, zone, dsh)) }
            MedCardUi(
                on = true,
                model = MedCard.of(meds.map { it.plan() }, marks, now, zone, dsh, repo.offRanges(settings)),
                medications = meds.associateBy { it.id },
                doses = doses.associateBy { it.id },
                suggestions = meds.mapNotNull { m -> suggestSite(m, doses)?.let { m.id to it } }.toMap(),
                now = now,
                zone = zone,
                dayStartHour = dsh,
                todaySymptoms = todays,
                fluids = app.kalil.core.med.SideEffects.fluidsLine(todays.map { it.log() }, today),
                // D9-05: „once“ lives in med_settings.summaryOffers (backed up), not on the device.
                week4 = WEEK4_OFFER !in settings.summaryOffers.split(',') &&
                    meds.any { m ->
                        m.endedDay == null && !LocalDate.parse(m.startDay).plusWeeks(WEEK4_FROM).isAfter(today)
                    },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), MedCardUi())

        val events = MutableSharedFlow<MedCardEvent>(extraBufferCapacity = 1)

        fun refresh() {
            ticks.value++
        }

        /** „נלקח“ (Due), „לקחתי“ with its time, or „לא לקחתי“ (SKIPPED) — then the dose notification goes. */
        fun answer(dose: DueDose, status: DoseStatus, takenAt: Long? = null, site: InjectionSite? = null) =
            viewModelScope.launch {
                val w = repo.answer(dose.medicationId, dose.date, dose.at, status, takenAt, site)
                when (w) {
                    is DoseWrite.Written -> {
                        state.value.medications[dose.medicationId]?.let { cancelReminder(it.notifSlot) }
                        val at = takenAt ?: clock.nowMillis()
                        val med = state.value.medications[dose.medicationId]
                        events.tryEmit(
                            MedCardEvent.Answered(
                                w.undo,
                                status,
                                at,
                                site.takeIf {
                                    med?.isInjection == true
                                },
                            ),
                        )
                    }
                    is DoseWrite.AlreadyMarked ->
                        events.tryEmit(MedCardEvent.AlreadyMarked(w.row.takenAt ?: w.row.updatedAt))
                }
            }

        /** „איך אתה מרגיש?“ from Today (A-11): the same write as the medication screen's chips. */
        fun logSymptom(
            symptom: app.kalil.core.med.Symptom,
            severity: app.kalil.core.med.Severity,
            note: String?,
        ) = viewModelScope.launch {
            val r = symptoms.log(symptom, severity, note)
            events.tryEmit(MedCardEvent.Symptom(r.undo, symptom, severity, note, r.openCareCard))
        }

        private val careState = MutableStateFlow(MedCareUi())

        /** 009 T570: the protein chips and the low-intake line for Today (empty while the module is off). */
        val care: StateFlow<MedCareUi> = careState

        /** Re-reads the chips and the line for what Today shows now (called on Today's changes and on resume). */
        fun updateCare(intake: TodayIntake) = viewModelScope.launch {
            if (!ModuleGate.visible(ModuleEntry.PROTEIN_CHIPS, state.value.on) || intake.day != clock.today()) {
                careState.value = MedCareUi()
                return@launch
            }
            val now = clock.nowMillis()
            val nowMin = LogicalDay.minuteOfDay(now, clock.stamp().tzOffsetMin)
            val gap = careSource.proteinGap(
                { windows ->
                    app.kalil.core.med.ProteinDay(
                        nowMin = nowMin,
                        windowEnds = windows,
                        proteinTargetG = intake.proteinTargetG.toDouble(),
                        proteinEatenG = intake.proteinG.toDouble(),
                        kcalEaten = intake.eatenKcal.toDouble(),
                        kcalTarget = intake.targetKcal.toDouble(),
                        showTargets = intake.showTargets,
                    )
                },
                intake.hebrew,
            )
            careState.value = MedCareUi(gap, careSource.lowIntake())
        }

        /** A protein chip (1 tap, P10): logged at its usual amount to the meal of now; Today's snackbar offers Undo. */
        fun logProtein(key: String, hebrew: Boolean) = viewModelScope.launch { careSource.logChip(key, hebrew) }

        /** The close-day sheet's header (FR-RX23): the low-intake line for [day], module on only. */
        suspend fun lowIntakeOn(day: String): app.kalil.med.LowIntakeLine? =
            if (ModuleGate.visible(ModuleEntry.LOW_INTAKE_LINE, state.value.on)) careSource.lowIntakeOn(day) else null

        /** The week-4 card: opened or „לא עכשיו“ — never again (FR-RX46). */
        fun week4Done() = viewModelScope.launch { repo.addSummaryOffer(WEEK4_OFFER) }

        fun undo(token: MedUndo) = viewModelScope.launch { repo.undo(token) }

        /** „לקחתי“ on an unmarked dose: the times to offer, the due time first (FR-RX18). */
        fun choices(dose: DueDose): List<TakenChoice> {
            val s = state.value
            val minute = s.medications[dose.medicationId]?.timeMin ?: return emptyList()
            return MedCard.takenChoices(dose, minute, clock.nowMillis(), s.zone, s.dayStartHour)
        }

        /** „שעה אחרת“: [minute] today, or yesterday when it is still ahead. */
        fun otherTime(minute: Int): Long =
            state.value.let { MedCard.otherTime(minute, clock.nowMillis(), it.zone, it.dayStartHour) }

        private fun cancelReminder(slot: Int) {
            runCatching { NotificationManagerCompat.from(context).cancel(MedAlarmPlanner.doseId(slot)) }
        }

        private companion object {
            const val STOP_MS = 5_000L
            const val WEEK4_FROM = 3L
            const val WEEK4_OFFER = "week4"
        }
    }

private val MedicationEntity.isInjection get() = form == app.kalil.core.med.MedForm.INJECTION
