package app.kalil.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.target.TargetCalculator
import app.kalil.core.trend.WeightTrend

/**
 * Weigh-in (Today tile, Progress). A value more than 2 kg off [referenceKg] (the trend) asks once —
 * saving it is the owner's confirmation (plan.md §2: outliers are confirmed, never silently used).
 */
@Composable
fun WeightDialog(
    initial: Double?,
    referenceKg: Double?,
    onDismiss: () -> Unit,
    /** 011 FR-H50, A-27: a weigh-in is deleted from its editor (Undo in the bar), never by a one-tap trash. */
    onDelete: (() -> Unit)? = null,
    onSave: (Double) -> Unit,
) {
    var text by remember { mutableStateOf(initial?.toString().orEmpty()) }
    val value = text.replace(',', '.').toDoubleOrNull()
    val valid = value != null && value in TargetCalculator.MIN_WEIGHT_KG..TargetCalculator.MAX_WEIGHT_KG
    val unusual = valid && referenceKg != null && WeightTrend.needsConfirmation(value!!, referenceKg)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.weight_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { v ->
                        text = v.filter { it.isDigit() || it == '.' || it == ',' }.take(WEIGHT_CHARS)
                    },
                    // A named field for TalkBack (BUG-001), not only the dialog title.
                    label = { Text(stringResource(R.string.weight_field_label)) },
                    suffix = { Text(stringResource(R.string.unit_kg)) },
                    singleLine = true,
                    isError = text.isNotEmpty() && !valid,
                    // U-D-15: a red field always says why.
                    supportingText = if (text.isNotEmpty() && !valid) {
                        {
                            Text(
                                stringResource(
                                    R.string.error_range_weight_dialog,
                                    app.kalil.core.target.TargetCalculator.MIN_WEIGHT_KG.toInt(),
                                    app.kalil.core.target.TargetCalculator.MAX_WEIGHT_KG.toInt(),
                                ),
                            )
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                if (unusual) {
                    Text(
                        stringResource(R.string.weight_unusual),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { value?.let(onSave) }, enabled = valid) {
                Text(stringResource(if (unusual) R.string.weight_save_anyway else R.string.action_save))
            }
        },
        dismissButton = {
            androidx.compose.foundation.layout.Row {
                onDelete?.let {
                    TextButton(onClick = it, modifier = Modifier.testTag("weight_delete")) {
                        Text(stringResource(R.string.action_delete))
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

private const val WEIGHT_CHARS = 6
