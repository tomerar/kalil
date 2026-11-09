package app.kalil.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.theme.ChipShape
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.ThumbShape
import kotlinx.coroutines.launch

/** [MANUAL]: a photo from ≤ 1.2 that now waits for manual entry; [REVIEW]: an old proposal waiting for Confirm. */
enum class EntryBadge { NONE, AI, CLAUDE, PENDING, REVIEW, MANUAL }

/**
 * Logged food entry: photo thumb, name, kcal, macro dots, badge; swipe end→start to delete,
 * tap to edit (§8). Delete is soft with undo at the call site (FR-008). Accessibility custom
 * actions mirror the swipe so TalkBack users can delete too.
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
) {
    val deleteLabel = stringResource(R.string.action_delete)
    val row = @Composable {
        Surface(
            onClick = onClick,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().semantics {
                if (onDelete !=
                    null
                ) {
                    customActions = listOf(
                        CustomAccessibilityAction(deleteLabel) {
                            onDelete()
                            true
                        },
                    )
                }
            },
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Thumb(photo)
                Column(Modifier.weight(1f)) {
                    Text(
                        name,
                        style = MaterialTheme.typography.bodyLarge.byContent(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    MacroLine(proteinG, carbsG, fatG)
                    if (badge != EntryBadge.NONE) Badge(badge)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(formatNumber(kcal), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.unit_kcal),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 2.dp, bottom = 2.dp),
                    )
                }
            }
        }
    }
    if (onDelete == null) {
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
        EntryBadge.MANUAL -> stringResource(R.string.badge_manual) to MaterialTheme.colorScheme.tertiaryContainer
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
    EntryRow("Shakshuka + 2 slices bread", 520, 24, 48, 26, badge = EntryBadge.AI, onDelete = {})
}
