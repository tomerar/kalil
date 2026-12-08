package app.kalil.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme

/** One "label: old → new" row of a proposed change. */
@Immutable
data class DiffRow(val label: String, val old: String, val new: String)

/**
 * Old → new diff, reason, Accept / Edit / Dismiss (§8). Nothing changes until the owner taps
 * Accept (Constitution II).
 */
@Composable
fun ProposalCard(
    title: String,
    rows: List<DiffRow>,
    reason: String,
    onAccept: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /** 014 FR-V42: the Claude feed says „עדכן“ / „השאר“; elsewhere Accept / Dismiss. */
    acceptLabel: String = stringResource(R.string.action_accept),
    dismissLabel: String = stringResource(R.string.action_dismiss),
    /** 014 FR-V42: a line under the title — the stale line („מבוסס על נתונים מ-…“); null = none. */
    note: String? = null,
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold).byContent())
            note?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DiffTable(rows)
            Text(
                reason,
                style = MaterialTheme.typography.bodyMedium.byContent(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAccept, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(acceptLabel)
                }
                OutlinedButton(onClick = onEdit, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.action_edit))
                }
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(dismissLabel)
                }
            }
        }
    }
}

@Composable
internal fun DiffTable(rows: List<DiffRow>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                Text(row.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.proposal_from_to, ltr(row.old), ltr(row.new)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@KalilPreviews
@Composable
private fun ProposalCardPreview() = KalilTheme {
    ProposalCard(
        "Lunch correction",
        listOf(DiffRow("Lunch", "640", "760")),
        "Looks like the rice was fried in oil — added ~1 tbsp.",
        {},
        {},
        {},
    )
}
