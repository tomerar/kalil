package app.kalil.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.theme.ChipShape
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.ThumbShape
import kotlinx.coroutines.launch

/**
 * [REVIEW]: an old proposal waiting for Confirm; [PLANNED]: copied to a later time (G19: counted in its own day, not
 * eaten yet). 008 FR-E22: [PENDING] = „ממתין לפרטים“ — a photo waiting for details (PENDING and FAILED alike);
 * FR-E35: [ESTIMATE] = „בערך“.
 */
enum class EntryBadge { NONE, AI, CLAUDE, PENDING, REVIEW, PLANNED, ESTIMATE }

/**
 * T404 (P8): the row's visible ⋮ menu — Edit · Move · Copy · Duplicate · Delete. Each is also a TalkBack action.
 * A null action is left out (e.g. a meal still waiting for review can't be copied).
 */
class EntryRowMenu(
    val onMove: (() -> Unit)? = null,
    val onCopy: (() -> Unit)? = null,
    val onDuplicate: (() -> Unit)? = null,
    /** T405: TalkBack's way into selection mode (the long-press is announced too, as "Select"). */
    val onSelect: (() -> Unit)? = null,
)

/**
 * Logged food entry: photo thumb, name, kcal, macro dots, badge. Delete any way (T404, US-L2): a full swipe toward
 * the start (end → start, so to the right in Hebrew), the ⋮ menu, or a TalkBack action — always soft with an Undo at
 * the call site, never a confirm. Long-press starts selection mode (T405); while [selected] is non-null the row is in
 * selection mode: a tap toggles it, swipe is off and a checkbox replaces the ⋮ (G22).
 */
@Composable
fun EntryRow(
    name: String,
    kcal: Int,
    proteinG: Int,
    carbsG: Int,
    fatG: Int,
    modifier: Modifier = Modifier,
    photo: Painter? = null,
    badge: EntryBadge = EntryBadge.NONE,
    onClick: () -> Unit = {},
    onDelete: (() -> Unit)? = null,
    menu: EntryRowMenu? = null,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean? = null,
    /** T407: the amount as logged ("2 slices · 60 g"), under the name; null = not shown. */
    amount: String? = null,
) {
    val row = @Composable {
        RowBody(
            RowData(name, kcal, proteinG, carbsG, fatG, photo, badge, amount),
            onClick,
            onDelete,
            menu,
            onLongClick,
            selected,
        )
    }
    if (onDelete == null || selected != null) {
        Box(modifier) { row() }
        return
    }
    val state = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    val haptics = app.kalil.ui.haptics.rememberKalilHaptics()
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        onDismiss = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                haptics.perform(app.kalil.ui.haptics.KalilHaptic.GESTURE_END) // DR-29: swipe end
                onDelete()
            }
            // Snap back so the row is visible again if it stays in the list (e.g. after Undo).
            scope.launch { state.reset() }
        },
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(
                    MaterialTheme.colorScheme.surfaceContainerHighest,
                ).padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { Icon(Icons.Rounded.Delete, contentDescription = null) } // exposed via customActions
        },
    ) { row() }
}

private class RowData(
    val name: String,
    val kcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val photo: Painter?,
    val badge: EntryBadge,
    val amount: String?,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowBody(
    d: RowData,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
    menu: EntryRowMenu?,
    onLongClick: (() -> Unit)?,
    selected: Boolean?,
) {
    val selecting = selected != null
    // In selection mode a tap (spoken "Select"/"Unselect") is the only row action (G22).
    val actions = rowActions(onClick, onDelete, menu).takeIf { !selecting }.orEmpty()
    val clickLabel = stringResource(if (selected == true) R.string.select_unselect else R.string.select_select)
    val longLabel = stringResource(R.string.select_select)
    val stateText = stringResource(if (selected == true) R.string.select_selected else R.string.select_not_selected)
    Surface(
        color = if (selected == true) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        modifier = Modifier.fillMaxWidth()
            .combinedClickable(
                onClickLabel = clickLabel.takeIf { selecting },
                onLongClickLabel = longLabel.takeIf { onLongClick != null && !selecting },
                // Kept while selecting (it only adds the row): changing the gesture mid-press would turn the
                // long-press that started selection mode into a tap on release.
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .semantics {
                if (selected != null) {
                    this.selected = selected
                    stateDescription = stateText
                }
                if (actions.isNotEmpty()) customActions = actions
            },
    ) {
        val showMenu = menu != null && !selecting
        val waiting = d.badge == EntryBadge.PENDING
        Row(
            Modifier.padding(start = 16.dp, end = if (showMenu) 4.dp else 16.dp, top = 8.dp, bottom = 8.dp)
                .heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (selected != null) Checkbox(checked = selected, onCheckedChange = null)
            Thumb(d.photo)
            Column(Modifier.weight(1f)) {
                Text(
                    d.name,
                    style = MaterialTheme.typography.bodyLarge.byContent(),
                    // Large text: the ⋮ (T404) takes width, so the name gets more lines instead of an ellipsis.
                    maxLines = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > LARGE_FONT) 4 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                d.amount?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // 008 FR-E24: a photo waiting for details has no numbers yet.
                if (!waiting) MacroLine(d.proteinG, d.carbsG, d.fatG)
                if (d.badge != EntryBadge.NONE) Badge(d.badge)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(if (waiting) "—" else formatNumber(d.kcal), style = MaterialTheme.typography.titleMedium)
                if (!waiting) {
                    Text(
                        stringResource(R.string.unit_kcal),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 2.dp, bottom = 2.dp),
                    )
                }
            }
            if (showMenu) RowMenu(d.name, onClick, onDelete, menu!!)
        }
    }
}

/** The ⋮ menu's actions, spoken by TalkBack (every gesture and menu item has a spoken twin, P8). */
@Composable
private fun rowActions(
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?,
    menu: EntryRowMenu?,
): List<CustomAccessibilityAction> {
    val labels = listOf(
        stringResource(R.string.action_move),
        stringResource(R.string.action_copy),
        stringResource(R.string.action_duplicate),
        stringResource(R.string.select_select),
        stringResource(R.string.action_delete),
    )
    val edit = stringResource(R.string.action_edit)
    return buildList {
        if (menu != null) {
            add(
                CustomAccessibilityAction(edit) {
                    onEdit()
                    true
                },
            )
        }
        listOf(menu?.onMove, menu?.onCopy, menu?.onDuplicate, menu?.onSelect, onDelete).forEachIndexed { i, action ->
            if (action != null) {
                add(
                    CustomAccessibilityAction(labels[i]) {
                        action()
                        true
                    },
                )
            }
        }
    }
}

@Composable
private fun RowMenu(name: String, onEdit: () -> Unit, onDelete: (() -> Unit)?, menu: EntryRowMenu) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Rounded.MoreVert, stringResource(R.string.cd_more_options, name))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(
                R.string.action_edit to onEdit,
                R.string.action_move to menu.onMove,
                R.string.action_copy to menu.onCopy,
                R.string.action_duplicate to menu.onDuplicate,
                R.string.action_delete to onDelete,
            ).forEach { (label, action) ->
                if (action != null) {
                    DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = {
                        open = false
                        action()
                    })
                }
            }
        }
    }
}

@Composable
private fun Thumb(photo: Painter?) {
    val m = Modifier.size(48.dp).clip(ThumbShape)
    if (photo != null) {
        Image(photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = m)
    } else {
        Box(m.background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Restaurant, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MacroLine(p: Int, c: Int, f: Int) {
    val data = KalilTheme.data
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(data.protein, data.carbs, data.fat).forEach { Dot(it) }
        Text(
            stringResource(R.string.macros_short, formatNumber(p), formatNumber(c), formatNumber(f)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Dot(color: Color) = Canvas(Modifier.size(6.dp)) { drawCircle(color) }

@Composable
private fun Badge(badge: EntryBadge) {
    val (label, color) = when (badge) {
        EntryBadge.AI -> stringResource(R.string.badge_ai) to MaterialTheme.colorScheme.secondaryContainer
        EntryBadge.CLAUDE -> stringResource(R.string.badge_claude) to KalilTheme.data.claude.copy(alpha = 0.18f)
        EntryBadge.PENDING -> stringResource(R.string.badge_pending) to MaterialTheme.colorScheme.tertiaryContainer
        EntryBadge.REVIEW -> stringResource(R.string.badge_review) to MaterialTheme.colorScheme.tertiaryContainer
        EntryBadge.PLANNED -> stringResource(R.string.badge_planned) to MaterialTheme.colorScheme.surfaceContainerHigh
        // 008 FR-E35: „בערך“ — a rough size, his best number (neutral, never a warning colour).
        EntryBadge.ESTIMATE -> stringResource(R.string.badge_estimate) to MaterialTheme.colorScheme.surfaceContainerHigh
        EntryBadge.NONE -> return
    }
    Surface(shape = ChipShape, color = color, modifier = Modifier.padding(top = 4.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@KalilPreviews
@Composable
private fun EntryRowPreview() = KalilTheme {
    EntryRow("Shakshuka + 2 slices bread", 520, 24, 48, 26, badge = EntryBadge.AI, onDelete = {}, menu = EntryRowMenu())
}

/** Above this font scale a row's name may take 4 lines (the ⋮ leaves less width). */
private const val LARGE_FONT = 1.3f
