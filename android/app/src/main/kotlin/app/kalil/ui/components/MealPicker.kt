package app.kalil.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.food.MealPreselect
import app.kalil.core.model.MealSlot
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.slotName

/**
 * 007 T521 (FR-M22, A-11, A-26): the one meal picker — 4 chips in the day's time order, „אחר“ only when it is (or
 * was, R9) the meal.
 * [selected] null = still being resolved (nothing chosen yet). Chips wrap (at most 2 rows at 200 %, U-D-14); each
 * ≥ 48 dp.
 */
@Composable
fun MealPicker(
    selected: MealSlot?,
    onSlot: (MealSlot) -> Unit,
    modifier: Modifier = Modifier,
    /** The edit sheet offers „אחר“ when the logged meal has it (L14). */
    showOther: Boolean = MealPreselect.showsOther(selected),
) {
    // R9: once „אחר“ was shown (preselected), it stays after he picks another meal — he can go back to it
    var otherSeen by rememberSaveable { mutableStateOf(false) }
    if (showOther && !otherSeen) otherSeen = true
    FlowRow(
        modifier.padding(horizontal = 16.dp).testTag(TAG),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val slots = if (showOther || otherSeen) MealPreselect.CHIPS + MealSlot.OTHER else MealPreselect.CHIPS
        slots.forEach { slot ->
            FilterChip(
                selected = selected == slot,
                onClick = { onSlot(slot) },
                label = { Text(stringResource(slotName(slot))) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

/**
 * 007 FR-M23: a later step of a flow shows the meal chosen on its first screen as „לארוחת ערב ▾“; a tap opens the
 * [MealPicker] in a small sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealPickerCompact(selected: MealSlot?, onSlot: (MealSlot) -> Unit, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(
        onClick = { open = true },
        modifier = modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp).testTag(COMPACT_TAG),
    ) {
        Text(stringResource(mealFor(selected)))
        Icon(Icons.Rounded.ArrowDropDown, contentDescription = stringResource(R.string.meal_picker_change))
    }
    if (open) {
        ModalBottomSheet(
            onDismissRequest = { open = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.meal_picker_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
                )
                MealPicker(selected, {
                    open = false
                    onSlot(it)
                })
            }
        }
    }
}

/** „לארוחת ערב“ / "For dinner" — one string per meal (Hebrew prepositions differ: „לנשנוש“). */
fun mealFor(slot: MealSlot?): Int = when (slot) {
    MealSlot.BREAKFAST -> R.string.meal_for_breakfast
    MealSlot.LUNCH -> R.string.meal_for_lunch
    MealSlot.DINNER -> R.string.meal_for_dinner
    MealSlot.SNACK -> R.string.meal_for_snack
    MealSlot.OTHER, null -> R.string.meal_for_other
}

const val MEAL_PICKER_TAG = "meal-picker"
private const val TAG = MEAL_PICKER_TAG
const val MEAL_PICKER_COMPACT_TAG = "meal-picker-compact"
private const val COMPACT_TAG = MEAL_PICKER_COMPACT_TAG

@KalilPreviews
@Composable
private fun MealPickerPreview() = KalilTheme {
    Column {
        MealPicker(MealSlot.LUNCH, {})
        MealPicker(MealSlot.OTHER, {})
        MealPickerCompact(MealSlot.DINNER, {})
    }
}
