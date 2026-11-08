package app.kalil.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R

@Immutable
data class CaptureAction(val icon: ImageVector, val label: String, val onClick: () -> Unit)

/**
 * Camera-first FAB (§8, ux-flows §3): tap = camera; long-press (or TalkBack's "more ways"
 * action) expands Favorite · Barcode · Text · Water · Weight · Workout. One primary action.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CaptureFab(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onCamera: () -> Unit,
    actions: List<CaptureAction>,
    modifier: Modifier = Modifier,
) {
    val cameraLabel = stringResource(R.string.capture_camera)
    val moreLabel = stringResource(R.string.capture_open_menu)
    val closeLabel = stringResource(R.string.capture_close_menu)
    val reduced = app.kalil.ui.theme.rememberReduceMotion()
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AnimatedVisibility(
            expanded,
            // Reduce motion (in-app or system): a 150 ms fade only.
            enter = if (reduced) {
                fadeIn(app.kalil.ui.theme.KalilMotion.Tween.fade())
            } else {
                fadeIn(app.kalil.ui.theme.KalilMotion.Effects.fast()) +
                    expandVertically(app.kalil.ui.theme.KalilMotion.Spatial.default())
            },
            exit = if (reduced) {
                fadeOut(app.kalil.ui.theme.KalilMotion.Tween.fade())
            } else {
                fadeOut(app.kalil.ui.theme.KalilMotion.Effects.fast()) +
                    shrinkVertically(app.kalil.ui.theme.KalilMotion.Spatial.default())
            },
        ) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                actions.forEach { action ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Visual label only; the button below carries the same text for TalkBack.
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.clearAndSetSemantics {},
                        ) {
                            Text(
                                action.label,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        SmallFloatingActionButton(
                            onClick = {
                                onExpandedChange(false)
                                action.onClick()
                            },
                            modifier = Modifier.padding(start = 12.dp).size(48.dp),
                        ) { Icon(action.icon, contentDescription = action.label) }
                    }
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shadowElevation = 3.dp,
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .semantics {
                    role = Role.Button
                    contentDescription = if (expanded) closeLabel else cameraLabel
                    // TalkBack: "More ways to log" in the actions menu (002 US-D4 #1).
                    customActions = listOf(
                        androidx.compose.ui.semantics.CustomAccessibilityAction(moreLabel) {
                            onExpandedChange(!expanded)
                            true
                        },
                    )
                }
                .combinedClickable(
                    onClickLabel = if (expanded) closeLabel else cameraLabel,
                    onLongClickLabel = moreLabel,
                    onLongClick = { onExpandedChange(!expanded) },
                    onClick = { if (expanded) onExpandedChange(false) else onCamera() },
                ),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (expanded) Icons.Rounded.Close else Icons.Rounded.PhotoCamera,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}
