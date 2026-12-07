package app.kalil.ui.food

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.model.MealSlot
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.components.formatNumber
import app.kalil.ui.today.DayFooter
import app.kalil.ui.today.EntryUi
import app.kalil.ui.today.QuickSnackVisuals
import app.kalil.ui.today.QuickSnackbar
import app.kalil.ui.today.TodayEntryActions
import app.kalil.ui.today.TodayUiState
import app.kalil.ui.today.TodayViewModel
import app.kalil.ui.today.UsualChipsActions
import app.kalil.ui.today.entryActions
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 011 T608 (FR-H20…H23, ux-flows §3): the Food area — the day's full food diary, where food is edited. It shows the
 * day Today shows (one [app.kalil.ui.today.SelectedDay]) through the same view model, so every meal function keeps
 * its 1.8 behaviour; only the place changed (P14).
 */
@Composable
fun FoodDayRoute(
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
    onCaptureOnDay: (CaptureMethod, MealSlot?, String) -> Unit,
    onAddToDay: (String, MealSlot?) -> Unit,
    /** A meal waiting for review (a photo, a Claude proposal) opens the review screen. */
    onOpenReview: (String) -> Unit,
    /** 🕒: the changes sheet, filtered to Food on this day. */
    onOpenChanges: (String) -> Unit,
    onOpenCoach: () -> Unit = {},
    onCravingOpen: () -> Unit = {},
    /** Review › "Enter manually" and the change bar's „פתח“ open this meal's editor here. */
    editRequest: String? = null,
    onEditRequestHandled: () -> Unit = {},
    /** 012 T630 (FR-W63): the entries Add food's flow added — tinted for 2 s once, then handled. */
    highlightRequest: List<String>? = null,
    onHighlightHandled: () -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val editor = EntryEditorHost(snackbar, editRequest, onEditRequestHandled)
    val focus = EntryEvents(viewModel, snackbar)
    LaunchedEffect(highlightRequest) {
        highlightRequest?.let {
            if (it.isNotEmpty()) focus.show(it.toSet())
            onHighlightHandled()
        }
    }
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val allSelected by viewModel.allPicked.collectAsStateWithLifecycle()
    val usualChips by viewModel.usualChips.collectAsStateWithLifecycle()
    androidx.lifecycle.compose.LifecycleResumeEffect(state.loading, state.dayOffset) {
        if (!state.loading) viewModel.refreshUsualChips()
        onPauseOrDispose {}
    }
    val hebrewNow = app.kalil.i18n.AppLanguage.fromTag(
        androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language,
    ) == app.kalil.i18n.AppLanguage.HEBREW
    LaunchedEffect(hebrewNow) { viewModel.setHebrew(hebrewNow) }
    val snapNow = app.kalil.ui.closeday.rememberSnapNow(viewModel::snapNow)
    var calendarSheet by rememberSaveable { mutableStateOf(false) }
    var closeDaySheet by rememberSaveable { mutableStateOf<String?>(null) }
    var snackSheet by rememberSaveable { mutableStateOf(false) }
    var snacks by remember { mutableStateOf(emptyList<app.kalil.data.entity.LibraryFoodEntity>()) }
    LaunchedEffect(snackSheet) { if (snackSheet) snacks = viewModel.plannedSnacks() }
    // F1-36a
    var pendingCapture by rememberSaveable(stateSaver = app.kalil.ui.today.PendingCaptureSaver) {
        mutableStateOf<Pair<CaptureMethod, MealSlot?>?>(null)
    }
    val scope = rememberCoroutineScope()
    FoodDayScreen(
        state = state,
        onPreviousDay = viewModel::previousDay,
        onNextDay = viewModel::nextDay,
        onToday = viewModel::toToday,
        onOpenChanges = { onOpenChanges(state.day) },
        onOpenCalendar = { calendarSheet = true },
        onCapture = { method, slot ->
            if (method == CaptureMethod.SNACK) { // the sheet's „בא לי לנשנש“: the craving flow, as on 1.8 Today
                onCravingOpen()
                snackSheet = true
                return@FoodDayScreen
            }
            if (method in AREA_CAPTURES) return@FoodDayScreen onCapture(method, slot) // never a break-fast question
            // Food inside a fast → ask first (US4 #5); never under the floor (FR-035).
            scope.launch {
                if (viewModel.shouldConfirmBreakFast()) pendingCapture = method to slot else onCapture(method, slot)
            }
        },
        onCaptureOnDay = onCaptureOnDay,
        onAddToDay = onAddToDay,
        onOpenEntry = { e -> if (e.needsReview) onOpenReview(e.id) else editor.open(e.id) },
        onOpenItem = { e, item -> editor.open(e.id, item) },
        onDeleteEntry = { viewModel.deleteEntry(it) },
        onCloseDay = { closeDaySheet = state.day },
        onReopenDay = viewModel::reopenDay,
        onCraving = {
            onCravingOpen()
            snackSheet = true
        },
        entryActions = remember(viewModel, snapNow) { viewModel.entryActions(snapNow::launch) },
        usual = UsualChipsActions(usualChips, viewModel::logUsualChip) { viewModel.dismissUsualChip(it) },
        selection = selection,
        allSelected = allSelected,
        focusEntryId = focus.scrollTo,
        onFocused = focus::scrolled,
        highlightIds = focus.highlight,
        snackbar = snackbar,
    )
    if (calendarSheet) app.kalil.ui.diary.PastDaysRoute(onDismiss = { calendarSheet = false })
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
    closeDaySheet?.let { day ->
        app.kalil.ui.closeday.CloseDayRoute(
            day,
            onDismiss = { closeDaySheet = null },
            onDetails = { slot, d ->
                closeDaySheet = null
                if (d == state.day && state.dayOffset == 0) {
                    onCapture(CaptureMethod.FAVORITE, slot)
                } else {
                    onCaptureOnDay(CaptureMethod.FAVORITE, slot, d)
                }
            },
            onOpenPhoto = { id ->
                closeDaySheet = null
                onOpenReview(id)
            },
            round = { d -> app.kalil.ui.closeday.ClaudeRoundRow(d.day, d.pending) },
        )
    }
}

/** The Food area's stateless screen (previews, screenshots and the UI tests render it with the real view model). */
@Composable
fun FoodDayScreen(
    state: TodayUiState,
    onPreviousDay: () -> Unit = {},
    onNextDay: () -> Unit = {},
    onToday: () -> Unit = {},
    onOpenChanges: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onCapture: (CaptureMethod, MealSlot?) -> Unit = { _, _ -> },
    onCaptureOnDay: (CaptureMethod, MealSlot?, String) -> Unit = { _, _, _ -> },
    onAddToDay: (String, MealSlot?) -> Unit = { _, _ -> },
    onOpenEntry: (EntryUi) -> Unit = {},
    /** 012 T629 (FR-W51): an item row of a multi-item meal — that item's editor (default: the meal's). */
    onOpenItem: (EntryUi, String) -> Unit = { e, _ -> onOpenEntry(e) },
    /** The row's ⋮ › „מחק“ and the TalkBack action (FR-H50: never a gesture). */
    onDeleteEntry: (String) -> Unit = {},
    onCloseDay: () -> Unit = {},
    onReopenDay: () -> Unit = {},
    onCraving: () -> Unit = {},
    entryActions: TodayEntryActions = TodayEntryActions(),
    usual: UsualChipsActions = UsualChipsActions(),
    selection: Set<String> = emptySet(),
    allSelected: Boolean = false,
    focusEntryId: String? = null,
    onFocused: () -> Unit = {},
    highlightIds: Set<String> = emptySet(),
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val past = state.dayOffset > 0
    val ahead = state.dayOffset < 0
    val locked = state.dayComplete && !ahead // D-94
    // Water is not in Food: the sheet's „שתייה“ opens the Water area (T610; the app maps it).
    val capture = rememberDayCapture(
        state,
        onCapture,
        onCaptureOnDay,
        onAddToDay,
        onToday,
        { onCapture(CaptureMethod.WATER, null) },
    )
    val sel = rememberMealSelection(state, selection, entryActions)
    val selecting = selection.isNotEmpty()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box {
            val listState = rememberLazyListState()
            val reducedMotion = app.kalil.ui.theme.rememberReduceMotion()
            LaunchedEffect(focusEntryId, state.meals) {
                val meal = state.meals.indexOfFirst { m -> m.entries.any { it.id == focusEntryId } }
                if (focusEntryId != null && meal >= 0) {
                    val index = HEADER_ITEMS + meal
                    if (reducedMotion) listState.scrollToItem(index) else listState.animateScrollToItem(index)
                    onFocused()
                }
            }
            val density = androidx.compose.ui.platform.LocalDensity.current
            LazyColumn(
                modifier = Modifier.padding(
                    top = with(density) { sel.bars.first.toDp() },
                    bottom = with(density) { sel.bars.second.toDp() },
                ),
                state = listState,
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "top") { FoodTopBar(onOpenChanges, onOpenCalendar) }
                item(key = "day") { DayHeader(state, onPreviousDay, onNextDay) }
                if (locked) item(key = "locked") { DayLockedLine(onReopenDay) }
                val rows = MealRows(
                    onOpenEntry,
                    onDeleteEntry,
                    { sel.picker = it },
                    entryActions,
                    selection,
                    sameAsToday = ahead,
                    onReopen = onReopenDay,
                    copyToToday = if (past) ({ ids, slot -> copyIdsToToday(state, ids, slot, entryActions) }) else null,
                    onOpenItem = onOpenItem,
                )
                items(state.meals, key = { it.slot.name }) { section ->
                    val craving = section.slot == MealSlot.SNACK && state.cravingChip && state.dayOffset == 0
                    // 006 T506 (A-11, R36): the rule is applied as the list draws (the chips are from the last resume).
                    val chips = usual.ui?.takeIf {
                        it.slot == section.slot &&
                            app.kalil.core.today.TodayRules.usualChips(
                                section.slot,
                                section.state,
                                state.dayOffset,
                                state.cravingChip,
                                state.fasting,
                                rows.selecting,
                                state.lifeMode,
                            )
                    }?.chips.orEmpty()
                    Meal(
                        section,
                        capture,
                        rows,
                        onCraving.takeIf { craving },
                        pastDay = past,
                        highlightIds = highlightIds,
                        aheadDay = ahead,
                        usual = usual.copy(ui = usual.ui?.copy(chips = chips)),
                        onCopyToToday = copyToToday(state, section, entryActions).takeIf { past },
                        locked = locked,
                    )
                }
                // 013 A-3 (E7): a day with nothing logged — FOOD after the meals,
                // 48 dp clear of the kcal above and below.
                if (state.meals.all { it.entries.isEmpty() }) {
                    item(key = "empty_bubble") {
                        Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                            app.kalil.ui.components.KalilBubble(
                                app.kalil.ui.components.BubbleKind.FOOD,
                                app.kalil.ui.components.BubbleSize.MEDIUM,
                            )
                        }
                    }
                }
                item(key = "totals") { DayTotals(state) }
                // D-94: a closed day says so once, on top (the locked line); the footer is for closing.
                if (!ahead && !locked) {
                    item(key = "footer") { DayFooter(state, onCloseDay, onReopenDay, fabLane = !selecting) }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp)) { data ->
                if (data.visuals is QuickSnackVisuals) {
                    QuickSnackbar(
                        data,
                    )
                } else {
                    androidx.compose.material3.Snackbar(data)
                }
            }
            if (selecting) {
                SelectionBars(sel, state, selection, allSelected, entryActions)
            } else if (!ahead && !locked) {
                CaptureFab(capture) // FR-H05: the only FAB in the app; long-press = Claude (D-68, D-71)
            }
        }
    }
}

/**
 * D-94 (T612a): „היום סגור ✓ · פתח מחדש“ in place of „+ הוסף“ — one tap reopens (journaled, revertible in the bar).
 * TalkBack reads the line and the button as one action.
 */
@Composable
internal fun DayLockedLine(onReopen: () -> Unit) {
    val cd = stringResource(R.string.day_locked_cd)
    androidx.compose.material3.Surface(
        onClick = onReopen,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .testTag(DAY_LOCKED_TAG)
            .clearAndSetSemantics {
                contentDescription = cd
                role = Role.Button
            },
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.day_locked_line),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(R.string.close_day_reopen),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

const val DAY_LOCKED_TAG = "day_locked"

/** ux §13.6: the meal's live entries copied into the same meal today (journaled as one COPY group). */
private fun copyToToday(
    state: TodayUiState,
    section: app.kalil.ui.today.MealSectionUi,
    actions: TodayEntryActions,
): () -> Unit = {
    copyIdsToToday(state, section.entries.filter { !it.needsReview }.map { it.id }, section.slot, actions)
}

/** „העתק להיום“: [ids] into the same meal today (journaled COPY). */
private fun copyIdsToToday(state: TodayUiState, ids: List<String>, slot: MealSlot, actions: TodayEntryActions) {
    val today = runCatching { LocalDate.parse(state.day).plusDays(state.dayOffset.toLong()) }.getOrNull()
    if (today != null && ids.isNotEmpty()) actions.onMoveCopy(ids, true, listOf(today), slot)
}

@Composable
private fun FoodTopBar(onOpenChanges: () -> Unit, onOpenCalendar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.food_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        IconButton(onClick = onOpenChanges) {
            Icon(Icons.Rounded.History, contentDescription = stringResource(R.string.food_changes))
        }
        IconButton(onClick = onOpenCalendar) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = stringResource(R.string.food_calendar))
        }
    }
}

/**
 * „‹ אתמול   היום · 1,030 קק״ל   ›“ — the day switch. A horizontal swipe changes the day **on this header only**
 * (FR-H21): rows never react to a sideways gesture (FR-H50). The swipe follows the arrows' direction in RTL too.
 */
@Composable
internal fun DayHeader(
    state: TodayUiState,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    /** Food shows the day's kcal; another area (Water) shows the day only. */
    withKcal: Boolean = true,
) {
    val canBack = state.dayOffset < app.kalil.ui.today.TodayViewModel.MAX_DAYS_BACK
    val canForward = state.dayOffset > -app.kalil.core.food.CopyPlan.MAX_DAYS_AHEAD
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val back by rememberUpdatedState(onPreviousDay.takeIf { canBack })
    val forward by rememberUpdatedState(onNextDay.takeIf { canForward })
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(DAY_HEADER_TAG)
            .pointerInput(rtl) {
                var dx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dx = 0f },
                    onDragEnd = {
                        // Toward the end (right in LTR, left in RTL) = the day before, like the ‹ arrow at the start.
                        val toEnd = if (rtl) -dx else dx
                        if (toEnd > SWIPE_PX) {
                            back?.invoke()
                        } else if (toEnd < -SWIPE_PX) {
                            forward?.invoke()
                        }
                    },
                ) { _, amount -> dx += amount }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPreviousDay, enabled = canBack) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.day_prev))
        }
        Text(
            if (withKcal) {
                stringResource(R.string.food_day_total, dayLabel(state), formatNumber(state.energy.eatenKcal))
            } else {
                dayLabel(state)
            },
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        IconButton(onClick = onNextDay, enabled = canForward) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.day_next))
        }
    }
}

@Composable
private fun dayLabel(state: TodayUiState): String = when (state.dayOffset) {
    0 -> stringResource(R.string.day_label_today)
    1 -> stringResource(R.string.day_label_yesterday)
    else -> runCatching { LocalDate.parse(state.day) }.getOrNull()?.let { app.kalil.ui.components.mediumDate(it) }
        .orEmpty()
}

/** ux §3.1: the day's totals (counted entries; a photo waiting for details is 0 until finished, D-75). */
@Composable
private fun DayTotals(state: TodayUiState) {
    val counted = state.meals.flatMap { it.entries }.filter { !it.needsReview }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(
            stringResource(
                R.string.food_totals,
                formatNumber(state.energy.eatenKcal),
                formatNumber(state.proteinG),
                formatNumber(counted.sumOf { it.carbsG }),
                formatNumber(counted.sumOf { it.fatG }),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The top bar and the day header come before the meals (the scroll-to-entry index). */
private const val HEADER_ITEMS = 2
private const val SWIPE_PX = 120f
const val DAY_HEADER_TAG = "food_day_header"

/** Captures that are not food: they open their area, with no break-fast question. */
private val AREA_CAPTURES = setOf(CaptureMethod.WATER, CaptureMethod.WEIGHT, CaptureMethod.WORKOUT)
