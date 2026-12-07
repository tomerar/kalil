package app.kalil.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.target.TargetCalculator
import app.kalil.core.trend.WeightTrend
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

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
    // F82 I1: the typed text survives a rotation.
    var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initial?.toString().orEmpty()) }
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
                // 014 T676 (FR-V23, P8): typed first, ± 0.1 as the second way (from the typed value, else the trend).
                Steppers(
                    current = value ?: referenceKg ?: initial,
                    onStep = { kg -> text = String.format(java.util.Locale.ROOT, "%.1f", kg) },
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

/** ± 0.1 kg, 56 dp each; holding one repeats (long-press), TalkBack reads „פחות: …“ / „יותר: …“. */
@Composable
private fun Steppers(current: Double?, onStep: (Double) -> Unit) {
    val base = current ?: return
    val step = { delta: Double ->
        val next = Math.round((base + delta) * TENTHS) / TENTHS
        if (next in TargetCalculator.MIN_WEIGHT_KG..TargetCalculator.MAX_WEIGHT_KG) onStep(next)
    }
    val amount = "0.1 " + stringResource(R.string.unit_kg)
    androidx.compose.foundation.layout.Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp, androidx.compose.ui.Alignment.CenterHorizontally),
        modifier = Modifier.fillMaxWidth(),
    ) {
        RepeatButton(stringResource(R.string.cd_less, amount), "−") { step(-STEP_KG) }
        RepeatButton(stringResource(R.string.cd_more, amount), "+") { step(STEP_KG) }
    }
}

@Composable
private fun RepeatButton(label: String, sign: String, onStep: () -> Unit) {
    val latest by androidx.compose.runtime.rememberUpdatedState(onStep)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.material3.Surface(
        shape = androidx.compose.foundation.shape.CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.size(56.dp)
            // TalkBack: one double-tap = one step; a tap = one step; a hold repeats (the release after it is not one more).
            .semantics {
                contentDescription = label
                role = androidx.compose.ui.semantics.Role.Button
                onClick {
                    latest()
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    var held = false
                    val repeat = scope.launch {
                        delay(REPEAT_AFTER_MS)
                        held = true
                        while (isActive) {
                            latest()
                            delay(REPEAT_EVERY_MS)
                        }
                    }
                    val up = waitForUpOrCancellation()
                    repeat.cancel()
                    if (up != null && !held) latest()
                }
            },
    ) {
        androidx.compose.foundation.layout.Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
            Text(sign, style = MaterialTheme.typography.headlineSmall)
        }
    }
}

private const val STEP_KG = 0.1
private const val TENTHS = 10.0
private const val REPEAT_AFTER_MS = 500L
private const val REPEAT_EVERY_MS = 90L
