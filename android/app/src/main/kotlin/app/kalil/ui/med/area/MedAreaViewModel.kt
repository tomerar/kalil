package app.kalil.ui.med.area

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.HeroKind
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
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
    ) : ViewModel() {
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
            repo.observeSettings(),
            repo.observeMedications(),
            repo.observeDoses(),
            resumed,
        ) { settings, meds, doses, _ -> Triple(settings, meds, doses) }
            .transformLatest { (settings, meds, doses) ->
                if (settings?.enabled != true) {
                    emit(MedAreaUi(loaded = true, on = false))
                    return@transformLatest
                }
                val off = repo.offRanges(settings)
                while (true) {
                    val now = clock.nowMillis()
                    val ui = MedArea.build(meds, doses, off, now, clock.zone(), clock.dayStartHour())
                        .copy(introSeen = settings.introSeenAt != null)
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

        /** FR-MA64 „קניתי עט“ / „קניתי חבילה“: journaled; the change bar says „נוספו … · עכשיו …“. */
        fun bought(medicationId: String) {
            viewModelScope.launch { repo.boughtPack(medicationId) }
        }

        /** The clock's now, read when a sheet opens (its chips say „עכשיו, 10:03“). */
        fun now(): Long = clock.nowMillis()

        fun introSeen() {
            viewModelScope.launch { repo.markIntroSeen() }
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
        }
    }
