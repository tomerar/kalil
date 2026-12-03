package app.kalil.ui.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import app.kalil.ui.theme.CardShape
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle

/** What the card's buttons do (009 T568). */
class MedCardActions(
    val onAnswer: (DueDose, DoseStatus, Long?, InjectionSite?) -> Unit = { _, _, _, _ -> },
    /** The answered line's „בטל“: the answer row goes (P9). */
    val onUndoAnswer: (String) -> Unit = {},
    val choices: (DueDose) -> List<TakenChoice> = { emptyList() },
    val otherTime: (Int) -> Long = { 0L },
    /** The module's place (Settings › ליווי טיפול תרופתי). */
    val onOpen: () -> Unit = {},
    /** A-11: „איך אתה מרגיש?“ — the side-effect chips in a sheet. */
    val onFeel: () -> Unit = {},
    /** The card's ⋮ › „מתי לפנות לעזרה“ (2 taps from Today). */
    val onHelp: () -> Unit = {},
    /** FR-RX46: the week-4 line — open the summary, or „לא עכשיו“ (both hide it for good). */
    val onSummary: () -> Unit = {},
    val onSummaryLater: () -> Unit = {},
)

/**
 * 009 T568 (FR-RX12, RX18, RX19; NC-8 (a), A-11): „התרופה שלי“ on Today while the module is on. On a dose day while
 * the dose is open: the due line and „נלקח“ (+ the site chips for an injection); after the answer one line with
 * „בטל“ for the rest of the day; 4 h after the due: the neutral question with the leaflet pointer. Every other day:
 * the collapsed one-line door. Never "missed", never a number about the dose (FR-RX70).
 */
@Composable
fun MedicationCard(
    ui: MedCardUi,
    actions: MedCardActions,
    modifier: Modifier = Modifier,
    /** 009 T570 (FR-RX23/RX24): the low-intake line, at the card's foot. */
    lowIntake: app.kalil.med.LowIntakeLine? = null,
) {
    val model = ui.model
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth().testTag("med_card"),
    ) {
        if (model.collapsed) return@Surface Collapsed(ui, actions, lowIntake)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.med_card_title),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                CardMenu(actions)
            }
            if (model.noMedication) {
                Text(stringResource(R.string.med_card_no_med), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(
                    onClick = actions.onOpen,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("med_card_add"),
                ) { Text(stringResource(R.string.med_add)) }
            }
            model.lines.forEach { line ->
                val med = ui.medications[line.medicationId] ?: return@forEach
                when (line) {
                    is MedCardLine.Due -> DueLine(ui, med, line.dose, actions)
                    is MedCardLine.Answered -> AnsweredLine(ui, line, actions)
                    is MedCardLine.Unmarked -> UnmarkedLine(ui, med, line.dose, actions)
                }
            }
            Footer(ui, actions, lowIntake)
        }
    }
}

/** FR-RX25 and A-11: the fluids line after vomiting or diarrhea today, and „איך אתה מרגיש?“. */
@Composable
private fun Footer(ui: MedCardUi, actions: MedCardActions, lowIntake: app.kalil.med.LowIntakeLine?) {
    if (ui.week4) Week4(actions)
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

/** FR-RX46 (NC-6 (a)): „4 שבועות עם הליווי — הסיכום לביקור מוכן“, once. */
@Composable
private fun Week4(actions: MedCardActions) {
    Column(Modifier.testTag("med_week4"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.sum_week4_title), style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = actions.onSummary,
                modifier = Modifier.heightIn(min = 48.dp).testTag("med_week4_open"),
            ) { Text(stringResource(R.string.sum_week4_open)) }
            TextButton(
                onClick = actions.onSummaryLater,
                modifier = Modifier.heightIn(min = 48.dp).testTag("med_week4_later"),
            ) { Text(stringResource(R.string.sum_week4_later)) }
        }
    }
}

/** The card's ⋮: „מתי לפנות לעזרה“ (FR-RX33/34) and the module's place. */
@Composable
private fun CardMenu(actions: MedCardActions) {
    var open by androidx.compose.runtime.remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        androidx.compose.material3.IconButton(
            onClick = { open = true },
            modifier = Modifier.testTag("med_card_menu"),
        ) {
            androidx.compose.material3.Icon(
                androidx.compose.material.icons.Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.med_menu),
            )
        }
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(stringResource(R.string.med_help)) },
                onClick = {
                    open = false
                    actions.onHelp()
                },
                modifier = Modifier.testTag("med_card_help"),
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(stringResource(R.string.med_card_open)) },
                onClick = {
                    open = false
                    actions.onOpen()
                },
            )
        }
    }
}

/** A-11: „התרופה שלי · הבא: חמישי“ — one quiet line that opens the module's place. */
@Composable
private fun Collapsed(ui: MedCardUi, actions: MedCardActions, lowIntake: app.kalil.med.LowIntakeLine?) {
    val text = listOfNotNull(
        stringResource(R.string.med_card_title),
        ui.model.next?.let { stringResource(R.string.med_card_next, nextWord(it, ui)) },
    ).joinToString(" · ")
    Column(Modifier.padding(start = 0.dp, end = 4.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = uiDirection()),
                modifier = Modifier.weight(1f)
                    .clickable(onClickLabel = stringResource(R.string.med_card_open), onClick = actions.onOpen)
                    .heightIn(min = 48.dp).padding(16.dp).testTag("med_card_collapsed"),
            )
            CardMenu(actions)
        }
        Column(Modifier.padding(horizontal = 16.dp)) { Footer(ui, actions, lowIntake) }
    }
}

@Composable
private fun DueLine(ui: MedCardUi, med: MedicationEntity, dose: DueDose, actions: MedCardActions) {
    val time = clockOf(dose.at, ui.zone)
    // 010 FR-L40: a dose after midnight (before the day start) says its own calendar day — „חמישי · 01:30“, not „היום“.
    val calendar = Instant.ofEpochMilli(dose.at).atZone(ui.zone).toLocalDate()
    val night = calendar != ui.today
    val day = weekday(calendar)
    val cd = if (night) {
        stringResource(R.string.med_card_due_day_cd, med.name, day, time)
    } else {
        stringResource(R.string.med_card_due_cd, med.name, time)
    }
    Text(
        if (night) {
            stringResource(R.string.med_card_due_day, day, ltr(time), isolate(med.name))
        } else {
            stringResource(R.string.med_card_due, ltr(time), isolate(med.name))
        },
        style = MaterialTheme.typography.bodyLarge.copy(textDirection = uiDirection()),
        modifier = Modifier.semantics { contentDescription = cd },
    )
    var site by rememberSaveable(med.id) { mutableStateOf(ui.suggestions[med.id]?.site?.name) }
    if (med.form == MedForm.INJECTION) SiteChips(med, ui.suggestions[med.id], site, ui.now) { site = it.name }
    // 010 FR-L42: „עכשיו / בשעה אחרת“ at any time, not only after due + 4 h.
    var otherTime by rememberSaveable(dose.id) { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { actions.onAnswer(dose, DoseStatus.TAKEN, null, siteOf(site)) },
            modifier = Modifier.heightIn(min = 48.dp).testTag("med_taken_${med.id}"),
        ) { Text(stringResource(R.string.med_action_taken)) }
        OutlinedButton(
            onClick = { otherTime = true },
            modifier = Modifier.heightIn(min = 48.dp).testTag("med_taken_other_${med.id}"),
        ) { Text(stringResource(R.string.med_card_other_time)) }
    }
    if (otherTime) {
        TimeDialog(med.timeMin ?: DEFAULT_MINUTE, onDismiss = { otherTime = false }) { minute ->
            otherTime = false
            actions.onAnswer(dose, DoseStatus.TAKEN, actions.otherTime(minute), siteOf(site))
        }
    }
}

/** „נלקח 18:04 · הבא: חמישי · בטל“ for the rest of the day. */
@Composable
private fun AnsweredLine(ui: MedCardUi, line: MedCardLine.Answered, actions: MedCardActions) {
    val row = ui.doses[line.dose.id]
    val first = if (line.status == DoseStatus.SKIPPED) {
        stringResource(R.string.med_card_skipped_line)
    } else {
        stringResource(R.string.med_card_taken_line, ltr(clockOf(row?.takenAt ?: line.dose.at, ui.zone)))
    }
    val text = listOfNotNull(
        isolate(ui.medications[line.medicationId]?.name.orEmpty()),
        first,
        line.next?.let { stringResource(R.string.med_card_next, nextWord(it, ui)) },
    ).joinToString(" · ")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge.copy(textDirection = uiDirection()),
            modifier = Modifier.weight(1f).testTag("med_answered_${line.medicationId}"),
        )
        TextButton(
            onClick = { actions.onUndoAnswer(line.dose.id) },
            modifier = Modifier.heightIn(min = 48.dp).testTag("med_undo_${line.medicationId}"),
        ) { Text(stringResource(R.string.action_undo)) }
    }
}

/** FR-RX18: the neutral question — „לקחתי“ (when?) · „לא לקחתי“ — and the leaflet pointer. Kalil computes nothing. */
@Composable
private fun UnmarkedLine(ui: MedCardUi, med: MedicationEntity, dose: DueDose, actions: MedCardActions) {
    Text(
        stringResource(R.string.med_card_unmarked, isolate(med.name), dayWord(dose.date, ui.today)),
        style = MaterialTheme.typography.bodyLarge.copy(textDirection = uiDirection()),
        modifier = Modifier.testTag("med_unmarked_${med.id}"),
    )
    var asking by rememberSaveable(dose.id) { mutableStateOf(false) }
    var site by rememberSaveable(med.id) { mutableStateOf(ui.suggestions[med.id]?.site?.name) }
    var otherTime by rememberSaveable(dose.id) { mutableStateOf(false) }
    if (!asking) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { asking = true },
                modifier = Modifier.heightIn(min = 48.dp).testTag("med_took_${med.id}"),
            ) { Text(stringResource(R.string.med_card_took)) }
            OutlinedButton(
                onClick = { actions.onAnswer(dose, DoseStatus.SKIPPED, null, null) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("med_didnt_${med.id}"),
            ) { Text(stringResource(R.string.med_card_didnt)) }
        }
    } else {
        Text(stringResource(R.string.med_card_when), style = MaterialTheme.typography.titleSmall)
        if (med.form == MedForm.INJECTION) SiteChips(med, ui.suggestions[med.id], site, ui.now) { site = it.name }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            actions.choices(dose).forEachIndexed { i, c ->
                val label = choiceLabel(c, dose, ui)
                val click = { actions.onAnswer(dose, DoseStatus.TAKEN, c.at, siteOf(site)) }
                val tag = Modifier.heightIn(min = 48.dp).testTag("med_when_${c.kind.name}")
                if (i == 0) {
                    Button(onClick = click, modifier = tag) { Text(label) }
                } else {
                    OutlinedButton(onClick = click, modifier = tag) { Text(label) }
                }
            }
            OutlinedButton(
                onClick = { otherTime = true },
                modifier = Modifier.heightIn(min = 48.dp).testTag("med_when_other"),
            ) { Text(stringResource(R.string.med_card_other_time)) }
        }
    }
    if (otherTime) {
        TimeDialog(med.timeMin ?: DEFAULT_MINUTE, onDismiss = { otherTime = false }) { minute ->
            otherTime = false
            actions.onAnswer(dose, DoseStatus.TAKEN, actions.otherTime(minute), siteOf(site))
        }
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
    val undoLabel = stringResource(R.string.action_undo)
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
                is app.kalil.ui.med.MedCardEvent.Answered -> {
                    val time = clockOf(e.at, viewModel.state.value.zone)
                    val text = when {
                        e.status == DoseStatus.SKIPPED -> res.getString(R.string.med_card_skipped_line)
                        e.site != null ->
                            res.getString(
                                R.string.med_answer_taken_site,
                                time,
                                res.getString(MedAlarmPlanner.siteName(e.site)),
                            )
                        else -> res.getString(R.string.med_answer_taken, time)
                    }
                    if (snackbar.showUndo(text, undoLabel, talkBackOn(context))) viewModel.undo(e.undo)
                }
                is app.kalil.ui.med.MedCardEvent.Symptom -> {
                    if (e.openCareCard) help = true
                    val text = app.kalil.ui.med.symptomSaved(res, e.symptom, e.severity, e.note)
                    if (snackbar.showUndo(text, undoLabel, talkBackOn(context))) viewModel.undo(e.undo)
                }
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
            onUndoAnswer = { id -> viewModel.undo(app.kalil.med.MedUndo.Rows(doses = mapOf(id to null))) },
            choices = viewModel::choices,
            otherTime = viewModel::otherTime,
            onOpen = onOpen,
            onFeel = { feel = true },
            onHelp = { help = true },
            onSummary = {
                viewModel.week4Done()
                app.kalil.ui.med.MedSummaryRequest.pending.value = true
                onOpen()
            },
            onSummaryLater = { viewModel.week4Done() },
        )
    }
    return { MedicationCard(ui, actions, Modifier.padding(horizontal = 16.dp), care.lowIntake) }
}
