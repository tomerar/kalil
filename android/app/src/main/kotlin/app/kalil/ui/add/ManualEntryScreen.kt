package app.kalil.ui.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.runtime.LaunchedEffect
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
import app.kalil.ui.navigation.kalilShared
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme

@Composable
fun ManualEntryRoute(
    onDone: () -> Unit,
    onBack: () -> Unit,
    sharedKey: String? = null,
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
        onFavorite = viewModel::onFavorite,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onKeepMine = { viewModel.keepMine() },
        onUseLatest = { viewModel.useLatest() },
        onFinished = onDone,
        modifier = sharedKey?.let { Modifier.kalilShared(it) } ?: Modifier,
    )
}

/** Manual entry and edit (T038). Save stays visible at the bottom. */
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
    onDelete: () -> Unit,
    onKeepMine: () -> Unit = {},
    onUseLatest: () -> Unit = {},
    onFinished: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    RejectOnInvalid(state.rejects)
    // Left without saving (delete, or a meal deleted meanwhile + "Use latest"): no "Saved" morph.
    androidx.compose.runtime.LaunchedEffect(state.done, state.saved) { if (state.done && !state.saved) onFinished() }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (state.editing) R.string.edit_entry_title else R.string.manual_title))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    if (state.editing) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete))
                        }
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
        // The meal changed while editing: bring the notice into view (review).
        androidx.compose.runtime.LaunchedEffect(state.conflict) { if (state.conflict) scroll.animateScrollTo(0) }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.conflict) {
                // Announced: the owner may have tapped Save scrolled far below the banner (review).
                ConflictBanner(state.entryDeleted, onKeepMine, onUseLatest)
            }
            SlotChips(state.slot, onSlot, allowAuto = !state.editing)
            state.items.forEachIndexed { index, item ->
                ItemCard(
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
                state.saveAsFavorite,
                onFavorite,
                Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun ItemCard(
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
        {},
    )
}

/** A10: the meal changed while editing — nothing was saved; the owner chooses (his draft is still here). */
@Composable
private fun ConflictBanner(deleted: Boolean, onKeepMine: () -> Unit, onUseLatest: () -> Unit) {
    androidx.compose.material3.Surface(
        color = androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().semantics {
            liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite
        },
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp)) {
            Text(
                stringResource(if (deleted) R.string.manual_conflict_deleted else R.string.manual_conflict),
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSecondaryContainer,
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(end = 8.dp),
            )
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                androidx.compose.material3.TextButton(onClick = onUseLatest) {
                    Text(stringResource(R.string.manual_use_latest))
                }
                androidx.compose.material3.TextButton(onClick = onKeepMine) {
                    Text(stringResource(R.string.manual_keep_mine))
                }
            }
        }
    }
}
