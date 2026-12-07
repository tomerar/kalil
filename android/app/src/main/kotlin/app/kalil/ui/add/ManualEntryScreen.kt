package app.kalil.ui.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.RejectOnInvalid
import app.kalil.ui.components.shakeOn
import app.kalil.ui.components.typedDecimal
import app.kalil.ui.theme.KalilTheme

@Composable
fun ManualEntryRoute(
    onDone: () -> Unit,
    onBack: () -> Unit,
    viewModel: ManualEntryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 006 A-16: bank names (and the name a promoted food keeps) follow the language on screen.
    val hebrew = app.kalil.i18n.AppLanguage.fromTag(
        androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language,
    ) == app.kalil.i18n.AppLanguage.HEBREW
    androidx.compose.runtime.LaunchedEffect(hebrew) { viewModel.setHebrew(hebrew) }
    val quickName = stringResource(R.string.quick_kcal_item)
    androidx.compose.runtime.LaunchedEffect(quickName) { viewModel.setQuickName(quickName) }
    ManualEntryScreen(
        state = state,
        onBack = onBack,
        onItem = viewModel::onItem,
        onAddItem = viewModel::addItem,
        onRemoveItem = viewModel::removeItem,
        onSlot = viewModel::onSlot,
        onFavorite = viewModel::onSaveToMyFoods,
        onClash = viewModel::onClash,
        onPick = { i, s -> viewModel.onPick(i, s) },
        onAmount = { i, q, u -> viewModel.onAmount(i, q, u) },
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
    onPick: (Int, app.kalil.food.Suggestion) -> Unit = { _, _ -> },
    onAmount: (Int, String, String) -> Unit = { _, _, _ -> },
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
                    // 007 FR-M28: logging is „רשום“ („שמור“ is only for My foods)
                    text = stringResource(R.string.action_log),
                    confirmed = state.saved,
                    onClick = onSave,
                    onFinished = onFinished,
                    modifier = Modifier.padding(16.dp).shakeOn(state.rejects).testTag("manual-log"),
                )
            }
        },
    ) { padding ->
        val scroll = rememberScrollState()
        Column(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding().verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.barcode?.let { code ->
                Text(
                    stringResource(R.string.manual_barcode_carried, app.kalil.ui.components.ltr(code)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            // FR-M23: the meal chosen on an earlier screen shows as „לארוחת X ▾“; opened directly, the full picker.
            if (state.slotGiven) {
                app.kalil.ui.components.MealPickerCompact(state.slot, onSlot)
            } else {
                app.kalil.ui.components.MealPicker(state.slot, onSlot)
            }
            state.items.forEachIndexed { index, item ->
                ManualItemCard(
                    item,
                    invalid = index in state.invalid,
                    mismatch = index in state.mismatch,
                    canRemove = state.items.size > 1,
                    onChange = {
                        onItem(index, it)
                    },
                    onRemove = { onRemoveItem(index) },
                    suggestions = if (state.suggestFor == index) state.suggestions else emptyList(),
                    onPick = { onPick(index, it) },
                    onAmount = { q, u -> onAmount(index, q, u) },
                    saveToMyFoods = state.saveToMyFoods,
                    gramsNeeded = state.barcode != null && state.saveToMyFoods,
                )
            }
            TextButton(onClick = onAddItem, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(stringResource(R.string.manual_add_item))
            }
            // 007 FR-M14: a checkbox, off by default — saving is not pinning (★ is My foods' / the row's).
            SaveCheckbox(state.saveToMyFoods, onFavorite)
            // 007 review R7/R13: nothing was written — said kindly, the form stays, „רשום“ tries again
            if (state.failed) {
                Text(
                    stringResource(R.string.manual_log_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

/** „גם לשמור לאוכל שלי“ — the whole row toggles it (≥ 48 dp), read as one checkbox by TalkBack. */
@Composable
private fun SaveCheckbox(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, role = androidx.compose.ui.semantics.Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Checkbox(checked = checked, onCheckedChange = null)
        Text(stringResource(R.string.manual_save_favorite), modifier = Modifier.padding(start = 12.dp))
    }
}

/** One manual item in the shared [app.kalil.ui.components.ItemEditor] (T522); also the edit sheet's new item (T409). */
@Suppress("LongParameterList")
@Composable
internal fun ManualItemCard(
    item: ItemForm,
    invalid: Boolean,
    mismatch: Boolean,
    canRemove: Boolean,
    onChange: (ItemForm) -> Unit,
    onRemove: () -> Unit,
    suggestions: List<app.kalil.food.Suggestion> = emptyList(),
    onPick: (app.kalil.food.Suggestion) -> Unit = {},
    onAmount: (String, String) -> Unit = { _, _ -> },
    saveToMyFoods: Boolean = false,
    gramsNeeded: Boolean = false,
) {
    // Re-audit R-03: the message and the red mark go to the field that is actually wrong.
    val problem = if (invalid) itemProblem(item, unnamedOk = !saveToMyFoods, gramsNeeded = gramsNeeded) else null
    val maxKcal = app.kalil.ui.components.formatNumber(
        app.kalil.core.food.NutritionValidator.MAX_KCAL_PER_ITEM.toInt(),
    )
    val maxGrams = app.kalil.ui.components.formatNumber(
        app.kalil.core.food.NutritionValidator.MAX_GRAMS_PER_ITEM.toInt(),
    )
    val problemText = when (problem) {
        ItemProblem.NAME -> stringResource(R.string.error_item_name)
        ItemProblem.KCAL -> stringResource(R.string.error_item_kcal, maxKcal)
        ItemProblem.GRAMS -> stringResource(R.string.error_range_grams, maxGrams)
        ItemProblem.MACROS -> if (macroAboveMax(item)) {
            stringResource(
                R.string.error_item_macros_max,
                app.kalil.ui.components.formatNumber(app.kalil.core.food.NutritionValidator.MAX_MACRO_G.toInt()),
            )
        } else {
            stringResource(R.string.error_item_macros)
        }
        null -> null
    }
    app.kalil.ui.components.ItemEditor(
        values = app.kalil.ui.components.EditorValues(
            item.name,
            item.kcal,
            item.protein,
            item.carbs,
            item.fat,
            item.grams,
        ),
        onValues = { v ->
            onChange(
                item.copy(
                    name = v.name,
                    kcal = v.kcal,
                    protein = v.protein,
                    carbs = v.carbs,
                    fat = v.fat,
                    grams = v.grams.orEmpty(),
                ),
            )
        },
        suggestions = suggestions,
        onPick = onPick,
        modifier = Modifier.padding(horizontal = 16.dp),
        problem = problem?.let { app.kalil.ui.components.EditorField.valueOf(it.name) },
        problemText = problemText,
        source = item.source,
        // F04 B2: a gentle check, never a blocker.
        note = stringResource(R.string.manual_macro_mismatch).takeIf { mismatch && !invalid },
        onRemove = onRemove.takeIf { canRemove },
        amount = if (item.linked && item.units.isNotEmpty()) {
            { PickedAmount(item, onAmount) }
        } else {
            null
        },
    )
}

/** A-7: the picked food's amount — a count and its unit chips (his portions, a serving, grams). */
@Composable
private fun PickedAmount(item: ItemForm, onAmount: (String, String) -> Unit) {
    var text by androidx.compose.runtime.saveable.rememberSaveable(item.unit) {
        androidx.compose.runtime.mutableStateOf(item.qty)
    }
    if (typedDecimal(text).toDoubleOrNull() != typedDecimal(item.qty).toDoubleOrNull()) text = item.qty
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { v ->
                text = v.filter { it.isDigit() || it == '.' || it == ',' }.take(MAX_CHARS)
                item.unit?.let { onAmount(text, it) }
            },
            label = { Text(stringResource(R.string.item_amount)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item.units.forEach { u ->
                androidx.compose.material3.FilterChip(
                    selected = item.unit == u,
                    onClick = {
                        onAmount(
                            if (item.unit ==
                                u
                            ) {
                                item.qty
                            } else {
                                "1".takeIf { u != ItemPick.UNIT_G } ?: "100"
                            },
                            u,
                        )
                    },
                    label = { Text(unitName(u)) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
private fun unitName(unit: String): String = when (unit) {
    ItemPick.UNIT_G -> stringResource(R.string.edit_unit_g)
    app.kalil.food.MyFoods.UNIT_SERVING -> stringResource(R.string.edit_unit_portion)
    else -> unit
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
