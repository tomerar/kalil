package app.kalil.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.food.NutritionValidator
import app.kalil.core.food.roundKcal
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.food.MyFoods
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.LabeledSwitch
import app.kalil.ui.components.RejectOnInvalid
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.components.shakeOn
import app.kalil.ui.components.typedDecimal
import app.kalil.ui.theme.KalilTheme

/** Everything the form can do, for the stateless screen. */
class MyFoodEditActions(
    val onBack: () -> Unit = {},
    val onEdit: (MyFoodForm.() -> MyFoodForm) -> Unit = {},
    val onPart: (Int, PartForm) -> Unit = { _, _ -> },
    val onAddPart: () -> Unit = {},
    val onRemovePart: (Int) -> Unit = {},
    val onAddPortion: () -> Unit = {},
    val onRemovePortion: (Int) -> Unit = {},
    val onQuery: (String) -> Unit = {},
    val onPick: (LibraryFoodEntity) -> Unit = {},
    /** 007 A-17: a part's name typed (its autocomplete) and a pick into that part. */
    val onPartName: (Int, PartForm) -> Unit = { i, p -> onPart(i, p) },
    val onPickInto: (Int, LibraryFoodEntity) -> Unit = { _, f -> onPick(f) },
    val onSlot: (MealSlot?) -> Unit = {},
    val onSave: () -> Unit = {},
)

@Composable
fun MyFoodEditRoute(
    onBack: () -> Unit,
    onSaved: (logged: Boolean) -> Unit,
    viewModel: MyFoodEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val resources = androidx.compose.ui.platform.LocalResources.current // configuration-aware (lint)
    LaunchedEffect(Unit) { viewModel.start { resources.getString(R.string.my_food_copy_name, it) } }
    // 006 A-16 (T511): a bank ingredient is named in the language on screen, as in Add food.
    val hebrew = app.kalil.i18n.AppLanguage.fromTag(
        androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language,
    ) == app.kalil.i18n.AppLanguage.HEBREW
    LaunchedEffect(hebrew) { viewModel.setHebrew(hebrew) }
    LaunchedEffect(state.done) { if (state.done) onSaved(state.logged) }
    // 007 FR-M12 (review R5): a new food with a taken name asks „שמור כחדש / ביטול“ first.
    state.clash?.let { SaveClashDialog(it, viewModel::onClash) }
    MyFoodEditScreen(
        state,
        MyFoodEditActions(
            onBack = onBack,
            onEdit = { viewModel.edit(it) },
            onPart = viewModel::onPart,
            onAddPart = viewModel::addPart,
            onRemovePart = viewModel::removePart,
            onAddPortion = viewModel::addPortion,
            onRemovePortion = viewModel::removePortion,
            onQuery = { viewModel.onQuery(it) },
            onPick = viewModel::pick,
            onPartName = viewModel::onPartName,
            onPickInto = viewModel::pickInto,
            onSlot = viewModel::onSlot,
            onSave = { viewModel.save() },
        ),
    )
}

/**
 * T412 form (G23): name, per 100 g (default) or per portion, values in label order, named portions, favorite.
 * T415 recipe: ingredients (typed or from My foods) + total cooked weight. A meal: its parts. T413: from a label, with
 * the barcode, "How much did you eat?" and Save and log. Save stays visible at the bottom.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyFoodEditScreen(state: MyFoodEditUiState, actions: MyFoodEditActions) {
    val form = state.form
    RejectOnInvalid(state.rejects)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(title(form.kind, state.editing))) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 2.dp) {
                Button(
                    onClick = actions.onSave,
                    enabled = !state.saving,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(16.dp).shakeOn(state.rejects),
                ) {
                    Text(stringResource(if (form.barcode != null) R.string.my_food_save_log else R.string.action_save))
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            form.barcode?.let { code ->
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        stringResource(R.string.my_food_barcode, ltr(code)),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        stringResource(R.string.barcode_create_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TextInput(
                form.name,
                R.string.my_food_name,
                isError = state.problem == FormProblem.NAME,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) { v -> actions.onEdit { copy(name = v) } }
            // 006 T509 (FR-B11, A-24): where the values come from.
            state.source?.let { src ->
                Text(
                    stringResource(
                        when (src) {
                            FoodValuesSource.MOH -> R.string.bank_source_moh
                            FoodValuesSource.USDA -> R.string.bank_source_usda
                            FoodValuesSource.YOURS -> R.string.bank_source_yours
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            when (form.kind) {
                MyFoodKind.FOOD -> FoodFields(state, actions)
                MyFoodKind.RECIPE, MyFoodKind.MEAL -> PartFields(state, actions)
            }
            Problem(state.problem)
            LabeledSwitch(
                stringResource(R.string.my_food_favorite),
                form.favorite,
                { on -> actions.onEdit { copy(favorite = on) } },
                Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

private fun title(kind: MyFoodKind, editing: Boolean) = when (kind) {
    MyFoodKind.FOOD -> if (editing) R.string.my_food_edit_title else R.string.my_food_new_title
    MyFoodKind.RECIPE -> if (editing) R.string.my_recipe_edit_title else R.string.my_recipe_new_title
    MyFoodKind.MEAL -> if (editing) R.string.my_meal_edit_title else R.string.my_meal_new_title
}

@Composable
private fun FoodFields(state: MyFoodEditUiState, actions: MyFoodEditActions) {
    val form = state.form
    val valuesBad = state.problem == FormProblem.KCAL
    // BUG-029: a macro the form refused is marked on its own field, not only in the message.
    val macroBad = { v: String -> valuesBad || (state.problem == FormProblem.MACROS && !macroOk(v)) }
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(form.per100, { actions.onEdit { copy(per100 = true) } }, {
            Text(stringResource(R.string.my_food_basis_100))
        })
        FilterChip(!form.per100, { actions.onEdit { copy(per100 = false) } }, {
            Text(stringResource(R.string.my_food_basis_portion))
        })
    }
    Text(
        stringResource(R.string.my_food_label_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    if (!form.per100) {
        Num(
            form.servingGrams,
            R.string.my_food_serving_grams,
            R.string.unit_g,
            state.problem == FormProblem.WEIGHT || state.problem == FormProblem.BARCODE_WEIGHT,
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) { v -> actions.onEdit { copy(servingGrams = v) } }
    }
    // Label order (Israeli label): energy, protein, carbohydrates, fat.
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Num(form.kcal, R.string.manual_kcal, R.string.unit_kcal, valuesBad, Modifier.weight(1f)) { v ->
            actions.onEdit { copy(kcal = v) }
        }
        Num(form.protein, R.string.manual_protein, R.string.unit_g, macroBad(form.protein), Modifier.weight(1f)) { v ->
            actions.onEdit { copy(protein = v) }
        }
    }
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Num(form.carbs, R.string.manual_carbs, R.string.unit_g, macroBad(form.carbs), Modifier.weight(1f)) { v ->
            actions.onEdit { copy(carbs = v) }
        }
        Num(form.fat, R.string.manual_fat, R.string.unit_g, macroBad(form.fat), Modifier.weight(1f)) { v ->
            actions.onEdit { copy(fat = v) }
        }
    }
    if (state.mismatch && state.problem == null) {
        Text(
            stringResource(R.string.manual_macro_mismatch),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
    Portions(state, actions)
    if (form.barcode != null) {
        Num(
            form.eatenGrams,
            R.string.my_food_eaten,
            R.string.unit_g,
            state.problem == FormProblem.EATEN,
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) { v -> actions.onEdit { copy(eatenGrams = v) } }
        app.kalil.ui.components.MealPicker(state.slot, actions.onSlot)
    }
}

@Composable
private fun Portions(state: MyFoodEditUiState, actions: MyFoodEditActions) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.my_food_portions),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.my_food_portions_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.form.portions.forEachIndexed { i, p ->
            val bad = i in state.badPortions
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextInput(p.name, R.string.my_food_portion_name, bad, Modifier.weight(1f)) { v ->
                    actions.onEdit { copy(portions = portions.toMutableList().also { it[i] = p.copy(name = v) }) }
                }
                Num(p.grams, R.string.my_food_portion_grams, R.string.unit_g, bad, Modifier.weight(1f)) { v ->
                    actions.onEdit { copy(portions = portions.toMutableList().also { it[i] = p.copy(grams = v) }) }
                }
                IconButton(onClick = { actions.onRemovePortion(i) }) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.my_food_remove_portion))
                }
            }
        }
        TextButton(onClick = actions.onAddPortion) { Text(stringResource(R.string.my_food_add_portion)) }
    }
}

@Composable
private fun PartFields(state: MyFoodEditUiState, actions: MyFoodEditActions) {
    val form = state.form
    Text(
        stringResource(if (form.kind == MyFoodKind.RECIPE) R.string.my_recipe_ingredients else R.string.my_meal_items),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
    )
    // 007 A-17 (P11): each part is the one item editor; its name field is the ingredient picker (no second search).
    form.parts.forEachIndexed { i, p ->
        val rows = if (state.suggestFor == i && state.query == p.name) state.suggestions else emptyList()
        PartEditor(
            p,
            i in state.badParts,
            suggestions = rows.map { f -> partSuggestion(f) },
            onChange = { actions.onPart(i, it) },
            onName = { actions.onPartName(i, it) },
            onPick = { s -> actions.onPickInto(i, s.entity) },
        ) { actions.onRemovePart(i) }
    }
    TextButton(onClick = actions.onAddPart, modifier = Modifier.padding(horizontal = 8.dp)) {
        Text(stringResource(R.string.my_recipe_add_ingredient))
    }
    if (form.kind == MyFoodKind.RECIPE) {
        Num(
            form.cookedGrams,
            R.string.my_recipe_cooked,
            R.string.unit_g,
            state.problem == FormProblem.COOKED,
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) { v -> actions.onEdit { copy(cookedGrams = v) } }
        Text(
            stringResource(R.string.my_recipe_cooked_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
    state.total?.let { total ->
        Column(Modifier.padding(horizontal = 16.dp).semantics(mergeDescendants = true) {}) {
            Text(
                stringResource(R.string.my_recipe_total, formatNumber(total.kcal.roundKcal())),
                style = MaterialTheme.typography.titleSmall,
            )
            state.totalPer100?.let {
                Text(
                    stringResource(R.string.my_recipe_per100, formatNumber(it.kcal.roundKcal())),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/** A suggestion row for a part: the food at its usual amount (bank foods arrive as their transient rows). */
private fun partSuggestion(f: LibraryFoodEntity): app.kalil.food.Suggestion {
    val amount = MyFoods.usual(f)
    val kcal = app.kalil.ui.add.AddFoodViewModel.rowKcal(f, amount) ?: f.kcalPerServing
    // a transient bank row is not in his library (no use count, no last use): shown under „בסיסי“
    val bank = MyFoods.bankLink(f)?.takeIf { f.useCount == 0 && f.lastUsedAt == null }
    return app.kalil.food.Suggestion(f, null, amount, kcal, basic = bank != null)
}

@Suppress("LongParameterList")
@Composable
private fun PartEditor(
    part: PartForm,
    bad: Boolean,
    suggestions: List<app.kalil.food.Suggestion>,
    onChange: (PartForm) -> Unit,
    onName: (PartForm) -> Unit,
    onPick: (app.kalil.food.Suggestion) -> Unit,
    onRemove: () -> Unit,
) {
    app.kalil.ui.components.ItemEditor(
        values = app.kalil.ui.components.EditorValues(
            part.name,
            part.kcal,
            part.protein,
            part.carbs,
            part.fat,
            part.grams,
        ),
        onValues = { v ->
            when {
                v.name != part.name -> onName(part.copy(name = v.name))
                v.grams != part.grams -> onChange(part.copy(grams = v.grams.orEmpty()))
                // a typed value is his: the part stops following its per-100 g values
                else -> onChange(
                    part.copy(kcal = v.kcal, protein = v.protein, carbs = v.carbs, fat = v.fat, per100 = null),
                )
            }
        },
        suggestions = suggestions,
        onPick = onPick,
        modifier = Modifier.padding(horizontal = 16.dp),
        problem = when {
            bad && part.name.isBlank() -> app.kalil.ui.components.EditorField.NAME
            bad && app.kalil.ui.components.macrosAboveMax(part.protein, part.carbs, part.fat) ->
                app.kalil.ui.components.EditorField.MACROS
            bad -> app.kalil.ui.components.EditorField.KCAL
            else -> null
        },
        onRemove = onRemove,
    )
}

@Composable
private fun Problem(problem: FormProblem?) {
    problem ?: return
    val maxGrams = formatNumber(NutritionValidator.MAX_GRAMS_PER_ITEM.toInt())
    val text = when (problem) {
        FormProblem.NAME -> stringResource(R.string.error_item_name)
        FormProblem.KCAL -> stringResource(R.string.my_food_err_kcal)
        FormProblem.MACROS -> stringResource(R.string.error_item_macros)
        FormProblem.MACROS_MAX -> stringResource(
            R.string.error_item_macros_max,
            formatNumber(NutritionValidator.MAX_MACRO_G.toInt()),
        )
        FormProblem.WEIGHT, FormProblem.EATEN -> stringResource(R.string.error_range_grams, maxGrams)
        FormProblem.BARCODE_WEIGHT -> stringResource(R.string.my_food_err_barcode_weight)
        FormProblem.PORTIONS -> stringResource(R.string.my_food_err_portions)
        FormProblem.PARTS -> stringResource(R.string.my_food_err_parts)
        FormProblem.COOKED -> stringResource(R.string.my_food_err_cooked)
        FormProblem.GONE -> stringResource(R.string.my_food_err_gone)
    }
    Text(
        text,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun TextInput(value: String, label: Int, isError: Boolean, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        modifier = modifier,
    )
}

@Composable
private fun Num(
    value: String,
    label: Int,
    unit: Int,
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
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        modifier = modifier,
    )
}

private const val MAX_CHARS = 7

/** A macro as typed: empty, or a number of grams ≥ 0 ("," is a decimal separator) — the form's own rule. */
private fun macroOk(v: String) =
    v.isBlank() || typedDecimal(v).toDoubleOrNull()?.let { it.isFinite() && it >= 0 } == true

@KalilPreviews
@Composable
private fun MyFoodEditPreview() = KalilTheme {
    MyFoodEditScreen(MyFoodsSamples.foodForm, MyFoodEditActions())
}

@KalilPreviews
@Composable
private fun MyRecipeEditPreview() = KalilTheme {
    MyFoodEditScreen(MyFoodsSamples.recipeForm, MyFoodEditActions())
}
