package app.kalil.ui.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.food.Cup
import app.kalil.core.food.DrinkCatalog
import app.kalil.core.food.DrinkLogRef
import app.kalil.data.repo.WaterRepository
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.KalilTheme
import kotlinx.coroutines.launch

/** What the drinks card does (T414a–c): every action logs, edits or removes through [TodayViewModel]. */
class DrinksActions(
    /** A cup, "+ last" or "other…": drink code, ml, the drink's name in his language. */
    val onAdd: (String, Int, String) -> Unit = { _, _, _ -> },
    val onRemoveLast: () -> Unit = {},
    val onRemove: (String) -> Unit = {},
    /** Timeline editor: id, drink, ml, name, minute of the day (null = time kept). */
    val onEdit: (String, String, Int, String, Int?) -> Unit = { _, _, _, _, _ -> },
    val onSaveCups: (List<Cup>) -> Unit = {},
)

/**
 * The drinks sheet from the Today tile (DR-31: today + a 7-day sparkline; T414a cups; T414c the timeline). Opens
 * fully, like the edit sheet; its editors open inside it, next to what he tapped.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaterSheet(state: TodayUiState, actions: DrinksActions, onDismiss: () -> Unit) {
    val sheet = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Box(Modifier.verticalScroll(rememberScrollState())) { DrinksCard(state, actions) }
    }
}

/** The drink's own name in his language (G12 code; unknown → "Other drink"). */
@Composable
fun drinkName(code: String): String = stringResource(drinkNameRes(code))

fun drinkNameRes(code: String?): Int = when (DrinkCatalog.code(code)) {
    DrinkCatalog.WATER -> R.string.drink_water
    "sparkling" -> R.string.drink_sparkling
    "tea" -> R.string.drink_tea
    "coffee" -> R.string.drink_coffee
    "coffee_milk" -> R.string.drink_coffee_milk
    "milk" -> R.string.drink_milk
    "juice" -> R.string.drink_juice
    "soda" -> R.string.drink_soda
    "diet_soda" -> R.string.drink_diet_soda
    "beer" -> R.string.drink_beer
    else -> R.string.drink_other
}

@Composable
private fun cupName(cup: Cup) = cup.name.ifBlank { drinkName(cup.drink) }

@Composable
private fun amount(name: String, ml: Int) =
    stringResource(R.string.drinks_amount, name, ltr("${formatNumber(ml)} ${stringResource(R.string.unit_ml)}"))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrinksCard(state: TodayUiState, actions: DrinksActions) {
    val day = state.day.takeIf { state.dayOffset > 0 }
    // The open editor: a timeline row's id, or OTHER; and the cup being edited (an id, or NEW_CUP).
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var cupsOpen by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.drinks_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        if (day != null) Text(stringResource(R.string.drinks_on_day, ltr(day)))
        DrinksProgress(state.waterMl, state.waterGoalMl)
        if (state.fluidWeek.isNotEmpty()) WeekSparkline(state.fluidWeek)
        val cups = app.kalil.core.food.DrinkCups.visible(state.cups)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            cups.forEach { cup -> CupButton(cup) { actions.onAdd(cup.drink, cup.ml, it) } }
        }
        QuickRow(state.lastDrink, state.waterEntries.isNotEmpty(), actions, onOther = { editor = OTHER })
        if (editor == OTHER) {
            DrinkEditor(null, onClose = { editor = null }) { drink, ml, name, _ ->
                actions.onAdd(drink, ml, name)
                editor = null
            }
        }
        TextButton(onClick = { cupsOpen = !cupsOpen }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.drinks_edit_cups))
        }
        if (cupsOpen) CupsEditor(state.cups, actions.onSaveCups)
        Text(
            stringResource(R.string.drinks_counts_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.waterEntries.isEmpty()) {
            Text(
                stringResource(R.string.drinks_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.waterEntries.reversed().forEach { e ->
            if (editor == e.id) {
                DrinkEditor(e, onClose = { editor = null }, onDelete = {
                    actions.onRemove(e.id)
                    editor = null
                }) { drink, ml, name, minute ->
                    actions.onEdit(e.id, drink, ml, name, minute)
                    editor = null
                }
            } else {
                DrinkRow(e, onOpen = { editor = e.id }, onDelete = { actions.onRemove(e.id) })
            }
        }
    }
}

@Composable
private fun DrinksProgress(waterMl: Int, goalMl: Int) {
    val ml = stringResource(R.string.unit_ml)
    Text(
        stringResource(R.string.water_progress, formatNumber(waterMl), formatNumber(goalMl), ml),
        style = MaterialTheme.typography.titleMedium,
    )
    LinearProgressIndicator(
        progress = { if (goalMl > 0) (waterMl.toFloat() / goalMl).coerceIn(0f, 1f) else 0f },
        modifier = Modifier.fillMaxWidth(),
        color = KalilTheme.data.water,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        drawStopIndicator = {},
    )
}

/** DR-31: the last 7 days as a small line, spoken as numbers (no colour-only meaning). */
@Composable
private fun WeekSparkline(week: List<Int>) {
    val color = KalilTheme.data.water
    val numbers = week.map { formatNumber(it) }
    val spoken = stringResource(R.string.drinks_week_cd, numbers.joinToString(", "))
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = spoken }) {
        Text(
            stringResource(R.string.drinks_week),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Canvas(Modifier.fillMaxWidth().height(32.dp).padding(vertical = 4.dp)) {
            val top = (week.maxOrNull() ?: 0).coerceAtLeast(1).toFloat()
            val step = if (week.size > 1) size.width / (week.size - 1) else 0f
            val points = week.mapIndexed { i, v -> Offset(i * step, size.height * (1f - v / top)) }
            points.zipWithNext { a, b -> drawLine(color, a, b, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round) }
            points.lastOrNull()?.let { drawCircle(color, 4.dp.toPx(), it) }
        }
    }
}

@Composable
private fun CupButton(cup: Cup, onClick: (String) -> Unit) {
    val name = cupName(cup)
    val label = amount(name, cup.ml)
    val cd = stringResource(R.string.drinks_add_cup_cd, label)
    FilledTonalButton(
        onClick = { onClick(name) },
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = cd },
    ) {
        Text("$name ${ltr("+${formatNumber(cup.ml)}")}")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickRow(last: DrinkLogRef?, hasDrinks: Boolean, actions: DrinksActions, onOther: () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        last?.let { l ->
            val name = drinkName(l.drink)
            val label = amount(name, l.ml)
            val cd = stringResource(R.string.drinks_add_again_cd, label)
            OutlinedButton(
                onClick = { actions.onAdd(l.drink, l.ml, name) },
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = cd },
            ) { Text(stringResource(R.string.drinks_add_last, label)) }
        }
        OutlinedButton(onClick = onOther, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.drinks_other))
        }
        val removeCd = stringResource(R.string.drinks_remove_last_cd)
        OutlinedButton(
            onClick = actions.onRemoveLast,
            enabled = hasDrinks,
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = removeCd },
        ) { Text(stringResource(R.string.drinks_remove_last)) }
    }
}

/** T414c: one timeline row — tap = edit, full swipe toward the start = delete (Undo), TalkBack actions for both. */
@Composable
private fun DrinkRow(e: WaterItem, onOpen: () -> Unit, onDelete: () -> Unit) {
    val name = drinkName(e.drink)
    val editCd = stringResource(R.string.drinks_edit_cd, amount(name, e.ml), e.time)
    val deleteLabel = stringResource(R.string.action_delete)
    val state = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        onDismiss = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onDelete()
            scope.launch { state.reset() }
        },
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { Icon(Icons.Rounded.Delete, contentDescription = null) }
        },
    ) {
        Surface(
            Modifier.fillMaxWidth().clickable(onClickLabel = editCd, onClick = onOpen).semantics {
                customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete().let { true } })
            },
        ) {
            Row(
                Modifier.heightIn(min = 56.dp).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(ltr(e.time), style = MaterialTheme.typography.bodyLarge)
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.bodyLarge)
                    if (e.kcal > 0) {
                        Text(
                            stringResource(R.string.drinks_kcal, formatNumber(e.kcal)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    ltr("${formatNumber(e.ml)} ${stringResource(R.string.unit_ml)}"),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

/**
 * "אחר…" (other…) and the timeline editor (T414c), inline in the sheet: amount (keypad open, its ✓ saves), drink type
 * and, when editing, the time. [onSave] gets drink, ml, name and the minute of the day (null = not changed).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrinkEditor(
    editing: WaterItem?,
    onClose: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (String, Int, String, Int?) -> Unit,
) {
    var drink by rememberSaveable { mutableStateOf(editing?.drink ?: DrinkCatalog.WATER) }
    var ml by rememberSaveable { mutableStateOf(editing?.ml?.toString().orEmpty()) }
    var minute by rememberSaveable { mutableStateOf<Int?>(null) }
    var picking by remember { mutableStateOf(false) }
    val amount = ml.toIntOrNull()?.takeIf { it in 1..WaterRepository.MAX_ML_PER_ENTRY }
    val name = drinkName(drink)
    val save = { amount?.let { onSave(drink, it, name, minute) } }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    EditorCard(if (editing == null) R.string.drinks_other_title else R.string.drinks_edit_title) {
        OutlinedTextField(
            value = ml,
            onValueChange = { v -> ml = v.filter { it.isDigit() }.take(MAX_DIGITS) },
            label = { Text(stringResource(R.string.drinks_ml)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
        DrinkChips(drink) { code ->
            drink = code
            // A new type without his own amount yet starts at its usual cup.
            if (ml.isEmpty()) ml = DrinkCatalog.DEFAULTS.getValue(code).defaultMl.toString()
        }
        if (editing != null) {
            app.kalil.ui.settings.TimeButton(R.string.drinks_time, minute ?: editing.minute) { picking = true }
        }
        EditorButtons(enabled = amount != null, onSave = { save() }, onClose = onClose, onDelete = onDelete)
    }
    if (picking) {
        app.kalil.ui.settings.TimeDialog(minute ?: editing?.minute ?: 0, onDismiss = { picking = false }) {
            minute = it
            picking = false
        }
    }
}

@Composable
private fun EditorCard(title: Int, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrinkChips(selected: String, onPick: (String) -> Unit) {
    Text(stringResource(R.string.drinks_type), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DrinkCatalog.DEFAULTS.keys.forEach { code ->
            FilterChip(
                selected = code == selected,
                onClick = { onPick(code) },
                label = { Text(drinkName(code)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorButtons(
    enabled: Boolean,
    onSave: () -> Unit,
    onClose: () -> Unit,
    onDelete: (() -> Unit)?,
    deleteLabel: Int = R.string.action_delete,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = onSave, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.action_save))
        }
        onDelete?.let {
            TextButton(onClick = it, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(deleteLabel)) }
        }
        TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.action_cancel))
        }
    }
}

/** T414a (G14): his cups — name, drink, size, order, hide; at most six. Every change is saved at once. */
@Composable
private fun CupsEditor(cups: List<Cup>, onSave: (List<Cup>) -> Unit) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val save = { list: List<Cup> ->
        onSave(list)
        editing = null
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.drinks_cups_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        cups.forEachIndexed { i, cup ->
            if (editing == cup.id) {
                CupEditor(cup, isNew = false, onClose = { editing = null }, onRemove = {
                    save(cups.filterNot { it.id == cup.id })
                }) { changed -> save(cups.map { if (it.id == changed.id) changed else it }) }
            } else {
                CupRow(cup, i, cups, onSave) { editing = cup.id }
            }
        }
        when {
            editing == NEW_CUP -> {
                val water = DrinkCatalog.DEFAULTS.getValue(DrinkCatalog.WATER).defaultMl
                val id = rememberSaveable { app.kalil.data.repo.DayClock.newId() }
                CupEditor(Cup(id, "", DrinkCatalog.WATER, water, cups.size), isNew = true, { editing = null }, {}) {
                    save(cups + it)
                }
            }
            cups.size < app.kalil.core.food.DrinkCups.MAX_CUPS ->
                TextButton(onClick = { editing = NEW_CUP }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.drinks_cup_new))
                }
            else -> Text(stringResource(R.string.drinks_cups_max), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CupRow(cup: Cup, i: Int, cups: List<Cup>, onSave: (List<Cup>) -> Unit, onEdit: () -> Unit) {
    val name = cupName(cup)
    val label = amount(name, cup.ml)
    Row(verticalAlignment = Alignment.CenterVertically) {
        val editCd = stringResource(R.string.drinks_cup_edit_cd, label)
        TextButton(
            onClick = onEdit,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = editCd },
        ) {
            Text(
                if (cup.hidden) "$label · ${stringResource(R.string.drinks_cup_hidden)}" else label,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val up = stringResource(R.string.drinks_cup_up_cd, name)
        val down = stringResource(R.string.drinks_cup_down_cd, name)
        TextButton(
            onClick = { onSave(app.kalil.core.food.DrinkCups.move(cups, cup.id, -1)) },
            enabled = i > 0,
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = up },
        ) { Text("↑") }
        TextButton(
            onClick = { onSave(app.kalil.core.food.DrinkCups.move(cups, cup.id, 1)) },
            enabled = i < cups.lastIndex,
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = down },
        ) { Text("↓") }
    }
}

@Composable
private fun CupEditor(cup: Cup, isNew: Boolean, onClose: () -> Unit, onRemove: () -> Unit, onSave: (Cup) -> Unit) {
    var name by rememberSaveable { mutableStateOf(cup.name) }
    var drink by rememberSaveable { mutableStateOf(cup.drink) }
    var ml by rememberSaveable { mutableStateOf(cup.ml.toString()) }
    var hidden by rememberSaveable { mutableStateOf(cup.hidden) }
    val amount = ml.toIntOrNull()?.takeIf { it in CUP_ML }
    val save = { amount?.let { onSave(cup.copy(name = name.trim(), drink = drink, ml = it, hidden = hidden)) } }
    EditorCard(R.string.drinks_cups_title) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(app.kalil.core.food.DrinkCups.MAX_NAME) },
            label = { Text(stringResource(R.string.drinks_cup_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = ml,
            onValueChange = { v -> ml = v.filter { it.isDigit() }.take(MAX_DIGITS) },
            label = { Text(stringResource(R.string.drinks_ml)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            modifier = Modifier.fillMaxWidth(),
        )
        DrinkChips(drink) { drink = it }
        FilterChip(
            selected = !hidden,
            onClick = { hidden = !hidden },
            label = { Text(stringResource(R.string.drinks_cup_show)) },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        EditorButtons(amount != null, { save() }, onClose, onRemove.takeIf { !isNew }, R.string.drinks_cup_remove)
    }
}

/** T414b: the same drink a moment ago — "log again?" (never silently doubled). */
@Composable
fun DrinkAgainDialog(pending: PendingDrink, onAgain: () -> Unit, onSkip: () -> Unit) {
    val label = amount(pending.name.ifBlank { drinkName(pending.drink) }, pending.ml)
    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text(stringResource(R.string.drinks_dup_title)) },
        text = { Text(stringResource(R.string.drinks_dup_text, label)) },
        confirmButton = {
            TextButton(onClick = onAgain, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.drinks_dup_again))
            }
        },
        dismissButton = {
            TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.drinks_dup_skip))
            }
        },
    )
}

private const val MAX_DIGITS = 4
private const val OTHER = "other…"
private const val NEW_CUP = "new-cup"
private val CUP_ML = app.kalil.core.food.DrinkCups.MIN_ML..app.kalil.core.food.DrinkCups.MAX_ML

@KalilPreviews
@Composable
private fun DrinksCardPreview() = KalilTheme {
    Surface { DrinksCard(TodaySamples.drinks, DrinksActions()) }
}
