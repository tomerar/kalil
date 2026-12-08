package app.kalil.ui.food

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import app.kalil.ui.components.dayShift
import app.kalil.ui.components.staggerIn
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.text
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
import app.kalil.ui.today.slotName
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
    val food = rememberFoodCapture(viewModel, onCapture, onCravingOpen, onOpenCoach)
    FoodDayScreen(
        state = state,
        onPreviousDay = viewModel::previousDay,
        onNextDay = viewModel::nextDay,
        onToday = viewModel::toToday,
        onOpenChanges = { onOpenChanges(state.day) },
        onOpenCalendar = { calendarSheet = true },
        onCapture = food.capture,
        onCaptureOnDay = onCaptureOnDay,
        onAddToDay = onAddToDay,
        onOpenEntry = { e -> if (e.needsReview) onOpenReview(e.id) else editor.open(e.id) },
        onOpenItem = { e, item -> editor.open(e.id, item) },
        onDeleteEntry = { viewModel.deleteEntry(it) },
        onCloseDay = { closeDaySheet = state.day },
        onReopenDay = viewModel::reopenDay,
        onCraving = food.openCraving,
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
            val emptyBand = emptyBand(state, locked)
            // 014 T683 (ux §2 motion, question #29): the meals stagger in on Food's first open in the session; a day
            // change slides the day's content in from the side of the swipe. Reduce motion: neither.
            val entrance = app.kalil.ui.components.rememberEntrance("food")
            val shift = app.kalil.ui.components.rememberDayShift(state.dayOffset)
            LazyColumn(
                modifier = Modifier.padding(
                    top = with(density) { sel.bars.first.toDp() },
                    bottom = with(density) { sel.bars.second.toDp() },
                ),
                state = listState,
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 014 FR-V12 (D-104): one bubble per screen — the empty day's own bubble wins over the header's.
                item(key = "top") { FoodTopBar(state, onOpenChanges, onOpenCalendar, bubble = emptyBand == null) }
                item(key = "day") { FoodDaySummary(state, onPreviousDay, onNextDay) }
                if (locked) {
                    item(key = "locked") {
                        Box(Modifier.dayShift(shift)) { DayLockedLine(onReopenDay) }
                    }
                }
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
                itemsIndexed(state.meals, key = { _, it -> it.slot.name }) { index, section ->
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
                    // 014 T673 (FR-V21): each meal on the day's timeline — logged, now, later (a tap = Add for it).
                    val kind = timelineKind(section, locked, past, ahead, rows.selecting)
                    MealTimeline(
                        time = section.startMin?.let { hhmm(it) }.orEmpty(),
                        kind = kind,
                        onLaterTap = { capture(CaptureMethod.FAVORITE, section.slot) }.takeIf { !ahead && !selecting },
                        laterLabel = stringResource(R.string.add_to_meal_cd, stringResource(slotName(section.slot))),
                        modifier = Modifier.staggerIn(entrance, index).dayShift(shift),
                    ) {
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
                }
                // 014 T680 (FR-V41, supersedes 013 A-3 E7): a day with nothing logged — the band's page after the
                // meals (every meal keeps its 1.9.3 taps), 48 dp clear of the kcal above and below.
                emptyBand?.let { band ->
                    item(key = "empty_bubble") {
                        EmptyDayPage(
                            band,
                            emptyActions(state, capture, entryActions, onCloseDay),
                            Modifier.padding(vertical = 48.dp).dayShift(shift),
                        )
                    }
                }
                // D-94: a closed day says so once, on top (the locked line); the footer is for closing.
                if (!ahead && !locked) {
                    item(key = "footer") {
                        Box(Modifier.dayShift(shift)) { DayFooter(state, onCloseDay, onReopenDay) }
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)) { data ->
                if (data.visuals is QuickSnackVisuals) {
                    QuickSnackbar(
                        data,
                    )
                } else {
                    androidx.compose.material3.Snackbar(data)
                }
            }
            if (selecting) SelectionBars(sel, state, selection, allSelected, entryActions)
        }
    }
    // 014 T664 (FR-V11, D-109): the frame's „+“ captures for the day on screen; none on a day ahead (FT3-05), a closed
    // day (F-D94) or while selecting. Long-press = Claude (D-68, D-71).
    app.kalil.ui.components.FrameFab(
        app.kalil.ui.navigation.TopLevelDestination.FOOD,
        capture.takeIf { !selecting && !ahead && !locked },
    )
}

/**
 * 014 T680 (FR-V41, A-16): the empty page's band — nothing logged, not closed (D-94), no day state, not a day ahead;
 * the header bubble's clock ([app.kalil.ui.components.LocalBubbleClock]: 12:30 in previews and screen tests).
 */
@Composable
private fun emptyBand(state: TodayUiState, locked: Boolean): app.kalil.core.brand.EmptyBand? {
    if (locked || state.meals.any { it.entries.isNotEmpty() }) return null
    val c = app.kalil.ui.components.LocalBubbleClock.current
    return app.kalil.core.brand.EmptyDay.of(
        c.minuteOfDay,
        c.dayStartHour,
        c.closeDayMinute,
        state.dayOffset,
        hasState = state.dayState != null,
    )
}

/**
 * A-24: the empty page's actions are the existing doors — the now card's „צלם לאחר כך“ (Claude's photo where the
 * D-71 capture is not wired), T406 "כמו אתמול" for BREAKFAST (one journaled COPY group), Add, and the close-day sheet.
 */
private fun emptyActions(
    state: TodayUiState,
    capture: (CaptureMethod, MealSlot?) -> Unit,
    actions: TodayEntryActions,
    onCloseDay: () -> Unit,
): EmptyDayActions {
    val now = state.meals.firstOrNull { it.state == app.kalil.core.today.SlotState.NOW }?.slot
    val breakfast = state.meals.firstOrNull { it.slot == MealSlot.BREAKFAST }
    return EmptyDayActions(
        onSnap = {
            actions.onSnapNow?.invoke(now ?: MealSlot.OTHER) ?: capture(CaptureMethod.CLAUDE, now)
        },
        onLikeYesterday = { actions.onSameAsYesterday(MealSlot.BREAKFAST) }
            .takeIf { state.dayOffset == 0 && breakfast?.yesterdayIds.orEmpty().isNotEmpty() },
        onAdd = { capture(CaptureMethod.FAVORITE, now) },
        onRough = onCloseDay,
    )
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

/**
 * 014 T665 (FR-V12, D-104): Food's `ScreenHeader` — the HEADER bubble (the band, companion FOOD), „אוכל“, 🕒 and 📅.
 * FR-V12 asks 24 dp before the day summary; at 24 the bubble sat 40 dp from its kcal, so the gap is 36 (24 here + the
 * list's 12) and the bubble stays ≥ 48 dp from the day's kcal (SC-B3 wins).
 */
@Composable
private fun FoodTopBar(
    state: TodayUiState,
    onOpenChanges: () -> Unit,
    onOpenCalendar: () -> Unit,
    bubble: Boolean,
) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    // ux §2: the header's date — „יום שבת · 7.11“ (the day on screen).
    val date = runCatching {
        LocalDate.parse(state.day).format(java.time.format.DateTimeFormatter.ofPattern("EEEE · d.M", locale))
    }.getOrNull()
    app.kalil.ui.components.ScreenHeader(
        title = stringResource(R.string.food_title),
        bubble = app.kalil.ui.components.tabBubble(app.kalil.ui.components.BubbleKind.FOOD).takeIf { bubble },
        modifier = Modifier.padding(bottom = 24.dp),
        subtitle = date?.let { d ->
            {
                Text(
                    app.kalil.ui.components.isolate(d),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    ) {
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

/**
 * 014 T673 (FR-V21, ux §2): the day summary — „1,130“ (20/800, the food text tone) „מתוך 1,950 קק״ל“, the day with
 * ‹ › (48 each) at the end, and an 8 dp macro bar by grams (protein · carbs · fat, 2 dp gaps). A horizontal swipe on
 * the card changes the day (FR-H21, P5: so do the arrows); rows never react to a sideways gesture (FR-H50). TalkBack
 * reads one sentence for the numbers („היום · 1,130 קק״ל“, then the target) and the bar's grams; the arrows are their
 * own buttons. In Sick / Break (and with no target) the target is left out, as on Today.
 */
@Composable
internal fun FoodDaySummary(state: TodayUiState, onPreviousDay: () -> Unit, onNextDay: () -> Unit) {
    val canBack = state.dayOffset < app.kalil.ui.today.TodayViewModel.MAX_DAYS_BACK
    val canForward = state.dayOffset > -app.kalil.core.food.CopyPlan.MAX_DAYS_AHEAD
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val back by rememberUpdatedState(onPreviousDay.takeIf { canBack })
    val forward by rememberUpdatedState(onNextDay.takeIf { canForward })
    val eaten = formatNumber(state.energy.eatenKcal)
    val resting = state.lifeMode == app.kalil.core.layout.LifeMode.SICK ||
        state.lifeMode == app.kalil.core.layout.LifeMode.BREAK
    val target = state.energy.targetKcal.takeIf { it > 0 && !resting }
    val ofTarget = target?.let { stringResource(R.string.food_day_of, formatNumber(it)) }
    val day = dayLabel(state)
    val spoken = stringResource(R.string.food_day_total, day, eaten)
    val counted = state.meals.flatMap { it.entries }.filter { !it.needsReview }
    val totals = stringResource(
        R.string.food_totals,
        eaten,
        formatNumber(state.proteinG),
        formatNumber(counted.sumOf { it.carbsG }),
        formatNumber(counted.sumOf { it.fatG }),
    )
    Surface(
        shape = app.kalil.ui.theme.CardShape,
        color = app.kalil.ui.components.raisedSurface(),
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 16.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(DAY_HEADER_TAG)
                    .pointerInput(rtl) {
                        var dx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dx = 0f },
                            onDragEnd = {
                                // Toward the end (right in LTR, left in RTL) = the day before, like ‹ at the start.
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
                androidx.compose.foundation.layout.FlowRow(
                    Modifier.weight(1f).clearAndSetSemantics {
                        text = androidx.compose.ui.text.AnnotatedString(spoken)
                        ofTarget?.let { contentDescription = "$spoken, $it" }
                    },
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        app.kalil.ui.components.isolate(eaten),
                        style = app.kalil.ui.theme.KalilTheme.type.cardTitle.copy(
                            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                        ),
                        color = app.kalil.ui.theme.KalilTheme.area.food.text,
                        modifier = Modifier.padding(end = 6.dp).align(Alignment.CenterVertically),
                    )
                    Text(
                        ofTarget ?: stringResource(R.string.unit_kcal),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
                IconButton(onClick = onPreviousDay, enabled = canBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.day_prev),
                    )
                }
                Text(
                    day,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics {},
                )
                IconButton(onClick = onNextDay, enabled = canForward) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.day_next),
                    )
                }
            }
            MacroBar(state.proteinG, counted.sumOf { it.carbsG }, counted.sumOf { it.fatG }, totals)
        }
    }
}

/** The day's grams as three parts (protein · carbs · fat) of one 8 dp bar, 2 dp apart; empty = the track only. */
@Composable
private fun MacroBar(protein: Int, carbs: Int, fat: Int, spoken: String) {
    val data = app.kalil.ui.theme.KalilTheme.data
    val track = app.kalil.ui.theme.KalilTheme.area.food.track
    val parts = listOf(protein to data.protein, carbs to data.carbs, fat to data.fat).filter { it.first > 0 }
    Row(
        Modifier.padding(end = 12.dp).fillMaxWidth().height(8.dp).testTag(MACRO_BAR_TAG)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (parts.isEmpty()) {
            Box(Modifier.fillMaxSize().background(track, androidx.compose.foundation.shape.CircleShape))
        } else {
            parts.forEach { (grams, color) ->
                Box(
                    Modifier.weight(grams.toFloat()).fillMaxSize()
                        .background(color, androidx.compose.foundation.shape.CircleShape),
                )
            }
        }
    }
}

const val MACRO_BAR_TAG = "food_macro_bar"

/** The top bar and the day summary come before the meals (the scroll-to-entry index). */
private const val HEADER_ITEMS = 2
private const val SWIPE_PX = 120f
const val DAY_HEADER_TAG = "food_day_header"
