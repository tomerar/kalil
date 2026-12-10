package app.kalil.ui.med

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedNameSuggestions
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.SitesOff
import app.kalil.core.reminders.QuietHours
import app.kalil.data.entity.MedicationEntity
import app.kalil.med.MedDraft
import app.kalil.med.MedicationRepository
import app.kalil.notify.MedAlarmPlanner
import app.kalil.ui.components.byContent
import app.kalil.ui.components.hhmm
import app.kalil.ui.components.ltr
import app.kalil.ui.settings.TimeDialog
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.TextStyle

/**
 * 009 T567 (FR-RX10, RX11, RX17, RX70; A-12; NC-4): add or edit a medication. Every field is his own words or a pick;
 * nothing about the dose is checked beyond its length (FR-RX70). Weekdays run Sunday first (as the app's weeks).
 */
@Composable
fun MedicationForm(
    initial: MedicationEntity?,
    today: LocalDate,
    quiet: QuietHours,
    onSave: (MedDraft) -> Unit,
    onCancel: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var form by rememberSaveable { mutableStateOf(initial?.form ?: MedForm.INJECTION) }
    var schedule by rememberSaveable { mutableStateOf(initial?.schedule ?: MedSchedule.WEEKLY) }
    var weekday by rememberSaveable { mutableIntStateOf(initial?.weekday ?: today.dayOfWeek.value) }
    var time by rememberSaveable { mutableIntStateOf(initial?.timeMin ?: DEFAULT_TIME) }
    var dose by rememberSaveable { mutableStateOf(initial?.doseText ?: "") }
    var instructions by rememberSaveable { mutableStateOf(initial?.instructions ?: "") }
    var leaflet by rememberSaveable { mutableStateOf(initial?.leafletUrl ?: "") }
    var start by rememberSaveable { mutableStateOf(initial?.startDay ?: today.toString()) }
    var sitesOff by rememberSaveable { mutableStateOf(initial?.sitesOff ?: SitesOff.encode(SitesOff.DEFAULT_OFF)) }
    var tried by rememberSaveable { mutableStateOf(false) }
    val ready = name.isNotBlank() && dose.isNotBlank()

    Column(Modifier.padding(16.dp).testTag("med_form"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(if (initial == null) R.string.med_form_title_new else R.string.med_form_title_edit),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        NameField(name) { name = it.take(MedicationRepository.NAME_MAX) }
        Label(R.string.med_form_form)
        Chips(MedForm.entries, form, { formName(it) }) { form = it }
        Label(R.string.med_form_schedule)
        Chips(MedSchedule.entries, schedule, { scheduleName(it) }) { schedule = it }
        ScheduleFields(schedule, weekday, time, quiet, onWeekday = { weekday = it }, onTime = { time = it })
        OutlinedTextField(
            value = dose,
            textStyle = LocalTextStyle.current.byContent(),
            onValueChange = { dose = it.take(MedicationRepository.DOSE_MAX) },
            label = { Text(stringResource(R.string.med_form_dose)) },
            placeholder = { Text(stringResource(R.string.med_form_dose_hint)) },
            singleLine = true,
            isError = tried && dose.isBlank(),
            modifier = Modifier.fillMaxWidth().testTag("med_form_dose"),
        )
        Hint(R.string.med_form_dose_note)
        OutlinedTextField(
            value = instructions,
            textStyle = LocalTextStyle.current.byContent(),
            onValueChange = { instructions = it.take(MedicationRepository.INSTRUCTIONS_MAX) },
            label = { Text(stringResource(R.string.med_form_instructions)) },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = leaflet,
            textStyle = LocalTextStyle.current.byContent(),
            onValueChange = { leaflet = it.trim() },
            label = { Text(stringResource(R.string.med_form_leaflet)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        StartDay(start, onStart = { start = it })
        if (form == MedForm.INJECTION) Sites(SitesOff.decode(sitesOff)) { sitesOff = SitesOff.encode(it) }
        if (tried && !ready) {
            Text(stringResource(R.string.med_form_required), color = MaterialTheme.colorScheme.error)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
            Button(
                onClick = {
                    tried = true
                    if (ready) {
                        onSave(
                            MedDraft(
                                name = name,
                                form = form,
                                schedule = schedule,
                                weekday = weekday.takeIf { schedule == MedSchedule.WEEKLY },
                                timeMin = time.takeIf { schedule != MedSchedule.NONE },
                                doseText = dose,
                                instructions = instructions,
                                leafletUrl = leaflet.takeIf { it.isNotBlank() }?.let(::withScheme),
                                startDay = start,
                                sitesOff = SitesOff.decode(sitesOff),
                            ),
                        )
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("med_form_save"),
            ) { Text(stringResource(R.string.action_save)) }
        }
        MedFooter()
    }
}

/** The name, with NC-4's short list under it while he types (free text always wins). */
@Composable
private fun NameField(name: String, onName: (String) -> Unit) {
    OutlinedTextField(
        value = name,
        textStyle = LocalTextStyle.current.byContent(),
        onValueChange = onName,
        label = { Text(stringResource(R.string.med_form_name)) },
        placeholder = { Text(stringResource(R.string.med_form_name_hint)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("med_form_name"),
    )
    val suggestions = MedNameSuggestions.suggest(name)
    if (suggestions.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            suggestions.forEach { s ->
                SuggestionChip(onClick = { onName(s) }, label = { Text(s) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
    }
}

@Composable
private fun ScheduleFields(
    schedule: MedSchedule,
    weekday: Int,
    time: Int,
    quiet: QuietHours,
    onWeekday: (Int) -> Unit,
    onTime: (Int) -> Unit,
) {
    if (schedule == MedSchedule.NONE) return Hint(R.string.med_form_none_sub)
    if (schedule == MedSchedule.WEEKLY) {
        Label(R.string.med_form_day)
        val locale = LocalConfiguration.current.locales[0]
        Chips(SUNDAY_FIRST, weekday, { DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, locale) }, onWeekday)
    }
    var picking by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { picking = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("med_form_time")) {
        Text(stringResource(R.string.med_form_time, ltr(hhmm(time))))
    }
    if (picking) {
        TimeDialog(time, onDismiss = { picking = false }) {
            picking = false
            onTime(it)
        }
    }
    // FR-RX17 (NC-7 (a)): the dose rings at his time, quiet hours or not — said once, plainly.
    if (quiet.contains(time)) Hint(R.string.med_form_quiet)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StartDay(
    start: String,
    onStart: (String) -> Unit,
    /** 016 P17: the area's text colour for the action inside the medication area. */
    action: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val day = runCatching { LocalDate.parse(start) }.getOrNull() ?: LocalDate.now()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.med_form_start, ltr(shortDate(day))),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { picking = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.med_form_change_day), color = action)
        }
    }
    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        onStart(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString())
                    }
                    picking = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) { DatePicker(state) }
    }
}

/** A-12: arms are listed but off until he turns them on, with the leaflet's reason next to them. */
@Composable
private fun Sites(off: Set<InjectionSite>, onOff: (Set<InjectionSite>) -> Unit) {
    Label(R.string.med_form_sites)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        InjectionSite.entries.forEach { site ->
            FilterChip(
                selected = site !in off,
                onClick = { onOff(if (site in off) off - site else off + site) },
                label = { Text(stringResource(MedAlarmPlanner.siteName(site))) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
    Hint(R.string.med_form_arms_note)
}

@Composable
private fun <T> Chips(items: List<T>, selected: T, label: @Composable (T) -> String, onPick: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            FilterChip(
                selected = item == selected,
                onClick = { onPick(item) },
                label = { Text(label(item)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
private fun Label(text: Int) = Text(stringResource(text), style = MaterialTheme.typography.titleSmall)

@Composable
internal fun Hint(text: Int, modifier: Modifier = Modifier) = Text(
    stringResource(text),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier,
)

@Composable
internal fun formName(form: MedForm) = stringResource(
    when (form) {
        MedForm.INJECTION -> R.string.med_form_INJECTION
        MedForm.PILL -> R.string.med_form_PILL
        MedForm.OTHER -> R.string.med_form_OTHER
    },
)

@Composable
private fun scheduleName(schedule: MedSchedule) = stringResource(
    when (schedule) {
        MedSchedule.WEEKLY -> R.string.med_form_WEEKLY
        MedSchedule.DAILY -> R.string.med_form_DAILY
        MedSchedule.NONE -> R.string.med_form_NONE
    },
)

/** „12.11.2026“ — the summary's and the timeline's day format. */
internal fun shortDate(day: LocalDate) = "${day.dayOfMonth}.${day.monthValue}.${day.year}"

/**
 * A link typed without a scheme opens as https. 010 FR-L53 (K-30): only http, https and tel open — a `javascript:`,
 * `intent:`, `file:` or `content:` link is never handed to the system (null: no button).
 */
internal fun withScheme(url: String): String? {
    val link = url.trim().takeIf { it.isNotEmpty() } ?: return null
    val scheme = SCHEME.find(link)?.groupValues?.get(1)?.lowercase()
        ?.takeUnless { link.length > it.length + 1 && link[it.length + 1].isDigit() && '.' in it } // host:port
    return when (scheme) {
        null -> "https://$link"
        in OPENABLE -> link
        else -> null
    }
}

private val SCHEME = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):")
private val OPENABLE = setOf("http", "https", "tel")

private const val DEFAULT_TIME = 9 * 60
private val SUNDAY_FIRST = listOf(7, 1, 2, 3, 4, 5, 6)
