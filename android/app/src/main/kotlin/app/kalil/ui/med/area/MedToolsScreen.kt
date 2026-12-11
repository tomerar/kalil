package app.kalil.ui.med.area

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.HistoryLine
import app.kalil.core.med.HistoryLineKind
import app.kalil.core.med.HistoryWeek
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.ModuleEntry
import app.kalil.core.med.ModuleGate
import app.kalil.core.med.ScheduleChange
import app.kalil.core.med.Severity
import app.kalil.data.entity.MedicationEntity
import app.kalil.ui.areas.AreaScaffold
import app.kalil.ui.areas.MedGateViewModel
import app.kalil.ui.components.KalilSheet
import app.kalil.ui.components.hhmm
import app.kalil.ui.components.isolate
import app.kalil.ui.components.ltr
import app.kalil.ui.components.shortDate
import app.kalil.ui.med.MedSummaryRequest
import app.kalil.ui.med.SideEffectChips
import app.kalil.ui.med.chosenMark
import app.kalil.ui.med.severityName
import app.kalil.ui.med.symptomName
import app.kalil.ui.med.uiDirection
import app.kalil.ui.navigation.MedTarget
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilShapeScale
import app.kalil.ui.theme.KalilTheme
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle

/** The eight rows of Tools (FR-MA94), in the spec's order. */
enum class ToolsRow { HISTORY, SITES, SYMPTOMS, HUNGER, TASKS, SUMMARY, MEDS, REMINDERS }

/** Tools' own pages: the list and each row's page (rows 2–4 are sheets over the list); FORM the medication form. */
private enum class ToolsPage { LIST, HISTORY, TASKS, SUMMARY, MEDS, REMINDERS, FORM }

/**
 * 016 T734a (FR-MA94, P13): „כלים“ — `MedToolsDest`. Only while the module is on (off → it leaves at once, as the
 * area). [target] a notification's TOOLS_TASKS / TOOLS_SUMMARY (FR-MA03): it opens on that page.
 */
@Composable
fun MedToolsRoute(
    onBack: () -> Unit,
    onOpenChanges: () -> Unit,
    target: String? = null,
    gate: MedGateViewModel = hiltViewModel(),
) {
    app.kalil.ui.med.MedColors {
        val module by gate.on.collectAsStateWithLifecycle()
        val on = module?.let { ModuleGate.visible(ModuleEntry.HUB_PLACE, it) }
        LaunchedEffect(on) { if (on == false) onBack() }
        if (on != true) return@MedColors
        MedToolsHost(onBack, onOpenChanges, target)
    }
}

/**
 * The list and its eight rows' pages (T734a rows 1–4, T734b rows 5–8). Every write is journaled; the area's change
 * bar shows it here too (A-1: Tools is inside the area). [summary] and [form] are the 1.8 summary and the medication
 * form (T734c rebuilds the form); tests pass stand-ins.
 */
@Composable
@Suppress("LongParameterList", "CyclomaticComplexMethod")
fun MedToolsHost(
    onBack: () -> Unit,
    onOpenChanges: () -> Unit,
    target: String? = null,
    viewModel: MedToolsViewModel = hiltViewModel(),
    summary: @Composable (onFailed: () -> Unit) -> Unit = { failed -> HiltSummary(failed) },
    /** Row 7's add / edit (T734c): the form, and the questions after its save, on one view model per destination. */
    form: @Composable (id: String?, onDone: () -> Unit) -> Unit = { id, done ->
        MedFormRoute(id, done, hiltViewModel(key = MED_FORM_VM_KEY))
    },
    formDialogs: @Composable (SnackbarHostState) -> Unit = { MedFormDialogs(hiltViewModel(key = MED_FORM_VM_KEY), it) },
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val start = when (target) {
        MedTarget.TOOLS_TASKS.name -> ToolsPage.TASKS
        MedTarget.TOOLS_SUMMARY.name -> ToolsPage.SUMMARY
        MED_TOOLS_HISTORY -> ToolsPage.HISTORY // 1.9.8 BUG-209: the hero's „האחרונה“ chip
        else -> ToolsPage.LIST
    }
    var page by rememberSaveable { mutableStateOf(start) }
    // The page the form returns to (My medications or Reminders).
    var formFrom by rememberSaveable { mutableStateOf(ToolsPage.MEDS) }
    var formId by rememberSaveable { mutableStateOf<String?>(null) }
    var sheet by rememberSaveable { mutableStateOf<ToolsRow?>(null) }
    var help by rememberSaveable { mutableStateOf(false) }
    // FR-MA96: a task reminder's „הכן סיכום“ (and a stale 1.9.6 intent, A-11) while Tools is already open.
    val requested by MedSummaryRequest.pending.collectAsStateWithLifecycle()
    LaunchedEffect(requested) {
        if (requested) {
            page = ToolsPage.SUMMARY
            MedSummaryRequest.pending.value = false
        }
    }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    LaunchedEffect(viewModel) { viewModel.events.collect { help = true } }
    if (help) MedHelpSheet(leafletOfMeds(ui)) { help = false }
    formDialogs(snackbar)
    when (sheet) {
        ToolsRow.SITES -> SitesSheet(ui.sites, viewModel::setSite) { sheet = null }
        ToolsRow.SYMPTOMS -> SymptomsSheet(ui, viewModel) { sheet = null }
        ToolsRow.HUNGER -> HungerSheet(ui) { sheet = null }
        else -> Unit
    }
    if (!ui.loaded) return
    val toList = { page = ToolsPage.LIST }
    val openForm = { id: String?, from: ToolsPage ->
        formId = id
        formFrom = from
        page = ToolsPage.FORM
    }
    if (page != ToolsPage.LIST) BackHandler { page = if (page == ToolsPage.FORM) formFrom else ToolsPage.LIST }
    when (page) {
        ToolsPage.LIST -> AreaScaffold(
            R.string.medx_tools,
            onBack,
            onOpenChanges,
            snackbar,
            subtitle = stringResource(R.string.medx_tools_sub),
        ) {
            item {
                ToolsRows(ui) { row ->
                    when (row) {
                        ToolsRow.HISTORY -> page = ToolsPage.HISTORY
                        ToolsRow.SITES, ToolsRow.SYMPTOMS, ToolsRow.HUNGER -> sheet = row
                        ToolsRow.TASKS -> page = ToolsPage.TASKS
                        ToolsRow.SUMMARY -> page = ToolsPage.SUMMARY
                        ToolsRow.MEDS -> page = ToolsPage.MEDS
                        ToolsRow.REMINDERS -> page = ToolsPage.REMINDERS
                    }
                }
            }
        }
        ToolsPage.HISTORY -> HistoryPage(ui, viewModel, snackbar, onOpenChanges, toList)
        ToolsPage.TASKS -> TasksPage(ui, viewModel, snackbar, onOpenChanges, toList)
        ToolsPage.SUMMARY -> {
            val failed = stringResource(R.string.sum_share_failed)
            AreaScaffold(R.string.medx_t_summary, toList, onOpenChanges, snackbar) {
                item(key = "summary") { summary { scope.launch { snackbar.showSnackbar(failed) } } }
            }
        }
        ToolsPage.MEDS -> MedsPage(ui, viewModel, snackbar, onOpenChanges, toList) { openForm(it, ToolsPage.MEDS) }
        ToolsPage.REMINDERS -> RemindersPage(
            ui,
            viewModel,
            snackbar,
            onOpenChanges,
            toList,
            onForm = { openForm(it, ToolsPage.REMINDERS) },
            notificationsOff = notificationsOff(ui.active),
            onFixNotifications = {
                app.kalil.ui.handoff.SystemIntents.launch(
                    context,
                    app.kalil.ui.handoff.SystemIntents.channel(context, app.kalil.med.ModuleState.CHANNEL),
                )
            },
        )
        ToolsPage.FORM -> {
            val back = { page = formFrom }
            AreaScaffold(R.string.medx_t_meds, back, onOpenChanges, snackbar) {
                item(key = "form") { form(formId, back) }
            }
        }
    }
}

/** Row 6: the 1.8 visit summary, unchanged (its own view model keeps its choices, F52 I1). */
@Composable
private fun HiltSummary(onFailed: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    app.kalil.ui.med.VisitSummaryRoute(
        hiltViewModel<app.kalil.ui.med.VisitSummaryViewModel>(key = "visit-summary"),
        app.kalil.ui.med.SummaryActions(
            onShare = { intent ->
                runCatching { context.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
            },
            onFailed = onFailed,
        ),
    )
}

/** FR-L32: a medication has a reminder time but Android has its notifications off. */
@Composable
private fun notificationsOff(active: List<MedicationEntity>): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    var off by remember { mutableStateOf(false) }
    val timed = active.any { it.schedule != app.kalil.core.med.MedSchedule.NONE && it.timeMin != null && it.reminderOn }
    androidx.lifecycle.compose.LifecycleResumeEffect(timed) {
        off = timed && !app.kalil.notify.NotifyAccess.allowed(context, app.kalil.core.notify.AlarmChannel.MED_DOSE)
        onPauseOrDispose {}
    }
    return off
}

private fun leafletOfMeds(ui: MedToolsUi): String? =
    app.kalil.ui.med.leafletOf(ui.history.map { it.med } + ui.sites.map { it.med })

/** FR-MA94: the eight rows in one card; sites only when an injection is active. */
@Composable
internal fun ToolsRows(ui: MedToolsUi, onOpen: (ToolsRow) -> Unit) {
    val rows = ToolsRow.entries.filter { it != ToolsRow.SITES || ui.sites.isNotEmpty() }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = CardShape,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
    ) {
        Column {
            rows.forEachIndexed { i, row ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                ToolRow(row, subtitle(row, ui)) { onOpen(row) }
            }
        }
    }
}

@Composable
private fun subtitle(row: ToolsRow, ui: MedToolsUi): String = when (row) {
    ToolsRow.HISTORY -> pluralStringResource(R.plurals.medx_t_history_sub, ui.marked, ui.marked)
    ToolsRow.SITES -> stringResource(R.string.medx_t_sites_sub)
    ToolsRow.SYMPTOMS -> stringResource(R.string.medx_t_symptoms_sub)
    ToolsRow.HUNGER -> stringResource(R.string.medx_t_hunger_sub)
    ToolsRow.TASKS -> stringResource(R.string.medx_t_tasks_sub)
    ToolsRow.SUMMARY -> stringResource(R.string.medx_t_summary_sub)
    ToolsRow.MEDS -> stringResource(R.string.medx_t_meds_sub)
    ToolsRow.REMINDERS -> stringResource(R.string.medx_t_reminders_sub)
}

private fun titleOf(row: ToolsRow): Int = when (row) {
    ToolsRow.HISTORY -> R.string.medx_t_history
    ToolsRow.SITES -> R.string.medx_t_sites
    ToolsRow.SYMPTOMS -> R.string.medx_t_symptoms
    ToolsRow.HUNGER -> R.string.medx_t_hunger
    ToolsRow.TASKS -> R.string.medx_t_tasks
    ToolsRow.SUMMARY -> R.string.medx_t_summary
    ToolsRow.MEDS -> R.string.medx_t_meds
    ToolsRow.REMINDERS -> R.string.medx_t_reminders
}

private fun iconOf(row: ToolsRow): ImageVector = when (row) {
    ToolsRow.HISTORY -> Icons.Rounded.History
    ToolsRow.SITES -> Icons.Rounded.Place
    ToolsRow.SYMPTOMS -> Icons.Rounded.LocalHospital
    ToolsRow.HUNGER -> Icons.Rounded.Restaurant
    ToolsRow.TASKS -> Icons.AutoMirrored.Rounded.ListAlt
    ToolsRow.SUMMARY -> Icons.Rounded.Description
    ToolsRow.MEDS -> Icons.Rounded.Medication
    ToolsRow.REMINDERS -> Icons.Rounded.NotificationsNone
}

@Composable
private fun ToolRow(row: ToolsRow, s: String, onClick: () -> Unit) {
    val roles = KalilTheme.area.med
    val t = stringResource(titleOf(row))
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth().testTag(toolsRowTag(row)),
    ) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 10.dp).clearAndSetSemantics {
                contentDescription = "$t, $s"
                role = Role.Button
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(44.dp).clip(KalilShapeScale.medium).background(roles.container),
                contentAlignment = Alignment.Center,
            ) { Icon(iconOf(row), null, tint = roles.onContainer) }
            Column(Modifier.weight(1f)) {
                Text(t, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text(s, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---- History (FR-MA94 row 1, FR-MA95) --------------------------------------------------------------------------

@Composable
private fun HistoryPage(
    ui: MedToolsUi,
    viewModel: MedToolsViewModel,
    snackbar: SnackbarHostState,
    onOpenChanges: () -> Unit,
    onBack: () -> Unit,
) {
    // The line being answered (its medication id and its due's time, or the extra's own id).
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var marking by rememberSaveable { mutableStateOf<String?>(null) }
    val names = ui.history.size > 1
    AreaScaffold(R.string.medx_t_history, onBack, onOpenChanges, snackbar) {
        if (ui.history.isEmpty()) {
            item { Hint(R.string.medx_hist_none) }
        }
        ui.history.forEach { h ->
            h.weeks.forEach { w ->
                item(key = "${h.med.id}-${w.start}") { WeekCard(h.med, w, names, ui.zone) { editing = lineKey(it) } }
            }
        }
    }
    val found = ui.history.firstNotNullOfOrNull { h ->
        h.weeks.flatMap { it.lines }.firstOrNull { lineKey(it) == (editing ?: marking) }?.let { h.med to it }
    }
    if (found == null) {
        editing = null
        marking = null
        return
    }
    val (med, line) = found
    if (editing != null) {
        HistoryEditSheet(
            med,
            line,
            ui.zone,
            onTaken = {
                marking = editing
                editing = null
            },
            onSkipped = {
                viewModel.answer(med, line, DoseStatus.SKIPPED, null, null)
                editing = null
            },
            onRemove = {
                line.mark?.let { viewModel.removeExtra(it.id) }
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
    if (marking != null) {
        val sheet = ui.sheetFor(med, line)
        MedMarkSheet(
            sheet,
            now = remember(marking) { viewModel.now() },
            zone = ui.zone,
            onDone = { at, site ->
                viewModel.answer(med, line, DoseStatus.TAKEN, at, site)
                marking = null
            },
            onDismiss = { marking = null },
        )
    }
}

private fun lineKey(line: HistoryLine): String = line.mark?.id ?: line.due?.id ?: "${line.day}-${line.at}"

@Composable
internal fun WeekCard(
    med: MedicationEntity,
    w: HistoryWeek,
    names: Boolean,
    zone: ZoneId,
    onTap: (HistoryLine) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = CardShape,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag(historyWeekTag(med.id, w.start)),
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Text(
                stringResource(R.string.medx_hist_week, ltr(shortDate(w.start))),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).semantics { heading() },
            )
            w.changes.forEach { c ->
                Text(
                    stringResource(R.string.medx_hist_change, ltr(shortDate(c.fromDay)), scheduleWords(c)),
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = uiDirection()),
                    color = KalilTheme.area.med.text,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).testTag(MED_HIST_CHANGE_TAG),
                )
            }
            val change = stringResource(R.string.medx_hist_edit)
            w.lines.forEach { line ->
                Text(
                    historyText(line, med, names, zone),
                    style = MaterialTheme.typography.bodyLarge.copy(textDirection = uiDirection()),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = change) { onTap(line) }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag(historyLineTag(lineKey(line))),
                )
            }
        }
    }
}

/** „חמישי 3.12 · 10:00 · בטן שמאל · 2.5 מ״ג · נלקח“ — the dose as recorded, never re-read from the plan. */
@Composable
private fun historyText(line: HistoryLine, med: MedicationEntity, names: Boolean, zone: ZoneId): String {
    val locale = LocalConfiguration.current.locales[0]
    val day = "${line.day.dayOfWeek.getDisplayName(TextStyle.FULL, locale)} ${ltr(shortDate(line.day))}"
    val time = ltr(hhmm(minuteOf(line.at, zone)))
    val shown = line.kind == HistoryLineKind.TAKEN || line.kind == HistoryLineKind.EXTRA
    val site = line.mark?.site?.takeIf { shown }?.let { siteText(it) }
    val dose = line.mark?.doseText?.takeIf { shown && it.isNotBlank() }?.let { isolate(it) }
    // SC-MA2: a 1.8 dose note stays visible (read only) on its line.
    val note = line.mark?.note?.takeIf { it.isNotBlank() }?.let { isolate(it) }
    val status = when (line.kind) {
        HistoryLineKind.TAKEN -> stringResource(R.string.medx_hist_taken)
        HistoryLineKind.SKIPPED -> stringResource(R.string.medx_hist_skipped)
        HistoryLineKind.UNMARKED -> stringResource(R.string.medx_hist_unmarked)
        HistoryLineKind.EXTRA -> stringResource(R.string.medx_hist_extra)
        HistoryLineKind.ASKING -> stringResource(R.string.medx_hist_open)
        HistoryLineKind.ANSWERED -> null
    }
    return listOfNotNull(isolate(med.name).takeIf { names }, day, time, site, dose, status, note).joinToString(" · ")
}

/** G-20: the plan from that day — „שני ב-09:00“ as the 1.8 schedule words. */
@Composable
private fun scheduleWords(c: ScheduleChange): String {
    val time = c.timeMin?.let { ltr(hhmm(it)) }.orEmpty()
    return when (c.schedule) {
        MedSchedule.WEEKLY -> stringResource(
            R.string.med_sched_weekly,
            DayOfWeek.of(c.weekday ?: 1).getDisplayName(TextStyle.FULL, LocalConfiguration.current.locales[0]),
            time,
        )
        MedSchedule.DAILY -> stringResource(R.string.med_sched_daily, time)
        MedSchedule.NONE -> stringResource(R.string.med_sched_none)
    }
}

private fun minuteOf(at: Long, zone: ZoneId): Int =
    Instant.ofEpochMilli(at).atZone(zone).toLocalTime().let { it.hour * MINUTES_PER_HOUR + it.minute }

/**
 * FR-MA95: a line's two answers — „נלקח“ (then the mark sheet: when, and where for an injection) and „לא נלקח“. An
 * extra is only re-timed (it never answers a due, FR-MA46).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryEditSheet(
    med: MedicationEntity,
    line: HistoryLine,
    zone: ZoneId,
    onTaken: () -> Unit,
    onSkipped: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    KalilSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag(MED_HIST_EDIT_TAG)) {
        Column(
            Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                historyText(line, med, names = true, zone = zone),
                style = MaterialTheme.typography.titleMedium.copy(textDirection = uiDirection()),
                modifier = Modifier.semantics { heading() },
            )
            val roles = KalilTheme.area.med
            Button(
                onClick = onTaken,
                colors = ButtonDefaults.buttonColors(containerColor = roles.button, contentColor = roles.onButton),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(MED_HIST_TAKEN_TAG),
            ) {
                // 1.9.8 BUG-209: a dose already taken is corrected here — its time, and an injection's site.
                val taken = line.mark?.status == DoseStatus.TAKEN
                Text(
                    stringResource(
                        when {
                            !taken -> R.string.medx_hist_taken
                            med.form == MedForm.INJECTION -> R.string.medx_hist_change_site
                            else -> R.string.medx_hist_change_time
                        },
                    ),
                )
            }
            if (line.kind != HistoryLineKind.EXTRA && line.kind != HistoryLineKind.SKIPPED) {
                OutlinedButton(
                    onClick = onSkipped,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(MED_HIST_SKIPPED_TAG),
                ) { Text(stringResource(R.string.medx_hist_skipped)) }
            }
            // 1.9.8 T738 (BUG-211): an extra dose logged by mistake can go (undo in the bar).
            if (line.kind == HistoryLineKind.EXTRA && line.mark != null) {
                OutlinedButton(
                    onClick = onRemove,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(MED_HIST_REMOVE_TAG),
                ) { Text(stringResource(R.string.medx_hist_remove)) }
            }
        }
    }
}

// ---- Sites (FR-MA94 row 2) -------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SitesSheet(
    sites: List<SitesUi>,
    onSet: (MedicationEntity, InjectionSite, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    KalilSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag(MED_SITES_SHEET_TAG)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SitesContent(sites, onSet)
        }
    }
}

/** The Sites sheet's body (stateless; also its screenshot). */
@Composable
internal fun SitesContent(sites: List<SitesUi>, onSet: (MedicationEntity, InjectionSite, Boolean) -> Unit) {
    SheetTitle(R.string.medx_t_sites)
    sites.forEach { s -> SitesOf(s, names = sites.size > 1, onSet) }
}

@Composable
private fun SitesOf(s: SitesUi, names: Boolean, onSet: (MedicationEntity, InjectionSite, Boolean) -> Unit) {
    if (names) Text(s.med.name, style = MaterialTheme.typography.titleMedium)
    s.suggested?.let {
        Text(
            stringResource(R.string.medx_sites_next, siteText(it)),
            style = MaterialTheme.typography.bodyLarge,
            color = KalilTheme.area.med.text,
        )
    }
    Text(stringResource(R.string.medx_sites_last), style = MaterialTheme.typography.titleSmall)
    if (s.last.isEmpty()) Hint(R.string.medx_sites_none)
    s.last.forEach { (day, site) ->
        Text(
            "${ltr(shortDate(day))} · ${siteText(site)}",
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = uiDirection()),
        )
    }
    Text(stringResource(R.string.medx_sites_which), style = MaterialTheme.typography.titleSmall)
    InjectionSite.entries.forEach { site ->
        val on = site in s.enabled
        val last = on && s.enabled.size == 1
        Row(
            // The whole row is one switch (48 dp, one TalkBack stop); the last site on stays on.
            Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(siteSwitchTag(site))
                .toggleable(value = on, enabled = !last, role = Role.Switch) { onSet(s.med, site, it) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(siteText(site), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(
                checked = on,
                onCheckedChange = null,
                enabled = !last,
                // P17: the medication area's own colour (berry), not the brand ink.
                colors = SwitchDefaults.colors(
                    checkedTrackColor = KalilTheme.area.med.button,
                    checkedThumbColor = KalilTheme.area.med.onButton,
                    disabledCheckedTrackColor = KalilTheme.area.med.button.copy(alpha = DISABLED_ALPHA),
                ),
            )
        }
    }
    if (s.enabled.size == 1) Hint(R.string.medx_sites_keep_one)
}

// ---- Symptoms (FR-MA94 row 3) ----------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SymptomsSheet(ui: MedToolsUi, viewModel: MedToolsViewModel, onDismiss: () -> Unit) {
    var day by rememberSaveable { mutableStateOf<String?>(null) }
    KalilSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag(MED_SYMPTOMS_SHEET_TAG)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val open = day?.let { LocalDate.parse(it) }
            if (open == null) {
                SymptomsContent(ui) { day = it.toString() }
            } else {
                SymptomDayEditor(ui, open, viewModel) { day = null }
            }
        }
    }
}

/** The Symptoms sheet's day list (stateless; also its screenshot): one dated line a day, newest first. */
@Composable
internal fun SymptomsContent(ui: MedToolsUi, onDay: (LocalDate) -> Unit) {
    SheetTitle(R.string.medx_t_symptoms)
    if (ui.symptoms.isEmpty()) Hint(R.string.medx_sym_none)
    ui.symptoms.forEach { d -> SymptomDayLine(d) { onDay(d.day) } }
}

/** „ג׳ 9.12 · בחילה (קלה), עייפות (בינונית)“. */
@Composable
private fun SymptomDayLine(d: app.kalil.core.med.SymptomDay, onTap: () -> Unit) {
    val items = d.rows.map {
        stringResource(R.string.medx_sym_item, symptomName(it.symptom), severityName(it.severity, it.symptom))
    }
    Text(
        "${dayWords(d.day)} · ${items.joinToString(", ")}",
        style = MaterialTheme.typography.bodyLarge.copy(textDirection = uiDirection()),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.medx_hist_edit), onClick = onTap)
            .heightIn(min = 48.dp)
            .padding(vertical = 10.dp)
            .testTag(symptomDayTag(d.day)),
    )
}

@Composable
private fun dayWords(day: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    return "${day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)} ${ltr(shortDate(day))}"
}

/** One day: each symptom with its strength (the chips set it exactly) and „הסר“; then the chips to add one. */
@Composable
private fun ColumnScope.SymptomDayEditor(
    ui: MedToolsUi,
    day: LocalDate,
    viewModel: MedToolsViewModel,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Text(
        dayWords(day),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.semantics { heading() },
    )
    val rows = ui.symptomRows.filter { it.logicalDay == day.toString() }
    rows.forEach { row ->
        Text(symptomName(row.symptom), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Severity.entries.forEach { sev ->
                FilterChip(
                    selected = row.severity == sev,
                    onClick = { viewModel.setSeverity(row, sev) },
                    label = { Text(severityName(sev, row.symptom)) },
                    leadingIcon = chosenMark(row.severity == sev),
                    enabled = row.symptom != app.kalil.core.med.Symptom.OTHER,
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            TextButton(
                onClick = { viewModel.removeSymptom(row.id) },
                modifier = Modifier.heightIn(min = 48.dp).testTag(symptomRemoveTag(row.id)),
            ) { Text(stringResource(R.string.medx_sym_remove)) }
        }
    }
    Text(stringResource(R.string.medx_sym_add), style = MaterialTheme.typography.titleSmall)
    SideEffectChips(rows, onLog = { s, sev, note -> viewModel.logSymptom(day, s, sev, note) })
    TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(R.string.medx_t_symptoms))
    }
}

// ---- Hunger (FR-MA94 row 4) ------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HungerSheet(ui: MedToolsUi, onDismiss: () -> Unit) {
    KalilSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag(MED_HUNGER_SHEET_TAG)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HungerContent(ui)
        }
    }
}

/** The Hunger sheet's body (stateless; also its screenshot): the weekly average, newest first. */
@Composable
internal fun HungerContent(ui: MedToolsUi) {
    SheetTitle(R.string.medx_t_hunger)
    if (ui.hunger.isEmpty()) Hint(R.string.medx_hunger_none)
    ui.hunger.forEach { w ->
        val count = pluralStringResource(R.plurals.medx_hunger_answers, w.count, w.count)
        Text(
            "${stringResource(
                R.string.medx_hunger_week,
                stringResource(R.string.medx_hist_week, ltr(shortDate(w.start))),
                ltr("${w.mean}"),
            )} · $count",
            style = MaterialTheme.typography.bodyLarge.copy(textDirection = uiDirection()),
            modifier = Modifier.heightIn(min = 48.dp).padding(vertical = 10.dp).testTag(hungerWeekTag(w.start)),
        )
    }
}

@Composable
private fun SheetTitle(title: Int) = Text(
    stringResource(title),
    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
    modifier = Modifier.semantics { heading() },
)

@Composable
private fun Hint(text: Int) = Text(
    stringResource(text),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(horizontal = 16.dp),
)

private const val MINUTES_PER_HOUR = 60

fun toolsRowTag(row: ToolsRow) = "med_tools_${row.name.lowercase()}"

fun historyWeekTag(medId: String, start: LocalDate) = "med_hist_week_${medId}_$start"

fun historyLineTag(key: String) = "med_hist_line_$key"

fun siteSwitchTag(site: InjectionSite) = "med_site_switch_${site.name}"

fun symptomDayTag(day: LocalDate) = "med_sym_day_$day"

fun symptomRemoveTag(id: String) = "med_sym_remove_$id"

fun hungerWeekTag(start: LocalDate) = "med_hunger_week_$start"

const val MED_HIST_CHANGE_TAG = "med_hist_change"
const val MED_HIST_EDIT_TAG = "med_hist_edit"
const val MED_HIST_TAKEN_TAG = "med_hist_taken"
const val MED_HIST_SKIPPED_TAG = "med_hist_skipped"
const val MED_SITES_SHEET_TAG = "med_sites_sheet"
const val MED_SYMPTOMS_SHEET_TAG = "med_symptoms_sheet"
const val MED_HUNGER_SHEET_TAG = "med_hunger_sheet"

private const val DISABLED_ALPHA = 0.38f

/** 1.9.8 BUG-209: [MedToolsDest.target] that opens Tools on History (the hero's „האחרונה“ chip). */
const val MED_TOOLS_HISTORY = "HISTORY"

/** 1.9.8 T738: „מחק את הרישום“ on an extra dose in the History edit sheet. */
const val MED_HIST_REMOVE_TAG = "med_hist_remove"
