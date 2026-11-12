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
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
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
import app.kalil.ui.today.slotName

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
        ),
    )
}

/** T407: the add sheet's amount step, "+" quick-log and quick calories. */
class AddFoodMore(
    val onOpen: (LibraryFoodEntity) -> Unit = {},
    val onStep: (app.kalil.ui.library.MyFoodsEvent) -> Unit = {},
    val onQuickKcal: (String) -> Unit = {},
    val onAddQuickKcal: () -> Unit = {},
)

/**
 * Add Food hub (T037, ux-flows §3, T407): quick calories; a tap on a favorite/recent opens its amount step with the
 * usual amount (2 taps); its "+" logs the usual amount in one tap.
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
        ) { app.kalil.ui.library.AmountStepContent(step, state.slot, more.onStep) }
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
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item { SlotChips(state.slot, onSlot) }
            item { QuickKcal(state.quickKcal, more.onQuickKcal, more.onAddQuickKcal) }
            item {
                FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    placeholder = { Text(stringResource(R.string.add_food_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
            }
            if (state.query.isNotBlank()) {
                section(R.string.add_food_results, state.results, onLog, R.string.add_food_no_results, more.onOpen)
            } else {
                // T477 (A-19, G-07): no favorites yet = one quiet line, no heading above an empty list.
                if (state.favorites.isEmpty()) {
                    item { NoFavoritesLine() }
                } else {
                    section(R.string.add_food_favorites, state.favorites, onLog, null, more.onOpen)
                }
                section(R.string.add_food_recents, state.recents, onLog, null, more.onOpen)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: Int,
    foods: List<LibraryFoodEntity>,
    onLog: (String) -> Unit,
    emptyText: Int?,
    onOpen: (LibraryFoodEntity) -> Unit,
) {
    if (foods.isEmpty() && emptyText == null) return
    item {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).semantics { heading() },
        )
    }
    if (foods.isEmpty() && emptyText != null) {
        item {
            Text(
                stringResource(emptyText),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
    items(foods, key = { "$title-${it.id}" }) { food ->
        FoodRow(food, onOpen = { onOpen(food) }, onQuickLog = { onLog(food.id) })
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

/** T407 (US-L4): a tap opens the amount step; the "+" logs the usual amount in one tap (P8: two ways). */
@Composable
private fun FoodRow(food: LibraryFoodEntity, onOpen: () -> Unit, onQuickLog: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(
            onClickLabel = stringResource(R.string.relog_amount_label),
            onClick = onOpen,
        ).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            food.name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            "${formatNumber(food.kcalPerServing.toInt())} ${stringResource(R.string.unit_kcal)}",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 12.dp),
        )
        IconButton(onClick = onQuickLog) {
            Icon(Icons.Rounded.Add, stringResource(R.string.relog_quick_cd, food.name))
        }
    }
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
