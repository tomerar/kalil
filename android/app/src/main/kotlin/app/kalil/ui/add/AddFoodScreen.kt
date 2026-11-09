package app.kalil.ui.add

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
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
    AddFoodScreen(
        state,
        onBack,
        viewModel::onQuery,
        viewModel::onSlot,
        viewModel::log,
        onMyFoods = onMyFoods,
        onMethod = onMethod,
    )
}

/** Add Food hub (T037, ux-flows §3): one tap on a favorite/recent logs it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFoodScreen(
    state: AddFoodUiState,
    onBack: () -> Unit,
    onQuery: (String) -> Unit,
    onSlot: (MealSlot?) -> Unit,
    onLog: (String) -> Unit,
    onMyFoods: (MealSlot?) -> Unit = {},
    onMethod: (CaptureMethod, MealSlot?) -> Unit,
) {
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
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQuery,
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    placeholder = { Text(stringResource(R.string.add_food_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
            }
            if (state.query.isNotBlank()) {
                section(R.string.add_food_results, state.results, onLog, emptyText = R.string.add_food_no_results)
            } else {
                section(R.string.add_food_favorites, state.favorites, onLog, emptyText = R.string.add_food_no_favorites)
                section(R.string.add_food_recents, state.recents, onLog, emptyText = null)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: Int,
    foods: List<LibraryFoodEntity>,
    onLog: (String) -> Unit,
    emptyText: Int?,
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
    items(foods, key = { "$title-${it.id}" }) { food -> FoodRow(food) { onLog(food.id) } }
}

@Composable
private fun FoodRow(food: LibraryFoodEntity, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 16.dp),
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
