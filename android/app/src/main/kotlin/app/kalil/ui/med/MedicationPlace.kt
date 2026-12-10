package app.kalil.ui.med

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.med.MedUndo

/**
 * 009 T562/T567 (FR-RX03, RX10): the module's place. The first time: the intro statement, then „הוסף תרופה“ or
 * „דלג בינתיים“; after that the medication screen, and the form for a new or edited medication. [onMessage] shows a
 * write's line with its Undo (P9) in the Settings snackbar.
 */
@Composable
fun MedicationPlace(
    about: Boolean,
    onAboutDone: () -> Unit,
    onSkip: () -> Unit,
    onMessage: (String, MedUndo?) -> Unit = { _, _ -> },
    viewModel: MedicationViewModel = hiltViewModel(),
    /** 011 D11-04: the week-4 summary offer (FR-RX46) — on top of the area, no longer on home. */
    week4: (@Composable () -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val saved = stringResource(R.string.med_saved_snack)
    val changed = stringResource(R.string.med_dose_changed_snack)
    val ended = stringResource(R.string.med_ended_snack)
    val tooMany = stringResource(R.string.med_form_too_many)
    val extra = stringResource(R.string.med_extra_snack)
    val doseEdited = stringResource(R.string.med_dose_edited_snack)
    val res = androidx.compose.ui.platform.LocalContext.current.resources
    var careCard by rememberSaveable { mutableStateOf(false) }
    var summary by rememberSaveable { mutableStateOf(false) }
    // FR-RX46: the week-4 card and the pre-visit reminder open the summary here.
    val requested by MedSummaryRequest.pending.collectAsStateWithLifecycle()
    LaunchedEffect(requested) {
        if (requested) {
            summary = true
            MedSummaryRequest.pending.value = false
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            when (e) {
                is MedEvent.Saved -> onMessage(if (e.doseChanged) changed else saved, e.undo)
                is MedEvent.Ended -> onMessage(ended, e.undo)
                MedEvent.TooMany -> onMessage(tooMany, null)
                is MedEvent.Extra -> onMessage(extra, e.undo)
                is MedEvent.DoseEdited -> onMessage(doseEdited, e.undo)
                is MedEvent.FirstAnswered -> onMessage(
                    res.getString(R.string.med_answer_taken, clockLine(e.at, state.zone)),
                    e.undo,
                )
                is MedEvent.Task -> onMessage(taskLine(res, e), e.undo)
                is MedEvent.Symptom -> {
                    if (e.openCareCard) careCard = true
                    onMessage(symptomSaved(res, e.symptom, e.severity, e.note), e.undo)
                }
            }
        }
    }
    if (careCard) CareCardSheet(leafletOf(state.medications)) { careCard = false }
    val first by viewModel.firstDose.collectAsStateWithLifecycle()
    first?.let { ask ->
        FirstDoseDialog(ask, state.zone, state.today, onYes = {
            viewModel.answerFirst(it)
        }, onNotYet = viewModel::notYet)
    }
    if (!state.loaded) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val edit = editing
    when {
        summary && state.on -> {
            BackHandler { summary = false }
            val context = androidx.compose.ui.platform.LocalContext.current
            val failed = stringResource(R.string.sum_share_failed)
            VisitSummaryRoute(
                summaryViewModel(),
                SummaryActions(
                    onShare = { intent ->
                        runCatching {
                            context.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    },
                    onFailed = { onMessage(failed, null) },
                ),
            )
        }
        !state.introSeen -> MedIntro(onOk = viewModel::introSeen)
        about -> MedIntro(onOk = onAboutDone)
        edit != null -> {
            BackHandler { editing = null }
            MedicationForm(
                initial = state.medications.firstOrNull { it.id == edit },
                today = state.today,
                quiet = state.quiet,
                onSave = { draft -> viewModel.save(draft, edit.takeIf { it != NEW }) { editing = null } },
                onCancel = { editing = null },
            )
        }
        state.medications.isEmpty() && !state.skipped -> MedEmptyState(onAdd = { editing = NEW }, onSkip = {
            viewModel.skip()
            onSkip()
        })
        else -> MedicationScreen(
            state,
            MedScreenActions(
                onAdd = { editing = NEW },
                onEdit = { editing = it },
                onEnd = viewModel::end,
                onExtra = { id, site, minute -> viewModel.logExtra(id, site, minute) },
                onLogTaken = { viewModel.ask(it) },
                onEditDose = viewModel::editDose,
                onSymptom = viewModel::logSymptom,
                onHelp = { careCard = true },
                onSummary = { summary = true },
                onFixReminders = {
                    app.kalil.ui.handoff.SystemIntents.launch(
                        context,
                        app.kalil.ui.handoff.SystemIntents.channel(context, app.kalil.med.ModuleState.CHANNEL),
                    )
                },
            ),
            tasks = MedTaskActions(onSave = viewModel::saveTask, onDone = viewModel::setTaskDone),
            remindersOff = remindersOff(state),
            week4 = week4,
        )
    }
}

private const val NEW = "new"

/**
 * FR-RX46 (NC-6 (a)), 011 D11-04: „4 שבועות עם הליווי — הסיכום לביקור מוכן“, once — „לסיכום“ opens the summary,
 * „לא עכשיו“ hides it for good. Null while it isn't due (or the module is off).
 */
@Composable
fun week4Offer(viewModel: MedCardViewModel = hiltViewModel(key = "med-week4")): (@Composable () -> Unit)? {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    if (!ui.week4 || !app.kalil.core.med.ModuleGate.visible(app.kalil.core.med.ModuleEntry.SUMMARY_OFFER, ui.on)) {
        return null
    }
    return {
        Week4Offer(onOpen = {
            viewModel.week4Done()
            MedSummaryRequest.pending.value = true
        }, onLater = { viewModel.week4Done() })
    }
}

@Composable
internal fun Week4Offer(onOpen: () -> Unit, onLater: () -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp).testTag("med_week4"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(R.string.sum_week4_title), style = MaterialTheme.typography.bodyMedium)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.OutlinedButton(
                onClick = onOpen,
                modifier = Modifier.heightIn(min = 48.dp).testTag("med_week4_open"),
            ) { Text(stringResource(R.string.sum_week4_open)) }
            androidx.compose.material3.TextButton(
                onClick = onLater,
                modifier = Modifier.heightIn(min = 48.dp).testTag("med_week4_later"),
            ) { Text(stringResource(R.string.sum_week4_later)) }
        }
    }
}

/** The summary's own view model (its choices survive process death, F52 I1). */
@Composable
private fun summaryViewModel(): VisitSummaryViewModel = hiltViewModel(key = "visit-summary")

/** 009 FR-RX46: a one-shot "open the summary" from the week-4 card or a task reminder's „הכן סיכום“. */
object MedSummaryRequest {
    val pending = kotlinx.coroutines.flow.MutableStateFlow(false)
}

/** „נשמר · בדיקת דם“ / „בוצע · חידוש מרשם · הבא ב-15.3“ / „פתח שוב“. */
private fun taskLine(res: android.content.res.Resources, e: MedEvent.Task): String {
    val name = res.getString(app.kalil.notify.MedAlarmPlanner.taskKindName(e.kind))
    return when (e.what) {
        TaskWrite.SAVED -> res.getString(R.string.med_task_saved, name)
        TaskWrite.DONE -> e.nextDay?.let { d ->
            val day = java.time.LocalDate.parse(d)
            res.getString(R.string.med_task_next_line, name, app.kalil.ui.components.ltrRun(shortDate(day)))
        } ?: res.getString(R.string.med_task_done_line, name)
        TaskWrite.REOPENED -> res.getString(R.string.med_task_reopen)
    }
}

/** The plain statement (FR-RX03, the red line in words), once. */
@Composable
fun MedIntro(onOk: () -> Unit) {
    Column(Modifier.padding(16.dp).testTag("med_intro"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            stringResource(R.string.med_intro_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.med_intro_body), style = MaterialTheme.typography.bodyLarge)
        Button(onClick = onOk, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.med_intro_ok))
        }
    }
}

/** No medication yet: add one, or skip and keep the module on (the Today card then says „הוסף תרופה“). */
@Composable
fun MedEmptyState(onAdd: () -> Unit, onSkip: (() -> Unit)? = null) {
    Column(Modifier.padding(16.dp).testTag("med_empty"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.med_empty), style = MaterialTheme.typography.bodyLarge)
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.med_add))
        }
        if (onSkip != null) {
            OutlinedButton(onClick = onSkip, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.med_skip))
            }
        }
        MedFooter()
    }
}

/** FR-RX70: once on every module screen that touches medication. */
@Composable
fun MedFooter(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.med_footer),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(vertical = 8.dp),
    )
}

/**
 * The place's ⋮ (FR-RX03, RX04, RX06): „על הליווי“ · „כבה“ · „מחק את נתוני הליווי“ (two steps). [onHidden] gets the
 * Undo of an off; [onDeleted] runs after a delete.
 */
@Composable
fun MedicationMenu(
    onAbout: () -> Unit,
    onHidden: (MedUndo) -> Unit,
    onDeleted: () -> Unit,
    viewModel: MedicationViewModel = hiltViewModel(),
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var step by rememberSaveable { mutableStateOf(0) }
    var help by rememberSaveable { mutableStateOf(false) }
    if (help) {
        val state by viewModel.state.collectAsStateWithLifecycle()
        CareCardSheet(leafletOf(state.medications)) { help = false }
    }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("med_menu")) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.med_menu))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.med_menu_about)) }, onClick = {
                open = false
                onAbout()
            })
            DropdownMenuItem(
                text = { Text(stringResource(R.string.med_help)) },
                onClick = {
                    open = false
                    help = true
                },
                modifier = Modifier.testTag("med_menu_help"),
            )
            DropdownMenuItem(text = { Text(stringResource(R.string.med_menu_off)) }, onClick = {
                open = false
                viewModel.turnOff(onHidden)
            })
            DropdownMenuItem(
                text = { Text(stringResource(R.string.med_menu_delete)) },
                onClick = {
                    open = false
                    step = 1
                },
                modifier = Modifier.testTag("med_menu_delete"),
            )
        }
    }
    if (step > 0) {
        DeleteDialog(
            step = step,
            onNext = { step = 2 },
            onConfirm = {
                step = 0
                viewModel.deleteAll(onDeleted)
            },
            onCancel = { step = 0 },
        )
    }
}

@Composable
internal fun DeleteDialog(step: Int, onNext: () -> Unit, onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.med_delete_title)) },
        text = {
            Text(stringResource(if (step == 1) R.string.med_delete_body else R.string.med_delete_sure))
        },
        confirmButton = {
            if (step == 1) {
                TextButton(onClick = onNext, modifier = Modifier.testTag("med_delete_next")) {
                    Text(stringResource(R.string.med_delete_next))
                }
            } else {
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("med_delete_confirm"),
                ) { Text(stringResource(R.string.med_delete_confirm)) }
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** A row of the place: a title and an optional trailing slot (used by T567's sections). */
@Composable
internal fun MedSectionTitle(text: String, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp)) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing()
    }
}

/** „09:00“ in the zone of the write. */
private fun clockLine(at: Long, zone: java.time.ZoneId): String =
    java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalTime().let {
        app.kalil.ui.components.hhmm(it.hour * MINUTES_PER_HOUR + it.minute)
    }

private const val MINUTES_PER_HOUR = 60

/**
 * 010 T592 (FR-L32, K-27): an active medication has a reminder time, but Android won't show it — the „medication“
 * channel (or Kalil's notifications) is off. Re-checked each time the screen resumes (he may come back from Settings).
 */
@Composable
private fun remindersOff(state: MedPlaceState): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    var off by remember { mutableStateOf(false) }
    val timed = state.active.any { it.schedule != app.kalil.core.med.MedSchedule.NONE && it.timeMin != null }
    androidx.lifecycle.compose.LifecycleResumeEffect(timed) {
        off = timed && !app.kalil.notify.NotifyAccess.allowed(context, app.kalil.core.notify.AlarmChannel.MED_DOSE)
        onPauseOrDispose {}
    }
    return off
}
