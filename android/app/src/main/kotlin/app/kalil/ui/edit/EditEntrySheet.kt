package app.kalil.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.food.AmountUnit
import app.kalil.core.food.NutritionValidator
import app.kalil.core.model.MealSlot
import app.kalil.ui.add.ItemForm
import app.kalil.ui.add.ManualItemCard
import app.kalil.ui.add.itemProblem
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.RejectOnInvalid
import app.kalil.ui.components.shakeOn
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** What the sheet's controls do (the ViewModel's handlers; no-ops in previews). */
class EditEntryActions(
    val onAmount: (Int, String) -> Unit = { _, _ -> },
    val onUnit: (Int, AmountUnit) -> Unit = { _, _ -> },
    val onValues: (Int, ItemValues) -> Unit = { _, _ -> },
    val onScale: (Double) -> Unit = {},
    val onRemoveItem: (Int) -> Unit = {},
    val onMoveItem: (Int, MealSlot?, LocalDate) -> Unit = { _, _, _ -> },
    val onSlot: (MealSlot) -> Unit = {},
    val onStepDay: (Long) -> Unit = {},
    val onTime: (Int, Int) -> Unit = { _, _ -> },
    val onNote: (String) -> Unit = {},
    val onSave: () -> Unit = {},
    val onDuplicate: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onKeepMine: () -> Unit = {},
    val onUseLatest: () -> Unit = {},
    val onStartNewItem: () -> Unit = {},
    val onNewItem: (ItemForm) -> Unit = {},
    val onCancelNewItem: () -> Unit = {},
    /** 007 T529: a suggestion swaps the item; Undo in the editor puts it back (A-18). */
    val onSwap: (Int, app.kalil.food.Suggestion) -> Unit = { _, _ -> },
    val onUnswap: (Int) -> Unit = {},
    /** 012 T629 (FR-W51): the item editor's „כל הארוחה (N פריטים)“, its ×½ ×1 ×2 and its „מחק“. */
    val onWholeMeal: () -> Unit = {},
    val onScaleItem: (Int, Double) -> Unit = { _, _ -> },
    val onDeleteItem: () -> Unit = {},
)

fun EditEntryViewModel.actions() = EditEntryActions(
    onAmount = ::onAmount,
    onUnit = ::onUnit,
    onValues = ::onValues,
    onScale = ::scale,
    onRemoveItem = ::removeItem,
    onMoveItem = { i, s, d -> moveItem(i, s, d) },
    onSlot = ::onSlot,
    onStepDay = ::stepDay,
    onTime = ::onTime,
    onNote = ::onNote,
    onSave = { save() },
    onDuplicate = { duplicate() },
    onDelete = { delete() },
    onKeepMine = { keepMine() },
    onUseLatest = { useLatest() },
    onStartNewItem = ::startNewItem,
    onNewItem = ::onNewItem,
    onCancelNewItem = ::cancelNewItem,
    onSwap = ::swap,
    onUnswap = ::unswap,
    onWholeMeal = ::wholeMeal,
    onScaleItem = { i, k -> scaleItem(i, k) },
    onDeleteItem = { deleteItem() },
)

/** T403: the one editor for a logged meal (US-L1), as a bottom sheet over Today. Closes when the work is done. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditEntrySheet(
    viewModel: EditEntryViewModel,
    onClose: () -> Unit,
    onNotSaved: (NotSaved) -> Unit = { onClose() },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onClose() }
    val hebrew = app.kalil.i18n.AppLanguage.fromTag(
        androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language,
    ) == app.kalil.i18n.AppLanguage.HEBREW
    LaunchedEffect(hebrew) { viewModel.setHebrew(hebrew) }
    // FT2-01: a draft that couldn't be saved closes the sheet too - Today offers "Not saved … · Keep editing" (FT3-01).
    val notSaved by androidx.compose.runtime.rememberUpdatedState(onNotSaved)
    LaunchedEffect(viewModel) { viewModel.closedUnsaved.collect { notSaved(it) } }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // FT-05 (P9): a swipe down, a tap outside or Back keeps his changes — saved with "Meal updated · Undo". FT2-01:
    // the sheet never bounces back; FT2-16: a save already running finishes first.
    ModalBottomSheet(
        onDismissRequest = { viewModel.dismiss() },
        sheetState = sheet,
    ) {
        EditEntryContent(state, viewModel.actions())
    }
}

/** The sheet's content (stateless; previews and screenshots render it directly). */
@Composable
fun EditEntryContent(state: EditEntryUiState, actions: EditEntryActions, modifier: Modifier = Modifier) {
    val form = state.form ?: return
    RejectOnInvalid(state.rejects)
    val scroll = rememberScrollState()
    LaunchedEffect(state.conflict) { if (state.conflict) scroll.animateScrollTo(0) }
    val firstAmount = remember { FocusRequester() }
    // US-L1: the keypad opens on the first item's amount, its digits selected — typing replaces them (012 T629: on
    // the item's amount in its item editor).
    LaunchedEffect(form.entryId, state.focusIndex) { runCatching { firstAmount.requestFocus() } }
    Column(modifier.fillMaxWidth()) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(scroll).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.focusIndex >= 0) {
                ItemFields(state, form, actions, firstAmount)
            } else {
                EditFields(state, form, actions, firstAmount)
            }
        }
        // FT-05: Save stays in view — pinned under the fields, above the keypad.
        androidx.compose.material3.HorizontalDivider()
        EditButtons(state, actions)
    }
}

@Composable
private fun EditFields(
    state: EditEntryUiState,
    form: EditForm,
    actions: EditEntryActions,
    firstAmount: FocusRequester,
) {
    Text(
        stringResource(R.string.edit_sheet_title, state.kcal),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
    )
    if (state.conflict) ConflictBanner(state.entryDeleted, actions.onKeepMine, actions.onUseLatest)
    form.items.forEachIndexed { index, item ->
        ItemCard(
            item = item,
            invalid = index in state.invalid,
            canRemove = form.items.size > 1,
            currentSlot = form.slot,
            focus = firstAmount.takeIf { index == 0 },
            actions = actions,
            index = index,
            moveDays = LocalDate.parse(form.day) to LocalDate.parse(form.today),
            suggestions = if (state.suggestFor == index) state.suggestions else emptyList(),
        )
    }
    NewItem(state, actions)
    // ×½ / ×2 have nothing to scale in an empty meal (T409).
    if (form.items.isNotEmpty()) ScaleChips(actions)
    Label(R.string.edit_meal)
    // L14 / FR-M22: the one meal picker; the edit sheet keeps „אחר“ (a logged meal can be moved there, 1.5.0).
    app.kalil.ui.components.MealPicker(form.slot, actions.onSlot, showOther = true)
    DayAndTime(form, state.canGoLater, actions)
    OutlinedTextField(
        value = form.note,
        onValueChange = actions.onNote,
        label = { Text(stringResource(R.string.edit_note)) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )
}

/**
 * 012 T629 (FR-W51, ux §13.5, 011 mockup 4): one item of a multi-item meal — its card (amount, units, values), its
 * own ×½ ×1 ×2, and „כל הארוחה (N פריטים)“ to the whole meal's editor (time, meal, delete all) with the same draft.
 */
@Composable
private fun ItemFields(
    state: EditEntryUiState,
    form: EditForm,
    actions: EditEntryActions,
    firstAmount: FocusRequester,
) {
    val index = state.focusIndex
    val item = form.items[index]
    if (state.conflict) ConflictBanner(state.entryDeleted, actions.onKeepMine, actions.onUseLatest)
    ItemCard(
        item = item,
        invalid = index in state.invalid,
        canRemove = false,
        currentSlot = form.slot,
        focus = firstAmount,
        actions = actions,
        index = index,
        moveDays = LocalDate.parse(form.day) to LocalDate.parse(form.today),
        suggestions = if (state.suggestFor == index) state.suggestions else emptyList(),
    )
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple(HALF, R.string.edit_half, R.string.item_half_cd),
            Triple(1.0, R.string.amount_times_one, R.string.item_as_logged_cd),
            Triple(2.0, R.string.edit_double, R.string.item_double_cd),
        ).forEach { (k, label, cd) ->
            val description = stringResource(cd)
            AssistChip(
                onClick = { actions.onScaleItem(index, k) },
                label = { Text(stringResource(label), style = ltr()) },
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = description },
            )
        }
    }
    val n = form.items.size
    TextButton(
        onClick = actions.onWholeMeal,
        modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp),
    ) { Text(androidx.compose.ui.res.pluralStringResource(R.plurals.editor_whole_entry, n, n)) }
}

@Composable
private fun EditButtons(state: EditEntryUiState, actions: EditEntryActions) {
    val itemMode = state.focusIndex >= 0
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 012 T629: in the item editor „מחק“ removes the item (the change bar undoes it, P9).
        TextButton(
            onClick = if (itemMode) actions.onDeleteItem else actions.onDelete,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.action_delete))
        }
        // FT2-13: nothing to duplicate in an empty meal; the item editor duplicates nothing (the row's ⋮ does).
        if (state.form?.items?.isNotEmpty() == true && !itemMode) {
            TextButton(onClick = actions.onDuplicate, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_duplicate))
            }
        }
        Button(
            onClick = actions.onSave,
            enabled = !state.saving,
            modifier = Modifier.heightIn(min = 48.dp).shakeOn(state.rejects),
        ) {
            Text(stringResource(R.string.action_save))
        }
    }
}

/**
 * T409 (BUG-024): "+ Add item" and the new item's form (manual entry's card and rules). A meal with no items says
 * so and opens with the form, so an old pending photo can be filled in here.
 */
@Composable
private fun NewItem(state: EditEntryUiState, actions: EditEntryActions) {
    val form = state.form ?: return
    val item = state.newItem
    if (form.items.isEmpty()) {
        Text(
            stringResource(R.string.edit_no_items),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
    if (item != null) {
        ManualItemCard(
            item = item,
            invalid = state.newItemInvalid,
            mismatch = itemProblem(item) == null &&
                NutritionValidator.macroMismatch(
                    item.kcal.num() ?: 0.0,
                    item.protein.num() ?: 0.0,
                    item.carbs.num() ?: 0.0,
                    item.fat.num() ?: 0.0,
                ),
            canRemove = form.items.isNotEmpty(),
            onChange = actions.onNewItem,
            onRemove = actions.onCancelNewItem,
        )
    }
    TextButton(
        onClick = actions.onStartNewItem,
        modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp),
    ) {
        Text(
            stringResource(
                if (item == null ||
                    form.items.isEmpty()
                ) {
                    R.string.edit_add_item
                } else {
                    R.string.manual_add_item
                },
            ),
        )
    }
}

/** Meal-level ×½ / ×2 (every item, amounts included). */
@Composable
private fun ScaleChips(actions: EditEntryActions) {
    FlowRow(
        Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // FT-04: the chips change every item — said in words next to them.
        Text(stringResource(R.string.edit_whole_meal), style = MaterialTheme.typography.labelLarge)
        val half = stringResource(R.string.edit_half_cd)
        val double = stringResource(R.string.edit_double_cd)
        AssistChip(
            onClick = { actions.onScale(HALF) },
            label = { Text(stringResource(R.string.edit_half), style = ltr()) },
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = half },
        )
        AssistChip(
            onClick = { actions.onScale(2.0) },
            label = { Text(stringResource(R.string.edit_double), style = ltr()) },
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = double },
        )
    }
}

@Composable
private fun Label(text: Int) = Text(
    stringResource(text),
    style = MaterialTheme.typography.labelLarge,
    modifier = Modifier.padding(horizontal = 16.dp),
)

@Suppress("LongParameterList")
@Composable
private fun ItemCard(
    item: EditItem,
    invalid: Boolean,
    canRemove: Boolean,
    currentSlot: MealSlot,
    focus: FocusRequester?,
    actions: EditEntryActions,
    index: Int,
    /** The meal's day and today: where "Move this item" can go. */
    moveDays: Pair<LocalDate, LocalDate>,
    suggestions: List<app.kalil.food.Suggestion> = emptyList(),
) {
    var editValues by rememberSaveable(item.id) { mutableStateOf(false) }
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.values.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                var moving by rememberSaveable(item.id) { mutableStateOf(false) }
                ItemMenu(item.values.name, canRemove, onValues = { editValues = !editValues }, onMove = {
                    moving = true
                }) { actions.onRemoveItem(index) }
                if (moving) {
                    // T406 (G19): the same targets as Today's Move — a meal, the shown day, next days up to +7.
                    app.kalil.ui.today.MoveCopyDialog(
                        app.kalil.ui.today.MoveCopyRequest(listOf(item.id), copy = false, setOf(currentSlot)),
                        days = app.kalil.ui.today.targetDays(moveDays.first, moveDays.second),
                        today = moveDays.second,
                        onPick = { days, slot ->
                            moving = false
                            actions.onMoveItem(index, slot, days.first())
                        },
                        onDismiss = { moving = false },
                        shown = moveDays.first,
                    )
                }
            }
            AmountField(
                amount = item.amount,
                name = item.values.name,
                isError = invalid,
                focus = focus,
                onChange = { actions.onAmount(index, it) },
                onDone = actions.onSave,
            )
            UnitChips(item.unit) { actions.onUnit(index, it) }
            // T407: a counted item reads as logged — "2 slices · 60 g" — and both scale with the amount.
            val shown = item.shownPortion()
            if (shown.qty != null && item.unitLabel != null) {
                app.kalil.ui.components.itemAmountText(shown.qty, item.unitLabel, shown.grams)?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(
                stringResource(
                    R.string.edit_item_values,
                    item.values.kcal,
                    item.values.protein,
                    item.values.carbs,
                    item.values.fat,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // The live rescale is announced as he types (polite).
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (editValues) {
                // 007 T529 (FR-M26): the one item editor — its name suggests his foods and the bank
                app.kalil.ui.components.ItemEditor(
                    values = app.kalil.ui.components.EditorValues(
                        item.values.name,
                        item.values.kcal,
                        item.values.protein,
                        item.values.carbs,
                        item.values.fat,
                    ),
                    onValues = { v -> actions.onValues(index, ItemValues(v.name, v.kcal, v.protein, v.carbs, v.fat)) },
                    suggestions = suggestions,
                    onPick = { actions.onSwap(index, it) },
                )
                if (item.swapped != null) {
                    androidx.compose.material3.TextButton(
                        onClick = { actions.onUnswap(index) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.edit_unswap)) }
                }
            }
            if (invalid) {
                val v = item.values
                Text(
                    if (app.kalil.ui.components.macrosAboveMax(v.protein, v.carbs, v.fat)) {
                        stringResource(
                            R.string.error_item_macros_max,
                            app.kalil.ui.components.formatNumber(
                                app.kalil.core.food.NutritionValidator.MAX_MACRO_G.toInt(),
                            ),
                        )
                    } else {
                        stringResource(R.string.edit_item_error)
                    },
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

@Composable
private fun ItemMenu(name: String, canRemove: Boolean, onValues: () -> Unit, onMove: () -> Unit, onRemove: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(Icons.Rounded.MoreVert, stringResource(R.string.cd_more_options, name))
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        DropdownMenuItem(text = { Text(stringResource(R.string.edit_move_item)) }, onClick = {
            open = false
            onMove() // T406: the shared Move picker (meal, day, next days)
        })
        DropdownMenuItem(text = { Text(stringResource(R.string.edit_values)) }, onClick = {
            open = false
            onValues()
        })
        if (canRemove) {
            DropdownMenuItem(text = { Text(stringResource(R.string.manual_remove_item)) }, onClick = {
                open = false
                onRemove()
            })
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun AmountField(
    amount: String,
    name: String,
    isError: Boolean,
    focus: FocusRequester?,
    onChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    // Only the first amount opens pre-selected (typing replaces it); others put the cursor at the end.
    val start = if (focus != null) 0 else amount.length
    var field by remember { mutableStateOf(TextFieldValue(amount, TextRange(start, amount.length))) }
    // ×½ / ×2 or a unit change rewrote the amount: show it (cursor at the end).
    if (field.text != amount) field = TextFieldValue(amount, TextRange(amount.length))
    val label = stringResource(R.string.edit_amount_of, name)
    OutlinedTextField(
        value = field,
        onValueChange = { v ->
            val text = v.text.filter { it.isDigit() || it == '.' || it == ',' }.take(MAX_CHARS)
            field = v.copy(text = text)
            onChange(text)
        },
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth().let { m -> focus?.let { m.focusRequester(it) } ?: m },
    )
}

@Composable
private fun UnitChips(selected: AmountUnit, onUnit: (AmountUnit) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            AmountUnit.GRAM to R.string.edit_unit_g,
            AmountUnit.PORTION to R.string.edit_unit_portion,
            AmountUnit.PIECE to R.string.edit_unit_piece,
        ).forEach { (unit, label) ->
            FilterChip(
                selected = selected == unit,
                onClick = { onUnit(unit) },
                label = { Text(stringResource(label)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayAndTime(form: EditForm, canGoLater: Boolean, actions: EditEntryActions) {
    val locale = LocalConfiguration.current.locales[0]
    val day = LocalDate.parse(form.day)
    val dayText = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(day)
    val planned = day > LocalDate.parse(form.today)
    var picking by rememberSaveable { mutableStateOf(false) }
    Label(R.string.edit_when)
    FlowRow(
        Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { actions.onStepDay(-1) }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.edit_day_earlier))
            }
            Text(
                if (planned) stringResource(R.string.edit_day_planned, dayText) else dayText,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            IconButton(onClick = { actions.onStepDay(1) }, enabled = canGoLater) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.edit_day_later))
            }
        }
        val timeCd = stringResource(R.string.edit_time_cd, form.time)
        OutlinedButton(
            onClick = { picking = true },
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = timeCd },
        ) { Text(form.time) }
    }
    if (picking) {
        val (h, m) = form.time.split(":").map { it.toInt() }
        val picker = rememberTimePickerState(initialHour = h, initialMinute = m, is24Hour = true)
        AlertDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    picking = false
                    actions.onTime(picker.hour, picker.minute)
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel)) }
            },
            title = { Text(stringResource(R.string.edit_time)) },
            text = { TimeInput(picker) },
        )
    }
}

/** A10 / G21: the meal changed while the sheet was open — nothing was saved; he chooses (his draft is still here). */
@Composable
private fun ConflictBanner(deleted: Boolean, onKeepMine: () -> Unit, onUseLatest: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp)) {
            Text(
                stringResource(if (deleted) R.string.manual_conflict_deleted else R.string.manual_conflict),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(end = 8.dp),
            )
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onUseLatest, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.manual_use_latest))
                }
                TextButton(onClick = onKeepMine, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.manual_keep_mine))
                }
            }
        }
    }
}

/** "×½" / "×2" read the same in Hebrew (no bidi flip to "½×"). */
@Composable
private fun ltr() = androidx.compose.material3.LocalTextStyle.current.copy(
    textDirection = androidx.compose.ui.text.style.TextDirection.Ltr,
)

private const val HALF = 0.5
private const val MAX_CHARS = 7

/** A two-item lunch (previews and screenshots). */
object EditEntrySamples {
    private fun item(id: String, name: String, grams: Double, kcal: Double, p: Double, c: Double, f: Double) =
        EditItem(
            id = id,
            createdAt = 0,
            amount = grams.fmt(),
            unit = AmountUnit.GRAM,
            values = ItemValues(name, kcal.fmt(), p.fmt(), c.fmt(), f.fmt()),
            baseGrams = grams,
            baseQty = null,
            baseKcal = kcal,
            baseProtein = p,
            baseCarbs = c,
            baseFat = f,
            origin = app.kalil.core.model.ItemOrigin.MANUAL,
        )

    val lunch = EditEntryUiState(
        form = EditForm(
            entryId = "e1",
            expectedUpdatedAt = 1,
            slot = MealSlot.LUNCH,
            day = "2026-11-07",
            time = "13:05",
            note = "",
            items = listOf(
                item("i1", "Rice", 200.0, 260.0, 5.0, 56.0, 1.0),
                item("i2", "Chicken breast", 150.0, 250.0, 45.0, 0.0, 6.0),
            ),
            loadedDay = "2026-11-07",
            loadedTime = "13:05",
            today = "2026-11-07",
        ),
    )

    /** 012 T629 (FR-W51, 011 mockup 4): the item editor of a lunch's second item, „כל הארוחה (2 פריטים)“ under it. */
    val chickenItem = lunch.copy(focusItem = "i2")

    /** T409: an old waiting photo with nothing in it — the sheet opens on the new item's form. */
    val emptyMeal = lunch.copy(form = lunch.form!!.copy(items = emptyList()), newItem = ItemForm())
}

@KalilPreviews
@Composable
private fun EditEntryPreview() = KalilTheme {
    Surface { EditEntryContent(EditEntrySamples.lunch, EditEntryActions()) }
}
