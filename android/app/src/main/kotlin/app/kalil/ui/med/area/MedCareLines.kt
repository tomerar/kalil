package app.kalil.ui.med.area

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.food.roundKcal
import app.kalil.core.med.ProteinGapResult
import app.kalil.med.LowIntakeLine
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.isolate

/**
 * 009 FR-RX21, moved by 016 FR-MA86/MA89: „חסרים עוד 45 גרם חלבון היום“ and up to 3 chips, now only in the feel sheet's
 * hard-day help. A chip logs its usual amount in 1 tap (P10).
 */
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

/** 009 FR-RX23/RX24, moved by 016 FR-MA90: the kind line under the area's hero — never a number, never praise. */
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
