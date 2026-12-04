package app.kalil.ui.food

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.model.MealSlot
import app.kalil.food.UndoEvent
import app.kalil.food.collectLatestWhileResumed
import app.kalil.ui.today.QuickChoice
import app.kalil.ui.today.QuickSaveDialog
import app.kalil.ui.today.TodayNotice
import app.kalil.ui.today.TodayViewModel
import app.kalil.ui.today.dayChangedText
import app.kalil.ui.today.drinkNameRes
import app.kalil.ui.today.movedDay
import app.kalil.ui.today.showQuickUndo
import app.kalil.ui.today.showUndo
import app.kalil.ui.today.slotName
import app.kalil.ui.today.talkBackOn
import kotlinx.coroutines.launch

/*
 * 011 T608: what Today hosted for its meal rows, shared with the Food area (moved, not copied): the entry editor
 * (T403) and the day's change events (the check-in after a log, quick-calories' „שמור לאוכל שלי“, the selection's
 * notices, the scroll-and-tint to a new or restored entry).
 */

/** T403 (US-L1, G21): the meal editor sheet; a new session per opening = a fresh form. */
@Stable
class EntryEditor internal constructor(
    private val entry: MutableState<String?>,
    private val session: MutableState<String>,
) {
    val open: String? get() = entry.value

    fun open(id: String) {
        session.value = app.kalil.data.repo.DayClock.newId()
        entry.value = id
    }

    internal fun reopen(at: String, id: String) {
        session.value = at
        entry.value = id
    }

    internal fun close() {
        entry.value = null
    }

    internal val sessionId: String get() = session.value
}

/** Hosts the editor sheet and returns its controller; [editRequest] opens it once (Review › "Enter manually"). */
@Composable
fun EntryEditorHost(
    snackbar: SnackbarHostState,
    editRequest: String? = null,
    onEditRequestHandled: () -> Unit = {},
): EntryEditor {
    val entry = rememberSaveable { mutableStateOf<String?>(null) }
    val session = rememberSaveable { mutableStateOf("") }
    val editor = remember { EntryEditor(entry, session) }
    LaunchedEffect(editRequest) {
        editRequest?.let {
            editor.open(it)
            onEditRequestHandled()
        }
    }
    val sheetScope = rememberCoroutineScope()
    val notSavedText = stringResource(R.string.snack_edit_not_saved)
    val changedText = stringResource(R.string.snack_edit_not_saved_changed)
    val restoreLabel = stringResource(R.string.action_restore_draft)
    val sheetContext = LocalContext.current
    editor.open?.let { id ->
        val sheet = hiltViewModel<app.kalil.ui.edit.EditEntryViewModel>(key = "edit-${editor.sessionId}")
        LaunchedEffect(sheet, id) { sheet.open(id) }
        app.kalil.ui.edit.EditEntrySheet(
            sheet,
            onClose = { editor.close() },
            // FT2-01: the meal stays as it was; Keep editing reopens the same sheet (same session) with his draft.
            // FT3-01: the snackbar says why. CR3-02: the session travels with the event - a stale snackbar's Keep
            // editing reopens this draft, never another meal's sheet opened since.
            onNotSaved = { why ->
                val at = editor.sessionId
                editor.close()
                val text = if (why == app.kalil.ui.edit.NotSaved.MEAL_CHANGED) changedText else notSavedText
                sheetScope.launch {
                    if (snackbar.showUndo(text, restoreLabel, talkBackOn(sheetContext))) editor.reopen(at, id)
                }
            },
        )
    }
    return editor
}

/** DR-35 / F16 M1: the entry to scroll to once, and the one tinted for 2 s. */
@Stable
class EntryFocus {
    var scrollTo by mutableStateOf<String?>(null)
        private set
    var highlight by mutableStateOf<String?>(null)
        internal set

    fun show(id: String) {
        scrollTo = id
        highlight = id
    }

    fun scrolled() {
        scrollTo = null
    }
}

/**
 * The day's change events for a screen that lists meals: Undo offers (the change bar for journaled ones; the
 * snackbar only for quick calories), the check-in after an off-schedule log, the selection's notices, „שמור לאוכל
 * שלי“, and the scroll-and-tint to a logged or restored entry.
 */
@Composable
fun EntryEvents(viewModel: TodayViewModel, snackbar: SnackbarHostState): EntryFocus {
    val focus = remember { EntryFocus() }
    LaunchedEffect(focus.highlight) {
        if (focus.highlight != null) {
            kotlinx.coroutines.delay(app.kalil.ui.theme.KalilMotion.HIGHLIGHT_MILLIS)
            focus.highlight = null
        }
    }
    val logged = stringResource(R.string.snack_logged)
    val snapFailed = stringResource(R.string.snap_failed)
    val deleted = stringResource(R.string.snack_deleted)
    val undoLabel = stringResource(R.string.action_undo)
    val waterRemoved = stringResource(R.string.snack_drink_removed)
    val mlUnit = stringResource(R.string.unit_ml)
    val edited = stringResource(R.string.snack_edited)
    val moved = stringResource(R.string.snack_moved)
    val copied = stringResource(R.string.snack_copied)
    val replaced = stringResource(R.string.snack_claude_updated)
    val saveToMyFoods = stringResource(R.string.quick_save_action)
    var quickSave by rememberSaveable { mutableStateOf<Double?>(null) }
    val resources = androidx.compose.ui.platform.LocalResources.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    // NEW-10, R2-08: an Undo offered again (Today left RESUMED while its snackbar showed, or was recreated by a
    // rotation) does its one-time steps once.
    val context = LocalContext.current
    LaunchedEffect(lifecycle) {
        // G20: a new action replaces the shown snackbar (latest wins: the older one is simply kept, never undone).
        viewModel.undo.collectLatestWhileResumed(lifecycle) { event ->
            if (viewModel.firstShow(event) && event is UndoEvent.Logged) {
                viewModel.onLogged(event.entryId) // off-schedule → check-in
                focus.show(event.entryId) // F16 M1: the list scrolls to the new entry, DR-35 tint
            }
            // 011 T605 (A-10): a journaled change offers its Undo in the change bar, which never times out — no
            // snackbar. A quick-calories log keeps its own (its „שמור לאוכל שלי“; the meal tray takes it in T608).
            if (event.groupId != null && (event as? UndoEvent.Logged)?.quickKcal == null) {
                viewModel.offerUndo(event) { false }
                return@collectLatestWhileResumed
            }
            val text = when (event) {
                is UndoEvent.Logged -> event.snapSlot?.let { slot ->
                    if (slot == MealSlot.OTHER) {
                        resources.getString(R.string.snap_saved_other)
                    } else {
                        resources.getString(R.string.snap_saved, resources.getString(slotName(slot)))
                    }
                } ?: logged
                // CR-13 / FT-03 (G11): "Item deleted", or "Meal deleted · 3 items".
                is UndoEvent.Deleted -> viewModel.deletedItemCount(listOf(event.entryId)).let { n ->
                    if (n > 1) resources.getQuantityString(R.plurals.snack_deleted_meal, n, n) else deleted
                }
                // T414e: "נשמר · בטל" — Saved · Coffee · 200 ml, with Undo.
                is UndoEvent.WaterLogged -> resources.getString(
                    R.string.snack_drink_saved,
                    resources.getString(
                        R.string.drinks_amount,
                        resources.getString(drinkNameRes(event.drink)),
                        app.kalil.ui.components.ltrRun("${event.ml} $mlUnit"),
                    ),
                )
                is UndoEvent.WaterDeleted -> waterRemoved
                is UndoEvent.DrinkEdited -> edited
                is UndoEvent.Edited -> edited
                // FT-21: says where — "Moved to Lunch", with the day when it is another one.
                is UndoEvent.Moved -> viewModel.movedTo(event)?.let { (slot, day) ->
                    val meal = resources.getString(slotName(slot))
                    val locale = resources.configuration.locales[0]
                    val where = if (day == viewModel.state.value.day) meal else "$meal · ${movedDay(day, locale)}"
                    resources.getString(R.string.snack_moved_to, where)
                } ?: moved
                is UndoEvent.Copied -> copied
                is UndoEvent.Replaced -> replaced // T420b: a Claude correction updated the meal (G10)
                // 008 FR-E06, FR-E09: the day's state or a skip changed — what changed, with Undo.
                is UndoEvent.DayChanged -> dayChangedText(resources, event)
                is UndoEvent.DeletedMany -> viewModel.deletedItemCount(
                    event.entryIds,
                ).coerceAtLeast(event.entryIds.size)
                    .let { n -> resources.getQuantityString(R.plurals.snack_deleted_many, n, n) }
            }
            // Consumed once the snackbar ended (dismissed, timed out, Undo) — never before it was seen (NEW-10).
            val quick = (event as? UndoEvent.Logged)?.quickKcal
            if (quick != null) {
                // 007 T525 (A-16): a quick-calories log also offers „שמור לאוכל שלי“.
                var choice = QuickChoice.NONE
                viewModel.offerUndo(event) {
                    choice = snackbar.showQuickUndo(text, undoLabel, saveToMyFoods, talkBackOn(context))
                    choice == QuickChoice.UNDO
                }
                when (choice) {
                    QuickChoice.UNDO -> viewModel.undo(event)
                    QuickChoice.SAVE -> quickSave = quick
                    QuickChoice.NONE -> Unit
                }
                return@collectLatestWhileResumed
            }
            val undo = viewModel.offerUndo(event) { snackbar.showUndo(text, undoLabel, talkBackOn(context)) }
            if (undo) viewModel.undo(event)
        }
    }
    val selectionCleared = stringResource(R.string.select_cleared)
    val savedAsMeal = stringResource(R.string.select_saved_meal)
    val usualDismissed = stringResource(R.string.usual_chip_dismissed)
    LaunchedEffect(Unit) {
        viewModel.notices.collect { n ->
            when (n) {
                // 006 A-10 (P9): "won't be suggested · Undo"
                TodayNotice.USUAL_DISMISSED ->
                    if (snackbar.showUndo(usualDismissed, undoLabel, talkBackOn(context))) viewModel.undoUsualDismiss()
                TodayNotice.SELECTION_CLEARED -> snackbar.showSnackbar(selectionCleared)
                TodayNotice.SAVED_AS_MEAL -> snackbar.showSnackbar(savedAsMeal)
                TodayNotice.SNAP_FAILED -> snackbar.showSnackbar(snapFailed)
            }
        }
    }
    // 007 T525: the name dialog of a quick entry saved from its snackbar, then „נשמר לאוכל שלי · בטל“.
    quickSave?.let { kcal ->
        QuickSaveDialog(onSave = { name ->
            quickSave = null
            viewModel.saveQuick(name, kcal)
        }, onDismiss = { quickSave = null })
    }
    val savedText = stringResource(R.string.quick_saved)
    // R12: the offer is state — a rotation while it shows starts this again with the same offer
    val savedOffer by viewModel.savedToMyFoods.collectAsStateWithLifecycle()
    LaunchedEffect(savedOffer) {
        val delta = savedOffer ?: return@LaunchedEffect
        val undo = snackbar.showUndo(savedText, undoLabel, talkBackOn(context))
        viewModel.savedShown()
        if (undo) viewModel.undoSave(delta)
    }
    // 007 A-9: the selection's save asks before it updates or numbers a taken name.
    val saveClash by viewModel.saveClash.collectAsStateWithLifecycle()
    saveClash?.let { app.kalil.ui.library.SaveClashDialog(it.prompt, viewModel::onSaveClash) }
    // 011 T605: after an Undo or redo from the bar, the restored meal scrolls into view with the 2 s tint.
    LaunchedEffect(viewModel) { viewModel.restoredEntries.collect { focus.show(it) } }
    return focus
}

/** 003 T319: the craving sheet („בא לי לנשנש“) — planned snacks, water, the 10-minute wait, other ways, the coach. */
@Composable
fun CravingSheet(
    viewModel: TodayViewModel,
    remainingKcal: Int,
    snacks: List<app.kalil.data.entity.LibraryFoodEntity>,
    onClose: () -> Unit,
    onLogOther: () -> Unit,
    onAskCoach: () -> Unit,
) {
    app.kalil.ui.today.SnackSheet(
        remainingKcal = remainingKcal,
        snacks = snacks,
        kcal = viewModel.plannedKcal,
        onLog = {
            viewModel.logSnack(it)
            onClose()
        },
        onWater = { viewModel.addWater(app.kalil.ui.today.WATER_STEP_ML) },
        onLogOther = {
            onClose()
            viewModel.snackClosed()
            onLogOther()
        },
        onDismiss = {
            onClose()
            viewModel.snackClosed()
        },
        onAskCoach = {
            onClose()
            viewModel.snackClosed()
            onAskCoach()
        },
        waitEndsAt = viewModel.cravingEndsAt(),
        onStartWait = viewModel::startCravingWait,
    )
}
