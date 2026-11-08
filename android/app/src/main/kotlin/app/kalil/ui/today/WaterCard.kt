package app.kalil.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.data.repo.WaterRepository
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.KalilTheme

/** Water sheet from the Today tile (T062): +250 / +500 / custom, today's log with remove (undo via snackbar). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaterSheet(state: TodayUiState, onAdd: (Int) -> Unit, onRemove: (String) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        WaterCard(state.waterMl, state.waterGoalMl, state.waterEntries, onAdd, onRemove)
    }
}

@Composable
fun WaterCard(waterMl: Int, goalMl: Int, entries: List<WaterItem>, onAdd: (Int) -> Unit, onRemove: (String) -> Unit) {
    var custom by rememberSaveable { mutableStateOf("") }
    val ml = stringResource(R.string.unit_ml)
    val customMl = custom.toIntOrNull()?.takeIf { it in 1..WaterRepository.MAX_ML_PER_ENTRY }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.water_sheet_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.water_progress, formatNumber(waterMl), formatNumber(goalMl), ml),
            style = MaterialTheme.typography.titleMedium,
        )
        LinearProgressIndicator(
            progress = { if (goalMl > 0) (waterMl.toFloat() / goalMl).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth(),
            color = KalilTheme.data.water,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {},
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QUICK.forEach { amount ->
                FilledTonalButton(onClick = { onAdd(amount) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(ltr("+${formatNumber(amount)}"))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = custom,
                onValueChange = { v -> custom = v.filter { it.isDigit() }.take(MAX_DIGITS) },
                label = { Text(stringResource(R.string.water_custom, ml)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = {
                    customMl?.let(onAdd)
                    custom = ""
                },
                enabled = customMl != null,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.action_add)) }
        }
        if (entries.isEmpty()) {
            Text(
                stringResource(R.string.water_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        entries.reversed().forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(ltr(e.time), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text("${formatNumber(e.ml)} $ml", style = MaterialTheme.typography.bodyLarge)
                IconButton(onClick = { onRemove(e.id) }) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.water_remove, formatNumber(e.ml), e.time))
                }
            }
        }
    }
}

private val QUICK = listOf(250, 500)
private const val MAX_DIGITS = 4

@KalilPreviews
@Composable
private fun WaterCardPreview() = KalilTheme {
    WaterCard(
        1250,
        2500,
        listOf(WaterItem("a", "08:10", 250), WaterItem("b", "10:30", 500), WaterItem("c", "13:05", 500)),
        {},
        {},
    )
}
