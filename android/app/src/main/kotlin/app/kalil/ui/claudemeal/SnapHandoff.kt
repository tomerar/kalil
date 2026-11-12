package app.kalil.ui.claudemeal

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.claude.ClaudeHandoff
import app.kalil.ui.components.LabeledSwitch
import java.io.File

/** How the photo is sent; tests provide their own (an activity start can't be observed there). */
val LocalHandoffSend = staticCompositionLocalOf<(Context, Uri, String) -> ClaudeHandoff.Outcome> {
    { context, uri, text ->
        ClaudeHandoff.send(ClaudeHandoff.AndroidLauncher(context), uri, text, storeIfMissing = true)
    }
}

/**
 * 005 T472 (A-4, A-11): with the experiment on, Snap opens this small sheet — the camera, the gallery (P8), and the
 * 1.4.1 route one tap away. After "זה עבד?" = No, "Copy instructions" comes first (A-15).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnapSourceSheet(
    copyFirst: Boolean,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        SnapSourceList(copyFirst, onCamera, onGallery, onCopy, Modifier.navigationBarsPadding())
    }
}

/** The sheet's content (stateless, for screenshots). */
@Composable
fun SnapSourceList(
    copyFirst: Boolean,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Text(
            stringResource(R.string.snap_source_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
        )
        val copy: @Composable () -> Unit = {
            SourceRow(Icons.Rounded.ContentCopy, stringResource(R.string.snap_source_copy), onCopy)
        }
        if (copyFirst) copy()
        SourceRow(Icons.Rounded.PhotoCamera, stringResource(R.string.snap_source_camera), onCamera)
        SourceRow(Icons.Rounded.PhotoLibrary, stringResource(R.string.snap_source_gallery), onGallery)
        if (!copyFirst) copy()
    }
}

@Composable
private fun SourceRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** The photo he picked, full screen, before anything leaves the phone (FR-P03: only on his tap). */
@Composable
fun HandoffPreviewDialog(
    file: File,
    notInstalled: Boolean,
    onSend: () -> Unit,
    onNotNow: () -> Unit,
    onCopy: () -> Unit,
    /** R1-12 (P9): Back closes without deleting — the photo goes with the 24 h sweep; only "לא עכשיו" deletes. */
    onBack: () -> Unit,
) {
    val image = remember(file.path) {
        runCatching { android.graphics.BitmapFactory.decodeFile(file.path)?.asImageBitmap() }.getOrNull()
    }
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        HandoffPreview(image, notInstalled, onSend, onNotNow, onCopy)
    }
}

/** Stateless preview: the photo, what is sent, a big "שלח ל-Claude", a small "לא עכשיו", and the 1.4.1 route. */
@Composable
fun HandoffPreview(
    image: ImageBitmap?,
    notInstalled: Boolean,
    onSend: () -> Unit,
    onNotNow: () -> Unit,
    onCopy: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.snap_source_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Box(Modifier.fillMaxWidth().heightIn(min = 160.dp), contentAlignment = Alignment.Center) {
                val description = stringResource(R.string.handoff_photo_cd)
                if (image != null) {
                    Image(
                        image,
                        contentDescription = description,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    Icon(
                        Icons.Rounded.PhotoCamera,
                        contentDescription = description,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                stringResource(R.string.handoff_preview_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (notInstalled) {
                Text(
                    stringResource(R.string.handoff_no_claude),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Button(onClick = onSend, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(R.string.handoff_send))
            }
            OutlinedButton(onClick = onNotNow, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.handoff_not_now))
            }
            TextButton(onClick = onCopy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.snap_source_copy))
            }
        }
    }
}

/** A-15: "זה עבד?" — once, yes/no; dismissing it asks again at the next Snap. */
@Composable
fun HandoffWorkedDialog(onAnswer: (Boolean) -> Unit, onLater: () -> Unit) {
    AlertDialog(
        onDismissRequest = onLater,
        title = { Text(stringResource(R.string.handoff_worked_title)) },
        text = { Text(stringResource(R.string.handoff_worked_body)) },
        confirmButton = { Button(onClick = { onAnswer(true) }) { Text(stringResource(R.string.handoff_worked_yes)) } },
        dismissButton = {
            TextButton(onClick = { onAnswer(false) }) { Text(stringResource(R.string.handoff_worked_no)) }
        },
    )
}

/**
 * Settings › זיהוי אוכל (A-17): the experiment's switch and what it does — what is sent (one photo + the
 * instructions), to whom (the Claude app) and when (only on his tap).
 */
@Composable
fun HandoffSettings(viewModel: ClaudeFoodViewModel = hiltViewModel()) {
    val on by viewModel.handoffEnabled.collectAsStateWithLifecycle()
    HandoffSwitch(on == true, viewModel::setHandoffEnabled)
}

@Composable
fun HandoffSwitch(on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LabeledSwitch(stringResource(R.string.settings_handoff_title), on, { onChange(it) })
        Text(
            stringResource(R.string.settings_handoff_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
