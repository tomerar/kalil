package app.kalil.ui.add

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.food.roundKcal
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.checkTurn
import app.kalil.ui.components.formatNumber
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.showUndo
import app.kalil.ui.today.slotName

@Composable
fun AddFoodRoute(
    onBack: () -> Unit,
    /** 011 T609: each log (the screen stays open for the next item, FR-H30). */
    onLogged: () -> Unit,
    onMethod: (CaptureMethod, MealSlot?) -> Unit,
    onMyFoods: (MealSlot?) -> Unit = {},
    viewModel: AddFoodViewModel = hiltViewModel(),
    /** 007 FR-M05 / A-14: manual entry with the typed name (or kcal) and the meal. */
    onManual: (MealSlot?, String?, String?) -> Unit = { slot, _, _ -> onMethod(CaptureMethod.MANUAL, slot) },
    /** 011 T609: „סיום“ / Back — leaves the flow to where it started (every item is already saved). */
    onDone: () -> Unit = onBack,
    /** 012 T630 (FR-W63, A-11): „סיום“ / Back with the flow's entry ids — Food tints them for 2 s. */
    onFinish: (Set<String>) -> Unit = { onDone() },
    /** 012 T630 (FR-W60, A-32): a tray item to edit; null = the one entry editor sheet, hosted here. */
    onEditItem: ((app.kalil.core.food.MealTray.Item) -> Unit)? = null,
    /** 014 T674 (A-37): „צלם לאחר כך“ — the D-71 capture for the meal; null (another day's flow) = not offered. */
    onSnapLater: ((MealSlot?) -> Unit)? = null,
) {
    // F1-57 (BUG-091): a step opened from here is the flow's until the flow leaves the back stack (a tab switch keeps
    // this view model, but logs on the other tab are not the flow's) — RX1: KalilApp's one watch ends it.
    val step: (() -> Unit) -> Unit = { open ->
        viewModel.flow.stepOpened()
        open()
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val logged by viewModel.logged.collectAsStateWithLifecycle()
    LaunchedEffect(logged) { if (logged > 0) onLogged() }
    // FR-H33: „כמו אתמול“ keeps its one-step exit.
    val leave by viewModel.leave.collectAsStateWithLifecycle()
    LaunchedEffect(leave) { if (leave) onDone() }
    val tray by viewModel.flow.tray.collectAsStateWithLifecycle()
    var quickSave by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Double?>(null) }
    quickSave?.let { kcal ->
        app.kalil.ui.today.QuickSaveDialog(onSave = { name ->
            quickSave = null
            // F1-35b (H3-6): line 2 (its Undo) goes once the food is saved — a cancelled dialog leaves it as it was.
            viewModel.flow.clearLast()
            viewModel.saves.quick(name, kcal)
        }, onDismiss = { quickSave = null })
    }
    val clash by viewModel.saves.clash.collectAsStateWithLifecycle()
    clash?.let { c -> app.kalil.ui.library.SaveClashDialog(c.prompt, viewModel.saves::answer) }
    // 006 A-16: bank names (and the name a promoted food keeps) follow the language on screen.
    val hebrew = app.kalil.i18n.AppLanguage.fromTag(
        androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language,
    ) == app.kalil.i18n.AppLanguage.HEBREW
    LaunchedEffect(hebrew) { viewModel.setHebrew(hebrew) }
    // A-11: suggestions are recomputed when the screen resumes, never while it is visible.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.refreshUsual()
        onPauseOrDispose { }
    }
    val quickName = stringResource(R.string.quick_kcal_item)
    // 012 T630 (FR-W60, A-32): a tray item opens the one editor — the item's for a one-item entry, the meal's for more.
    val snackbar = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
    val editor = app.kalil.ui.food.EntryEditorHost(snackbar)
    val scan = { step { onMethod(CaptureMethod.BARCODE, state.slot) } }
    AddFoodScreen(
        state,
        onBack,
        viewModel::onQuery,
        viewModel::onSlot,
        { viewModel.log(it) },
        onMyFoods = { slot -> step { onMyFoods(slot) } },
        onMethod = { method, slot -> step { onMethod(method, slot) } },
        more = AddFoodMore(
            onOpen = { viewModel.open(it) },
            onStep = { e ->
                when (e) {
                    is app.kalil.ui.library.MyFoodsEvent.Draft -> viewModel.onDraft(e.draft)
                    is app.kalil.ui.library.MyFoodsEvent.Slot -> viewModel.onSlot(e.slot)
                    app.kalil.ui.library.MyFoodsEvent.Log -> viewModel.logStep()
                    else -> viewModel.dismissStep()
                }
            },
            onAddQuickKcal = { viewModel.logQuickKcal(quickName) },
            onFilter = viewModel::onFilter,
            onNotFound = { name, kcal -> step { onManual(state.slot, name, kcal) } },
            onPickOpen = viewModel::openPick,
            onPickLog = viewModel::logPick,
            onDismiss = viewModel::dismiss,
            onUndoDismiss = viewModel::undoDismiss,
            onDismissShown = viewModel::dismissShown,
            onMoreBank = viewModel::showAllBank,
            onRepeat = viewModel::repeatYesterday,
        ),
        tray = tray,
        trayActions = TrayActions(
            onDone = { onFinish(viewModel.flow.addedIds()) },
            onRemove = viewModel.flow::remove,
            onUndo = viewModel.flow::undoLast,
            onSaveQuick = { quickSave = it },
            onEdit = onEditItem ?: { item -> editor.open(item.entryId, item.itemId) },
            onScanMore = scan,
        ),
        clearKey = logged,
        snackbar = snackbar,
        onSnapLater = onSnapLater,
    )
}

/** T407: the add sheet's amount step, "+" quick-log and quick calories; 006: bank rows, usual now, dismiss. */
class AddFoodMore(
    val onOpen: (LibraryFoodEntity) -> Unit = {},
    val onStep: (app.kalil.ui.library.MyFoodsEvent) -> Unit = {},
    val onAddQuickKcal: () -> Unit = {},
    /** 007 FR-M21: a filter chip while typing. */
    val onFilter: (AddFilter) -> Unit = {},
    /** 007 FR-M05 / A-14: „לא מצאת…“ — manual entry with the name, or (a number) the kcal. */
    val onNotFound: (name: String?, kcal: String?) -> Unit = { _, _ -> },
    val onPickOpen: (FoodPick) -> Unit = { onOpen(it.entity) },
    val onPickLog: (FoodPick) -> Unit = {},
    val onDismiss: (FoodPick) -> Unit = {},
    val onUndoDismiss: () -> Unit = {},
    val onDismissShown: () -> Unit = {},
    val onMoreBank: () -> Unit = {},
    val onRepeat: () -> Unit = {},
)

/**
 * Add Food hub (T037, ux-flows §3, T407; 007 FR-M20 / A-24 order): MealPicker → search → „עכשיו בדרך כלל“ → „שלך“ (★
 * first) → methods. While typing (FR-M05/M07/M21): the filters, the quick row „רשום N קק״ל“ for a number, „שלך“ then
 * „בסיסי“, and „לא מצאת…“ last. A tap opens the amount step with the usual amount; "+" logs it in one tap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFoodScreen(
    state: AddFoodUiState,
    onBack: () -> Unit,
    onQuery: (String) -> Unit,
    onSlot: (MealSlot?) -> Unit,
    onLog: (String) -> Unit,
    onMyFoods: (MealSlot?) -> Unit = {},
    more: AddFoodMore = AddFoodMore(),
    tray: TrayUi = TrayUi(),
    trayActions: TrayActions = TrayActions(onDone = onBack),
    /** 011 T609: a new value clears the search field (after each log; ux §13.2). */
    clearKey: Int = 0,
    snackbar: androidx.compose.material3.SnackbarHostState =
        androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() },
    /** 014 T674 (A-37, BUG-089): „צלם לאחר כך“ for this meal — a photo now, details later; null = not offered. */
    onSnapLater: ((MealSlot?) -> Unit)? = null,
    onMethod: (CaptureMethod, MealSlot?) -> Unit,
) {
    state.step?.let { step ->
        app.kalil.ui.components.KalilSheet(
            onDismissRequest = { more.onStep(app.kalil.ui.library.MyFoodsEvent.Dismiss) },
            sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            androidx.compose.foundation.layout.Column {
                state.stepSource?.let { BankSourceLine(it) }
                app.kalil.ui.library.AmountStepContent(step, state.slot, more.onStep)
            }
        }
    }
    // 011 T609: Back leaves the flow like „סיום“ (to its origin, never to a step inside it).
    androidx.activity.compose.BackHandler(onBack = trayActions.onDone)
    state.dismissed?.let { name ->
        val text = stringResource(R.string.add_food_dismissed, name)
        val undo = stringResource(R.string.action_undo)
        val context = androidx.compose.ui.platform.LocalContext.current
        LaunchedEffect(name) {
            // P9 / FR-B09 (T511): the same 6 s Undo as Today (indefinite with TalkBack)
            if (snackbar.showUndo(text, undo, app.kalil.ui.today.talkBackOn(context))) {
                more.onUndoDismiss()
            } else {
                more.onDismissShown()
            }
        }
    }
    // 014 T674 (FR-V31, ux §3): the route drawn as a sheet — a 45 % scrim above, top corners 32, a grab handle; the
    // nav stays absent and the tray floats in its place. Logic unchanged (D-90: each „+“ saves at once).
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .background(
                androidx.compose.ui.graphics.Color.Black.copy(alpha = app.kalil.ui.components.SHEET_SCRIM_ALPHA),
            ),
    ) {
        androidx.compose.material3.Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(top = SHEET_TOP).testTag(ADD_SHEET_TAG),
        ) {
            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                topBar = { SheetHeader(trayActions.onDone) },
                bottomBar = { MealTray(tray, trayActions) },
                snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
            ) { padding ->
                AddList(state, padding, onQuery, onSlot, onLog, onMyFoods, more, tray, clearKey, onSnapLater, onMethod)
            }
        }
    }
}

/** ux §3: the handle (40×5), „מה אכלת?“ 26/800 and ✕ „סיום“ (011 ux §13.1: one exit name; every item is saved). */
@Composable
private fun SheetHeader(onDone: () -> Unit) {
    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Box(
            Modifier.padding(top = 10.dp).align(Alignment.CenterHorizontally).size(40.dp, 5.dp)
                .background(
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = HANDLE_ALPHA),
                    androidx.compose.foundation.shape.CircleShape,
                ),
        )
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.add_title),
                style = KalilTheme.type.screenTitle,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            IconButton(onClick = onDone) { Icon(Icons.Rounded.Close, stringResource(R.string.add_close)) }
        }
    }
}

@Composable
private fun AddList(
    state: AddFoodUiState,
    padding: androidx.compose.foundation.layout.PaddingValues,
    onQuery: (String) -> Unit,
    onSlot: (MealSlot?) -> Unit,
    onLog: (String) -> Unit,
    onMyFoods: (MealSlot?) -> Unit,
    more: AddFoodMore,
    tray: TrayUi,
    clearKey: Int,
    onSnapLater: ((MealSlot?) -> Unit)?,
    onMethod: (CaptureMethod, MealSlot?) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // 006 A-12 → 007 A-24 → 014 FR-V31: MealPicker → search → the ways → „עכשיו בדרך כלל“ / results.
        item(key = "picker") { app.kalil.ui.components.MealPicker(state.slot, onSlot) }
        item(key = "search") {
            // T407 root cause: typed text is shown from local state, not the view model's late copy (caret jump).
            var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(state.query) }
            var cleared by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(clearKey) }
            if (cleared != clearKey) {
                cleared = clearKey
                query = ""
            }
            // 011 ux §13.1: the search is focused from every entry point; it keeps focus after each log.
            val focus = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
            LaunchedEffect(clearKey) { runCatching { focus.requestFocus() } }
            val brand = MaterialTheme.colorScheme.primary
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    onQuery(it)
                },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                // 012 T630 (FR-W61, A-31): the scanner from the field's end (48 dp); the method button went.
                trailingIcon = {
                    IconButton(
                        onClick = { onMethod(CaptureMethod.BARCODE, state.slot) },
                        modifier = Modifier.testTag(SEARCH_SCAN_TAG),
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, stringResource(R.string.search_scan_barcode))
                    }
                },
                placeholder = { Text(stringResource(R.string.add_food_search_kcal)) },
                singleLine = true,
                // 014 FR-V31: a 56 dp pill with the brand outline.
                shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = brand,
                    unfocusedBorderColor = brand,
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focus),
            )
        }
        item(key = "ways") { Ways(state.slot, onMethod, onMyFoods, onSnapLater) }
        if (state.hint && state.query.isBlank()) item(key = "kcal-hint") { KcalHint() }
        if (state.query.isNotBlank()) {
            item(key = "filters") { Filters(state.filter, more.onFilter) }
            state.quick?.let { kcal -> item(key = "quick") { QuickRow(kcal, more.onAddQuickKcal) } }
            results(state, onLog, more, tray.times)
            item(key = "not-found") { NotFoundRow(state.query, state.quick, more.onNotFound) }
        } else {
            if (state.usual.isNotEmpty() || state.repeat != null) {
                heading(R.string.add_food_usual)
                state.repeat?.let { r -> item(key = "usual-repeat") { RepeatRow(r, more.onRepeat) } }
                items(state.usual, key = { "usual-${it.key}" }) { p ->
                    PickRow(p.entity.name, state.amounts[p.key], p.entity.kcalPerServing, { more.onPickOpen(p) }, {
                        more.onPickLog(p)
                    }, onDismiss = { more.onDismiss(p) }, times = tray.times[p.key] ?: 0)
                }
            }
            // FR-M20: one list of his foods („שלך“: ★ first, then recents); T477: none yet = one quiet line.
            if (state.mine.isEmpty()) {
                item(key = "no-favorites") { NoFavoritesLine() }
            } else {
                section(R.string.add_food_yours, state.mine, state.amounts, onLog, more.onOpen, tray.times)
            }
        }
        item(key = "end") { androidx.compose.foundation.layout.Spacer(Modifier.size(16.dp)) }
    }
}

/**
 * 014 T674 (FR-V31, A-9, A-37): the two way tiles — 1.9.3's Claude split row restyled, one tile per capture method:
 * **צלם** (`CaptureMethod.CLAUDE`, ink, primary) and **הדבק** (`PASTE`, lit after a Claude visit, FR-M16) — then
 * „הזן ידנית“, „האוכל שלי“ and „צלם לאחר כך“ (BUG-089; today's flow only), each one tap as in 1.9.3. The barcode is
 * the search field's icon (FR-W61).
 */
@Composable
private fun Ways(
    slot: MealSlot?,
    onMethod: (CaptureMethod, MealSlot?) -> Unit,
    onMyFoods: (MealSlot?) -> Unit,
    onSnapLater: ((MealSlot?) -> Unit)?,
) {
    val pasteHint = app.kalil.ui.components.LocalPasteHint.current
    val focused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused) { if (focused) pasteHint.refresh() }
    androidx.compose.foundation.layout.Column(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        app.kalil.ui.components.WayTiles(
            onSnap = { onMethod(CaptureMethod.CLAUDE, slot) },
            onPaste = { onMethod(CaptureMethod.PASTE, slot) },
            highlighted = pasteHint.highlighted,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Method(Icons.Rounded.Keyboard, R.string.capture_manual, Modifier.testTag("method-manual")) {
                onMethod(CaptureMethod.MANUAL, slot)
            }
            // T412: foods, meals and recipes he made — log with an amount, create from a label.
            Method(Icons.Rounded.Restaurant, R.string.my_foods_title) { onMyFoods(slot) }
            onSnapLater?.let { snap ->
                val meal = stringResource(slot?.let { slotName(it) } ?: R.string.slot_other)
                val cd = stringResource(R.string.snap_later_cd, meal)
                FilledTonalButton(
                    onClick = { snap(slot) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag(ADD_SNAP_LATER_TAG)
                        .semantics { contentDescription = cd },
                ) {
                    Icon(Icons.Rounded.AddAPhoto, null)
                    Text(stringResource(R.string.snap_later), modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

const val ADD_SHEET_TAG = "add_sheet"
const val ADD_SNAP_LATER_TAG = "add_snap_later"
private val SHEET_TOP = 70.dp
private const val HANDLE_ALPHA = 0.4f

const val SEARCH_SCAN_TAG = "add_search_scan"

/** 007 FR-M10 (A-31): once per install — calories can be typed in the search. */
@Composable
private fun KcalHint() {
    androidx.compose.material3.Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Text(
            stringResource(R.string.add_food_kcal_hint),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp),
        )
    }
}

/** 007 FR-M21 (A-13): „הכל · שלך · ארוחות ומתכונים · בסיסי“ while typing. */
@Composable
private fun Filters(selected: AddFilter, onFilter: (AddFilter) -> Unit) {
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            AddFilter.ALL to R.string.add_filter_all,
            AddFilter.YOURS to R.string.add_food_yours,
            AddFilter.MEALS to R.string.add_filter_meals,
            AddFilter.BASICS to R.string.add_food_basics,
        ).forEach { (f, label) ->
            FilterChip(
                selected = selected == f,
                onClick = { onFilter(f) },
                label = { Text(stringResource(label)) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("add-filter-${f.name}"),
            )
        }
    }
}

/** 007 FR-M07: „רשום 350 קק״ל“ · „קלוריות מהירות“ — a tap (or its "+") logs quick calories (never a food). */
@Composable
private fun QuickRow(kcal: Int, onLog: () -> Unit) {
    val n = formatNumber(kcal)
    val spoken = stringResource(R.string.add_food_quick_cd, n)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClickLabel = spoken, onClick = onLog)
            .padding(start = 16.dp, end = 4.dp).testTag("add-quick"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(stringResource(R.string.add_food_quick_row, n), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.quick_kcal_item),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onLog) { Icon(Icons.Rounded.Add, spoken) }
    }
}

/**
 * 007 FR-M05 / A-14: the last row — manual entry with the typed name, or (a number) with the kcal. D7-04: a number
 * above one item's bound ("3000") is still a number — „הזנה ידנית“ with neither the number as a name nor the kcal.
 */
@Composable
private fun NotFoundRow(query: String, quick: Int?, onNotFound: (String?, String?) -> Unit) {
    val number = quick != null || app.kalil.core.food.search.QuickQuery.isNumber(query)
    val text = if (number) {
        stringResource(R.string.add_food_not_found_manual)
    } else {
        // R6: the name he typed is one bidi-isolated run inside the sentence
        stringResource(R.string.add_food_not_found_named, app.kalil.ui.components.isolate(query.trim()))
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                if (number) onNotFound(null, quick?.toString()) else onNotFound(query.trim(), null)
            }
            .padding(horizontal = 16.dp).testTag("add-not-found"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Keyboard, null, tint = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
    }
}

/** 006 FR-B04: "שלך" (his foods), then "בסיסי" (the bank, 8 + "עוד"); nothing = one calm line and the routes below. */
private fun androidx.compose.foundation.lazy.LazyListScope.results(
    state: AddFoodUiState,
    onLog: (String) -> Unit,
    more: AddFoodMore,
    times: Map<String, Int>,
) {
    if (state.results.isEmpty() && state.bank.isEmpty()) {
        heading(R.string.add_food_results)
        item(key = "no-match") {
            Text(
                stringResource(R.string.add_food_no_match),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        return
    }
    section(R.string.add_food_yours, state.results, state.amounts, onLog, more.onOpen, times, state.query)
    if (state.bank.isNotEmpty()) {
        heading(R.string.add_food_basics)
        items(state.bank, key = { "bank-${it.key}" }) { p ->
            PickRow(p.entity.name, state.amounts[p.key], p.entity.kcalPerServing, { more.onPickOpen(p) }, {
                more.onPickLog(p)
            }, times = times[p.key] ?: 0, query = state.query)
        }
        if (state.moreBank > 0) {
            item(key = "more-bank") {
                androidx.compose.material3.TextButton(
                    onClick = more.onMoreBank,
                    modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.add_food_more_basics, state.moreBank)) }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.heading(title: Int) {
    item(key = "heading-$title") {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).semantics { heading() },
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: Int,
    foods: List<LibraryFoodEntity>,
    amounts: Map<String, PickAmount>,
    onLog: (String) -> Unit,
    onOpen: (LibraryFoodEntity) -> Unit,
    times: Map<String, Int> = emptyMap(),
    query: String = "",
) {
    if (foods.isEmpty()) return
    heading(title)
    items(foods, key = { "$title-${it.id}" }) { food ->
        PickRow(
            food.name,
            amounts[food.id],
            food.kcalPerServing,
            { onOpen(food) },
            { onLog(food.id) },
            times = times[food.id] ?: 0,
            query = query,
        )
    }
}

/** T477: a decorative star and one body-small line (TalkBack reads the line only). */
@Composable
private fun NoFavoritesLine() {
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.StarOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Text(
            stringResource(R.string.add_food_no_favorites),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/**
 * 014 FR-V31 (ux §3): the typed part of a name, underlined in the food text tone (case-insensitive, first match). The
 * text itself is unchanged — TalkBack and search read the plain name.
 */
@Composable
private fun highlightTyped(name: String, query: String): androidx.compose.ui.text.AnnotatedString {
    val typed = query.trim()
    val at = if (typed.isEmpty()) -1 else name.indexOf(typed, ignoreCase = true)
    if (at < 0) return androidx.compose.ui.text.AnnotatedString(name)
    val tone = KalilTheme.area.food.text
    return androidx.compose.ui.text.buildAnnotatedString {
        append(name)
        addStyle(
            androidx.compose.ui.text.SpanStyle(
                color = tone,
                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
            ),
            at,
            at + typed.length,
        )
    }
}

/** 006 FR-B10: "1 יחידה בינונית · 76 קק״ל" — the amount "+" logs and its kcal; without one, the stored kcal. */
@Composable
private fun pickLine(amount: PickAmount?, fallbackKcal: Double): String {
    val kcal = "${formatNumber((amount?.kcal ?: fallbackKcal).roundKcal())} ${stringResource(R.string.unit_kcal)}"
    val what = amount?.amount?.let { a ->
        when (a) {
            is app.kalil.food.FoodAmount.Portion -> app.kalil.ui.components.itemAmountText(a.count, a.name, null)
            is app.kalil.food.FoodAmount.Grams -> app.kalil.ui.components.itemAmountText(null, null, a.grams)
            is app.kalil.food.FoodAmount.Servings ->
                app.kalil.ui.components.itemAmountText(a.count, app.kalil.food.MyFoods.UNIT_SERVING, null)
            is app.kalil.food.FoodAmount.Share -> null
        }
    }
    return listOfNotNull(what, kcal).joinToString(" · ")
}

/**
 * T407 (US-L4) + 006: a tap opens the amount step; the "+" logs the usual amount in one tap (P8: two ways). TalkBack
 * reads the whole row ("תפוח, 1 יחידה בינונית, 76 קלוריות"); a usual-now row has ⋮ "אל תציע" (A-10).
 */
@Composable
private fun PickRow(
    name: String,
    amount: PickAmount?,
    fallbackKcal: Double,
    onOpen: () -> Unit,
    onQuickLog: () -> Unit,
    onDismiss: (() -> Unit)? = null,
    /** 011 ux §13.2: how many times this flow added the row — "+" shows ✓ (and „×2“); a tap adds another. */
    times: Int = 0,
    /** 014 FR-V31: the typed text, underlined where the name has it. */
    query: String = "",
) {
    val line = pickLine(amount, fallbackKcal)
    // FR-B12: TalkBack reads "1 יחידה בינונית, 76 קלוריות" for the line (never "קק״ל").
    val spoken = stringResource(
        R.string.pick_row_cd,
        line.substringBeforeLast(" · ", ""),
        formatNumber((amount?.kcal ?: fallbackKcal).roundKcal()),
    ).removePrefix(", ")
    val dontSuggest = stringResource(R.string.add_food_dont_suggest)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(
            onClickLabel = stringResource(R.string.relog_amount_label),
            onClick = onOpen,
        ).padding(start = 16.dp, end = 4.dp).semantics {
            if (onDismiss != null) {
                customActions = listOf(
                    androidx.compose.ui.semantics.CustomAccessibilityAction(dontSuggest) {
                        onDismiss()
                        true
                    },
                )
            }
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(
                highlightTyped(name, query),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { contentDescription = spoken },
            )
        }
        if (times > 1) {
            Text(
                stringResource(R.string.tray_times, times),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        // 014 T674 (FR-V31): a round „+“ in a 48 dp target (the food track); once added, ✓ on the food button colour.
        val food = KalilTheme.area.food
        val added = stringResource(R.string.add_row_added_a11y)
        IconButton(
            onClick = onQuickLog,
            modifier = Modifier.testTag("pick-add-$name").semantics {
                if (times > 0) stateDescription = added
            },
        ) {
            androidx.compose.foundation.layout.Box(
                Modifier.size(40.dp).background(
                    if (times > 0) food.button else food.track,
                    androidx.compose.foundation.shape.CircleShape,
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (times > 0) Icons.Rounded.Check else Icons.Rounded.Add,
                    stringResource(R.string.relog_quick_cd, name),
                    // 014 T671 (FR-V40): inside Add the row's ✓ is the save moment (no FAB here).
                    modifier = Modifier.checkTurn(times > 0),
                    tint = if (times > 0) food.onButton else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        if (onDismiss != null) {
            var open by androidx.compose.runtime.remember { mutableStateOf(false) }
            androidx.compose.foundation.layout.Box {
                IconButton(onClick = { open = true }) {
                    Icon(Icons.Rounded.MoreVert, stringResource(R.string.pick_menu_cd, name))
                }
                androidx.compose.material3.DropdownMenu(open, { open = false }) {
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(dontSuggest) },
                        onClick = {
                            open = false
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

/** 006 T505 (A-13): "כמו אתמול · 3 פריטים · 420 קק״ל" — one tap repeats yesterday's meal (Undo in Today). */
@Composable
private fun RepeatRow(r: app.kalil.food.RepeatYesterday, onRepeat: () -> Unit) {
    val items = androidx.compose.ui.res.pluralStringResource(R.plurals.repeat_items, r.items, r.items)
    val kcal = "${formatNumber(r.kcal.roundKcal())} ${stringResource(R.string.unit_kcal)}"
    val line = listOf(items, kcal).joinToString(" · ")
    val spoken = stringResource(R.string.repeat_row_cd, items, formatNumber(r.kcal.roundKcal()))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clickable(onClickLabel = stringResource(R.string.repeat_add_cd), onClick = onRepeat)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Replay, null, modifier = Modifier.padding(end = 12.dp))
        androidx.compose.foundation.layout.Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(stringResource(R.string.same_as_yesterday), style = MaterialTheme.typography.bodyLarge)
            Text(
                line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { contentDescription = spoken },
            )
        }
        IconButton(onClick = onRepeat) {
            Icon(Icons.Rounded.Add, stringResource(R.string.repeat_add_cd))
        }
    }
}

/** 006 T509 (FR-B11): a bank food's source, under its amount step. */
@Composable
private fun BankSourceLine(source: app.kalil.ui.library.FoodValuesSource) {
    Text(
        stringResource(
            when (source) {
                app.kalil.ui.library.FoodValuesSource.MOH -> R.string.bank_source_moh
                app.kalil.ui.library.FoodValuesSource.USDA -> R.string.bank_source_usda
                app.kalil.ui.library.FoodValuesSource.YOURS -> R.string.bank_source_yours
            },
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )
}

@Composable
private fun Method(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    FilledTonalButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp)) {
        Icon(icon, null)
        Text(stringResource(label), modifier = Modifier.padding(start = 8.dp))
    }
}

@KalilPreviews
@Composable
private fun AddFoodPreview() = KalilTheme {
    AddFoodScreen(AddFoodUiState(), {}, {}, {}, {}) { _, _ -> }
}
