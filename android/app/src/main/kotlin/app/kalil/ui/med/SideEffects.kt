package app.kalil.ui.med

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.med.RecentSymptom
import app.kalil.core.med.Severity
import app.kalil.core.med.SideEffects
import app.kalil.core.med.Symptom
import app.kalil.data.entity.MedSideEffectEntity
import app.kalil.ui.components.isolate
import app.kalil.ui.theme.CardShape
import java.time.LocalDate

/** The chosen chip carries a check, not only a colour (a11y). */
internal fun chosenMark(selected: Boolean): (@Composable () -> Unit)? = if (selected) {
    { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Check, contentDescription = null) }
} else {
    null
}

/** The symptom's name in his language. */
@Composable
fun symptomName(s: Symptom): String = stringResource(symptomRes(s))

fun symptomRes(s: Symptom): Int =
    when (s) {
        Symptom.NAUSEA -> R.string.med_sym_NAUSEA
        Symptom.CONSTIPATION -> R.string.med_sym_CONSTIPATION
        Symptom.DIARRHEA -> R.string.med_sym_DIARRHEA
        Symptom.VOMITING -> R.string.med_sym_VOMITING
        Symptom.LOW_APPETITE -> R.string.med_sym_LOW_APPETITE
        Symptom.HEARTBURN -> R.string.med_sym_HEARTBURN
        Symptom.FATIGUE -> R.string.med_sym_FATIGUE
        Symptom.BLOATING -> R.string.med_sym_BLOATING
        Symptom.HEADACHE -> R.string.med_sym_HEADACHE
        Symptom.DIZZINESS -> R.string.med_sym_DIZZINESS
        Symptom.STOMACH_PAIN -> R.string.med_sym_STOMACH_PAIN
        Symptom.INJECTION_SITE -> R.string.med_sym_INJECTION_SITE
        Symptom.OTHER -> R.string.med_sym_OTHER
    }

@Composable
fun severityName(s: Severity): String = stringResource(severityRes(s))

fun severityRes(s: Severity): Int = when (s) {
    Severity.MILD -> R.string.med_sev_MILD
    Severity.MODERATE -> R.string.med_sev_MODERATE
    Severity.SEVERE -> R.string.med_sev_SEVERE
}

/**
 * 009 T569 (FR-RX30): the chips — tap one, then „קל · בינוני · חזק“, saved with Undo (2 taps). A chip logged today
 * shows its severity; tapping it again edits that day's log. „אחר“ asks for a few words first.
 */
@Composable
fun SideEffectChips(
    today: List<MedSideEffectEntity>,
    onLog: (Symptom, Severity, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var other by rememberSaveable { mutableStateOf("") }
    var missing by rememberSaveable { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Symptom.entries.forEach { s ->
                val logged = today.filter { it.symptom == s && s != Symptom.OTHER }.maxByOrNull { it.severity }
                val name = symptomName(s)
                FilterChip(
                    selected = logged != null || open == s.name,
                    onClick = { open = if (open == s.name) null else s.name },
                    label = {
                        Text(
                            logged?.let { stringResource(R.string.med_feel_chip, name, severityName(it.severity)) }
                                ?: name,
                        )
                    },
                    leadingIcon = chosenMark(logged != null),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("se_chip_${s.name}"),
                )
            }
        }
        val symptom = Symptom.entries.firstOrNull { it.name == open } ?: return@Column
        Text(
            "${symptomName(symptom)} · ${stringResource(R.string.med_feel_how_strong)}",
            style = MaterialTheme.typography.titleSmall,
        )
        if (symptom == Symptom.OTHER) {
            OutlinedTextField(
                value = other,
                onValueChange = {
                    other = it.take(OTHER_MAX)
                    missing = false
                },
                label = { Text(stringResource(R.string.med_feel_other_hint)) },
                isError = missing,
                supportingText = if (missing) ({ Text(stringResource(R.string.med_feel_other_needed)) }) else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("se_other"),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Severity.entries.forEach { sev ->
                OutlinedButton(
                    onClick = {
                        if (symptom == Symptom.OTHER && other.isBlank()) {
                            missing = true
                        } else {
                            onLog(symptom, sev, other.trim().takeIf { symptom == Symptom.OTHER })
                            open = null
                            other = ""
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("se_sev_${sev.name}"),
                ) { Text(severityName(sev)) }
            }
        }
    }
}

/**
 * FR-RX32: the last 28 days, one row per symptom, a dot per day (size = severity, neutral colours — never red), and
 * TalkBack's words for each row („בחילה: 5 ימים ב-4 השבועות האחרונים, הכי חזק בינוני“). No interpretation, ever.
 */
@Composable
fun SymptomDots(rows: List<RecentSymptom>, today: LocalDate, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.med_dots_title), style = MaterialTheme.typography.titleSmall)
        if (rows.isEmpty()) {
            Text(stringResource(R.string.med_dots_none), style = MaterialTheme.typography.bodyMedium)
            return@Column
        }
        rows.forEach { row ->
            val name = symptomName(row.symptom)
            val cd = pluralStringResource(
                R.plurals.med_dots_cd,
                row.days.size,
                name,
                severityName(row.worst),
                row.days.size,
            )
            Column(
                Modifier.fillMaxWidth().testTag("se_dots_${row.symptom.name}")
                    .clearAndSetSemantics { contentDescription = cd },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(name, style = MaterialTheme.typography.bodyMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (back in SideEffects.RECENT_DAYS - 1 downTo 0) {
                        Dot(row.days[today.minusDays(back.toLong())])
                    }
                }
            }
        }
    }
}

@Composable
private fun Dot(severity: Severity?) {
    val size: Dp = when (severity) {
        null -> 4.dp
        Severity.MILD -> 6.dp
        Severity.MODERATE -> 9.dp
        Severity.SEVERE -> 12.dp
    }
    Box(Modifier.size(12.dp), contentAlignment = Alignment.Center) {
        val m = Modifier.size(size)
        if (severity == null) {
            Box(m.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
        } else {
            Box(m.background(MaterialTheme.colorScheme.primary, CircleShape))
        }
    }
}

/**
 * FR-RX33: „מתי לפנות לעזרה“ — static words from the leaflets: the emergency block first, then "soon — your doctor",
 * the footer and the sources; the leaflet link when one is saved. Never a diagnosis, never "stop" or "skip".
 */
@Composable
fun CareCardContent(leafletUrl: String?, modifier: Modifier = Modifier) {
    Column(modifier.testTag("care_card"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.med_help),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        HelpBlock(R.string.med_help_now_title, listOf(R.string.med_help_now_1, R.string.med_help_now_2), "care_now")
        HelpBlock(
            R.string.med_help_soon_title,
            listOf(
                R.string.med_help_soon_1,
                R.string.med_help_soon_2,
                R.string.med_help_soon_3,
                R.string.med_help_soon_4,
                R.string.med_help_soon_5,
                R.string.med_help_soon_6,
            ),
            "care_soon",
        )
        Text(stringResource(R.string.med_help_surgery), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.med_help_footer), style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(R.string.med_help_sources),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        leafletUrl?.let(::withScheme)?.let { url ->
            // FR-L53: only http, https, tel
            val uri = LocalUriHandler.current
            TextButton(
                onClick = { runCatching { uri.openUri(url) } },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.med_card_open_leaflet)) }
        }
    }
}

@Composable
private fun HelpBlock(title: Int, lines: List<Int>, tag: String) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            lines.forEach { Text("• " + stringResource(it), style = MaterialTheme.typography.bodyLarge) }
        }
    }
}

/** The care card as a sheet (from ⋮, the screen, or by itself after a red-flag chip — FR-RX34); „הבנתי“ closes it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CareCardSheet(leafletUrl: String?, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    app.kalil.ui.components.KalilSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            CareCardContent(leafletUrl)
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).heightIn(min = 48.dp).testTag("care_ok"),
            ) { Text(stringResource(R.string.med_help_ok)) }
        }
    }
}

/** Today's „איך אתה מרגיש?“ (A-11): the same chips in a sheet — link › chip › severity = 3 taps. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SideEffectSheet(
    today: List<MedSideEffectEntity>,
    onLog: (Symptom, Severity, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    app.kalil.ui.components.KalilSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        modifier = Modifier.testTag("se_sheet"),
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.med_feel_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            SideEffectChips(today, onLog)
            MedFooter()
        }
    }
}

/** The leaflet link to show on the care card: the first live medication that has one. */
fun leafletOf(meds: Collection<app.kalil.data.entity.MedicationEntity>): String? =
    meds.filter { it.endedDay == null }.firstNotNullOfOrNull { it.leafletUrl?.takeIf { u -> u.isNotBlank() } }

/** A symptom line for a snackbar: „נרשם · בחילה · קל“ (outside composition: the event collectors). */
fun symptomSaved(res: android.content.res.Resources, symptom: Symptom, severity: Severity, note: String?): String =
    res.getString(
        R.string.med_feel_saved,
        res.getString(
            R.string.med_feel_chip,
            note?.let { isolate(it) } ?: res.getString(symptomRes(symptom)),
            res.getString(severityRes(severity)),
        ),
    )

private const val OTHER_MAX = 80
