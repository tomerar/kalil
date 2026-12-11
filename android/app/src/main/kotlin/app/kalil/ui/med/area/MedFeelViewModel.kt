package app.kalil.ui.med.area

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.med.MedHunger
import app.kalil.core.med.ModuleEntry
import app.kalil.core.med.ModuleGate
import app.kalil.core.med.ProteinGapResult
import app.kalil.core.med.Severity
import app.kalil.core.med.SideEffects
import app.kalil.core.med.Symptom
import app.kalil.data.entity.MedSideEffectEntity
import app.kalil.data.repo.DayClock
import app.kalil.med.FeelIntake
import app.kalil.med.LowIntakeLine
import app.kalil.med.MedCareSource
import app.kalil.med.MedFeelSource
import app.kalil.med.MedicationRepository
import app.kalil.med.SideEffectWrites
import app.kalil.med.log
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
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * 016 FR-MA81…MA90: what the feel sheet and the area's low-intake line read — today's hunger answer and the week's
 * line, today's symptoms (the fluids line after vomiting or diarrhoea), today's protein and water, the protein chips
 * and the first-meal hint (A-2), and the low-intake line (FR-MA90). Empty while the module is off (P13).
 */
data class MedFeelUi(
    val loaded: Boolean = false,
    val today: LocalDate = NO_DAY,
    /** FR-MA82: today's answer, or null (unset). */
    val hunger: Int? = null,
    /** FR-MA83: (this week's mean, the first week's mean), or null. */
    val hungerLine: Pair<Int, Int>? = null,
    val symptoms: List<MedSideEffectEntity> = emptyList(),
    /** 1.8 FR-RX25, moved by A-2: vomiting or diarrhoea logged today → the fluids line. */
    val fluids: Boolean = false,
    val intake: FeelIntake = FeelIntake(),
    val gap: ProteinGapResult? = null,
    val lowIntake: LowIntakeLine? = null,
)

/** A logged symptom that opens the help card by itself (1.8 FR-RX34, kept: the safer behaviour). */
sealed interface MedFeelEvent {
    data object OpenHelp : MedFeelEvent
}

/**
 * 016 T733: the feel sheet's data and writes. Hunger is saved only by „שמור“ (journaled, one per day); a symptom
 * chip writes at once (journaled, the 1.8 ids); a protein chip logs its usual amount (P10). Every write lands in the
 * P14 change bar, which shows MED groups only inside the area (A-1).
 */
@HiltViewModel
class MedFeelViewModel
    @Inject
    constructor(
        private val repo: MedicationRepository,
        private val clock: DayClock,
        private val source: MedFeelSource,
        private val care: MedCareSource,
        private val symptoms: SideEffectWrites,
    ) : ViewModel() {
        private val resumed = MutableStateFlow(0)
        private val hebrew = MutableStateFlow(false)
        private val _events = MutableSharedFlow<MedFeelEvent>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
        val events: SharedFlow<MedFeelEvent> = _events

        /** Re-read on resume (the day, 15:00 and the close-day time move with the clock). */
        fun refresh() {
            resumed.value += 1
        }

        /** The bank's names and a chip's log follow his language (as Today's chips did). */
        fun setHebrew(on: Boolean) {
            hebrew.value = on
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        val ui: StateFlow<MedFeelUi> = resumed.flatMapLatest {
            val today = LocalDate.parse(clock.today())
            combine(
                repo.observeSettings(),
                repo.observeHungers(),
                repo.observeSideEffectsSince(today.toString()),
                // Today's food and drinks: the chips and the numbers follow each log (a chip tap included).
                combine(source.dayChanges(today.toString()), hebrew, ::Pair),
            ) { settings, hungers, effects, (_, he) -> Triple(settings?.enabled == true, hungers to effects, he) }
                .transformLatest { (on, rows, he) ->
                    if (!on) {
                        emit(MedFeelUi(loaded = true, today = today))
                        return@transformLatest
                    }
                    val (hungers, effects) = rows
                    val answers = hungers.associate { LocalDate.parse(it.logicalDay) to it.value }
                    val todays = effects.filter { it.logicalDay == today.toString() && it.deletedAt == null }
                    // P13 (D9-01): each line the area took over from Today still asks the one gate.
                    val read = source.intake()
                    val first = ModuleGate.visible(ModuleEntry.PROTEIN_FIRST, on)
                    val intake = read.copy(nothingLogged = read.nothingLogged && first)
                    emit(
                        MedFeelUi(
                            loaded = true,
                            today = today,
                            hunger = answers[today],
                            hungerLine = MedHunger.weekLine(answers, today),
                            symptoms = todays,
                            fluids = ModuleGate.visible(ModuleEntry.FLUIDS_LINE, on) &&
                                SideEffects.fluidsLine(todays.map { it.log() }, today),
                            intake = intake,
                            gap = source.gap(intake, he).takeIf { ModuleGate.visible(ModuleEntry.PROTEIN_CHIPS, on) },
                            lowIntake = care.lowIntake()
                                .takeIf { ModuleGate.visible(ModuleEntry.LOW_INTAKE_LINE, on) },
                        ),
                    )
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), MedFeelUi())

        /** FR-MA82: „שמור“ with an answer — one value for today (`hunger-<day>`), replaced, journaled. */
        fun saveHunger(value: Int) {
            if (value !in 0..MAX_HUNGER) return
            viewModelScope.launch { repo.saveHunger(clock.today(), value) }
        }

        /** FR-MA85: a symptom chip — the 1.8 write (ids `se-<day>-<SYMPTOM>`); the help opens by itself once (1.8). */
        fun logSymptom(symptom: Symptom, severity: Severity, note: String?) {
            viewModelScope.launch {
                if (symptoms.log(symptom, severity, note).openCareCard) _events.emit(MedFeelEvent.OpenHelp)
            }
        }

        /** FR-MA86: a protein chip (1 tap, P10) — his food or the basic, at its usual amount, into the meal of now. */
        fun logChip(key: String) {
            viewModelScope.launch { care.logChip(key, hebrew.value) }
        }

        private companion object {
            const val STOP_MS = 5_000L
            const val MAX_HUNGER = 10
        }
    }
