package app.kalil.ui.med.area

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.med.FirstDose
import app.kalil.core.reminders.QuietHours
import app.kalil.data.entity.MedicationEntity
import app.kalil.data.repo.DayClock
import app.kalil.med.MedDraft
import app.kalil.med.MedSave
import app.kalil.med.MedicationRepository
import app.kalil.med.plan
import app.kalil.notify.ReminderRepository
import app.kalil.ui.med.FirstDoseAsk
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** 016 T734c: what the form reads — his medications (edit prefills), the logical day and quiet hours. */
data class MedFormUi(
    val loaded: Boolean = false,
    val medications: List<MedicationEntity> = emptyList(),
    val today: LocalDate = NO_DAY,
    val quiet: QuietHours = ReminderRepository.DEFAULT_QUIET,
    val zone: ZoneId = ZoneId.of("UTC"),
)

/** FR-MA105: „להחיל 2.5 מ״ג גם על 6 הזריקות הקודמות…“ — asked once, after the save that set the first mg. */
data class BackfillAsk(val medicationId: String, val text: String, val mg: Double, val count: Int)

/** A save's outcome the screen needs besides the change bar: the 5-medication limit. */
enum class MedFormEvent { TOO_MANY, }

/**
 * 016 T734c (FR-MA100…MA106, A-5): the medication form's writes. Saving is one journaled change (the change bar shows
 * it, FR-MA14). After a new one, the 1.8 first-dose question (FR-L42); after the first mg, the backfill question
 * (FR-MA105) — both his own answers, nothing parsed (D-80).
 */
@HiltViewModel
class MedFormViewModel
    @Inject
    constructor(
        private val repo: MedicationRepository,
        private val clock: DayClock,
        private val reminders: ReminderRepository,
    ) : ViewModel() {
        private val quiet = MutableStateFlow(ReminderRepository.DEFAULT_QUIET)
        private val day = MutableStateFlow(NO_DAY)

        val ui: StateFlow<MedFormUi> = combine(repo.observeMedications(), quiet, day) { meds, q, today ->
            MedFormUi(loaded = today != NO_DAY, medications = meds, today = today, quiet = q, zone = clock.zone())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), MedFormUi())

        private val _events = MutableSharedFlow<MedFormEvent>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
        val events: SharedFlow<MedFormEvent> = _events

        /** FR-L42: the open first-dose question, right after a new medication is saved. */
        val firstDose = MutableStateFlow<FirstDoseAsk?>(null)

        /** FR-MA105: the open backfill question. */
        val backfill = MutableStateFlow<BackfillAsk?>(null)

        init {
            viewModelScope.launch {
                quiet.value = reminders.quietHours()
                day.value = LocalDate.parse(clock.today())
            }
        }

        /** A-5: the day a weekly change starts when this week's dose is already marked (null = no line). */
        suspend fun planStart(id: String?, draft: MedDraft): LocalDate? = id?.let { repo.planStartPreview(it, draft) }

        /** FR-MA100: a new medication ([id] null) or an edit; [done] runs once it is written. */
        fun save(draft: MedDraft, id: String?, done: () -> Unit) = viewModelScope.launch {
            val old = id?.let { repo.medications().firstOrNull { m -> m.id == it } }
            when (val r = repo.saveMedication(draft, id)) {
                is MedSave.Saved -> {
                    done()
                    if (old == null) ask(r.id) else askBackfill(old, draft)
                }
                MedSave.TooMany -> _events.tryEmit(MedFormEvent.TOO_MANY)
            }
        }

        /** FR-MA105: only when this save set the first mg and earlier taken marks share the dose text with no mg. */
        private suspend fun askBackfill(old: MedicationEntity, draft: MedDraft) {
            val mg = MedicationRepository.validMg(draft.doseMg) ?: return
            if (old.doseMg != null) return
            val text = draft.doseText.trim()
            val count = repo.pastWithoutMg(old.id, text).size
            if (count > 0) backfill.value = BackfillAsk(old.id, text, mg, count)
        }

        /** „כן“: the mg on those marks (one journaled change); „לא“ leaves them. */
        fun answerBackfill(yes: Boolean) = viewModelScope.launch {
            val ask = backfill.value ?: return@launch
            backfill.value = null
            if (yes) repo.backfillMg(ask.medicationId, ask.text, ask.mg)
        }

        private suspend fun ask(id: String) {
            val m = repo.medications().firstOrNull { it.id == id && it.endedDay == null } ?: return
            val due = FirstDose.question(m.plan(), clock.nowMillis(), clock.zone(), clock.dayStartHour())
            firstDose.value = due?.let { FirstDoseAsk(m.id, m.name, it) }
        }

        /** "Yes, at <due time>" ([minute] null) or "yes, at another time"; A-11 inside the repository. */
        fun answerFirst(minute: Int?) = viewModelScope.launch {
            val ask = firstDose.value ?: return@launch
            val now = clock.nowMillis()
            val at = if (minute == null) {
                minOf(ask.due.at, now)
            } else {
                FirstDose.takenAtFor(ask.due, minute, now, clock.zone()) ?: return@launch
            }
            firstDose.value = null
            repo.answerFirst(ask.medicationId, ask.due, at)
        }

        /** „עדיין לא“ — nothing is written. */
        fun notYet() {
            firstDose.value = null
        }

        private companion object {
            const val STOP_MS = 5_000L
        }
    }
