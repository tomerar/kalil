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
import app.kalil.food.UndoEvent
import app.kalil.food.collectLatestWhileResumed
import app.kalil.ui.today.QuickChoice
import app.kalil.ui.today.QuickSaveDialog
import app.kalil.ui.today.TodayNotice
import app.kalil.ui.today.TodayViewModel
import app.kalil.ui.today.showQuickUndo
import app.kalil.ui.today.showUndo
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
    private val item: MutableState<String?>,
) {
    val open: String? get() = entry.value

    /** 012 T629 (FR-W51): the item the sheet opened on (its item editor); null = the whole meal. */
    val openItem: String? get() = item.value

    fun open(id: String, itemId: String? = null) {
        session.value = app.kalil.data.repo.DayClock.newId()
        item.value = itemId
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
    val item = rememberSaveable { mutableStateOf<String?>(null) }
    val editor = remember { EntryEditor(entry, session, item) }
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
        LaunchedEffect(sheet, id) { sheet.open(id, editor.openItem) }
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

/** DR-35 / F16 M1: the entry to scroll to once, and the ones tinted for 2 s (012 A-11: a set). */
@Stable
class EntryFocus {
    var scrollTo by mutableStateOf<String?>(null)
        private set
    var highlight by mutableStateOf<Set<String>>(emptySet())
        internal set

    fun show(id: String) = show(setOf(id), id)

    /** 012 T630 (FR-W63): Add food's „סיום“ — every entry the flow added is tinted; the list scrolls to [to]. */
    fun show(ids: Set<String>, to: String? = ids.lastOrNull()) {
        scrollTo = to
        highlight = ids
    }

    fun scrolled() {
        scrollTo = null
    }
}

/**
 * The day's change events for a screen that lists meals: Undo offers (the change bar for every change; the
 * snackbar only for quick calories), the check-in after an off-schedule log, the selection's notices, „שמור לאוכל
 * שלי“, and the scroll-and-tint to a logged or restored entry.
 */
@Composable
fun EntryEvents(viewModel: TodayViewModel, snackbar: SnackbarHostState): EntryFocus {
    val focus = remember { EntryFocus() }
    LaunchedEffect(focus.highlight) {
        if (focus.highlight.isNotEmpty()) {
            kotlinx.coroutines.delay(app.kalil.ui.theme.KalilMotion.HIGHLIGHT_MILLIS)
            focus.highlight = emptySet()
        }
    }
    val logged = stringResource(R.string.snack_logged)
    val snapFailed = stringResource(R.string.snap_failed)
    val undoLabel = stringResource(R.string.action_undo)
    val saveToMyFoods = stringResource(R.string.quick_save_action)
    var quickSave by rememberSaveable { mutableStateOf<Double?>(null) }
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
            // 011 T605 (A-10, R3): every change offers its Undo in the change bar, which never times out — each event
            // carries its change's group (R3OneUndoSurfaceTest). Only a quick-calories log keeps a snackbar, for its
            // „שמור לאוכל שלי“ (007 T525, A-16). Consumed once the snackbar ended — never before it was seen (NEW-10).
            val quick = (event as? UndoEvent.Logged)?.quickKcal
            if (quick == null) {
                viewModel.offerUndo(event) { false }
                return@collectLatestWhileResumed
            }
            var choice = QuickChoice.NONE
            viewModel.offerUndo(event) {
                choice = snackbar.showQuickUndo(logged, undoLabel, saveToMyFoods, talkBackOn(context))
                choice == QuickChoice.UNDO
            }
            when (choice) {
                QuickChoice.UNDO -> viewModel.undo(event)
                QuickChoice.SAVE -> quickSave = quick
                QuickChoice.NONE -> Unit
            }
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
    // 007 T525: the name dialog of a quick entry saved from its snackbar; the save's Undo is in the change bar.
    quickSave?.let { kcal ->
        QuickSaveDialog(onSave = { name ->
            quickSave = null
            viewModel.saveQuick(name, kcal)
        }, onDismiss = { quickSave = null })
    }
    // 011 A-10 / D11-05: the quick save to My foods is journaled; its one Undo is the change bar's (no snackbar).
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
