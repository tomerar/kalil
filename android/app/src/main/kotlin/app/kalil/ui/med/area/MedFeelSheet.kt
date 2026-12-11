package app.kalil.ui.med.area

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.journal.AreaSummaries
import app.kalil.core.med.Severity
import app.kalil.core.med.Symptom
import app.kalil.ui.components.KalilSheet
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.med.CareCardContent
import app.kalil.ui.med.SideEffectChips
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.rememberReduceMotion

/** The feel sheet's writes (the route wires them to [MedFeelViewModel]). */
class FeelActions(
    /** FR-MA82: „שמור“ — the answer, or null when the slider was never touched (nothing is saved). */
    val onSave: (Int?) -> Unit = {},
    val onSymptom: (Symptom, Severity, String?) -> Unit = { _, _, _ -> },
    val onChip: (String) -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/**
 * 016 T733 (FR-MA81…MA88, A-2, A-7): „איך אתה מרגיש היום?“ — hunger 0–10 (unset until touched, saved only by „שמור“),
 * „והגוף?“ (not stored), and on „קשה לי היום“ the help, revealed 40 ms apart: the 1.8 symptom chips and fluids line,
 * today's protein and water, the first-meal hint and the protein chips, what helps (with its source), „זה בדרך כלל
 * עובר“ (tirzepatide / semaglutide only, A-15), and the full 1.8 help card. [glp1] = the focus medication has one of
 * the two ingredients; [leaflet] the 1.8 leaflet link.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedFeelSheet(feel: MedFeelUi, glp1: Boolean, leaflet: String?, actions: FeelActions) {
    KalilSheet(
        onDismissRequest = actions.onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.testTag(MED_FEEL_SHEET_TAG),
    ) {
        FeelContent(feel, glp1, leaflet, actions)
    }
}

/** The sheet's content (the goldens draw it without the sheet); [startHard] opens with the help revealed. */
@Composable
fun ColumnScope.FeelContent(
    feel: MedFeelUi,
    glp1: Boolean,
    leaflet: String?,
    actions: FeelActions,
    startHard: Boolean = false,
) {
    var hunger by rememberSaveable { mutableStateOf(feel.hunger) }
    var hard by rememberSaveable { mutableStateOf(true.takeIf { startHard }) }
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FeelTitle(stringResource(R.string.medx_feel_title))
            Text(
                stringResource(R.string.medx_feel_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HungerQuestion(hunger, feel.hungerLine) { hunger = it }
        BodyQuestion(hard) { hard = it }
        HardDayHelp(hard == true, feel, glp1, leaflet, actions)
    }
    SaveRow(
        onSkip = actions.onDismiss,
        onSave = {
            actions.onSave(hunger)
            actions.onDismiss()
        },
    )
}

/**
 * The feel sheet bound to its view model (the route and the tests use the same wiring): „שמור“ saves an answer only,
 * and a red-flag symptom asks [onHelp] to open the help card (1.8 FR-RX34, once per trigger).
 */
@Composable
fun MedFeelHost(feelVm: MedFeelViewModel, glp1: Boolean, leaflet: String?, onDismiss: () -> Unit, onHelp: () -> Unit) {
    val feel by feelVm.ui.collectAsStateWithLifecycle()
    val help by androidx.compose.runtime.rememberUpdatedState(onHelp)
    androidx.compose.runtime.LaunchedEffect(feelVm) {
        feelVm.events.collect { if (it == MedFeelEvent.OpenHelp) help() }
    }
    MedFeelSheet(
        feel,
        glp1 = glp1,
        leaflet = leaflet,
        actions = FeelActions(
            onSave = { value -> value?.let(feelVm::saveHunger) },
            onSymptom = feelVm::logSymptom,
            onChip = feelVm::logChip,
            onDismiss = onDismiss,
        ),
    )
}

@Composable
private fun FeelTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        modifier = Modifier.semantics { heading() },
    )
}

/** FR-MA82/MA83: the 0–10 slider with its value („—“ unset), the two end words, and the week's line when due. */
@Composable
private fun HungerQuestion(value: Int?, line: Pair<Int, Int>?, onChange: (Int) -> Unit) {
    val roles = KalilTheme.area.med
    val unset = stringResource(R.string.medx_hunger_unset)
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = INACTIVE_TRACK_ALPHA)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.medx_hunger_q), style = MaterialTheme.typography.titleMedium)
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = CardShape) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Slider(
                    value = (value ?: MID).toFloat(),
                    onValueChange = { onChange((it + HALF).toInt().coerceIn(0, MAX)) },
                    valueRange = 0f..MAX.toFloat(),
                    steps = MAX - 1,
                    colors = SliderDefaults.colors(
                        thumbColor = roles.accent,
                        // Unset: one even grey track (no side reads as an answer); answered: the area's colour.
                        activeTrackColor = if (value == null) track else roles.accent,
                        inactiveTrackColor = track,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent,
                    ),
                    modifier = Modifier.weight(1f).testTag(MED_HUNGER_TAG).semantics {
                        stateDescription = value?.toString() ?: unset
                    },
                )
                Text(
                    value?.let { formatNumber(it) } ?: "—",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 40.dp).testTag(MED_HUNGER_VALUE_TAG),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.medx_hunger_lo), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.medx_hunger_hi), style = MaterialTheme.typography.bodySmall)
        }
        line?.let { (now, base) ->
            Text(
                stringResource(R.string.medx_hunger_line, formatNumber(now), formatNumber(base)),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag(MED_HUNGER_LINE_TAG),
            )
        }
    }
}

/** FR-MA84: „בסדר“ / „קשה לי היום“ — the choice only opens the help; it is never stored. */
@Composable
private fun BodyQuestion(hard: Boolean?, onChange: (Boolean) -> Unit) {
    val roles = KalilTheme.area.med
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.medx_body_q), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to R.string.medx_body_ok, true to R.string.medx_body_hard).forEach { (isHard, label) ->
                FilterChip(
                    selected = hard == isHard,
                    onClick = { onChange(isHard) },
                    label = { Text(stringResource(label)) },
                    leadingIcon = app.kalil.ui.med.chosenMark(hard == isHard),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = roles.container,
                        selectedLabelColor = roles.onContainer,
                        selectedLeadingIconColor = roles.onContainer,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                        .testTag(if (isHard) MED_BODY_HARD_TAG else MED_BODY_OK_TAG),
                )
            }
        }
    }
}

/** FR-MA85…MA88: the revealed help, one block after another (40 ms apart; at once with reduce motion). */
@Composable
private fun HardDayHelp(shown: Boolean, feel: MedFeelUi, glp1: Boolean, leaflet: String?, actions: FeelActions) {
    val reduce = rememberReduceMotion()
    AnimatedVisibility(
        visible = shown,
        enter = if (reduce) EnterTransition.None else expandVertically(),
        exit = shrinkVertically(),
    ) {
        Column(Modifier.testTag(MED_HARD_DAY_TAG), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val step: @Composable ColumnScope.(Int, @Composable () -> Unit) -> Unit = { i, content ->
                Column(
                    Modifier.animateEnterExit(
                        enter = if (reduce) {
                            EnterTransition.None
                        } else {
                            fadeIn(tween(FADE_MS, delayMillis = i * STAGGER_MS))
                        },
                    ),
                ) { content() }
            }
            step(0) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.medx_what_feels), style = MaterialTheme.typography.titleMedium)
                    SideEffectChips(feel.symptoms, actions.onSymptom)
                    if (feel.fluids) {
                        Text(
                            stringResource(R.string.med_fluids_line),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag(MED_FLUIDS_TAG),
                        )
                    }
                }
            }
            step(1) { TodayNumbers(feel, actions.onChip) }
            step(2) {
                InfoCard(
                    R.string.medx_helps_title,
                    R.string.medx_helps_text,
                    stringResource(R.string.medx_helps_src),
                    MED_HELPS_TAG,
                )
            }
            if (glp1) {
                step(3) {
                    InfoCard(
                        R.string.medx_passes_title,
                        R.string.medx_passes_text,
                        stringResource(R.string.medx_passes_src),
                        MED_PASSES_TAG,
                    )
                }
            }
            step(4) { HelpCard(leaflet) }
        }
    }
}

/** FR-MA86: today's protein and water, read-only; the first-meal hint and the 1.8 protein chips under them (A-2). */
@Composable
private fun TodayNumbers(feel: MedFeelUi, onChip: (String) -> Unit) {
    val i = feel.intake
    val data = KalilTheme.data
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (i.proteinTargetG > 0) {
            NumberTile(
                stringResource(R.string.medx_today_protein, formatNumber(i.proteinG), formatNumber(i.proteinTargetG)),
                i.proteinG.toFloat() / i.proteinTargetG,
                data.protein,
                MED_TODAY_PROTEIN_TAG,
            )
        }
        if (i.waterGoalMl > 0) {
            NumberTile(
                stringResource(
                    R.string.medx_today_water,
                    ltr(AreaSummaries.liters(i.waterMl)),
                    ltr(AreaSummaries.liters(i.waterGoalMl)),
                ),
                i.waterMl.toFloat() / i.waterGoalMl,
                data.water,
                MED_TODAY_WATER_TAG,
            )
        }
        if (i.firstMeal) {
            Text(
                stringResource(
                    R.string.med_protein_first,
                    ltr("${formatNumber(i.proteinG)} / ${formatNumber(i.proteinTargetG)}"),
                ),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.testTag(MED_FIRST_MEAL_TAG),
            )
        }
        feel.gap?.let { ProteinGapChips(it, onChip) }
    }
}

@Composable
private fun NumberTile(text: String, fraction: Float, color: Color, tag: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = CardShape,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                color = color,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                drawStopIndicator = {},
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** FR-MA87: a card with a source — never instructions about the medication. */
@Composable
private fun InfoCard(title: Int, text: Int, source: String, tag: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = CardShape,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
            Text(
                source,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * FR-MA88 + A-7: the full 1.8 help card (both tiers, every `med_help_*` item, the footer, the sources, the leaflet
 * link) and, in Hebrew only (A-14), „חייג 101“ — `ACTION_DIAL`, never `ACTION_CALL`.
 */
@Composable
fun HelpCard(leaflet: String?, modifier: Modifier = Modifier) {
    app.kalil.ui.med.MedColors {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = CardShape,
            modifier = modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CareCardContent(leaflet, emergencyAction = if (hebrew()) ({ DialButton() }) else null)
            }
        }
    }
}

@Composable
private fun DialButton() {
    val context = LocalContext.current
    // DS-5: a filled button inside the emergency block (it only opens the dialler, never calls).
    Button(
        onClick = {
            runCatching {
                context.startActivity(
                    android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:$EMERGENCY"))
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(MED_DIAL_TAG),
    ) { Text(stringResource(R.string.medx_help_dial)) }
}

@Composable
private fun hebrew(): Boolean = LocalConfiguration.current.locales[0].language.let { it == "iw" || it == "he" }

/** ⋮ „מתי לפנות לעזרה“ (FR-MA88): the same card as the hard-day help, with „הבנתי“. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedHelpSheet(leaflet: String?, onDismiss: () -> Unit) {
    KalilSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.testTag(MED_HELP_SHEET_TAG),
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HelpCard(leaflet)
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).heightIn(min = 48.dp).testTag("care_ok"),
            ) { Text(stringResource(R.string.med_help_ok)) }
        }
    }
}

/** „דלג“ (saves nothing) and „שמור“, pinned under the scrolling part. */
@Composable
private fun SaveRow(onSkip: () -> Unit, onSave: () -> Unit) {
    val roles = KalilTheme.area.med
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 56.dp).testTag(MED_FEEL_SKIP_TAG)) {
            Text(stringResource(R.string.medx_skip), color = roles.text)
        }
        Button(
            onClick = onSave,
            colors = ButtonDefaults.buttonColors(containerColor = roles.button, contentColor = roles.onButton),
            modifier = Modifier.weight(1f).heightIn(min = 56.dp).testTag(MED_FEEL_SAVE_TAG),
        ) { Text(stringResource(R.string.medx_save)) }
    }
}

private const val MID = 5
private const val MAX = 10
private const val HALF = 0.5f
private const val FADE_MS = 200
private const val STAGGER_MS = 40
private const val EMERGENCY = "101"

private const val INACTIVE_TRACK_ALPHA = 0.45f

const val MED_FEEL_SHEET_TAG = "med_feel_sheet"
const val MED_HUNGER_TAG = "med_hunger"
const val MED_HUNGER_VALUE_TAG = "med_hunger_value"
const val MED_HUNGER_LINE_TAG = "med_hunger_line"
const val MED_BODY_OK_TAG = "med_body_ok"
const val MED_BODY_HARD_TAG = "med_body_hard"
const val MED_HARD_DAY_TAG = "med_hard_day"
const val MED_FLUIDS_TAG = "med_fluids"
const val MED_TODAY_PROTEIN_TAG = "med_today_protein"
const val MED_TODAY_WATER_TAG = "med_today_water"
const val MED_FIRST_MEAL_TAG = "med_first_meal"
const val MED_HELPS_TAG = "med_helps"
const val MED_PASSES_TAG = "med_passes"
const val MED_DIAL_TAG = "med_dial"
const val MED_HELP_SHEET_TAG = "med_help_sheet"
const val MED_FEEL_SAVE_TAG = "med_feel_save"
const val MED_FEEL_SKIP_TAG = "med_feel_skip"
