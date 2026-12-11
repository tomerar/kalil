package app.kalil.ui.med

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.med.DueDose
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.data.entity.MedicationEntity
import app.kalil.ui.components.hhmm
import app.kalil.ui.components.isolate
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.KalilTheme
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.TextStyle

/*
 * 016 T734d: what the 1.8 / 1.9.6 medication place shared with the area, kept when the place itself was removed —
 * the intro, the first-dose question, the delete dialog, the footer, the summary request and small formatters. P17:
 * inside the area, actions take the berry text and button roles.
 */

/** 009 FR-RX46: a one-shot "open the summary" from a task reminder's „הכן סיכום“ (or a stale 1.9.6 intent). */
object MedSummaryRequest {
    val pending = kotlinx.coroutines.flow.MutableStateFlow(false)
}

/** 010 FR-L42: „כבר לקחת את המנה של <יום>?“ — the medication and the due asked about (never the dose). */
data class FirstDoseAsk(val medicationId: String, val name: String, val due: DueDose)

/**
 * 016 T736 design review DS-1/DS-2 (P17, §T): inside the medication area every default Material part — a filled
 * button, a selected chip, a focused field, a switch — takes the berry roles instead of the app's green. The data
 * colours and the rest of the scheme stay as they are.
 */
@Composable
fun MedColors(content: @Composable () -> Unit) {
    val roles = KalilTheme.area.med
    val scheme = MaterialTheme.colorScheme
    MaterialTheme(
        colorScheme = scheme.copy(
            primary = roles.button,
            onPrimary = roles.onButton,
            primaryContainer = roles.container,
            onPrimaryContainer = roles.onContainer,
            secondaryContainer = roles.container,
            onSecondaryContainer = roles.onContainer,
        ),
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography,
        content = content,
    )
}

/** The plain statement (FR-RX03, the red line in words), once. */
@Composable
fun MedIntro(onOk: () -> Unit) {
    val roles = KalilTheme.area.med
    Column(Modifier.padding(16.dp).testTag("med_intro"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            stringResource(R.string.med_intro_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.med_intro_body), style = MaterialTheme.typography.bodyLarge)
        Button(
            onClick = onOk,
            colors = ButtonDefaults.buttonColors(containerColor = roles.button, contentColor = roles.onButton),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.med_intro_ok)) }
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

/** FR-RX06 (A-8): „מחק את נתוני הליווי“ in two steps — the second in the error colour. */
@Composable
internal fun DeleteDialog(step: Int, onNext: () -> Unit, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val text = KalilTheme.area.med.text
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.med_delete_title)) },
        text = {
            Text(stringResource(if (step == 1) R.string.med_delete_body else R.string.med_delete_sure))
        },
        confirmButton = {
            if (step == 1) {
                TextButton(onClick = onNext, modifier = Modifier.testTag("med_delete_next")) {
                    Text(stringResource(R.string.med_delete_next), color = text)
                }
            } else {
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("med_delete_confirm"),
                ) { Text(stringResource(R.string.med_delete_confirm)) }
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel), color = text) }
        },
    )
}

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
    val action = KalilTheme.area.med.text
    var picking by rememberSaveable(ask.due.id) { mutableStateOf(false) }
    val due = Instant.ofEpochMilli(ask.due.at).atZone(zone)
    val minute = due.hour * MINUTES_PER_HOUR + due.minute
    val time = ltr(hhmm(minute))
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
                ) { Text(stringResource(R.string.med_first_yes_at, time), color = action) }
                TextButton(
                    onClick = { picking = true },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("med_first_other"),
                ) { Text(stringResource(R.string.med_first_other), color = action) }
                TextButton(
                    onClick = onNotYet,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("med_first_not_yet"),
                ) { Text(stringResource(R.string.med_first_not_yet), color = action) }
            }
        },
    )
    if (picking) {
        app.kalil.ui.settings.TimeDialog(minute, onDismiss = { picking = false }) {
            picking = false
            onYes(it)
        }
    }
}

/** „כל יום חמישי · 18:00“ / „כל יום · 08:00“ / „לפי הצורך“. */
@Composable
internal fun scheduleLine(m: MedicationEntity): String {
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
 * A line built from the app's words with isolated names, dates and times inside: its direction is the UI's, never
 * guessed from the first letter (a leading date would turn a Hebrew line left-to-right).
 */
@Composable
internal fun uiDirection(): TextDirection =
    if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextDirection.Rtl else TextDirection.Ltr

/** The medication's start day with „שינוי תאריך“ ([action] = the area's text colour inside the area). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StartDay(start: String, onStart: (String) -> Unit, action: Color = Color.Unspecified) {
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
                }) { Text(stringResource(R.string.action_save), color = action) }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) {
                    Text(stringResource(R.string.action_cancel), color = action)
                }
            },
        ) { DatePicker(state) }
    }
}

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
private const val MINUTES_PER_HOUR = 60
