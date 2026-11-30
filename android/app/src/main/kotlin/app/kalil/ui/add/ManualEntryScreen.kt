package app.kalil.ui.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.LabeledSwitch
import app.kalil.ui.components.RejectOnInvalid
import app.kalil.ui.components.shakeOn
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme

@Composable
fun ManualEntryRoute(
    onDone: () -> Unit,
    onBack: () -> Unit,
    viewModel: ManualEntryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ManualEntryScreen(
        state = state,
        onBack = onBack,
        onItem = viewModel::onItem,
        onAddItem = viewModel::addItem,
        onRemoveItem = viewModel::removeItem,
        onSlot = viewModel::onSlot,
        onFavorite = viewModel::onSaveToMyFoods,
        onClash = viewModel::onClash,
        onSave = viewModel::save,
        onFinished = onDone,
    )
}

/** Manual entry of a new meal (T038). Save stays visible at the bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualEntryScreen(
    state: ManualEntryUiState,
    onBack: () -> Unit,
    onItem: (Int, ItemForm) -> Unit,
    onAddItem: () -> Unit,
    onRemoveItem: (Int) -> Unit,
    onSlot: (app.kalil.core.model.MealSlot?) -> Unit,
    onFavorite: (Boolean) -> Unit,
    onSave: () -> Unit,
    onFinished: () -> Unit = {},
    modifier: Modifier = Modifier,
    onClash: (app.kalil.ui.library.ClashAnswer) -> Unit = {},
) {
    RejectOnInvalid(state.rejects)
    state.clash?.let { app.kalil.ui.library.SaveClashDialog(it, onClash) }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.manual_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 2.dp) {
                app.kalil.ui.components.ConfirmMorphButton(
                    text = stringResource(R.string.action_save),
                    confirmed = state.saved,
                    onClick = onSave,
                    onFinished = onFinished,
                    modifier = Modifier.padding(16.dp).shakeOn(state.rejects),
                )
            }
        },
    ) { padding ->
        val scroll = rememberScrollState()
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SlotChips(state.slot, onSlot)
            state.items.forEachIndexed { index, item ->
                ManualItemCard(
                    item,
                    invalid = index in state.invalid,
                    mismatch = index in state.mismatch,
                    canRemove = state.items.size > 1,
                    onChange = {
                        onItem(index, it)
                    },
                ) {
                    onRemoveItem(index)
                }
            }
            TextButton(onClick = onAddItem, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(stringResource(R.string.manual_add_item))
            }
            LabeledSwitch(
                stringResource(R.string.manual_save_favorite),
                state.saveToMyFoods,
                onFavorite,
                Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

/** One manual item: name, kcal, grams, macros; the wrong field marked (R-03). Also the edit sheet's new item (T409). */
@Suppress("LongParameterList")
@Composable
internal fun ManualItemCard(
    item: ItemForm,
    invalid: Boolean,
    mismatch: Boolean,
    canRemove: Boolean,
    onChange: (ItemForm) -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        // Re-audit R-03: the message and the red mark go to the field that is actually wrong.
        val problem = if (invalid) itemProblem(item) else null
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = item.name,
                    onValueChange = { onChange(item.copy(name = it)) },
                    label = { Text(stringResource(R.string.manual_name)) },
                    singleLine = true,
                    isError = problem == ItemProblem.NAME,
                    modifier = Modifier.weight(1f),
                )
                if (canRemove) {
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.manual_remove_item))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Num(
                    item.kcal,
                    R.string.unit_kcal,
                    R.string.manual_kcal,
                    problem == ItemProblem.KCAL,
                    Modifier.weight(1f),
                ) {
                    onChange(item.copy(kcal = it))
                }
                Num(
                    item.grams,
                    R.string.unit_g,
                    R.string.manual_grams,
                    problem == ItemProblem.GRAMS,
                    Modifier.weight(1f),
                ) {
                    onChange(item.copy(grams = it))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Num(
                    item.protein,
                    R.string.unit_g,
                    R.string.manual_protein,
                    problem == ItemProblem.MACROS,
                    Modifier.weight(1f),
                ) {
                    onChange(item.copy(protein = it))
                }
                Num(
                    item.carbs,
                    R.string.unit_g,
                    R.string.manual_carbs,
                    problem == ItemProblem.MACROS,
                    Modifier.weight(1f),
                ) {
                    onChange(item.copy(carbs = it))
                }
                Num(
                    item.fat,
                    R.string.unit_g,
                    R.string.manual_fat,
                    problem == ItemProblem.MACROS,
                    Modifier.weight(1f),
                ) {
                    onChange(item.copy(fat = it))
                }
            }
            if (problem != null) {
                val maxKcal = app.kalil.ui.components.formatNumber(
                    app.kalil.core.food.NutritionValidator.MAX_KCAL_PER_ITEM.toInt(),
                )
                val maxGrams = app.kalil.ui.components.formatNumber(
                    app.kalil.core.food.NutritionValidator.MAX_GRAMS_PER_ITEM.toInt(),
                )
                Text(
                    when (problem) {
                        ItemProblem.NAME -> stringResource(R.string.error_item_name)
                        ItemProblem.KCAL -> stringResource(R.string.error_item_kcal, maxKcal)
                        ItemProblem.GRAMS -> stringResource(R.string.error_range_grams, maxGrams)
                        ItemProblem.MACROS -> stringResource(R.string.error_item_macros)
                    },
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics {
                        liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite
                    },
                )
            }
            // F04 B2: a gentle check, never a blocker.
            if (mismatch && !invalid) {
                Text(
                    stringResource(R.string.manual_macro_mismatch),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Num(
    value: String,
    unit: Int,
    label: Int,
    isError: Boolean,
    modifier: Modifier,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == '.' || it == ',' }.take(MAX_CHARS)) },
        label = { Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        suffix = { Text(stringResource(unit)) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

private const val MAX_CHARS = 7

@KalilPreviews
@Composable
private fun ManualPreview() = KalilTheme {
    ManualEntryScreen(
        ManualEntryUiState(
            items = listOf(
                ItemForm(name = "Rice", grams = "200", kcal = "260", protein = "5", carbs = "56", fat = "1"),
            ),
        ),
        {},
        { _, _ -> },
        {},
        {},
        {},
        {},
        {},
    )
}
