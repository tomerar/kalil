package app.kalil.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.food.roundKcal
import app.kalil.core.habits.FastState
import app.kalil.core.model.CheckInReason
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme
import kotlinx.coroutines.delay

/**
 * "Start fast" / "End fast" from the card (003 T319, U-D-18); null = no buttons (previews, a past day). DR-33:
 * [onEditStart] / [onEditEnd] get the picked minute of the day; [editRefused] = the last edit was impossible.
 */
data class FastActions(
    val onStart: () -> Unit = {},
    val onEnd: () -> Unit = {},
    val onEditStart: (Int) -> Unit = {},
    val onEditEnd: (Int) -> Unit = {},
    val editRefused: Boolean = false,
)

/** Live fasting / cut-off card on Today (T079, ux-flows §2 hero split). Neutral wording only. */
@Composable
fun FastingCard(
    state: FastState,
    liftedToday: Boolean,
    modifier: Modifier = Modifier,
    actions: FastActions? = null,
    /** 014 T672: transparent on Today's fasting hero container (A-28: this card lives here). */
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainer,
) {
    if (state == FastState.Off) return
    val (title, detail) = when (state) {
        is FastState.Eating -> stringResource(R.string.fast_eating) to
            stringResource(R.string.fast_closes_in, fastDuration(state.closesInMin))
        is FastState.Fasting -> stringResource(R.string.fast_fasting, fastDuration(state.fastedMin)) to
            stringResource(R.string.fast_opens_in, fastDuration(state.opensInMin))
        is FastState.Open -> stringResource(R.string.fast_kitchen_open) to
            stringResource(R.string.fast_closes_in, fastDuration(state.closesInMin))
        is FastState.KitchenClosed -> stringResource(R.string.fast_kitchen_closed) to
            stringResource(R.string.fast_opens_in, fastDuration(state.opensInMin))
        FastState.Off -> "" to ""
    }
    val content = if (color == androidx.compose.ui.graphics.Color.Transparent) {
        androidx.compose.material3.LocalContentColor.current
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(shape = CardShape, color = color, contentColor = content, modifier = modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(16.dp).semantics(mergeDescendants = true) {
            },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (liftedToday) {
                Text(
                    stringResource(R.string.fast_lifted),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (actions != null) FastButton(state, actions)
        }
    }
}

@Composable
internal fun FastButton(state: FastState, actions: FastActions) {
    var confirmEnd by rememberSaveable { mutableStateOf(false) }
    when (app.kalil.core.habits.FastControls.button(state)) {
        app.kalil.core.habits.FastControls.Button.START ->
            OutlinedButton(onClick = actions.onStart, modifier = Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) {
                Text(stringResource(R.string.fast_start_now))
            }
        app.kalil.core.habits.FastControls.Button.END ->
            OutlinedButton(onClick = {
                confirmEnd = true
            }, modifier = Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) {
                Text(stringResource(R.string.live_end_fast))
            }
        null -> Unit
    }
    if (confirmEnd) {
        BreakFastDialog(
            onConfirm = {
                confirmEnd = false
                actions.onEnd()
            },
            onDismiss = { confirmEnd = false },
        )
    }
}

@Composable
internal fun fastDuration(minutes: Int): String =
    // Words around the numbers: never LTR-isolated (that scrambles Hebrew).
    if (minutes >=
        HOUR
    ) {
        stringResource(R.string.duration_h_min, minutes / HOUR, minutes % HOUR)
    } else {
        stringResource(R.string.duration_min, minutes)
    }

/** One-tap "what brought this on?" after an off-schedule log (FR-030). Skippable, no judgment. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckInSheet(onAnswer: (CheckInReason?) -> Unit) {
    ModalBottomSheet(onDismissRequest = { onAnswer(null) }) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.checkin_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics {
                    heading()
                },
            )
            Text(stringResource(R.string.checkin_body), style = MaterialTheme.typography.bodyMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CheckInReason.entries.forEach { reason ->
                    AssistChip(onClick = {
                        onAnswer(reason)
                    }, label = { Text(stringResource(reasonLabel(reason))) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            TextButton(onClick = {
                onAnswer(null)
            }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.checkin_skip)) }
        }
    }
}

fun reasonLabel(r: CheckInReason) = when (r) {
    CheckInReason.HUNGRY -> R.string.reason_hungry
    CheckInReason.BORED -> R.string.reason_bored
    CheckInReason.STRESSED -> R.string.reason_stressed
    CheckInReason.TIRED -> R.string.reason_tired
    CheckInReason.SOCIAL -> R.string.reason_social
    CheckInReason.CRAVING -> R.string.reason_craving
    CheckInReason.OTHER -> R.string.reason_other
}

/** "I want to snack" (FR-031, US4 #2): what's left, planned snacks, a 10-minute wait with water. No guilt. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnackSheet(
    remainingKcal: Int,
    snacks: List<LibraryFoodEntity>,
    onLog: (String) -> Unit,
    onWater: () -> Unit,
    onLogOther: () -> Unit,
    onDismiss: () -> Unit,
    waitEndsAt: Long? = null,
    onStartWait: () -> Long? = { null },
    onAskCoach: (() -> Unit)? = null,
    /** 007 T527: each snack's kcal at its usual amount (a recipe's share); missing = its stored kcal. */
    kcal: Map<String, Int> = emptyMap(),
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        SnackContent(
            remainingKcal,
            snacks,
            onLog,
            onWater,
            onLogOther,
            onDismiss,
            waitEndsAt,
            onStartWait,
            onAskCoach,
            kcal,
        )
    }
}

@Composable
fun SnackContent(
    remainingKcal: Int,
    snacks: List<LibraryFoodEntity>,
    onLog: (String) -> Unit,
    onWater: () -> Unit,
    onLogOther: () -> Unit,
    onDismiss: () -> Unit,
    /** A wait already running (003 T319): it went on while he was away; the notification told him when it ended. */
    waitEndsAt: Long? = null,
    /** Starts the wait outside the screen (alarm + notification); returns when it ends, or null (previews). */
    onStartWait: () -> Long? = { null },
    /** Re-audit E-04: "Ideas from the coach" — the craving moment is when the coach helps most. */
    onAskCoach: (() -> Unit)? = null,
    kcal: Map<String, Int> = emptyMap(),
) {
    // Saved so the wait survives rotation (review L2).
    var endsAt by rememberSaveable { mutableStateOf(waitEndsAt) }
    var secondsLeft by rememberSaveable {
        mutableIntStateOf(endsAt?.let { remainingSeconds(it) } ?: 0)
    }
    var waited by rememberSaveable { mutableStateOf(endsAt != null && secondsLeft == 0) }
    LaunchedEffect(secondsLeft > 0) {
        while (secondsLeft > 0) {
            delay(SECOND)
            secondsLeft = endsAt?.let { remainingSeconds(it) } ?: (secondsLeft - 1)
            if (secondsLeft == 0) waited = true
        }
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.snack_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics {
                heading()
            },
        )
        Text(
            stringResource(R.string.snack_left, formatNumber(remainingKcal)),
            style = MaterialTheme.typography.titleMedium,
        )
        if (snacks.isNotEmpty()) {
            Text(stringResource(R.string.snack_planned), style = MaterialTheme.typography.bodyMedium)
            snacks.forEach { food ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(food.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    val shown = kcal[food.id] ?: food.kcalPerServing.roundKcal()
                    Text(
                        stringResource(R.string.snack_kcal, formatNumber(shown)),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = {
                        onLog(food.id)
                    }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_add)) }
                }
            }
        }
        if (onAskCoach != null) {
            TextButton(onClick = onAskCoach, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.snack_ask_coach))
            }
        }
        when {
            secondsLeft > 0 -> {
                // 013 A-17: CRAVING beside the countdown only with the coach row between it and the last kcal text
                // (≥ 48 dp: 12 + 48 + 12); with no coach row a kcal line sits 12 dp above, so no bubble.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (onAskCoach != null) {
                        app.kalil.ui.components.KalilBubble(
                            app.kalil.ui.components.BubbleKind.CRAVING,
                            app.kalil.ui.components.BubbleSize.MEDIUM,
                        )
                    }
                    Text(
                        ltr("%d:%02d".format(secondsLeft / MINUTE_SECONDS, secondsLeft % MINUTE_SECONDS)),
                        style = MaterialTheme.typography.displaySmall,
                    )
                }
                Text(stringResource(R.string.snack_waiting), style = MaterialTheme.typography.bodyMedium)
                FilledTonalButton(onClick = onWater, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.snack_water))
                }
            }
            waited -> {
                Text(stringResource(R.string.snack_after), style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onLogOther, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.snack_still_hungry))
                    }
                    Button(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.snack_passed))
                    }
                }
            }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    endsAt = onStartWait()
                    secondsLeft = WAIT_SECONDS
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.snack_wait)) }
                OutlinedButton(onClick = onLogOther, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.snack_log_other))
                }
            }
        }
    }
}

/** "Break the fast now?" — the owner decides; breaking early is simply recorded (US4 #5–#6). */
@Composable
fun BreakFastDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.break_fast_title)) },
        text = { Text(stringResource(R.string.break_fast_body)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.break_fast_yes)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.break_fast_no)) } },
    )
}

private fun remainingSeconds(endsAt: Long): Int =
    ((endsAt - System.currentTimeMillis()) / SECOND).toInt().coerceIn(0, WAIT_SECONDS)

private const val HOUR = 60
private const val MINUTE_SECONDS = 60
private const val WAIT_SECONDS = 10 * 60
private const val SECOND = 1_000L

@KalilPreviews
@Composable
private fun FastingCardPreview() = KalilTheme {
    FastingCard(FastState.Fasting(opensInMin = 190, fastedMin = 790), liftedToday = false)
}
