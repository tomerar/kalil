package app.kalil.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.model.MealSlot
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/**
 * What Today's meal rows can do besides open and swipe (004 Phase 21, P8): the ⋮ menu and its TalkBack twins
 * (T404), selection mode (T405), and the move/copy targets (T406). Each is one [TodayViewModel] call with one Undo.
 */
class TodayEntryActions(
    /** Move ([copy] false) or copy [ids] to each of [days] (one for a move), into [slot] (null = keep the meal). */
    val onMoveCopy: (ids: List<String>, copy: Boolean, days: List<LocalDate>, slot: MealSlot?) -> Unit =
        { _, _, _, _ -> },
    val onDuplicate: (String) -> Unit = {},
    /** FR-L11: the one-time gesture hint was read ("Got it"). */
    val onHintSeen: () -> Unit = {},
)

/** The view model's handlers for Today's rows (the route and the on-screen tests wire the same ones). */
fun TodayViewModel.entryActions() = TodayEntryActions(
    onMoveCopy = { ids, copy, days, slot -> moveCopy(ids, copy, days, slot) },
    onDuplicate = { duplicate(it) },
    onHintSeen = { gestureHintSeen() },
)

/** A move/copy waiting for its target (the picker is open). */
data class MoveCopyRequest(val ids: List<String>, val copy: Boolean, val slots: Set<MealSlot>)

/** The meals offered as targets, in the day's order; OTHER last (L14). */
private val TARGET_SLOTS = listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER, MealSlot.OTHER)

/**
 * T404/T406 (G19) "Move to" / "Copy to": the days (relative to the shown day, labelled with their date) and a meal.
 * A meal button commits at once, so "move an item to another meal" is ⋮ → Move → the meal (P10 ≤ 3). A move takes
 * one day; a copy takes several. Keeping the meal on the same day would move nothing, so it is offered only when it
 * changes something.
 */
@Composable
fun MoveCopyDialog(
    request: MoveCopyRequest,
    days: List<LocalDate>,
    today: LocalDate,
    onPick: (List<LocalDate>, MealSlot?) -> Unit,
    onDismiss: () -> Unit,
) {
    val shown = days.first()
    var picked by rememberSaveable(request) { mutableStateOf(listOf(shown.toString())) }
    val chosen = picked.map(LocalDate::parse)
    val sameDayMove = !request.copy && chosen == listOf(shown)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (request.copy) R.string.move_copy_title_copy else R.string.move_copy_title_move))
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (days.size > 1) {
                    Text(
                        stringResource(R.string.move_copy_day),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        days.forEach { day ->
                            val key = day.toString()
                            FilterChip(
                                selected = key in picked,
                                onClick = {
                                    picked = when {
                                        !request.copy -> listOf(key)
                                        key !in picked -> picked + key
                                        picked.size > 1 -> picked - key // a copy keeps at least one day
                                        else -> picked
                                    }
                                },
                                label = { Text(dayLabel(day, today)) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
                Text(
                    stringResource(R.string.move_copy_meal),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.semantics { heading() },
                )
                if (!sameDayMove) {
                    OutlinedButton(
                        onClick = { onPick(chosen, null) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.move_copy_keep_meal)) }
                }
                TARGET_SLOTS.forEach { slot ->
                    // Moving a meal into the meal it is already in, on the same day, does nothing: not offered.
                    val noop = sameDayMove && request.slots == setOf(slot)
                    OutlinedButton(
                        onClick = { onPick(chosen, slot) },
                        enabled = !noop,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(stringResource(slotName(slot))) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** G19: "מחר · 10.11" — a relative name where there is one, else the weekday, always with the date. */
@Composable
fun dayLabel(day: LocalDate, today: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    val name = when (day) {
        today -> stringResource(R.string.day_today)
        today.plusDays(1) -> stringResource(R.string.day_tomorrow)
        today.minusDays(1) -> stringResource(R.string.day_yesterday)
        else -> day.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
    }
    return stringResource(R.string.day_with_date, name, day.format(DateTimeFormatter.ofPattern("d.M", locale)))
}

/**
 * FR-L11: one-time hints for the row gestures — first the swipe, then the long-press — each shown once, next to
 * the meals it explains, and closed with "Got it". Every gesture has a visible twin (the ⋮ menu, P8).
 */
@Composable
fun GestureHint(step: Int, onSeen: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.padding(horizontal = 16.dp).fillMaxWidth().semantics {
            liveRegion = LiveRegionMode.Polite
        },
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp)) {
            Text(
                stringResource(if (step == 0) R.string.hint_swipe else R.string.hint_long_press),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(end = 8.dp),
            )
            TextButton(onClick = onSeen, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.hint_got_it))
            }
        }
    }
}

/**
 * G20: an Undo snackbar lasts 6 s; with TalkBack on it waits until it is dismissed or acted on (indefinite, with a
 * close button). True = Undo was tapped. A newer action replaces it: the caller cancels this (collectLatest).
 */
suspend fun SnackbarHostState.showUndo(text: String, undoLabel: String, talkBack: Boolean): Boolean {
    val show: suspend () -> Boolean = {
        showSnackbar(text, undoLabel, withDismissAction = talkBack, duration = SnackbarDuration.Indefinite) ==
            SnackbarResult.ActionPerformed
    }
    return if (talkBack) show() else withTimeoutOrNull(UNDO_SNACKBAR_MILLIS) { show() } ?: false
}

/** G20: how long an Undo stays offered without TalkBack. */
const val UNDO_SNACKBAR_MILLIS = 6_000L

/** G20: TalkBack (touch exploration) is on — snackbars then never time out. */
fun talkBackOn(context: android.content.Context): Boolean =
    context.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        ?.isTouchExplorationEnabled == true
