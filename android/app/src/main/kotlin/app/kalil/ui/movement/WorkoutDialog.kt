package app.kalil.ui.movement

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.habits.WorkoutStats
import app.kalil.core.model.WorkoutType
import app.kalil.movement.workoutTypeName
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.KalilTheme
import kotlin.math.roundToInt

/**
 * Log a workout (T084, US6 #5): type, duration, optional note; a run or walk also takes the
 * distance and shows the pace. No sets or reps in the MVP.
 */
@Composable
fun WorkoutDialog(
    initialType: WorkoutType,
    initialMinutes: Int?,
    onDismiss: () -> Unit,
    /** 012 A-6: editing a stored workout — its distance, note and a title instead of „רישום אימון“. */
    initialDistanceM: Int? = null,
    initialNote: String? = null,
    title: String? = null,
    onSave: (WorkoutType, Int, Int?, String?) -> Unit,
) {
    var type by rememberSaveable { mutableStateOf(initialType) }
    var minutes by rememberSaveable { mutableStateOf(initialMinutes?.toString().orEmpty()) }
    var km by rememberSaveable { mutableStateOf(initialDistanceM?.let { kmText(it) }.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(initialNote.orEmpty()) }
    val duration = minutes.toIntOrNull()
    val validDuration = duration != null && duration in 1..MAX_MINUTES
    val distanceM = km.replace(',', '.').toDoubleOrNull()?.takeIf {
        it > 0 && it <= MAX_KM
    }?.let { (it * M_PER_KM).roundToInt() }
    val withDistance = type == WorkoutType.RUN || type == WorkoutType.WALK
    val validDistance = !withDistance || km.isBlank() || distanceM != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title ?: stringResource(R.string.workout_log_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkoutType.entries.forEach { t ->
                        FilterChip(type == t, onClick = {
                            type = t
                        }, label = { Text(stringResource(workoutTypeName(t))) })
                    }
                }
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { v -> minutes = v.filter { it.isDigit() }.take(MINUTE_CHARS) },
                    label = { Text(stringResource(R.string.workout_duration)) },
                    singleLine = true,
                    isError = minutes.isNotEmpty() && !validDuration,
                    supportingText = if (minutes.isNotEmpty() && !validDuration) {
                        { Text(stringResource(R.string.workout_duration_error, ltr("1–$MAX_MINUTES"))) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                if (withDistance) {
                    OutlinedTextField(
                        value = km,
                        onValueChange = { v ->
                            km = v.filter { it.isDigit() || it == '.' || it == ',' }.take(KM_CHARS)
                        },
                        label = { Text(stringResource(R.string.workout_distance)) },
                        singleLine = true,
                        isError = !validDistance,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    val pace = if (validDuration) WorkoutStats.paceSecPerKm(duration!!, distanceM) else null
                    if (pace != null) {
                        Text(
                            stringResource(R.string.workout_pace, ltr(paceText(pace))),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(NOTE_CHARS) },
                    label = { Text(stringResource(R.string.workout_note)) },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(type, duration!!, distanceM.takeIf { withDistance }, note.ifBlank { null }) },
                enabled = validDuration && validDistance,
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** 5100 m → "5.1" (the field's own text; "." whatever the locale, as the field accepts). */
internal fun kmText(meters: Int): String =
    java.math.BigDecimal(meters).movePointLeft(KM_DIGITS).stripTrailingZeros().toPlainString()

/** 330 → "5:30". */
fun paceText(secPerKm: Int): String = String.format(
    java.util.Locale.ROOT,
    "%d:%02d",
    secPerKm / SEC_PER_MIN,
    secPerKm % SEC_PER_MIN,
)

private const val MAX_MINUTES = 600
private const val MAX_KM = 200.0
private const val M_PER_KM = 1000
private const val KM_DIGITS = 3
private const val MINUTE_CHARS = 3
private const val KM_CHARS = 6
private const val NOTE_CHARS = 200
private const val SEC_PER_MIN = 60

@KalilPreviews
@Composable
private fun WorkoutDialogPreview() = KalilTheme {
    WorkoutDialog(WorkoutType.RUN, 30, {}) { _, _, _, _ -> }
}
