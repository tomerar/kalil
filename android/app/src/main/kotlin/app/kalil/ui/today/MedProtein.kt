package app.kalil.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.food.roundKcal
import app.kalil.core.med.ModuleEntry
import app.kalil.core.med.ModuleGate
import app.kalil.core.med.ProteinGapResult
import app.kalil.day.CloseDayData
import app.kalil.med.LowIntakeLine
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.isolate
import app.kalil.ui.med.MedCardViewModel
import app.kalil.ui.med.TodayIntake

/**
 * 009 T570 (FR-RX20, RX21): what the module adds under Today's protein bar — the first-meal hint and the protein
 * chips. Null (the default) = the module is off and the hero is 1.7.0's.
 */
class MedHero(
    /** FR-RX20: nothing logged yet today → „כדאי להתחיל בחלבון“ after the protein line. */
    val firstMeal: Boolean,
    val gap: ProteinGapResult?,
    val onChip: (String) -> Unit,
)

val LocalMedHero = compositionLocalOf<MedHero?> { null }

/** Today's hero additions from the card's view model; null while the module is off (P13). */
@Composable
fun rememberMedHero(state: TodayUiState, viewModel: MedCardViewModel): MedHero? {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val care by viewModel.care.collectAsStateWithLifecycle()
    val hebrew = LocalConfiguration.current.locales[0].language.let { it == "iw" || it == "he" }
    val showTargets = app.kalil.core.lifemode.LifeModeRules.effects(state.lifeMode).showTargets
    val intake = TodayIntake(
        day = state.day,
        proteinG = state.proteinG,
        proteinTargetG = state.proteinTargetG,
        eatenKcal = state.energy.eatenKcal,
        targetKcal = state.energy.targetKcal,
        showTargets = showTargets,
        hebrew = hebrew,
    )
    // ui.now moves on every resume (the card's refresh): the 15:00 and close-day lines follow the clock.
    LaunchedEffect(ui.on, ui.now, intake, state.dayState, state.pendingPhotos, state.loading) {
        if (!state.loading) viewModel.updateCare(intake)
    }
    if (!ModuleGate.visible(ModuleEntry.PROTEIN_FIRST, ui.on) || state.dayOffset != 0) return null
    val nothingLogged = state.meals.all { it.entries.isEmpty() } && state.energy.eatenKcal == 0
    return remember(care.gap, nothingLogged, showTargets, viewModel, hebrew) {
        MedHero(nothingLogged && showTargets, care.gap) { viewModel.logProtein(it, hebrew) }
    }
}

/** FR-RX21: „חסרים עוד 45 גרם חלבון היום“ and up to 3 chips; a chip logs its usual amount in 1 tap (P10). */
@Composable
fun ProteinGapChips(gap: ProteinGapResult, onChip: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().testTag("protein_gap"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.med_protein_missing, formatNumber(gap.missingG)),
            style = MaterialTheme.typography.bodyMedium,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val log = stringResource(R.string.med_protein_chip_log)
            gap.chips.forEach { f ->
                val grams = formatNumber(f.proteinG.roundKcal())
                val label = if (f.fromBank) {
                    stringResource(R.string.med_protein_chip_bank, isolate(f.name), grams)
                } else {
                    stringResource(R.string.med_protein_chip, isolate(f.name), grams)
                }
                val cd = stringResource(R.string.med_protein_chip_cd, isolate(f.name), grams) +
                    if (f.fromBank) ", " + stringResource(R.string.med_protein_from_bank) else ""
                AssistChip(
                    onClick = { onChip(f.key) },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("protein_chip_${f.key}").clearAndSetSemantics {
                        contentDescription = cd
                        role = Role.Button
                        onClick(log) {
                            onChip(f.key)
                            true
                        }
                    },
                )
            }
        }
    }
}

/** FR-RX23/RX24: the kind line — never a number, never praise. */
@Composable
fun LowIntakeText(line: LowIntakeLine, modifier: Modifier = Modifier) {
    Text(
        stringResource(
            when (line) {
                LowIntakeLine.DAY -> R.string.med_low_day
                LowIntakeLine.YESTERDAY -> R.string.med_low_yesterday
                LowIntakeLine.REPEATED -> R.string.med_low_repeated
            },
        ),
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier.testTag("med_low_intake"),
    )
}

/** FR-RX23: the close-day sheet's header line for its day (module on only; re-read on every change of the day). */
@Composable
fun LowIntakeHeader(d: CloseDayData, viewModel: MedCardViewModel) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val low by produceState<LowIntakeLine?>(null, d, ui.on) {
        value = if (ModuleGate.visible(ModuleEntry.LOW_INTAKE_LINE, ui.on)) viewModel.lowIntakeOn(d.day) else null
    }
    low?.let { LowIntakeText(it, Modifier.padding(horizontal = 16.dp)) }
}
