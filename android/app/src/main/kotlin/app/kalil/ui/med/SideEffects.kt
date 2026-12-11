package app.kalil.ui.med

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.med.Severity
import app.kalil.core.med.Symptom
import app.kalil.data.entity.MedSideEffectEntity
import app.kalil.ui.theme.CardShape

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

/** The severity word agreeing with the symptom's name (T735: Hebrew „בחילה (קלה)“, „כאב ראש (קל)“). */
@Composable
fun severityName(s: Severity, of: Symptom): String =
    stringResource(severityRes(s, LocalResources.current.getBoolean(feminineRes(of))))

fun severityRes(s: Severity, feminine: Boolean = false): Int = when (s) {
    Severity.MILD -> if (feminine) R.string.med_sev_f_MILD else R.string.med_sev_MILD
    Severity.MODERATE -> if (feminine) R.string.med_sev_f_MODERATE else R.string.med_sev_MODERATE
    Severity.SEVERE -> if (feminine) R.string.med_sev_f_SEVERE else R.string.med_sev_SEVERE
}

/** Whether the symptom's name is grammatically feminine in his language (`bools.xml` in values and values-iw). */
fun feminineRes(s: Symptom): Int =
    when (s) {
        Symptom.NAUSEA -> R.bool.med_sym_f_NAUSEA
        Symptom.CONSTIPATION -> R.bool.med_sym_f_CONSTIPATION
        Symptom.DIARRHEA -> R.bool.med_sym_f_DIARRHEA
        Symptom.VOMITING -> R.bool.med_sym_f_VOMITING
        Symptom.LOW_APPETITE -> R.bool.med_sym_f_LOW_APPETITE
        Symptom.HEARTBURN -> R.bool.med_sym_f_HEARTBURN
        Symptom.FATIGUE -> R.bool.med_sym_f_FATIGUE
        Symptom.BLOATING -> R.bool.med_sym_f_BLOATING
        Symptom.HEADACHE -> R.bool.med_sym_f_HEADACHE
        Symptom.DIZZINESS -> R.bool.med_sym_f_DIZZINESS
        Symptom.STOMACH_PAIN -> R.bool.med_sym_f_STOMACH_PAIN
        Symptom.INJECTION_SITE -> R.bool.med_sym_f_INJECTION_SITE
        Symptom.OTHER -> R.bool.med_sym_f_OTHER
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
                            logged?.let { stringResource(R.string.med_feel_chip, name, severityName(it.severity, s)) }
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
                ) { Text(severityName(sev, symptom)) }
            }
        }
    }
}

/**
 * FR-RX33: „מתי לפנות לעזרה“ — static words from the leaflets: the emergency block first, then "soon — your doctor",
 * the footer and the sources; the leaflet link when one is saved. Never a diagnosis, never "stop" or "skip".
 */
@Composable
fun CareCardContent(
    leafletUrl: String?,
    modifier: Modifier = Modifier,
    /** DS-5 (§O "the emergency block first"): the call button, inside the „מיד — חירום“ block. */
    emergencyAction: (@Composable () -> Unit)? = null,
) {
    app.kalil.ui.med.MedColors {
        Column(modifier.testTag("care_card"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.med_help),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            HelpBlock(
                R.string.med_help_now_title,
                listOf(R.string.med_help_now_1, R.string.med_help_now_2),
                "care_now",
                emergencyAction,
            )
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
}

@Composable
private fun HelpBlock(title: Int, lines: List<Int>, tag: String, action: (@Composable () -> Unit)? = null) {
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
            action?.invoke()
        }
    }
}

/** The leaflet link to show on the care card: the first live medication that has one. */
fun leafletOf(meds: Collection<app.kalil.data.entity.MedicationEntity>): String? =
    meds.filter { it.endedDay == null }.firstNotNullOfOrNull { it.leafletUrl?.takeIf { u -> u.isNotBlank() } }

private const val OTHER_MAX = 80
