package app.kalil.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.DueDose
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedCardLine
import app.kalil.core.med.MedForm
import app.kalil.core.med.ModuleEntry
import app.kalil.core.med.ModuleGate
import app.kalil.core.med.SiteSuggestion
import app.kalil.core.med.TakenChoice
import app.kalil.data.entity.MedicationEntity
import app.kalil.med.enabledSites
import app.kalil.notify.MedAlarmPlanner
import app.kalil.ui.components.isolate
import app.kalil.ui.components.ltr
import app.kalil.ui.med.MedCardUi
import app.kalil.ui.med.uiDirection
import app.kalil.ui.med.withScheme
import app.kalil.ui.settings.TimeDialog
import app.kalil.ui.settings.hhmm
import app.kalil.ui.components.AreaCard
import app.kalil.ui.components.AreaPill
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle

/** What the card's buttons do (009 T568). */
class MedCardActions(
    val onAnswer: (DueDose, DoseStatus, Long?, InjectionSite?) -> Unit = { _, _, _, _ -> },
    val choices: (DueDose) -> List<TakenChoice> = { emptyList() },
    val otherTime: (Int) -> Long = { 0L },
    /** The Medication area (Settings › ליווי טיפול תרופתי): the list, the help, the summary, side effects. */
    val onOpen: () -> Unit = {},
    /** A-11: „איך אתה מרגיש?“ — the side-effect chips in a sheet. */
    val onFeel: () -> Unit = {},
)

/**
 * 011 drift D11-04 (FR-H02, ux §2.2, the function table, A-10): home's ONE medication area card — „התרופה שלי“, one
 * summary line and the „נלקח“ pill while a dose is open. An injection's „נלקח“ opens the site sheet (the suggestion
 * chosen: 1 → 2 taps); an unmarked dose's „לקחתי“ opens the when-sheet with „לא לקחתי“ and the leaflet line. A tap on
 * the card opens the Medication area (the list, „מתי לפנות לעזרה“, the visit summary and its week-4 offer). A dose
 * answer is journaled: its one Undo is the change bar's. Under the card, only the day's lines that must stay in sight
 * (the fluids line, the low-intake line) and A-11's „איך אתה מרגיש?“. Never "missed", never a dose amount (D-80).
 */
@Composable
fun MedicationCard(
    ui: MedCardUi,
    actions: MedCardActions,
    modifier: Modifier = Modifier,
    /** 009 T570 (FR-RX23/RX24): the low-intake line, under the card. */
    lowIntake: app.kalil.med.LowIntakeLine? = null,
) {
    val model = ui.model
    val first = model.lines.firstOrNull { it.medicationId in ui.medications }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) } // the dose id the sheet answers
    val summary = summaryOf(ui, first)
    val pill = when {
        model.noMedication -> AreaPill(stringResource(R.string.med_add), actions.onOpen, tag = "med_card_add")
        first is MedCardLine.Due -> {
            val med = ui.medications.getValue(first.medicationId)
            AreaPill(stringResource(R.string.med_action_taken), {
                if (med.form == MedForm.INJECTION) {
                    sheet = first.dose.id
                } else {
                    actions.onAnswer(first.dose, DoseStatus.TAKEN, null, null)
                }
            }, tag = "med_taken_${med.id}")
        }
        first is MedCardLine.Unmarked ->
            AreaPill(stringResource(R.string.med_card_took), { sheet = first.dose.id }, tag = "med_took_${first.medicationId}")
        else -> null
    }
    Column(modifier.fillMaxWidth().testTag("med_card"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AreaCard(
            Icons.Rounded.Medication,
            stringResource(R.string.med_card_title),
            summary,
            actions.onOpen,
            pill,
            openTag = "med_card_open",
        )
        Column(Modifier.padding(horizontal = 16.dp)) { Footer(ui, actions, lowIntake) }
    }
    val open = sheet?.let { id ->
        model.lines.firstOrNull { line ->
            when (line) {
                is MedCardLine.Due -> line.dose.id == id
                is MedCardLine.Unmarked -> line.dose.id == id
                is MedCardLine.Answered -> false
            }
        }
    }
    if (sheet != null && open == null) sheet = null // answered elsewhere (a notification): nothing left to ask
    open?.let { line ->
        val med = ui.medications[line.medicationId] ?: return@let
        DoseSheet(ui, med, line, actions) { sheet = null }
    }
}

/** The card's one line: the open dose, the answer, or the next dose (A-11). */
@Composable
private fun summaryOf(ui: MedCardUi, line: MedCardLine?): String {
    val model = ui.model
    if (model.noMedication) return stringResource(R.string.med_card_no_med)
    val med = line?.let { ui.medications[it.medicationId] }
    return when (line) {
        is MedCardLine.Due -> dueText(ui, med!!, line.dose)
        is MedCardLine.Answered -> answeredText(ui, line)
        is MedCardLine.Unmarked -> stringResource(R.string.med_card_unmarked, isolate(med!!.name), dayWord(line.dose.date, ui.today))
        null -> model.next?.let { stringResource(R.string.med_card_next, nextWord(it, ui)) }
            ?: stringResource(R.string.med_card_open)
    }
}

/** FR-RX25 and A-11: the fluids line after vomiting or diarrhea today, the low-intake line, „איך אתה מרגיש?“. */
@Composable
private fun Footer(ui: MedCardUi, actions: MedCardActions, lowIntake: app.kalil.med.LowIntakeLine?) {
    lowIntake?.let { LowIntakeText(it) }
    if (ui.fluids) {
        Text(
            stringResource(R.string.med_fluids_line),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("med_fluids"),
        )
    }
    TextButton(
        onClick = actions.onFeel,
        modifier = Modifier.heightIn(min = 48.dp).testTag("med_feel"),
    ) { Text(stringResource(R.string.med_feel)) }
}

/** „היום · 18:00 · <name>“; 010 FR-L40: a dose after midnight says its own calendar day. */
@Composable
private fun dueText(ui: MedCardUi, med: MedicationEntity, dose: DueDose): String {
    val time = clockOf(dose.at, ui.zone)
    val calendar = Instant.ofEpochMilli(dose.at).atZone(ui.zone).toLocalDate()
    return if (calendar != ui.today) {
        stringResource(R.string.med_card_due_day, weekday(calendar), ltr(time), isolate(med.name))
    } else {
        stringResource(R.string.med_card_due, ltr(time), isolate(med.name))
    }
}

/** „<name> · נלקח 18:04 · הבא: חמישי“ for the rest of the day (its Undo: the change bar). */
@Composable
private fun answeredText(ui: MedCardUi, line: MedCardLine.Answered): String {
    val row = ui.doses[line.dose.id]
    val first = if (line.status == DoseStatus.SKIPPED) {
        stringResource(R.string.med_card_skipped_line)
    } else {
        stringResource(R.string.med_card_taken_line, ltr(clockOf(row?.takenAt ?: line.dose.at, ui.zone)))
    }
    return listOfNotNull(
        isolate(ui.medications[line.medicationId]?.name.orEmpty()),
        first,
        line.next?.let { stringResource(R.string.med_card_next, nextWord(it, ui)) },
    ).joinToString(" · ")
}

/**
 * The dose sheet: an injection's due dose — the sites (the suggestion chosen) and „נלקח“ / „בשעה אחרת“; an unmarked
 * dose (FR-RX18) — when („בשעה שתוכננה“ first), „לא לקחתי“, and the leaflet pointer. Kalil computes nothing.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DoseSheet(ui: MedCardUi, med: MedicationEntity, line: MedCardLine, actions: MedCardActions, onClose: () -> Unit) {
    val dose = when (line) {
        is MedCardLine.Due -> line.dose
        is MedCardLine.Unmarked -> line.dose
        is MedCardLine.Answered -> return
    }
    var site by rememberSaveable(med.id) { mutableStateOf(ui.suggestions[med.id]?.site?.name) }
    var otherTime by rememberSaveable(dose.id) { mutableStateOf(false) }
    val answer = { status: DoseStatus, at: Long? ->
        onClose()
        actions.onAnswer(dose, status, at, siteOf(site).takeIf { status == DoseStatus.TAKEN })
    }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onClose) {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp).testTag("med_dose_sheet"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val unmarked = line is MedCardLine.Unmarked
            Text(
                if (unmarked) {
                    stringResource(R.string.med_card_unmarked, isolate(med.name), dayWord(dose.date, ui.today))
                } else {
                    dueText(ui, med, dose)
                },
                style = MaterialTheme.typography.titleMedium.copy(textDirection = uiDirection()),
            )
            if (med.form == MedForm.INJECTION) SiteChips(med, ui.suggestions[med.id], site, ui.now) { site = it.name }
            if (unmarked) {
                Text(stringResource(R.string.med_card_when), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    actions.choices(dose).forEachIndexed { i, c ->
                        val label = choiceLabel(c, dose, ui)
                        val tag = Modifier.heightIn(min = 48.dp).testTag("med_when_${c.kind.name}")
                        if (i == 0) {
                            Button(onClick = { answer(DoseStatus.TAKEN, c.at) }, modifier = tag) { Text(label) }
                        } else {
                            OutlinedButton(onClick = { answer(DoseStatus.TAKEN, c.at) }, modifier = tag) { Text(label) }
                        }
                    }
                    OutlinedButton(
                        onClick = { otherTime = true },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("med_when_other"),
                    ) { Text(stringResource(R.string.med_card_other_time)) }
                    OutlinedButton(
                        onClick = { answer(DoseStatus.SKIPPED, null) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("med_didnt_${med.id}"),
                    ) { Text(stringResource(R.string.med_card_didnt)) }
                }
                Text(stringResource(R.string.med_card_leaflet), style = MaterialTheme.typography.bodyMedium)
                med.leafletUrl?.let(::withScheme)?.let { url ->
                    // FR-L53: only http, https, tel
                    val uri = LocalUriHandler.current
                    TextButton(
                        onClick = { runCatching { uri.openUri(url) } },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.med_card_open_leaflet)) }
                }
            } else {
                // 010 FR-L42: „עכשיו / בשעה אחרת“ at any time.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { answer(DoseStatus.TAKEN, null) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("med_sheet_taken"),
                    ) { Text(stringResource(R.string.med_action_taken)) }
                    OutlinedButton(
                        onClick = { otherTime = true },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("med_taken_other_${med.id}"),
                    ) { Text(stringResource(R.string.med_card_other_time)) }
                }
            }
        }
    }
    if (otherTime) {
        TimeDialog(med.timeMin ?: DEFAULT_MINUTE, onDismiss = { otherTime = false }) { minute ->
            otherTime = false
            answer(DoseStatus.TAKEN, actions.otherTime(minute))
        }
    }
}

/** FR-RX19, A-12: the enabled sites as chips, the suggestion chosen by default; any site can be picked (+1 tap). */
@Composable
private fun SiteChips(
    med: MedicationEntity,
    suggestion: SiteSuggestion?,
    chosen: String?,
    now: Long,
    onPick: (InjectionSite) -> Unit,
) {
    suggestion?.let { s ->
        val name = stringResource(MedAlarmPlanner.siteName(s.site))
        Text(
            s.lastUsed?.let { stringResource(R.string.med_card_site_suggested, name, ago(it, now)) }
                ?: stringResource(R.string.med_card_site_new, name),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        InjectionSite.entries.filter { it in med.enabledSites() }.forEach { site ->
            FilterChip(
                selected = chosen == site.name,
                onClick = { onPick(site) },
                label = { Text(stringResource(MedAlarmPlanner.siteName(site))) },
                leadingIcon = chosenMark(chosen == site.name),
                modifier = Modifier.heightIn(min = 48.dp).testTag("med_site_${site.name}"),
            )
        }
    }
}

@Composable
private fun ago(at: Long, now: Long): String {
    val days = ((now - at) / DAY_MS).toInt().coerceAtLeast(0)
    return when {
        days == 0 -> stringResource(R.string.med_day_today)
        days < DAYS_PER_WEEK -> pluralStringResource(R.plurals.med_ago_days, days, days)
        else -> (days / DAYS_PER_WEEK).let { pluralStringResource(R.plurals.med_ago_weeks, it, it) }
    }
}

@Composable
private fun choiceLabel(c: TakenChoice, dose: DueDose, ui: MedCardUi): String {
    val time = ltr(clockOf(c.at, ui.zone))
    val day = when (c.kind) {
        TakenChoice.Kind.DUE -> dose.date
        TakenChoice.Kind.YESTERDAY -> ui.today.minusDays(1)
        TakenChoice.Kind.TODAY -> ui.today
    }
    return when (day) {
        ui.today -> stringResource(R.string.med_choice_today, time)
        ui.today.minusDays(1) -> stringResource(R.string.med_choice_yesterday, time)
        else -> stringResource(R.string.med_choice_day, weekday(day), time)
    }
}

/** „הבא: חמישי“; today's next dose names its time, tomorrow says „מחר“. */
@Composable
private fun nextWord(next: DueDose, ui: MedCardUi): String {
    // 010 FR-L40: the calendar day of the dose itself (a night dose is on the day he chose).
    val calendar = Instant.ofEpochMilli(next.at).atZone(ui.zone).toLocalDate()
    return if (calendar == ui.today) {
        stringResource(R.string.med_choice_today, ltr(clockOf(next.at, ui.zone)))
    } else {
        dayWord(calendar, ui.today)
    }
}

@Composable
private fun dayWord(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(R.string.med_day_today)
    today.minusDays(1) -> stringResource(R.string.med_day_yesterday)
    today.plusDays(1) -> stringResource(R.string.med_day_tomorrow)
    else -> weekday(date)
}

@Composable
private fun weekday(date: LocalDate): String =
    date.dayOfWeek.getDisplayName(TextStyle.FULL, LocalConfiguration.current.locales[0])

/** The chosen chip carries a check, not only a colour (a11y). */
internal fun chosenMark(selected: Boolean): (@Composable () -> Unit)? = if (selected) {
    { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Check, contentDescription = null) }
} else {
    null
}

private fun siteOf(name: String?) = InjectionSite.entries.firstOrNull { it.name == name }

private fun clockOf(at: Long, zone: ZoneId): String =
    Instant.ofEpochMilli(at).atZone(zone).toLocalTime().let { hhmm(it.hour * MINUTES_PER_HOUR + it.minute) }

private const val MINUTES_PER_HOUR = 60
private const val DEFAULT_MINUTE = 9 * 60
private const val DAY_MS = 24 * 60 * 60 * 1000L
private const val DAYS_PER_WEEK = 7

/**
 * Today's slot for the card: null while the module is off (Today stays 1.7.0's, P13). The answers' lines go to Today's
 * snackbar with Undo; the card follows the clock on every resume.
 */
@Composable
fun medicationCardSlot(
    snackbar: androidx.compose.material3.SnackbarHostState,
    viewModel: app.kalil.ui.med.MedCardViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel(),
    onOpen: () -> Unit,
): (@Composable () -> Unit)? {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val care by viewModel.care.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val res = context.resources
    var feel by rememberSaveable { mutableStateOf(false) }
    var help by rememberSaveable { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    androidx.compose.runtime.LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            when (e) {
                // 011 T605 (A-10): a dose answer is a journaled change — its Undo is in the change bar.
                is app.kalil.ui.med.MedCardEvent.Answered -> Unit
                is app.kalil.ui.med.MedCardEvent.Symptom -> if (e.openCareCard) help = true
                is app.kalil.ui.med.MedCardEvent.AlreadyMarked -> snackbar.showSnackbar(
                    res.getString(R.string.med_already_marked, clockOf(e.at, viewModel.state.value.zone)),
                )
            }
        }
    }
    if (!ModuleGate.visible(ModuleEntry.TODAY_CARD, ui.on)) return null
    if (feel) {
        app.kalil.ui.med.SideEffectSheet(ui.todaySymptoms, onLog = { s, sev, note ->
            feel = false
            viewModel.logSymptom(s, sev, note)
        }, onDismiss = { feel = false })
    }
    if (help) app.kalil.ui.med.CareCardSheet(app.kalil.ui.med.leafletOf(ui.medications.values)) { help = false }
    val actions = androidx.compose.runtime.remember(viewModel, onOpen) {
        MedCardActions(
            onAnswer = { dose, status, at, site -> viewModel.answer(dose, status, at, site) },
            choices = viewModel::choices,
            otherTime = viewModel::otherTime,
            onOpen = onOpen,
            onFeel = { feel = true },
        )
    }
    return { MedicationCard(ui, actions, Modifier.padding(horizontal = 16.dp), care.lowIntake) }
}
