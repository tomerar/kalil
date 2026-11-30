package app.kalil.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.food.FoodBasis
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.food.MyFoodFilter
import app.kalil.food.MyFoods
import app.kalil.ui.components.EmptyState
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.formatNumber
import app.kalil.ui.theme.KalilTheme
import kotlin.math.roundToInt

/** What the My foods screen can ask for (one callback for the stateless screen). */
sealed interface MyFoodsEvent {
    data class Filter(val filter: MyFoodFilter) : MyFoodsEvent

    data class Query(val query: String) : MyFoodsEvent

    data class Open(val food: LibraryFoodEntity) : MyFoodsEvent

    data class Star(val food: LibraryFoodEntity) : MyFoodsEvent

    data class Rename(val id: String, val name: String) : MyFoodsEvent

    data class Archive(val food: LibraryFoodEntity, val archived: Boolean) : MyFoodsEvent

    data class Edit(val food: LibraryFoodEntity, val copy: Boolean) : MyFoodsEvent

    data class New(val kind: MyFoodKind) : MyFoodsEvent

    data class Draft(val draft: AmountDraft) : MyFoodsEvent

    data class Slot(val slot: MealSlot?) : MyFoodsEvent

    data object Log : MyFoodsEvent

    data object Dismiss : MyFoodsEvent

    /** 006 A-10: ⋮ "הצע שוב". */
    data class SuggestAgain(val food: LibraryFoodEntity) : MyFoodsEvent
}

@Composable
fun MyFoodsRoute(
    onBack: () -> Unit,
    onLogged: () -> Unit,
    onEdit: (id: String?, kind: MyFoodKind, copy: Boolean) -> Unit,
    viewModel: MyFoodsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val offer by viewModel.undoOffer.collectAsStateWithLifecycle()
    LaunchedEffect(state.logged) { if (state.logged) onLogged() }
    val snackbar = remember { SnackbarHostState() }
    // R6: a food's name (a restored " (n)" too) is one bidi-isolated run in the sentence
    val archivedName = app.kalil.ui.components.isolate((offer as? MyFoodsUndo.Archived)?.name.orEmpty())
    val restoredName = app.kalil.ui.components.isolate((offer as? MyFoodsUndo.Restored)?.name.orEmpty())
    val archived = stringResource(R.string.my_foods_archived_snack, archivedName)
    val restored = stringResource(R.string.my_foods_restored_snack, restoredName)
    val undoLabel = stringResource(R.string.action_undo)
    LaunchedEffect(offer) {
        val o = offer ?: return@LaunchedEffect
        val text = if (o is MyFoodsUndo.Archived) archived else restored
        val r = snackbar.showSnackbar(text, undoLabel, withDismissAction = true, duration = SnackbarDuration.Long)
        if (r == SnackbarResult.ActionPerformed) viewModel.undoLast() else viewModel.undoShown()
    }
    // 007 A-33: restoring a food whose name is taken asks first („שחזר בכל זאת“ / „ביטול“).
    val restoreClash by viewModel.restoreClash.collectAsStateWithLifecycle()
    restoreClash?.let { SaveClashDialog(it) { a -> viewModel.onRestoreClash(a) } }
    MyFoodsScreen(state, onBack, snackbar) { e ->
        when (e) {
            is MyFoodsEvent.Filter -> viewModel.onFilter(e.filter)
            is MyFoodsEvent.Query -> viewModel.onQuery(e.query)
            is MyFoodsEvent.Open -> viewModel.open(e.food)
            is MyFoodsEvent.Star -> viewModel.toggleFavorite(e.food)
            is MyFoodsEvent.Rename -> viewModel.rename(e.id, e.name)
            is MyFoodsEvent.Archive -> viewModel.setArchived(e.food, e.archived)
            is MyFoodsEvent.Edit -> onEdit(e.food.id, kindOf(e.food), e.copy)
            is MyFoodsEvent.New -> onEdit(null, e.kind, false)
            is MyFoodsEvent.Draft -> viewModel.onDraft(e.draft)
            is MyFoodsEvent.Slot -> viewModel.onSlot(e.slot)
            MyFoodsEvent.Log -> viewModel.log()
            MyFoodsEvent.Dismiss -> viewModel.dismiss()
            is MyFoodsEvent.SuggestAgain -> viewModel.suggestAgain(e.food)
        }
    }
}

fun kindOf(f: LibraryFoodEntity) = when {
    f.totalGrams != null -> MyFoodKind.RECIPE
    f.isMeal -> MyFoodKind.MEAL
    else -> MyFoodKind.FOOD
}

/** T412 My foods (US-L5, G23, ux: one list, filter chips, a tap → amount step → Log). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyFoodsScreen(
    state: MyFoodsUiState,
    onBack: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    onEvent: (MyFoodsEvent) -> Unit,
) {
    var renaming by remember { mutableStateOf<LibraryFoodEntity?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.my_foods_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
        floatingActionButton = { NewButton(onEvent) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item { Filters(state.filter) { onEvent(MyFoodsEvent.Filter(it)) } }
            item {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = { onEvent(MyFoodsEvent.Query(it)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    placeholder = { Text(stringResource(R.string.add_food_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (state.foods.isEmpty()) {
                item {
                    if (state.libraryEmpty) {
                        EmptyState(stringResource(R.string.my_foods_title), stringResource(R.string.my_foods_empty))
                    } else {
                        Text(
                            stringResource(emptyText(state.filter, state.query)),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
            items(state.foods, key = { it.id }) { f ->
                val off = MyFoods.dismissKeys(f).any { it in state.dismissed } // his id or its bank link (A-10)
                FoodRow(f, onEvent, onRename = { renaming = f }, suggestOff = off)
            }
            // Room for the FAB over the last row.
            item { Box(Modifier.heightIn(min = 88.dp)) }
        }
    }
    renaming?.let { f ->
        RenameDialog(f.name, onDismiss = { renaming = null }) { name ->
            onEvent(MyFoodsEvent.Rename(f.id, name))
            renaming = null
        }
    }
    state.step?.let { AmountSheet(it, state.slot, onEvent) }
}

@Composable
private fun Filters(selected: MyFoodFilter, onFilter: (MyFoodFilter) -> Unit) {
    FlowRow(
        Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MyFoodFilter.entries.forEach { f ->
            FilterChip(selected == f, { onFilter(f) }, { Text(stringResource(filterLabel(f))) })
        }
    }
}

/** F25 U1 (BUG-030): an empty filter says how something gets into it; a search with no match says just that. */
private fun emptyText(f: MyFoodFilter, query: String) = when {
    query.isNotBlank() -> R.string.my_foods_filter_empty
    else -> when (f) {
        MyFoodFilter.ALL -> R.string.my_foods_empty
        MyFoodFilter.FAVORITES -> R.string.my_foods_empty_favorites
        MyFoodFilter.MINE -> R.string.my_foods_empty_mine
        MyFoodFilter.MEALS -> R.string.my_foods_empty_meals
        MyFoodFilter.RECIPES -> R.string.my_foods_empty_recipes
        MyFoodFilter.ARCHIVED -> R.string.my_foods_empty_archived
    }
}

private fun filterLabel(f: MyFoodFilter) = when (f) {
    MyFoodFilter.ALL -> R.string.my_foods_filter_all
    MyFoodFilter.FAVORITES -> R.string.my_foods_filter_favorites
    MyFoodFilter.MINE -> R.string.my_foods_filter_mine
    MyFoodFilter.MEALS -> R.string.my_foods_filter_meals
    MyFoodFilter.RECIPES -> R.string.my_foods_filter_recipes
    MyFoodFilter.ARCHIVED -> R.string.my_foods_filter_archived
}

@Composable
private fun NewButton(onEvent: (MyFoodsEvent) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ExtendedFloatingActionButton(
            onClick = { open = true },
            icon = { Icon(Icons.Rounded.Add, null) },
            text = { Text(stringResource(R.string.my_foods_new)) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(
                MyFoodKind.FOOD to R.string.my_foods_new_food,
                MyFoodKind.RECIPE to R.string.my_foods_new_recipe,
                MyFoodKind.MEAL to R.string.my_foods_new_meal,
            ).forEach { (kind, label) ->
                DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = {
                    open = false
                    onEvent(MyFoodsEvent.New(kind))
                })
            }
        }
    }
}

/** One food: tap = amount step; star; ⋮ = edit, rename, duplicate & edit, archive/restore (also TalkBack actions). */
@Composable
private fun FoodRow(
    f: LibraryFoodEntity,
    onEvent: (MyFoodsEvent) -> Unit,
    onRename: () -> Unit,
    suggestOff: Boolean = false,
) {
    val suggestAgain = stringResource(R.string.my_foods_suggest_again)
    var menu by remember { mutableStateOf(false) }
    val archived = f.archivedAt != null
    val labels = MenuLabels(
        stringResource(R.string.action_edit),
        stringResource(R.string.my_foods_rename),
        stringResource(R.string.my_foods_duplicate),
        stringResource(if (archived) R.string.my_foods_restore else R.string.my_foods_archive),
    )
    val subtitle = subtitle(f)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button) { onEvent(MyFoodsEvent.Open(f)) }
            .semantics(mergeDescendants = true) {
                customActions = listOf(
                    CustomAccessibilityAction(labels.edit) {
                        true.also { onEvent(MyFoodsEvent.Edit(f, copy = false)) }
                    },
                    CustomAccessibilityAction(labels.rename) { true.also { onRename() } },
                    CustomAccessibilityAction(labels.duplicate) {
                        true.also { onEvent(MyFoodsEvent.Edit(f, copy = true)) }
                    },
                    CustomAccessibilityAction(labels.archive) {
                        true.also { onEvent(MyFoodsEvent.Archive(f, !archived)) }
                    },
                ) + if (suggestOff) {
                    listOf(
                        CustomAccessibilityAction(suggestAgain) {
                            true.also { onEvent(MyFoodsEvent.SuggestAgain(f)) }
                        },
                    )
                } else {
                    emptyList()
                }
            }
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(f.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val star = stringResource(if (f.favorite) R.string.my_foods_unstar else R.string.my_foods_star, f.name)
        IconToggleButton(
            checked = f.favorite,
            onCheckedChange = { onEvent(MyFoodsEvent.Star(f)) },
            modifier = Modifier.semantics { contentDescription = star },
        ) {
            Icon(
                if (f.favorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.run { if (f.favorite) primary else onSurfaceVariant },
            )
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Rounded.MoreVert, stringResource(R.string.cd_more_options, f.name))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(labels.edit) }, onClick = {
                    menu = false
                    onEvent(MyFoodsEvent.Edit(f, copy = false))
                })
                DropdownMenuItem(text = { Text(labels.rename) }, onClick = {
                    menu = false
                    onRename()
                })
                DropdownMenuItem(text = { Text(labels.duplicate) }, onClick = {
                    menu = false
                    onEvent(MyFoodsEvent.Edit(f, copy = true))
                })
                DropdownMenuItem(text = { Text(labels.archive) }, onClick = {
                    menu = false
                    onEvent(MyFoodsEvent.Archive(f, !archived))
                })
                if (suggestOff) {
                    DropdownMenuItem(text = { Text(suggestAgain) }, onClick = {
                        menu = false
                        onEvent(MyFoodsEvent.SuggestAgain(f))
                    })
                }
            }
        }
    }
}

private data class MenuLabels(val edit: String, val rename: String, val duplicate: String, val archive: String)

@Composable
private fun subtitle(f: LibraryFoodEntity): String {
    val def = MyFoods.definition(f)
    val kcal = formatNumber(f.kcalPerServing.roundToInt())
    return when {
        f.totalGrams != null ->
            stringResource(R.string.my_foods_recipe_line, formatNumber((def.per100g()?.kcal ?: 0.0).roundToInt()))
        f.isMeal -> stringResource(R.string.my_foods_meal_line, kcal)
        def.basis == FoodBasis.PER_100G -> stringResource(R.string.my_foods_per100, kcal)
        f.servingGrams != null ->
            stringResource(R.string.my_foods_per_portion_g, kcal, formatNumber(f.servingGrams.roundToInt()))
        else -> stringResource(R.string.my_foods_per_portion, kcal)
    }
}

@Composable
private fun RenameDialog(current: String, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.my_foods_rename)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.my_food_name)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onRename(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/**
 * The amount step (US-L4/L5): the usual amount pre-filled (G23), units of this food (grams, portions, named portions,
 * a part of a recipe), the meal, and Log with the calories it adds. Log = the 2nd tap from the list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AmountSheet(step: AmountStep, slot: MealSlot?, onEvent: (MyFoodsEvent) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = { onEvent(MyFoodsEvent.Dismiss) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        AmountStepContent(step, slot, onEvent)
    }
}

@Composable
fun AmountStepContent(step: AmountStep, slot: MealSlot?, onEvent: (MyFoodsEvent) -> Unit) {
    val draft = step.draft
    Column(
        Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            step.food.name,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
        )
        Text(
            stringResource(R.string.my_foods_how_much),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            step.units.forEach { u ->
                FilterChip(
                    draft.unit == u,
                    { onEvent(MyFoodsEvent.Draft(switchUnit(step, u))) },
                    { Text(unitLabel(u)) },
                )
            }
        }
        if (draft.unit == AmountUnit.Share) {
            ShareChips(draft) { onEvent(MyFoodsEvent.Draft(it)) }
        } else {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
            OutlinedTextField(
                value = draft.text,
                onValueChange = { v ->
                    val clean = v.filter { it.isDigit() || it == '.' || it == ',' }.take(MAX_CHARS)
                    onEvent(MyFoodsEvent.Draft(draft.copy(text = clean)))
                },
                label = { Text(stringResource(R.string.edit_amount_of, step.food.name)) },
                suffix = { Text(unitLabel(draft.unit)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (step.preview != null) onEvent(MyFoodsEvent.Log) }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focus),
            )
            TimesChips(step) { onEvent(MyFoodsEvent.Draft(it)) }
        }
        // FR-M23: the amount step is a later step — the meal shows as „לארוחת X ▾“.
        app.kalil.ui.components.MealPickerCompact(slot, { onEvent(MyFoodsEvent.Slot(it)) })
        val kcal = step.preview?.kcal?.roundToInt() ?: 0
        Button(
            onClick = { onEvent(MyFoodsEvent.Log) },
            enabled = step.preview != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp),
        ) {
            Text(stringResource(R.string.my_foods_log_kcal, formatNumber(kcal)))
        }
    }
}

/** T407 (US-L4): ×½ / ×1 / ×2 of the usual amount (in the unit shown; another unit: of what is typed). */
@Composable
private fun TimesChips(step: AmountStep, onDraft: (AmountDraft) -> Unit) {
    val base = step.usual.takeIf { it.unit == step.draft.unit } ?: step.draft
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple(HALF, R.string.edit_half, R.string.amount_half_cd),
            Triple(1.0, R.string.amount_times_one, R.string.amount_usual_cd),
            Triple(2.0, R.string.edit_double, R.string.amount_double_cd),
        ).forEach { (k, label, cd) ->
            val description = stringResource(cd)
            androidx.compose.material3.AssistChip(
                onClick = { onDraft(base.times(k)) },
                label = { Text(app.kalil.ui.components.ltr(stringResource(label))) }, // "×½", never "½×" in Hebrew
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = description },
            )
        }
    }
}

/** Switching unit keeps a sensible number: grams of a portion become its weight; a new portion starts at 1. */
private fun switchUnit(step: AmountStep, u: AmountUnit): AmountDraft {
    val grams = step.previewGrams
    return when (u) {
        AmountUnit.Grams -> AmountDraft(u, grams?.let(AmountDraft::fmt) ?: "100")
        AmountUnit.Share -> AmountDraft(u, "", step.draft.share)
        else -> AmountDraft(u, "1")
    }
}

@Composable
private fun ShareChips(draft: AmountDraft, onDraft: (AmountDraft) -> Unit) {
    val shares = listOf(
        QUARTER to R.string.my_foods_share_quarter,
        THIRD to R.string.my_foods_share_third,
        HALF to R.string.my_foods_share_half,
        1.0 to R.string.my_foods_share_all,
    )
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        shares.forEach { (fraction, label) ->
            val text = stringResource(label)
            val cd = stringResource(R.string.my_foods_share_cd, text)
            FilterChip(
                draft.share == fraction,
                { onDraft(draft.copy(share = fraction)) },
                { Text(text) },
                modifier = Modifier.semantics { contentDescription = cd },
            )
        }
    }
}

@Composable
private fun unitLabel(u: AmountUnit): String = when (u) {
    AmountUnit.Grams -> stringResource(R.string.edit_unit_g)
    AmountUnit.Servings -> stringResource(R.string.edit_unit_portion)
    is AmountUnit.Portion -> u.name
    AmountUnit.Share -> stringResource(R.string.my_foods_unit_share)
}

private const val MAX_CHARS = 7
private const val QUARTER = 0.25
private const val THIRD = 1.0 / 3
private const val HALF = 0.5

@KalilPreviews
@Composable
private fun MyFoodsPreview() = KalilTheme {
    MyFoodsScreen(MyFoodsUiState(foods = MyFoodsSamples.foods), {}) {}
}
