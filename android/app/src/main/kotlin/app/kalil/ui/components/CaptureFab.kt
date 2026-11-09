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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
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
data class CaptureAction(val icon: ImageVector, val label: String, val onClick: () -> Unit)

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
    Surface(
        shape = app.kalil.ui.theme.KalilShapeScale.large,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 3.dp,
        modifier = modifier
            .size(64.dp)
            .clip(app.kalil.ui.theme.KalilShapeScale.large)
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
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(32.dp))
        }
    }
}
