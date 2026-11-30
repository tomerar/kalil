package app.kalil.ui.add

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoCamera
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.formatNumber
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.showUndo
import app.kalil.ui.today.slotName
import kotlin.math.roundToInt

@Composable
fun AddFoodRoute(
    onBack: () -> Unit,
    onLogged: () -> Unit,
    onMethod: (CaptureMethod, MealSlot?) -> Unit,
    onMyFoods: (MealSlot?) -> Unit = {},
    viewModel: AddFoodViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val logged by viewModel.logged.collectAsStateWithLifecycle()
    LaunchedEffect(logged) { if (logged) onLogged() }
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
    AddFoodScreen(
        state,
        onBack,
        viewModel::onQuery,
        viewModel::onSlot,
        { viewModel.log(it) },
        onMyFoods = onMyFoods,
        onMethod = onMethod,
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
            onQuickKcal = viewModel::onQuickKcal,
            onAddQuickKcal = { viewModel.logQuickKcal(quickName) },
            onPickOpen = viewModel::openPick,
            onPickLog = viewModel::logPick,
            onDismiss = viewModel::dismiss,
            onUndoDismiss = viewModel::undoDismiss,
            onDismissShown = viewModel::dismissShown,
            onMoreBank = viewModel::showAllBank,
            onRepeat = viewModel::repeatYesterday,
        ),
    )
}

/** T407: the add sheet's amount step, "+" quick-log and quick calories; 006: bank rows, usual now, dismiss. */
class AddFoodMore(
    val onOpen: (LibraryFoodEntity) -> Unit = {},
    val onStep: (app.kalil.ui.library.MyFoodsEvent) -> Unit = {},
    val onQuickKcal: (String) -> Unit = {},
    val onAddQuickKcal: () -> Unit = {},
    val onPickOpen: (FoodPick) -> Unit = { onOpen(it.entity) },
    val onPickLog: (FoodPick) -> Unit = {},
    val onDismiss: (FoodPick) -> Unit = {},
    val onUndoDismiss: () -> Unit = {},
    val onDismissShown: () -> Unit = {},
    val onMoreBank: () -> Unit = {},
    val onRepeat: () -> Unit = {},
)

/**
 * Add Food hub (T037, ux-flows §3, T407; 006 A-12 order): meal chips → search → usual now → favorites → recents (minus
 * usual) → quick calories → methods. While typing: "שלך" (his foods), then "בסיסי" (the bank, 8 + "עוד"). A tap opens
 * the amount step with the usual amount; "+" logs it in one tap.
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
    onMethod: (CaptureMethod, MealSlot?) -> Unit,
) {
    state.step?.let { step ->
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { more.onStep(app.kalil.ui.library.MyFoodsEvent.Dismiss) },
            sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            androidx.compose.foundation.layout.Column {
                state.stepSource?.let { BankSourceLine(it) }
                app.kalil.ui.library.AmountStepContent(step, state.slot, more.onStep)
            }
        }
    }
    val snackbar = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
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
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.add_food_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item { SlotChips(state.slot, onSlot) }
            item {
                // T407 root cause: typed text is shown from local state, not the view model's late copy (caret jump).
                var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(state.query) }
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        onQuery(it)
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    placeholder = { Text(stringResource(R.string.add_food_search_all)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (state.query.isNotBlank()) {
                results(state, onLog, more)
            } else {
                if (state.usual.isNotEmpty() || state.repeat != null) {
                    heading(R.string.add_food_usual)
                    state.repeat?.let { r -> item(key = "usual-repeat") { RepeatRow(r, more.onRepeat) } }
                    items(state.usual, key = { "usual-${it.key}" }) { p ->
                        PickRow(p.entity.name, state.amounts[p.key], p.entity.kcalPerServing, { more.onPickOpen(p) }, {
                            more.onPickLog(p)
                        }, onDismiss = { more.onDismiss(p) })
                    }
                }
                // T477 (A-19, G-07): no favorites yet = one quiet line, no heading above an empty list.
                if (state.favorites.isEmpty()) {
                    item { NoFavoritesLine() }
                } else {
                    section(R.string.add_food_favorites, state.favorites, state.amounts, onLog, more.onOpen)
                }
                section(R.string.add_food_recents, state.recents, state.amounts, onLog, more.onOpen)
            }
            item { QuickKcal(state.quickKcal, more.onQuickKcal, more.onAddQuickKcal) }
            item {
                FlowRow(
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Method(Icons.Rounded.PhotoCamera, R.string.capture_claude) {
                        onMethod(CaptureMethod.CLAUDE, state.slot)
                    }
                    Method(Icons.Rounded.ContentPaste, R.string.capture_paste_claude) {
                        onMethod(CaptureMethod.PASTE, state.slot)
                    }
                    Method(Icons.Rounded.QrCodeScanner, R.string.capture_barcode) {
                        onMethod(CaptureMethod.BARCODE, state.slot)
                    }
                    Method(Icons.Rounded.Keyboard, R.string.method_manual) {
                        onMethod(CaptureMethod.MANUAL, state.slot)
                    }
                    // T412: foods, meals and recipes he made — log with an amount, create from a label.
                    Method(Icons.Rounded.Restaurant, R.string.my_foods_title) { onMyFoods(state.slot) }
                }
            }
        }
    }
}

/** 006 FR-B04: "שלך" (his foods), then "בסיסי" (the bank, 8 + "עוד"); nothing = one calm line and the routes below. */
private fun androidx.compose.foundation.lazy.LazyListScope.results(
    state: AddFoodUiState,
    onLog: (String) -> Unit,
    more: AddFoodMore,
) {
    if (state.results.isEmpty() && state.bank.isEmpty()) {
        heading(R.string.add_food_results)
        item {
            Text(
                stringResource(R.string.add_food_no_match),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        return
    }
    section(R.string.add_food_yours, state.results, state.amounts, onLog, more.onOpen)
    if (state.bank.isNotEmpty()) {
        heading(R.string.add_food_basics)
        items(state.bank, key = { "bank-${it.key}" }) { p ->
            PickRow(p.entity.name, state.amounts[p.key], p.entity.kcalPerServing, { more.onPickOpen(p) }, {
                more.onPickLog(p)
            })
        }
        if (state.moreBank > 0) {
            item {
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
) {
    if (foods.isEmpty()) return
    heading(title)
    items(foods, key = { "$title-${it.id}" }) { food ->
        PickRow(food.name, amounts[food.id], food.kcalPerServing, { onOpen(food) }, { onLog(food.id) })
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

/** 006 FR-B10: "1 יחידה בינונית · 76 קק״ל" — the amount "+" logs and its kcal; without one, the stored kcal. */
@Composable
private fun pickLine(amount: PickAmount?, fallbackKcal: Double): String {
    val kcal = "${formatNumber((amount?.kcal ?: fallbackKcal).roundToInt())} ${stringResource(R.string.unit_kcal)}"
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
) {
    val line = pickLine(amount, fallbackKcal)
    // FR-B12: TalkBack reads "1 יחידה בינונית, 76 קלוריות" for the line (never "קק״ל").
    val spoken = stringResource(
        R.string.pick_row_cd,
        line.substringBeforeLast(" · ", ""),
        formatNumber((amount?.kcal ?: fallbackKcal).roundToInt()),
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
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { contentDescription = spoken },
            )
        }
        IconButton(onClick = onQuickLog) {
            Icon(Icons.Rounded.Add, stringResource(R.string.relog_quick_cd, name))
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
    val kcal = "${formatNumber(r.kcal.roundToInt())} ${stringResource(R.string.unit_kcal)}"
    val line = listOf(items, kcal).joinToString(" · ")
    val spoken = stringResource(R.string.repeat_row_cd, items, formatNumber(r.kcal.roundToInt()))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onRepeat)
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

/** T407 quick calories (US-L4): a number and Add — logged as "Quick calories", never saved as a food. */
@Composable
private fun QuickKcal(initial: String, onText: (String) -> Unit, onAdd: () -> Unit) {
    // T407 root cause: the view model's copy reaches the screen a frame late when the phone is busy; a recomposition
    // with the stale text moved the caret to the start ("250" became "502"). What he types is shown from here.
    var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initial) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = AddFoodViewModel.quickKcalText(it)
                onText(text)
            },
            label = { Text(stringResource(R.string.quick_kcal)) },
            suffix = { Text(stringResource(R.string.unit_kcal)) },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                imeAction = androidx.compose.ui.text.input.ImeAction.Done,
            ),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onAdd() }),
            modifier = Modifier.weight(1f),
        )
        FilledTonalButton(
            onClick = onAdd,
            enabled = (text.toIntOrNull() ?: 0) > 0,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.action_add)) }
    }
}

/** Meal chips wrap onto a second line instead of hiding "Dinner" off-screen (U-D-14); in the day's time order. */
@Composable
fun SlotChips(
    selected: MealSlot?,
    onSlot: (MealSlot?) -> Unit,
    allowAuto: Boolean = true,
    /** L14: the edit sheet offers "Other" too (a meal saved as OTHER must show as chosen). */
    includeOther: Boolean = false,
) {
    androidx.compose.foundation.layout.FlowRow(
        Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (allowAuto) FilterChip(selected == null, { onSlot(null) }, { Text(stringResource(R.string.slot_auto)) })
        val slots = listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER)
        (if (includeOther) slots + MealSlot.OTHER else slots).forEach { slot ->
            FilterChip(selected == slot, { onSlot(slot) }, { Text(stringResource(slotName(slot))) })
        }
    }
}

@Composable
private fun Method(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(icon, null)
        Text(stringResource(label), modifier = Modifier.padding(start = 8.dp))
    }
}

@KalilPreviews
@Composable
private fun AddFoodPreview() = KalilTheme {
    AddFoodScreen(AddFoodUiState(), {}, {}, {}, {}) { _, _ -> }
}
