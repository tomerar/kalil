package app.kalil.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R

@Immutable
data class CaptureAction(
    val icon: ImageVector,
    val label: String,
    /** 007 A-27: a second part on the same row (Snap | Paste); the sheet draws the two as one split row. */
    val trailing: CaptureAction? = null,
    /** 007 FR-M17: the part is highlighted (Paste after a Claude round trip). */
    val accent: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * The main button (003 FR-E09, U-D-02): one tap opens a sheet with every way to log, each labelled; long-press
 * (or TalkBack's "Snap a meal" action) goes straight to the camera. Nothing important hides behind a gesture.
 */
@OptIn(ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CaptureFab(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onCamera: () -> Unit,
    actions: List<CaptureAction>,
    modifier: Modifier = Modifier,
    /** 014 T671 (FR-V40): a logging save just happened — the „+“ turns into ✓ (a 350 ms spring turn) and back. */
    confirmed: Boolean = false,
) {
    val cameraLabel = stringResource(R.string.capture_camera)
    val openLabel = stringResource(R.string.capture_open_menu)
    val haptics = app.kalil.ui.haptics.rememberKalilHaptics()
    if (expanded) {
        val sheet = androidx.compose.material3.rememberModalBottomSheetState()
        app.kalil.ui.haptics.SheetSettleHaptics(sheet)
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = {
            onExpandedChange(false)
        }, sheetState = sheet) {
            // A-08: at 200 % text the rows scroll instead of falling off the sheet.
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(bottom = 16.dp)) {
                Text(
                    stringResource(R.string.capture_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                        .semantics { heading() },
                )
                actions.forEach { action ->
                    val trailing = action.trailing
                    if (trailing != null) {
                        SplitActionRow(action, trailing) { onExpandedChange(false) }
                        return@forEach
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(role = Role.Button) {
                                onExpandedChange(false)
                                action.onClick()
                            }
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(action.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            action.label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 16.dp),
                        )
                    }
                }
            }
        }
    }
    // 014 FR-V11 (design-system §R): 64 dp, corner 22, `primaryContainer` (mint in „קליל“).
    Surface(
        shape = app.kalil.ui.theme.KalilShapeScale.fab,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shadowElevation = 3.dp,
        modifier = modifier
            .size(64.dp)
            .clip(app.kalil.ui.theme.KalilShapeScale.fab)
            .semantics {
                role = Role.Button
                contentDescription = openLabel
                customActions = listOf(
                    androidx.compose.ui.semantics.CustomAccessibilityAction(cameraLabel) {
                        onCamera()
                        true
                    },
                )
            }
            .combinedClickable(
                onClickLabel = openLabel,
                onLongClickLabel = cameraLabel,
                onLongClick = {
                    haptics.perform(app.kalil.ui.haptics.KalilHaptic.LONG_PRESS) // DR-29 (ours, not the default)
                    onCamera()
                },
                hapticFeedbackEnabled = false,
                onClick = { onExpandedChange(true) },
            ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            FabGlyph(confirmed)
        }
    }
}

/**
 * The FAB's glyph: „+“, or ✓ while a save moment shows. The ✓ turns in on the spatial spring (FR-V40 „+“ → ✓); the
 * caller never sets [confirmed] under reduce motion. Decorative: the button's label stays „Log something“ (A-10).
 */
@Composable
private fun FabGlyph(confirmed: Boolean) {
    val turn = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(confirmed) {
        if (confirmed) {
            turn.snapTo(-QUARTER_TURN)
            turn.animateTo(0f, app.kalil.ui.theme.KalilMotion.Spatial.default())
        } else {
            turn.snapTo(0f)
        }
    }
    Icon(
        if (confirmed) Icons.Rounded.Check else Icons.Rounded.Add,
        contentDescription = null,
        modifier = Modifier.size(32.dp).graphicsLayer { rotationZ = turn.value }
            .testTag(if (confirmed) FAB_CHECK_TAG else FAB_PLUS_TAG),
    )
}

private const val QUARTER_TURN = 90f

/** Test tags of the FAB's glyph (T671): „+“, or the save moment's ✓. */
const val FAB_PLUS_TAG = "fab-plus"
const val FAB_CHECK_TAG = "fab-check"

/** 007 T526 (FR-M16): the sheet's split row — the main action at start, its trailing part at end, each ≥ 48 dp. */
@Composable
private fun SplitActionRow(main: CaptureAction, trailing: CaptureAction, close: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button) {
                    close()
                    main.onClick()
                }
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .testTag(SNAP_TAG),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(main.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(main.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp))
        }
        PasteTrailing(onPaste = {
            close()
            trailing.onClick()
        }, highlighted = trailing.accent)
    }
}
