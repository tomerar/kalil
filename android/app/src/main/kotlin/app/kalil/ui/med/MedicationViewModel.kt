package app.kalil.ui.med

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.reminders.QuietHours
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedSettingsEntity
import app.kalil.data.entity.MedicationEntity
import app.kalil.data.settings.SettingsStore
import app.kalil.med.MedDraft
import app.kalil.med.MedSave
import app.kalil.med.MedUndo
import app.kalil.med.MedicationRepository
import app.kalil.med.ModuleState
import app.kalil.med.plan
import app.kalil.movement.HealthConnectSteps
import app.kalil.movement.MovementRepository
import app.kalil.movement.WalkWeek
import app.kalil.notify.ReminderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The medication place's state (009). [loaded] false until Room answered — nothing is drawn before. */
data class MedPlaceState(
    val loaded: Boolean = false,
    val on: Boolean = false,
    val introSeen: Boolean = false,
    val skipped: Boolean = false,
    /** Live rows, ended ones included (kept in history, FR-RX10). */
    val medications: List<MedicationEntity> = emptyList(),
    /** Live dose rows, newest first. */
    val doses: List<MedDoseEntity> = emptyList(),
    val quiet: QuietHours = ReminderRepository.DEFAULT_QUIET,
    /** FR-RX42 (NC-2 (a)): the general walking bar, shown here too while the module is on. */
    val walk: WalkWeek? = null,
    val stepsOn: Boolean = false,
    /** The logical day (the form's default start day and weekday). */
    val today: java.time.LocalDate = java.time.LocalDate.now(),
    /** FR-RX30/RX32: the side-effect rows of the last 28 days (today's drive the chips). */
    val sideEffects: List<app.kalil.data.entity.MedSideEffectEntity> = emptyList(),
    /** FR-RX60: live medical tasks (the section orders them). */
    val tasks: List<app.kalil.data.entity.MedTaskEntity> = emptyList(),
    /** FR-RX13 (D9-07): the dose edit sheet's clock — a taken time is never in the future. */
    val now: Long = 0L,
    val zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
) {
    val todaySymptoms get() = sideEffects.filter { it.logicalDay == today.toString() }

    val active: List<MedicationEntity> get() = medications.filter { it.endedDay == null }
    val ended: List<MedicationEntity> get() = medications.filter { it.endedDay != null }
}

/** What a write tells the screen: a line, with the Undo when there is one (P9). */
sealed interface MedEvent {
    data class Saved(val undo: MedUndo, val doseChanged: Boolean, val isNew: Boolean) : MedEvent

    data class Ended(val undo: MedUndo) : MedEvent

    data object TooMany : MedEvent

    /** „רשום מנה נוספת“ (FR-RX13): logged, with Undo. */
    data class Extra(val undo: MedUndo) : MedEvent

    /** FR-RX13 (D9-07): a dose's time or note edited, with Undo. */
    data class DoseEdited(val undo: MedUndo) : MedEvent

    /** 010 FR-L42: the first dose answered („נרשם · נלקח 09:00“), with Undo (A-11: the start day too). */
    data class FirstAnswered(val undo: MedUndo, val at: Long) : MedEvent

    /** T571: a task saved, done (with the next repeat's date) or opened again — its line and Undo. */
    data class Task(
        val undo: MedUndo,
        val kind: app.kalil.core.med.MedTaskKind,
        val what: TaskWrite,
        val nextDay: String? = null,
    ) : MedEvent

    /** A side-effect chip (FR-RX30): its line and Undo; [openCareCard] = a red-flag trigger, first time (FR-RX34). */
    data class Symptom(
        val undo: MedUndo,
        val symptom: app.kalil.core.med.Symptom,
        val severity: app.kalil.core.med.Severity,
        val note: String?,
        val openCareCard: Boolean,
    ) : MedEvent
}

/** 009 T562/T567: the module's place in Settings — the intro, the medications, the form and the ⋮ actions. */
@HiltViewModel
class MedicationViewModel
    @Inject
    constructor(
        private val repo: MedicationRepository,
        private val module: ModuleState,
        private val reminders: ReminderRepository,
        private val movement: MovementRepository,
        private val steps: HealthConnectSteps,
        private val clock: app.kalil.data.repo.DayClock,
        settings: SettingsStore,
        private val symptoms: app.kalil.med.SideEffectWrites,
        private val local: app.kalil.data.local.DeviceLocalStore,
        @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    ) : ViewModel() {
        private val skipped = MutableStateFlow(false)
        private val quiet = MutableStateFlow(ReminderRepository.DEFAULT_QUIET)

        val state: StateFlow<MedPlaceState> = combine(
            combine(
                repo.observeSettings(),
                repo.observeMedications(),
                repo.observeDoses(),
                recentSymptoms(),
                repo.observeTasks(),
                ::Rows,
            ),
            skipped,
            quiet,
            settings.settings.map { it.healthConnectSteps },
            movement.observeSummary(),
        ) { rows, skip, q, stepsSetting, _ ->
            val stepsOn = stepsSetting && runCatching { steps.granted() }.getOrDefault(false)
            place(rows.settings, rows.medications, rows.doses, skip).copy(
                sideEffects = rows.sideEffects,
                tasks = rows.tasks,
                quiet = q,
                walk = movement.walkWeek(keep = stepsOn),
                stepsOn = stepsOn,
                today = java.time.LocalDate.parse(clock.today()),
                now = clock.nowMillis(),
                zone = clock.zone(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), MedPlaceState())

        val events = kotlinx.coroutines.flow.MutableSharedFlow<MedEvent>(extraBufferCapacity = 1)

        /** 010 FR-L42: the open first-dose question (asked once, right after a new medication is saved). */
        val firstDose = MutableStateFlow<FirstDoseAsk?>(null)

        init {
            viewModelScope.launch { quiet.value = reminders.quietHours() }
        }

        private fun place(
            s: MedSettingsEntity?,
            meds: List<MedicationEntity>,
            doses: List<MedDoseEntity>,
            skip: Boolean,
        ) =
            MedPlaceState(
                loaded = true,
                on = s?.enabled == true,
                introSeen = s?.introSeenAt != null,
                skipped = skip,
                medications = meds,
                doses = doses,
            )

        /** FR-RX03: „הבנתי“ — shown once; again only from ⋮ › „על הליווי“. */
        fun introSeen() = viewModelScope.launch { repo.markIntroSeen() }

        fun skip() {
            skipped.value = true
        }

        /** FR-RX10/RX11: a new medication or an edit; a changed dose text is a timeline entry (with Undo). */
        fun save(draft: MedDraft, id: String?, done: () -> Unit) = viewModelScope.launch {
            val old = id?.let { i -> state.value.medications.firstOrNull { it.id == i } }
            when (val r = repo.saveMedication(draft, id)) {
                is MedSave.Saved -> {
                    val changed = old != null && old.doseText.trim() != draft.doseText.trim()
                    events.tryEmit(MedEvent.Saved(r.undo, doseChanged = changed, isNew = old == null))
                    done()
                    if (old == null) ask(r.id, latest = false)
                }
                MedSave.TooMany -> events.tryEmit(MedEvent.TooMany)
            }
        }

        /**
         * 010 FR-L42: the due to ask about for [id] — right after it was added ([latest] false: today's passed due,
         * or this week's), or from „רשום מנה שלקחתי“ ([latest] true: the latest due of the last week).
         */
        fun ask(id: String, latest: Boolean = true) = viewModelScope.launch {
            val m = repo.medications().firstOrNull { it.id == id && it.endedDay == null } ?: return@launch
            val now = clock.nowMillis()
            val zone = clock.zone()
            val dsh = clock.dayStartHour()
            val due = if (latest) {
                app.kalil.core.med.FirstDose.latest(m.plan(), now, zone, dsh)
            } else {
                app.kalil.core.med.FirstDose.question(m.plan(), now, zone, dsh)
            }
            firstDose.value = due?.let { FirstDoseAsk(m.id, m.name, it) }
        }

        /** "Yes, at <due time>" ([minute] null) or "yes, at another time" (a clock minute); A-11 inside the repo. */
        fun answerFirst(minute: Int?) = viewModelScope.launch {
            val ask = firstDose.value ?: return@launch
            val now = clock.nowMillis()
            val at = if (minute == null) {
                minOf(ask.due.at, now)
            } else {
                app.kalil.core.med.FirstDose.takenAtFor(ask.due, minute, now, clock.zone()) ?: return@launch
            }
            firstDose.value = null
            val w = repo.answerFirst(ask.medicationId, ask.due, at)
            if (w is app.kalil.med.DoseWrite.Written) events.tryEmit(MedEvent.FirstAnswered(w.undo, at))
        }

        /** „עדיין לא“ — nothing is written. */
        fun notYet() {
            firstDose.value = null
        }

        /** „הסתיים“ — kept in history (FR-RX10), with Undo. */
        fun end(id: String) = viewModelScope.launch { events.tryEmit(MedEvent.Ended(repo.endMedication(id))) }

        /** The last 28 days of side effects, from today's logical day as the screen opens. */
        private fun recentSymptoms() = kotlinx.coroutines.flow.flow {
            val from = java.time.LocalDate.parse(clock.today()).minusDays(RECENT_BACK)
            emitAll(repo.observeSideEffectsSince(from.toString()))
        }

        /** FR-RX30, RX34: a chip and its severity — saved with Undo; the care card may open by itself, once. */
        fun logSymptom(
            symptom: app.kalil.core.med.Symptom,
            severity: app.kalil.core.med.Severity,
            note: String?,
        ) = viewModelScope.launch {
            val r = symptoms.log(symptom, severity, note)
            events.tryEmit(MedEvent.Symptom(r.undo, symptom, severity, note, r.openCareCard))
        }

        /** ⋮ › „רשום מנה נוספת“ (FR-RX13): an unscheduled TAKEN row now; the dialog said „רק אם הרופא הורה כך“. */
        fun logExtra(id: String, site: app.kalil.core.med.InjectionSite?, minute: Int? = null) = viewModelScope.launch {
            // 010 FR-L43: the time he took it (default now) — that clock time today, or yesterday when still ahead.
            val now = clock.nowMillis()
            val at = minute?.let { app.kalil.core.med.MedCard.otherTime(it, now, clock.zone(), clock.dayStartHour()) }
            val w = repo.logExtra(id, at ?: now, site)
            if (w is app.kalil.med.DoseWrite.Written) events.tryEmit(MedEvent.Extra(w.undo))
        }

        /** FR-RX13 (D9-07): the dose edit sheet — the time he took it and a note. */
        fun editDose(id: String, takenAt: Long?, note: String?) = viewModelScope.launch {
            events.tryEmit(MedEvent.DoseEdited(repo.editDose(id, takenAt, note)))
        }

        /** FR-RX60/RX61: a new task (kind › save = 2 taps), with Undo; its reminder is planned by ModuleState. */
        fun saveTask(draft: TaskDraft) = viewModelScope.launch {
            val task = repo.newTask(draft.kind, draft.dueDay).copy(
                title = draft.title.takeIf { it.isNotBlank() },
                remindDaysBefore = draft.remindDaysBefore,
                remindAtMin = draft.remindDaysBefore?.let { draft.remindAtMin },
                repeatMonths = draft.repeatMonths,
            )
            events.tryEmit(MedEvent.Task(repo.saveTask(task), task.kind, TaskWrite.SAVED))
        }

        /** FR-RX62/RX63: „בוצע“ in one tap (a repeating one creates the next), or „פתח שוב“; Undo removes both. */
        fun setTaskDone(id: String, done: Boolean) = viewModelScope.launch {
            val task = state.value.tasks.firstOrNull { it.id == id } ?: return@launch
            val next = repo.nextRepeat(task).takeIf { done }
            val undo = repo.setDone(id, done, next)
            local.snoozeMedTask(id, null)
            // 010 FR-L45: done in the app → its reminder notification goes too.
            if (done) {
                runCatching {
                    androidx.core.app.NotificationManagerCompat.from(context)
                        .cancel(app.kalil.notify.MedAlarmPlanner.taskTag(id), app.kalil.notify.MedAlarmPlanner.TASK_ID)
                }
            }
            val what = if (done) TaskWrite.DONE else TaskWrite.REOPENED
            events.tryEmit(MedEvent.Task(undo, task.kind, what, next?.dueDay))
        }

        /** ⋮ › „כבה“ (FR-RX04): the same write as the switch; [done] gets the Undo. */
        fun turnOff(done: (MedUndo) -> Unit) = viewModelScope.launch { done(module.setEnabled(false)) }

        fun undo(token: MedUndo) = viewModelScope.launch { module.undo(token) }

        /** ⋮ › „מחק את נתוני הליווי“ after both confirms (FR-RX06, A-8). */
        fun deleteAll(done: () -> Unit) = viewModelScope.launch {
            module.deleteAll()
            runCatching { local.clearCareCardShown() }
            done()
        }

        private companion object {
            const val STOP_MS = 5_000L
            const val RECENT_BACK = app.kalil.core.med.SideEffects.RECENT_DAYS - 1L
        }
    }

/** 010 FR-L42: „כבר לקחת את המנה של <יום>?“ — the medication and the due asked about (never the dose). */
data class FirstDoseAsk(val medicationId: String, val name: String, val due: app.kalil.core.med.DueDose)

/** The rows the place reads from Room. */
private data class Rows(
    val settings: MedSettingsEntity?,
    val medications: List<MedicationEntity>,
    val doses: List<MedDoseEntity>,
    val sideEffects: List<app.kalil.data.entity.MedSideEffectEntity>,
    val tasks: List<app.kalil.data.entity.MedTaskEntity>,
)

/** What a task write was (the snackbar's line). */
enum class TaskWrite { SAVED, DONE, REOPENED }
