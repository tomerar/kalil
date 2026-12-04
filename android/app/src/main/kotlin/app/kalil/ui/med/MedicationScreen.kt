package app.kalil.ui.med

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.med.DoseChanges
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.ModuleEntry
import app.kalil.core.med.ModuleGate
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedicationEntity
import app.kalil.med.MedicationRepository
import app.kalil.med.enabledSites
import app.kalil.med.log
import app.kalil.med.suggestSite
import app.kalil.notify.MedAlarmPlanner
import app.kalil.ui.components.isolate
import app.kalil.ui.components.ltr
import app.kalil.ui.movement.WalkingBar
import app.kalil.ui.settings.hhmm
import app.kalil.ui.theme.CardShape
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle

/** What the medication screen's buttons do (T567); the later sections (T569, T571, T572) add theirs. */
class MedScreenActions(
    val onAdd: () -> Unit = {},
    val onEdit: (String) -> Unit = {},
    val onEnd: (String) -> Unit = {},
    /** ⋮ › „רשום מנה נוספת“ (FR-RX13): the medication, the site (injections), the clock minute (null = now, FR-L43). */
    val onExtra: (String, InjectionSite?, Int?) -> Unit = { _, _, _ -> },
    /** 010 FR-L42: „רשום מנה שלקחתי“ while the history is empty — asks about the medication's latest due. */
    val onLogTaken: (String) -> Unit = {},
    /** FR-RX30: a side-effect chip and its severity (2 taps). */
    val onSymptom: (app.kalil.core.med.Symptom, app.kalil.core.med.Severity, String?) -> Unit = { _, _, _ -> },
    /** FR-RX33: „מתי לפנות לעזרה“. */
    val onHelp: () -> Unit = {},
    /** FR-RX46: „סיכום לביקור“ on demand. */
    val onSummary: () -> Unit = {},
    /** FR-RX13 (D9-07): a dose's taken-at time (null = unchanged) and note, from the history's edit sheet. */
    val onEditDose: (String, Long?, String?) -> Unit = { _, _, _ -> },
    /** 010 FR-L32: the medication reminders can't show — opens the channel's (or Kalil's) notification settings. */
    val onFixReminders: () -> Unit = {},
)

/**
 * 009 T567 (FR-RX10, RX11, RX19, RX42, RX70): the module's own screen — his medications (edit, „הסתיים“, the dose
 * timeline), the doses with their sites, the last 8 sites, walking; ended medications stay in history. Names and
 * dose texts are bidi-isolated (D7-08); every dose reads „כפי שנרשם“; the footer sends questions to the doctor.
 */
@Composable
fun MedicationScreen(
    state: MedPlaceState,
    actions: MedScreenActions,
    zone: ZoneId = ZoneId.systemDefault(),
    tasks: MedTaskActions = MedTaskActions(),
    /** 010 FR-L32: a medication has a reminder time but its notifications are off (channel or app). */
    remindersOff: Boolean = false,
    /** 011 D11-04: the week-4 summary offer, moved here from home. */
    week4: (@Composable () -> Unit)? = null,
) {
    Column(Modifier.testTag("med_screen"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (remindersOff) RemindersOffCard(actions.onFixReminders)
        week4?.invoke()
        MedSectionTitle(stringResource(R.string.med_list_title))
        if (state.active.isEmpty()) Text(stringResource(R.string.med_empty), Modifier.padding(horizontal = 16.dp))
        state.active.forEach { MedicationRow(it, actions, suggestSite(it, state.doses)?.site) }
        if (state.active.size < MedicationRepository.MAX_ACTIVE) {
            OutlinedButton(
                onClick = actions.onAdd,
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().heightIn(min = 48.dp).testTag("med_add"),
            ) { Text(stringResource(R.string.med_add)) }
        } else {
            Hint(R.string.med_form_too_many, Modifier.padding(horizontal = 16.dp))
        }
        OutlinedButton(
            onClick = actions.onSummary,
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().heightIn(min = 48.dp).testTag("med_summary"),
        ) { Text(stringResource(R.string.sum_open)) }
        MedSectionTitle(stringResource(R.string.med_feel)) {
            TextButton(
                onClick = actions.onHelp,
                modifier = Modifier.heightIn(min = 48.dp).testTag("med_help"),
            ) { Text(stringResource(R.string.med_help)) }
        }
        SideEffectChips(state.todaySymptoms, actions.onSymptom, Modifier.padding(horizontal = 16.dp))
        SymptomDots(
            app.kalil.core.med.SideEffects.recent(state.sideEffects.map { it.log() }, state.today),
            state.today,
            Modifier.padding(horizontal = 16.dp),
        )
        MedSectionTitle(stringResource(R.string.med_tasks_title))
        MedTasksSection(state.tasks, state.today, tasks, Modifier.padding(horizontal = 16.dp))
        DoseHistory(state, zone, actions.onEditDose, actions.onLogTaken)
        LastSites(state)
        if (ModuleGate.visible(ModuleEntry.WALKING_IN_MODULE, state.on)) {
            MedSectionTitle(stringResource(R.string.med_walk_title))
            WalkingBar(state.walk, state.stepsOn, Modifier.padding(horizontal = 16.dp))
        }
        if (state.ended.isNotEmpty()) {
            MedSectionTitle(stringResource(R.string.med_ended_title))
            state.ended.forEach { m ->
                Text(
                    stringResource(
                        R.string.med_ended_line,
                        isolate(m.name),
                        ltr(shortDate(LocalDate.parse(m.endedDay))),
                    ),
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = uiDirection()),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        MedFooter(Modifier.padding(horizontal = 16.dp))
    }
}

/** 010 FR-L32 (K-27): plain words and one fix — the reminders are off in Android, not in Kalil. */
@Composable
private fun RemindersOffCard(onFix: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = CardShape,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag("med_reminders_off"),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.med_reminders_off),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Button(
                onClick = onFix,
                modifier = Modifier.heightIn(min = 48.dp).testTag("med_reminders_fix"),
            ) { Text(stringResource(R.string.med_reminders_fix)) }
        }
    }
}

@Composable
private fun MedicationRow(m: MedicationEntity, actions: MedScreenActions, suggested: InjectionSite?) {
    var extra by rememberSaveable(m.id) { mutableStateOf(false) }
    if (extra) {
        ExtraDoseDialog(m, suggested, onLog = { site, minute ->
            extra = false
            actions.onExtra(m.id, site, minute)
        }, onDismiss = { extra = false })
    }
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag("med_row_${m.id}"),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(isolate(m.name), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                RowMenu(m) { extra = true }
            }
            Text(
                "${formName(m.form)} · ${scheduleLine(m)}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                stringResource(R.string.med_as_prescribed, isolate(m.doseText)),
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = uiDirection()),
            )
            m.instructions?.let { Text(isolate(it), style = MaterialTheme.typography.bodyMedium) }
            Timeline(m)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val editCd = stringResource(R.string.med_edit_cd, m.name)
                Button(
                    onClick = { actions.onEdit(m.id) },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = editCd },
                ) { Text(stringResource(R.string.med_edit)) }
                val endCd = stringResource(R.string.med_end_cd, m.name)
                OutlinedButton(
                    onClick = { actions.onEnd(m.id) },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = endCd },
                ) { Text(stringResource(R.string.med_end)) }
            }
        }
    }
}

/** The row's ⋮: „רשום מנה נוספת“ (FR-RX13) — never on Today, where one answer per due is the rule. */
@Composable
private fun RowMenu(m: MedicationEntity, onExtra: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("med_more_${m.id}")) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.med_more_cd, m.name))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.med_extra)) },
                onClick = {
                    open = false
                    onExtra()
                },
                modifier = Modifier.testTag("med_extra_${m.id}"),
            )
        }
    }
}

/**
 * „רשום מנה נוספת“: the line „רק אם הרופא הורה כך“, the site for an injection (the suggestion first), and the time
 * (010 FR-L43: „עכשיו“ by default, or a clock time — today, or yesterday when it is still ahead).
 */
@Composable
private fun ExtraDoseDialog(
    m: MedicationEntity,
    suggested: InjectionSite?,
    onLog: (InjectionSite?, Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var site by rememberSaveable(m.id) { mutableStateOf(suggested?.name) }
    var minute by rememberSaveable(m.id) { mutableStateOf<Int?>(null) }
    var picking by rememberSaveable(m.id) { mutableStateOf(false) }
    if (picking) {
        app.kalil.ui.settings.TimeDialog(minute ?: m.timeMin ?: 0, onDismiss = { picking = false }) {
            picking = false
            minute = it
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.med_extra)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(isolate(m.name), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.med_extra_line), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(
                    onClick = { picking = true },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("med_extra_time"),
                ) {
                    Text(
                        minute?.let { stringResource(R.string.med_dose_edit_time, ltr(hhmm(it))) }
                            ?: stringResource(R.string.med_extra_now),
                    )
                }
                if (m.form == MedForm.INJECTION) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InjectionSite.entries.filter { it in m.enabledSites() }.forEach { s ->
                            FilterChip(
                                selected = site == s.name,
                                onClick = { site = s.name },
                                label = { Text(stringResource(MedAlarmPlanner.siteName(s))) },
                                leadingIcon = app.kalil.ui.today.chosenMark(site == s.name),
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onLog(InjectionSite.entries.firstOrNull { it.name == site }, minute) },
                modifier = Modifier.testTag("med_extra_save"),
            ) { Text(stringResource(R.string.med_extra_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** FR-RX11: „מ-12.11: <text>“ for every change after the first text. */
@Composable
private fun Timeline(m: MedicationEntity) {
    val changes = DoseChanges.decode(m.doseChangesJson).sortedBy { it.fromDay }
    if (changes.size < 2) return
    Text(stringResource(R.string.med_timeline_title), style = MaterialTheme.typography.titleSmall)
    changes.forEach { c ->
        Text(
            stringResource(R.string.med_timeline_from, ltr(shortDate(c.fromDay)), isolate(c.text)),
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = uiDirection()),
        )
    }
}

@Composable
private fun scheduleLine(m: MedicationEntity): String {
    val time = m.timeMin?.let { ltr(hhmm(it)) } ?: ""
    return when (m.schedule) {
        MedSchedule.WEEKLY -> stringResource(
            R.string.med_sched_weekly,
            DayOfWeek.of(m.weekday ?: 1).getDisplayName(TextStyle.FULL, LocalConfiguration.current.locales[0]),
            time,
        )
        MedSchedule.DAILY -> stringResource(R.string.med_sched_daily, time)
        MedSchedule.NONE -> stringResource(R.string.med_sched_none)
    }
}

/**
 * The last doses, newest first: day · time · taken / not taken · site (words, never only a picture). A tap opens the
 * edit sheet (FR-RX13, D9-07): the time he took it — that day or the day before, never later than now — and a note.
 */
@Composable
private fun DoseHistory(
    state: MedPlaceState,
    zone: ZoneId,
    onEdit: (String, Long?, String?) -> Unit,
    onLogTaken: (String) -> Unit,
) {
    MedSectionTitle(stringResource(R.string.med_history_title))
    val names = state.medications.associate { it.id to it.name }
    val recent = state.doses.take(HISTORY)
    if (recent.isEmpty()) {
        Hint(R.string.med_history_none, Modifier.padding(horizontal = 16.dp))
        // 010 FR-L42: „רשום מנה שלקחתי“ — answers the scheduled dose (one button per scheduled medication).
        state.active.filter { it.schedule != MedSchedule.NONE }.forEach { m ->
            val cd = stringResource(R.string.med_log_taken_cd, m.name)
            OutlinedButton(
                onClick = { onLogTaken(m.id) },
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = cd }
                    .testTag("med_log_taken_${m.id}"),
            ) { Text(stringResource(R.string.med_log_taken)) }
        }
        return
    }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val editLabel = stringResource(R.string.med_dose_edit_action)
    recent.forEach { d ->
        Text(
            doseLine(d, names[d.medicationId].orEmpty(), zone),
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = uiDirection()),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = editLabel) { editing = d.id }
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("med_dose_${d.id}"),
        )
    }
    state.doses.firstOrNull { it.id == editing }?.let { d ->
        DoseEditSheet(d, state.now, state.zone, onDismiss = { editing = null }) { takenAt, note ->
            editing = null
            onEdit(d.id, takenAt, note)
        }
    }
}

/** FR-RX13 (D9-07): the edit sheet „עריכת המנה“ — the day (that day or the day before), the time, an optional note. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DoseEditSheet(
    d: MedDoseEntity,
    now: Long,
    zone: ZoneId,
    onDismiss: () -> Unit,
    onSave: (Long?, String?) -> Unit,
) {
    val base = Instant.ofEpochMilli(d.dueAt ?: d.createdAt).atZone(zone).toLocalDate()
    val taken = d.takenAt?.let { Instant.ofEpochMilli(it).atZone(zone) }
    var dayBefore by rememberSaveable(d.id) { mutableStateOf(taken?.toLocalDate() == base.minusDays(1)) }
    var minute by rememberSaveable(d.id) { mutableStateOf(taken?.let { it.hour * MINUTES_PER_HOUR + it.minute }) }
    var note by rememberSaveable(d.id) { mutableStateOf(d.note.orEmpty()) }
    var picking by rememberSaveable(d.id) { mutableStateOf(false) }
    val day = if (dayBefore) base.minusDays(1) else base
    val at = minute?.let { m ->
        day.atTime(m / MINUTES_PER_HOUR, m % MINUTES_PER_HOUR).atZone(zone).toInstant().toEpochMilli()
    }
    val future = at != null && at > now
    val sheet = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        modifier = Modifier.testTag("med_dose_edit"),
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.med_dose_edit_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            if (d.status == DoseStatus.TAKEN && minute != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(base, base.minusDays(1)).forEachIndexed { i, option ->
                        FilterChip(
                            selected = (i == 1) == dayBefore,
                            onClick = { dayBefore = i == 1 },
                            label = { Text(ltr(shortDate(option))) },
                            leadingIcon = app.kalil.ui.today.chosenMark((i == 1) == dayBefore),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("med_dose_edit_day_$i"),
                        )
                    }
                }
                OutlinedButton(
                    onClick = { picking = true },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("med_dose_edit_time"),
                ) { Text(stringResource(R.string.med_dose_edit_time, ltr(hhmm(minute ?: 0)))) }
                if (future) {
                    Text(
                        stringResource(R.string.med_dose_edit_future),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            androidx.compose.material3.OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(MedicationRepository.NOTE_MAX) },
                label = { Text(stringResource(R.string.med_dose_edit_note)) },
                modifier = Modifier.fillMaxWidth().testTag("med_dose_edit_note"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onSave(at.takeIf { d.status == DoseStatus.TAKEN }, note) },
                    enabled = !future,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("med_dose_edit_save"),
                ) { Text(stringResource(R.string.action_save)) }
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    }
    if (picking) {
        app.kalil.ui.settings.TimeDialog(minute ?: 0, onDismiss = { picking = false }) {
            picking = false
            minute = it
        }
    }
}

@Composable
private fun doseLine(d: MedDoseEntity, name: String, zone: ZoneId): String {
    val day = ltr(shortDate(LocalDate.parse(d.logicalDay)))
    val time = d.takenAt?.let { ltr(hhmm(minuteOf(it, zone))) }
    val status = stringResource(
        when (d.status) {
            DoseStatus.TAKEN -> R.string.med_history_TAKEN
            DoseStatus.SKIPPED -> R.string.med_history_SKIPPED
            null -> R.string.med_history_unknown
        },
    )
    val site = d.site?.let { stringResource(MedAlarmPlanner.siteName(it)) }
    return listOfNotNull(day, time, isolate(name), status, site).joinToString(" · ")
}

/** FR-RX19: the last 8 sites as a list (no body diagram in 1.8). */
@Composable
private fun LastSites(state: MedPlaceState) {
    if (state.medications.none { it.form == MedForm.INJECTION }) return
    MedSectionTitle(stringResource(R.string.med_sites_title))
    val sites = state.doses.filter { it.site != null && it.status == DoseStatus.TAKEN }.take(LAST_SITES)
    if (sites.isEmpty()) return Hint(R.string.med_sites_none, Modifier.padding(horizontal = 16.dp))
    sites.forEach { d ->
        Text(
            "${ltr(shortDate(LocalDate.parse(d.logicalDay)))} · ${stringResource(MedAlarmPlanner.siteName(d.site!!))}",
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = uiDirection()),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

/**
 * A line built from the app's words with isolated names, dates and times inside: its direction is the UI's, never
 * guessed from the first letter (a leading date would turn a Hebrew line left-to-right).
 */
@Composable
internal fun uiDirection(): TextDirection =
    if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextDirection.Rtl else TextDirection.Ltr

private fun minuteOf(at: Long, zone: ZoneId) =
    Instant.ofEpochMilli(at).atZone(zone).toLocalTime().let { it.hour * MINUTES_PER_HOUR + it.minute }

private const val MINUTES_PER_HOUR = 60
private const val HISTORY = 12
private const val LAST_SITES = 8

/**
 * 010 T585 (FR-L42, K-9): „כבר לקחת את המנה של <יום>?“ — yes, at the due time / yes, at another time (a clock time
 * between 12 h before the due and now) / not yet. About *when* only — Kalil never asks or says how much (D-80).
 */
@Composable
fun FirstDoseDialog(
    ask: FirstDoseAsk,
    zone: ZoneId,
    today: LocalDate,
    onYes: (Int?) -> Unit,
    onNotYet: () -> Unit,
) {
    var picking by rememberSaveable(ask.due.id) { mutableStateOf(false) }
    val due = Instant.ofEpochMilli(ask.due.at).atZone(zone)
    val time = ltr(hhmm(due.hour * MINUTES_PER_HOUR + due.minute))
    val day = if (due.toLocalDate() == today) {
        stringResource(R.string.med_first_today)
    } else {
        due.dayOfWeek.getDisplayName(TextStyle.FULL, LocalConfiguration.current.locales[0])
    }
    AlertDialog(
        onDismissRequest = onNotYet,
        modifier = Modifier.testTag("med_first"),
        title = { Text(stringResource(R.string.med_first_title, day)) },
        text = { Text(isolate(ask.name), style = MaterialTheme.typography.titleSmall) },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(
                    onClick = { onYes(null) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("med_first_yes"),
                ) { Text(stringResource(R.string.med_first_yes_at, time)) }
                TextButton(
                    onClick = { picking = true },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("med_first_other"),
                ) { Text(stringResource(R.string.med_first_other)) }
                TextButton(
                    onClick = onNotYet,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("med_first_not_yet"),
                ) { Text(stringResource(R.string.med_first_not_yet)) }
            }
        },
    )
    if (picking) {
        app.kalil.ui.settings.TimeDialog(due.hour * MINUTES_PER_HOUR + due.minute, onDismiss = { picking = false }) {
            picking = false
            onYes(it)
        }
    }
}
