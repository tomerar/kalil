package app.kalil.ui.food

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.core.model.MealSlot
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.today.DeleteAllDialog
import app.kalil.ui.today.MoveCopyDialog
import app.kalil.ui.today.MoveCopyRequest
import app.kalil.ui.today.SaveMealDialog
import app.kalil.ui.today.SelectionBottomBar
import app.kalil.ui.today.SelectionTopBar
import app.kalil.ui.today.TodayEntryActions
import app.kalil.ui.today.TodayUiState
import app.kalil.ui.today.targetDays
import kotlinx.coroutines.launch
import java.time.LocalDate

/*
 * 011 T608: the meal list's selection mode (004 T405), its ⋮ Move/Copy picker (T404/T406) and the capture routing of
 * the day on screen (T408), moved out of Today so the Food area uses the same code.
 */

/** The selection mode's dialogs and bar heights for one meal list. */
@Stable
class MealSelection {
    /** The ⋮ / selection Move or Copy picker; null = closed. */
    var picker by mutableStateOf<MoveCopyRequest?>(null)

    /** T405: the contextual bars' heights (px), top to bottom; 0 when not selecting. */
    var bars by mutableStateOf(0 to 0)
    internal var confirmDeleteAll by mutableStateOf(false)
    internal var saveMeal by mutableStateOf<String?>(null)
}

/** The picker and the selection dialogs (shown over the list); Back leaves selection mode first (G22). */
@Composable
fun rememberMealSelection(
    state: TodayUiState,
    selection: Set<String>,
    entryActions: TodayEntryActions,
): MealSelection {
    val sel = remember { MealSelection() }
    sel.picker?.takeIf { state.day.isNotEmpty() }?.let { request ->
        val shown = LocalDate.parse(state.day)
        val today = shown.plusDays(state.dayOffset.toLong())
        MoveCopyDialog(
            request,
            days = targetDays(shown, today),
            today = today,
            onPick = { days, slot ->
                sel.picker = null
                entryActions.onMoveCopy(request.ids, request.copy, days, slot)
            },
            onDismiss = { sel.picker = null },
            shown = shown,
        )
    }
    val selecting = selection.isNotEmpty()
    if (!selecting && sel.bars != (0 to 0)) sel.bars = 0 to 0
    androidx.activity.compose.BackHandler(enabled = selecting) { entryActions.onClearSelection() }
    if (sel.confirmDeleteAll && selecting) {
        // D4-06: the dialog counts food items, as the bar after it does.
        DeleteAllDialog(selectedItemCount(state, selection), onDelete = {
            sel.confirmDeleteAll = false
            entryActions.onDeleteSelected()
        }, onKeep = { sel.confirmDeleteAll = false })
    }
    sel.saveMeal?.let { name ->
        SaveMealDialog(name, onSave = {
            sel.saveMeal = null
            entryActions.onSaveSelected(it)
        }, onDismiss = { sel.saveMeal = null })
    }
    return sel
}

/** The selection mode's top and bottom bars over the list. */
@Composable
fun BoxScope.SelectionBars(
    sel: MealSelection,
    state: TodayUiState,
    selection: Set<String>,
    allSelected: Boolean,
    entryActions: TodayEntryActions,
) {
    SelectionTopBar(
        selection.size,
        onClose = entryActions.onClearSelection,
        onSelectAll = entryActions.onSelectAll,
        modifier = Modifier.align(Alignment.TopCenter).onSizeChanged { sel.bars = it.height to sel.bars.second },
    )
    val slots = state.meals.filter { m ->
        m.entries.any { e -> e.knownIds.any { it in selection } }
    }
        .map { it.slot }.toSet()
    SelectionBottomBar(
        onMove = { sel.picker = MoveCopyRequest(selection.toList(), copy = false, slots) },
        onCopy = { sel.picker = MoveCopyRequest(selection.toList(), copy = true, slots) },
        onDelete = {
            if (allSelected && selection.size > 1) sel.confirmDeleteAll = true else entryActions.onDeleteSelected()
        },
        onSaveMeal = {
            sel.saveMeal = state.meals.flatMap { it.entries }.flatMap { e ->
                if (e.id in selection) listOf(e.name) else e.items.filter { it.id in selection }.map { it.name }
            }.joinToString(" + ").take(SAVED_NAME_CHARS)
        },
        modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { sel.bars = sel.bars.first to it.height },
    )
}

/**
 * D4-06: the food items a selection holds — a selected meal counts its items, an item row (012 T629) itself; never
 * fewer than the rows selected.
 */
internal fun selectedItemCount(state: TodayUiState, selection: Set<String>): Int =
    state.meals.flatMap { it.entries }.sumOf { e ->
        if (e.id in selection) e.itemCount else e.items.count { it.id in selection }
    }.coerceAtLeast(selection.size)

/**
 * 014 T664 (A-18): the „+“ of Progress and More is for today — today's state when the shared view model shows today
 * (so a closed today asks first, D-94), else that state moved to today with no day state (the writer still asks).
 */
internal fun todayState(state: TodayUiState): TodayUiState =
    if (state.dayOffset == 0) state else state.copy(dayOffset = 0, dayState = null)

/** A tab's food capture: [capture] for the „+“ and the sheets, [openCraving] for „בא לי לנשנש“ from a chip. */
class FoodCapture(val capture: (CaptureMethod, MealSlot?) -> Unit, val openCraving: () -> Unit)

/**
 * How Food (and, through the frame's „+“, Progress and More — 014 T664, A-18) turn a capture into its screen: the
 * sheet's „בא לי לנשנש“ opens the craving flow (as on 1.8 Today); food inside a fast asks first (US4 #5); water,
 * weight and a workout open their areas with no break-fast question. Draws the craving sheet and the question.
 */
@Composable
fun rememberFoodCapture(
    viewModel: app.kalil.ui.today.TodayViewModel,
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
    onCravingOpen: () -> Unit,
    onOpenCoach: () -> Unit,
): FoodCapture {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var snackSheet by rememberSaveable { mutableStateOf(false) }
    var snacks by remember { mutableStateOf(emptyList<app.kalil.data.entity.LibraryFoodEntity>()) }
    LaunchedEffect(snackSheet) { if (snackSheet) snacks = viewModel.plannedSnacks() }
    // F1-36a
    var pendingCapture by rememberSaveable(stateSaver = app.kalil.ui.today.PendingCaptureSaver) {
        mutableStateOf<Pair<CaptureMethod, MealSlot?>?>(null)
    }
    val scope = rememberCoroutineScope()
    if (snackSheet) {
        CravingSheet(
            viewModel,
            state.energy.remainingKcal,
            snacks,
            onClose = { snackSheet = false },
            onLogOther = { onCapture(CaptureMethod.FAVORITE, MealSlot.SNACK) },
            onAskCoach = onOpenCoach,
        )
    }
    pendingCapture?.let { (method, slot) ->
        app.kalil.ui.today.BreakFastDialog(
            onConfirm = {
                pendingCapture = null
                onCapture(method, slot)
            },
            onDismiss = { pendingCapture = null },
        )
    }
    val openCraving = {
        onCravingOpen()
        snackSheet = true
    }
    return FoodCapture(
        capture = { method, slot ->
            when (method) {
                CaptureMethod.SNACK -> openCraving()
                in AREA_CAPTURES -> onCapture(method, slot) // never a break-fast question
                // Food inside a fast → ask first (US4 #5); never under the floor (FR-035).
                else -> scope.launch {
                    if (viewModel.shouldConfirmBreakFast()) pendingCapture = method to slot else onCapture(method, slot)
                }
            }
        },
        openCraving = openCraving,
    )
}

/** Captures that are not food: they open their area, with no break-fast question. */
private val AREA_CAPTURES = setOf(CaptureMethod.WATER, CaptureMethod.WEIGHT, CaptureMethod.WORKOUT)

/**
 * 003 review H2 / re-audit R-01 / T408: where a capture lands for the day on screen. On an earlier day food goes to
 * that day (Claude, paste, recents, barcode on it; manual entry for it); water opens the drinks; a day ahead logs on
 * today (CR-07). D-94 (T612a): food for a closed day asks „היום סגור. לפתוח ולהוסיף?“ first (water, weight, movement
 * don't). F1-19 (H2-4): the closed-day ask is keyed by what was tapped, so after a rotation the screen showing then
 * opens it (never a lambda of the screen that went away).
 */
@Composable
fun rememberDayCapture(
    state: TodayUiState,
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
    onCaptureOnDay: (CaptureMethod, MealSlot?, String) -> Unit,
    onAddToDay: (String, MealSlot?) -> Unit,
    onToday: () -> Unit,
    onOpenWater: () -> Unit,
): (CaptureMethod, MealSlot?) -> Unit {
    val open = openCapture(state, onCapture, onCaptureOnDay, onAddToDay, onToday, onOpenWater)
    val ask = app.kalil.ui.daylock.rememberDayLockAsk(CAPTURE_ASK) { key ->
        app.kalil.ui.add.CaptureKey.decode(key)?.let { (method, slot) -> open(method, slot) }
    }
    return gated(state, open) { method, slot -> ask(state.day, app.kalil.ui.add.CaptureKey.encode(method, slot)) }
}

internal fun gated(
    state: TodayUiState,
    open: (CaptureMethod, MealSlot?) -> Unit,
    ask: (CaptureMethod, MealSlot?) -> Unit,
): (CaptureMethod, MealSlot?) -> Unit {
    if (!state.dayComplete || state.dayOffset < 0) return open
    return { method, slot -> if (method in UNLOCKED) open(method, slot) else ask(method, slot) }
}

private const val CAPTURE_ASK = "capture"

/** Water, weight and movement stay open on a closed day (D-94). */
private val UNLOCKED = setOf(CaptureMethod.WATER, CaptureMethod.WEIGHT, CaptureMethod.WORKOUT)

internal fun openCapture(
    state: TodayUiState,
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
    onCaptureOnDay: (CaptureMethod, MealSlot?, String) -> Unit,
    onAddToDay: (String, MealSlot?) -> Unit,
    onToday: () -> Unit,
    onOpenWater: () -> Unit,
): (CaptureMethod, MealSlot?) -> Unit = if (state.dayOffset <= 0) {
    { method, slot ->
        if (state.dayOffset < 0) onToday()
        if (method == CaptureMethod.WATER) onOpenWater() else onCapture(method, slot)
    }
} else {
    { method, slot ->
        when (method) {
            CaptureMethod.WATER -> onOpenWater() // FT-01: the drinks sheet, which logs onto the day on screen
            in PAST_DAY_ON_DAY -> onCaptureOnDay(method, slot, state.day)
            in PAST_DAY_FOOD -> onAddToDay(state.day, slot) // the meal he tapped stays that meal (re-audit E-06)
            else -> {
                onToday()
                onCapture(method, slot)
            }
        }
    }
}

/** T405: the suggested name for "Save as meal" (the items' names joined) is cut here; he can edit it. */
private const val SAVED_NAME_CHARS = 60

private val PAST_DAY_FOOD = setOf(
    CaptureMethod.CLAUDE,
    CaptureMethod.PASTE,
    CaptureMethod.FAVORITE,
    CaptureMethod.BARCODE,
    CaptureMethod.MANUAL,
    CaptureMethod.SNACK,
)

/** T408 (L9): on an earlier day these ways log straight onto that day (the others open manual entry for it). */
private val PAST_DAY_ON_DAY = setOf(
    CaptureMethod.CLAUDE,
    CaptureMethod.PASTE,
    CaptureMethod.FAVORITE,
    CaptureMethod.BARCODE,
)
