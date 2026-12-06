package app.kalil.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.food.roundKcal
import app.kalil.food.FoodAmount
import app.kalil.food.Suggestion
import app.kalil.ui.theme.CardShape

/** 007 T522: where an item's values come from — the line under its name (FR-M02, A-7). */
enum class ItemSource { MINE, MOH, USDA, EDITED }

/** Which field of an item is wrong (the one message under it, re-audit R-03). */
enum class EditorField { NAME, KCAL, GRAMS, MACROS }

/**
 * The fields every item editor shows, as typed (A-17: each host maps its own model to and from these). [grams] null =
 * no grams field (the host shows its amount in [ItemEditor]'s amount slot instead).
 */
data class EditorValues(
    val name: String,
    val kcal: String,
    val protein: String,
    val carbs: String,
    val fat: String,
    val grams: String? = null,
)

/**
 * 007 T522 (FR-M01…M04, FR-M26, A-17): the one item editor — the name with suggestions from the one search (his foods
 * first, then the bank; ≤ 5 rows from 2 letters), the source line, the host's amount, kcal and P/C/F. A pick is the
 * host's to apply ([onPick]); every number stays editable. Used by manual entry, recipe parts, the edit sheet and the
 * Claude review.
 */
@Suppress("LongParameterList", "LongMethod") // one shared editor: values, suggestions, problem, source, amount
@Composable
fun ItemEditor(
    values: EditorValues,
    onValues: (EditorValues) -> Unit,
    suggestions: List<Suggestion>,
    onPick: (Suggestion) -> Unit,
    modifier: Modifier = Modifier,
    problem: EditorField? = null,
    problemText: String? = null,
    source: ItemSource? = null,
    note: String? = null,
    onRemove: (() -> Unit)? = null,
    amount: (@Composable () -> Unit)? = null,
) {
    Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = values.name,
                    onValueChange = { onValues(values.copy(name = it)) },
                    label = { Text(stringResource(R.string.manual_name)) },
                    singleLine = true,
                    isError = problem == EditorField.NAME,
                    modifier = Modifier.weight(1f).testTag(NAME_TAG),
                )
                if (onRemove != null) {
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.manual_remove_item))
                    }
                }
            }
            SuggestionList(suggestions, onPick)
            source?.let { SourceLine(it) }
            amount?.invoke()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorNumber(
                    values.kcal,
                    R.string.unit_kcal,
                    R.string.manual_kcal,
                    problem == EditorField.KCAL,
                    Modifier.weight(1f),
                ) {
                    onValues(values.copy(kcal = it))
                }
                values.grams?.let { g ->
                    EditorNumber(
                        g,
                        R.string.unit_g,
                        R.string.manual_grams,
                        problem == EditorField.GRAMS,
                        Modifier.weight(1f),
                    ) {
                        onValues(values.copy(grams = it))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val bad = problem == EditorField.MACROS
                EditorNumber(values.protein, R.string.unit_g, R.string.manual_protein, bad, Modifier.weight(1f)) {
                    onValues(values.copy(protein = it))
                }
                EditorNumber(values.carbs, R.string.unit_g, R.string.manual_carbs, bad, Modifier.weight(1f)) {
                    onValues(values.copy(carbs = it))
                }
                EditorNumber(values.fat, R.string.unit_g, R.string.manual_fat, bad, Modifier.weight(1f)) {
                    onValues(values.copy(fat = it))
                }
            }
            problemText?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            note?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** FR-M01: „שלך“ rows first, then „בסיסי“; each shows its name and usual amount · kcal; a tap picks it. */
@Composable
private fun SuggestionList(suggestions: List<Suggestion>, onPick: (Suggestion) -> Unit) {
    if (suggestions.isEmpty()) return
    Column(Modifier.testTag(SUGGESTIONS_TAG)) {
        suggestions.forEach { s ->
            val group = stringResource(if (s.mine) R.string.add_food_yours else R.string.add_food_basics)
            val line = suggestionLine(s)
            val spoken = stringResource(R.string.suggestion_cd, s.entity.name, line, group)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(SUGGESTION_ROW_TAG)
                    .clickable(onClickLabel = stringResource(R.string.suggestion_pick)) { onPick(s) }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .semantics(mergeDescendants = true) { contentDescription = spoken },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(s.entity.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    group,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

/** "1 יחידה בינונית · 76 קק״ל" — the usual amount a pick fills, and its kcal. */
@Composable
fun suggestionLine(s: Suggestion): String {
    val kcal = "${formatNumber(s.kcal.roundKcal())} ${stringResource(R.string.unit_kcal)}"
    val what = when (val a = s.amount) {
        is FoodAmount.Portion -> itemAmountText(a.count, a.name, null)
        is FoodAmount.Grams -> itemAmountText(null, null, a.grams)
        is FoodAmount.Servings -> itemAmountText(a.count, app.kalil.food.MyFoods.UNIT_SERVING, null)
        is FoodAmount.Share -> null
    }
    return listOfNotNull(what, kcal).joinToString(" · ")
}

@Composable
private fun SourceLine(source: ItemSource) {
    Text(
        stringResource(
            when (source) {
                ItemSource.MINE -> R.string.item_source_mine
                ItemSource.MOH -> R.string.bank_source_moh
                ItemSource.USDA -> R.string.bank_source_usda
                ItemSource.EDITED -> R.string.bank_source_yours
            },
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag(SOURCE_TAG),
    )
}

@Composable
private fun EditorNumber(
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

const val ITEM_NAME_TAG = "item-name"
private const val NAME_TAG = ITEM_NAME_TAG
const val ITEM_SUGGESTIONS_TAG = "item-suggestions"
private const val SUGGESTIONS_TAG = ITEM_SUGGESTIONS_TAG
const val ITEM_SOURCE_TAG = "item-source"
const val SUGGESTION_ROW_TAG = "item-suggestion"
private const val SOURCE_TAG = ITEM_SOURCE_TAG
private const val MAX_CHARS = 7
