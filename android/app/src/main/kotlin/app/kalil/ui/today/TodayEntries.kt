package app.kalil.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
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
    /** T405: long-press (or TalkBack "Select") starts selection mode with this row. */
    val onSelect: (String) -> Unit = {},
    /** T405: a tap in selection mode. */
    val onToggle: (String) -> Unit = {},
    val onToggleMeal: (MealSlot) -> Unit = {},
    val onSelectAll: () -> Unit = {},
    val onClearSelection: () -> Unit = {},
    val onDeleteSelected: () -> Unit = {},
    val onSaveSelected: (String) -> Unit = {},
    /** T406: the meal card's "כמו אתמול" chip. */
    val onSameAsYesterday: (MealSlot) -> Unit = {},
    /** 008 FR-E20 (A-8): „צלם לאחר כך“ on today's NOW/MISSED meal — the camera, details later; null = none. */
    val onSnapNow: ((MealSlot) -> Unit)? = null,
    /** 008 FR-E08: the meal card's „לא אכלת · בטל“. */
    val onUnskip: (MealSlot) -> Unit = {},
)

/**
 * T406 (G19): the days a move/copy can land on — CR-12: a few days before the shown day (a meal logged on the wrong
 * day), the shown day, then each next day up to a week after today (later days hold planned meals).
 */
fun targetDays(shown: LocalDate, today: LocalDate): List<LocalDate> {
    val last = today.plusDays(app.kalil.core.food.CopyPlan.MAX_DAYS_AHEAD)
    return generateSequence(shown.minusDays(EARLIER_TARGET_DAYS)) { it.plusDays(1) }
        .takeWhile { !it.isAfter(last) }
        .toList()
}

/** CR-12: how many days before the shown one Move/Copy offers. */
const val EARLIER_TARGET_DAYS = 3L

/** The view model's handlers for Today's rows (the route and the on-screen tests wire the same ones). */
fun TodayViewModel.entryActions(onSnapNow: ((MealSlot) -> Unit)? = null) = TodayEntryActions(
    onMoveCopy = { ids, copy, days, slot -> moveCopy(ids, copy, days, slot) },
    onDuplicate = { duplicate(it) },
    onHintSeen = { gestureHintSeen() },
    onSelect = ::select,
    onToggle = ::toggle,
    onToggleMeal = ::toggleMeal,
    onSelectAll = ::selectAll,
    onClearSelection = ::clearSelection,
    onDeleteSelected = { deleteSelected() },
    onSaveSelected = { saveSelectedAsMeal(it) },
    onSameAsYesterday = { sameAsYesterday(it) },
    onSnapNow = onSnapNow,
    onUnskip = { unskip(it) },
)

/** 007 A-9: a selection save that met a taken name, and what it would save. */
data class SelectionClash(
    val prompt: app.kalil.ui.library.ClashPrompt,
    val save: app.kalil.food.OwnerSave,
    /** 007 T525: the save of a quick-calories entry (its own Undo snackbar), not of the selection. */
    val quick: Boolean = false,
)

/** Plain (no Undo) messages on Today's snackbar. */
enum class TodayNotice { SELECTION_CLEARED, SAVED_AS_MEAL, USUAL_DISMISSED, SNAP_FAILED }

/** 006 T506 (FR-B13): one "usual now" chip under the meal in state NOW — name, the kcal "+" logs. */
data class UsualChip(val key: String, val name: String, val kcal: Int, val food: app.kalil.food.UsualFood)

/** 006 T506: the chips for [slot], computed on resume only (A-11). */
data class UsualChipsUi(val slot: MealSlot, val chips: List<UsualChip>)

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
    /** The day the meals are on now (picked first); CR-12: [days] may start a few days before it. */
    shown: LocalDate = days.first(),
) {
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

/** 007 A-16: what he did with the quick-calories snackbar. */
enum class QuickChoice { UNDO, SAVE, NONE }

/** The quick-calories snackbar's look: its two actions (A-16). */
class QuickSnackVisuals(
    override val message: String,
    val undoLabel: String,
    val saveLabel: String,
    override val duration: SnackbarDuration,
) : androidx.compose.material3.SnackbarVisuals {
    override val actionLabel: String = undoLabel
    override val withDismissAction: Boolean = false

    /** Set by the Save button just before it dismisses the snackbar. */
    @Volatile var saved = false
}

/**
 * 007 T525 (FR-M15, A-16): "Logged" with two actions — „בטל“ and „שמור לאוכל שלי“ — under [showUndo]'s rules (6 s;
 * with TalkBack it stays until dismissed).
 */
suspend fun SnackbarHostState.showQuickUndo(text: String, undo: String, save: String, talkBack: Boolean): QuickChoice {
    val visuals = QuickSnackVisuals(text, undo, save, SnackbarDuration.Indefinite)
    val show: suspend () -> QuickChoice = {
        when {
            showSnackbar(visuals) == SnackbarResult.ActionPerformed -> QuickChoice.UNDO
            visuals.saved -> QuickChoice.SAVE
            else -> QuickChoice.NONE
        }
    }
    return if (talkBack) show() else withTimeoutOrNull(UNDO_SNACKBAR_MILLIS) { show() } ?: QuickChoice.NONE
}

/** The quick snackbar (A-16): two TextButtons, each ≥ 48 dp; Save dismisses it and says so. */
@Composable
fun QuickSnackbar(data: androidx.compose.material3.SnackbarData) {
    val v = data.visuals as QuickSnackVisuals
    androidx.compose.material3.Snackbar(
        action = {
            Row {
                TextButton(
                    onClick = {
                        v.saved = true
                        data.dismiss()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(v.saveLabel) }
                TextButton(onClick = { data.performAction() }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(v.undoLabel)
                }
            }
        },
        modifier = Modifier.padding(12.dp),
    ) { Text(v.message) }
}

/** 007 T525: one field — the name a quick-calories entry is saved under in My foods. */
@Composable
fun QuickSaveDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.quick_save_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(MAX_MEAL_NAME) },
                label = { Text(stringResource(R.string.select_save_meal_name)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** G20: how long an Undo stays offered without TalkBack. */
const val UNDO_SNACKBAR_MILLIS = 6_000L

/** G20: TalkBack (touch exploration) is on — snackbars then never time out. */
fun talkBackOn(context: android.content.Context): Boolean =
    context.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        ?.isTouchExplorationEnabled == true

// ---- T405 selection mode (FR-L04, G22) ----------------------------------------------------------------------------

/** The contextual top bar: ✕ (exit), "N נבחרו", Select all. Replaces the header while selecting. */
@Composable
fun SelectionTopBar(count: Int, onClose: () -> Unit, onSelectAll: () -> Unit, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 4.dp).heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, stringResource(R.string.select_exit))
            }
            Text(
                pluralStringResource(R.plurals.select_count, count, count),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            )
            TextButton(onClick = onSelectAll, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.select_all))
            }
        }
    }
}

/** The bottom bar while selecting: Move · Copy · Delete · Save as meal (the FAB is hidden meanwhile, G22). */
@Composable
fun SelectionBottomBar(
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onSaveMeal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        FlowRow(
            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            BarAction(Icons.AutoMirrored.Rounded.DriveFileMove, R.string.action_move, onMove)
            BarAction(Icons.Rounded.ContentCopy, R.string.action_copy, onCopy)
            BarAction(Icons.Rounded.Delete, R.string.action_delete, onDelete)
            BarAction(Icons.Rounded.BookmarkAdd, R.string.select_save_meal, onSaveMeal)
        }
    }
}

@Composable
private fun BarAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(icon, contentDescription = null)
        Text(stringResource(label), modifier = Modifier.padding(start = 6.dp))
    }
}

/** G22 / P9: "Select all" then Delete is the one delete that asks — with specific labels. */
@Composable
fun DeleteAllDialog(count: Int, onDelete: () -> Unit, onKeep: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(pluralStringResource(R.plurals.select_delete_all_title, count, count)) },
        confirmButton = {
            TextButton(onClick = onDelete) { Text(pluralStringResource(R.plurals.select_delete_n, count, count)) }
        },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.select_keep)) } },
    )
}

/** "Save as meal": the selected meals' items become one meal in his library, under the name he gives. */
@Composable
fun SaveMealDialog(initialName: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.select_save_meal_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(MAX_MEAL_NAME) },
                label = { Text(stringResource(R.string.select_save_meal_name)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private const val MAX_MEAL_NAME = 80
