package app.kalil.ui.changes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.kalil.R
import app.kalil.core.journal.BarAction
import app.kalil.core.journal.Kind

/**
 * 011 T605 (FR-H42, H46, design-system §P, ux §6): the change bar, docked above the navigation bar on every tab. It
 * never times out and a scroll never hides it; ✕ or a new logical day does. „בטל“ reverts the shown change; after an
 * undo the effect verb („מחק שוב“ / „הוסף שוב“ / „החזר את השינוי“) brings it back. A polite live region.
 */
@Composable
fun ChangeBarHost(
    viewModel: ChangeBarViewModel,
    onOpenChanges: (() -> Unit)? = null,
    onOpenRow: ((app.kalil.core.journal.RowKey) -> Unit)? = null,
    /** 014 FR-V10: on a tab the bar floats above the pill (all corners round); elsewhere it is docked. */
    floating: Boolean = false,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.refreshDay() // a new logical day hides it (ux §6.3)
        onPauseOrDispose {}
    }
    // BUG-074: also while Kalil stays open across 04:00 (no resume) — a minute tick while the screen is resumed.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            viewModel.dayTicks.collect { viewModel.refreshDay() }
        }
    }
    AnimatedVisibility(
        visible = state != null,
        enter = slideInVertically(tween(ENTER_MS)) { it } + fadeIn(tween(ENTER_MS)),
        exit = fadeOut(tween(ENTER_MS)),
    ) {
        state?.let { ui ->
            ChangeBar(
                ui = ui,
                onAct = viewModel::act,
                onDismiss = viewModel::dismiss,
                onOpenChanges = onOpenChanges,
                onOpenRow = onOpenRow,
                floating = floating,
            )
        }
    }
}

@Composable
fun ChangeBar(
    ui: BarUi,
    onAct: () -> Unit,
    onDismiss: () -> Unit,
    onOpenChanges: (() -> Unit)? = null,
    onOpenRow: ((app.kalil.core.journal.RowKey) -> Unit)? = null,
    floating: Boolean = false,
) {
    val res = LocalContext.current.resources
    val blocked = ui.changedSince
    val sentence = if (blocked != null) {
        res.getString(R.string.change_changed_since, ChangeSentence.subjectOf(res, ui.summary))
    } else {
        ChangeSentence.of(res, ui.summary, ui.group.madeDay)
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = if (floating) {
            MaterialTheme.shapes.large
        } else {
            MaterialTheme.shapes.large.copy(
                bottomStart = androidx.compose.foundation.shape.CornerSize(0.dp),
                bottomEnd = androidx.compose.foundation.shape.CornerSize(0.dp),
            )
        },
        shadowElevation = if (floating) 3.dp else 0.dp,
        border = BorderStroke(HAIRLINE, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(TAG)
            .semantics { paneTitle = sentence },
    ) {
        Column(Modifier.padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(iconOf(ui), contentDescription = null, modifier = Modifier.size(20.dp))
                Text(
                    sentence,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = Int.MAX_VALUE, // never ellipsized: at 200 % it wraps (ux §6.3)
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.change_close))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(start = 20.dp)) {
                when {
                    blocked != null -> blocked.firstOrNull()?.takeIf { onOpenRow != null }?.let { row ->
                        TextButton(onClick = { onOpenRow?.invoke(row) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.change_open))
                        }
                    }
                    else -> TextButton(onClick = onAct, modifier = Modifier.heightIn(min = 48.dp).testTag(ACT_TAG)) {
                        Text(stringResource(actionLabel(ui.action)))
                    }
                }
                onOpenChanges?.let {
                    TextButton(onClick = it, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.change_all, ui.count))
                    }
                }
            }
        }
    }
}

private fun actionLabel(action: BarAction): Int = when (action) {
    BarAction.Undo -> R.string.change_undo
    is BarAction.Redo -> when (action.originalKind) {
        Kind.DELETE -> R.string.change_redo_delete
        Kind.ADD, Kind.COPY -> R.string.change_redo_add
        else -> R.string.change_redo_edit
    }
}

private fun iconOf(ui: BarUi) = when (ui.summary?.kind ?: ui.group.kind) {
    Kind.ADD, Kind.COPY -> Icons.Outlined.Add
    Kind.DELETE -> Icons.Outlined.Delete
    Kind.MOVE -> Icons.Outlined.SwapHoriz
    Kind.REVERT -> Icons.AutoMirrored.Outlined.Undo
    Kind.EDIT, Kind.DAY -> Icons.Outlined.Edit
}

const val CHANGE_BAR_TAG = "change_bar"
private const val TAG = CHANGE_BAR_TAG
private const val ACT_TAG = "change_bar_act"
private const val ENTER_MS = 200
private val HAIRLINE = 1.dp
