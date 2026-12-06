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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import app.kalil.ui.today.showUndo
import kotlinx.coroutines.launch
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
        // 013 FR-B05 (placement-map row 44): PHOTO at the title's start; the sheet has no numbers.
        Row(
            Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            app.kalil.ui.components.KalilBubble(
                app.kalil.ui.components.BubbleKind.PHOTO,
                app.kalil.ui.components.BubbleSize.MEDIUM,
            )
            Text(
                stringResource(R.string.snap_source_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
        }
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
    /** 008 FR-E20: „שמור לאחר כך“ — kept as a photo waiting for details; null = not offered. */
    onSaveLater: (() -> Unit)? = null,
    /** R1-12 (P9): Back closes without deleting — the photo goes with the 24 h sweep; only "לא עכשיו" deletes. */
    onBack: () -> Unit,
) {
    val image = remember(file.path) {
        runCatching { android.graphics.BitmapFactory.decodeFile(file.path)?.asImageBitmap() }.getOrNull()
    }
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        HandoffPreview(image, notInstalled, onSend, onNotNow, onCopy, onSaveLater)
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
    onSaveLater: (() -> Unit)? = null,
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
            onSaveLater?.let {
                OutlinedButton(onClick = it, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.handoff_save_later))
                }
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
 * P-02: the Snap handoff's UI state. [sourceSheet], [sheetAfterAsk], [preview] and [previewNoClaude] survive a process
 * death (F30 I1); [picking] and [sending] don't (a restored preview shows again, R1-01).
 */
@androidx.compose.runtime.Stable
class SnapHandoffState(
    sourceSheet: androidx.compose.runtime.MutableState<Boolean>,
    sheetAfterAsk: androidx.compose.runtime.MutableState<Boolean>,
    preview: androidx.compose.runtime.MutableState<String?>,
    previewNoClaude: androidx.compose.runtime.MutableState<Boolean>,
) {
    var sourceSheet by sourceSheet
    var sheetAfterAsk by sheetAfterAsk

    /** The photo's path while the preview is up (or waits during the hint). */
    var preview by preview
    var previewNoClaude by previewNoClaude
    var picking by mutableStateOf(false)

    /**
     * R2-04: his answer to "זה עבד?" just now, handed straight to the sheet that opens after it — the stored answer
     * arrives a frame later and would flip "Copy instructions" mid-animation.
     */
    var answered by mutableStateOf<Boolean?>(null)

    /** R1-01: Send was tapped and the hint shows — the preview hides but keeps its photo until the share happened. */
    var sending by mutableStateOf(false)

    /** R2-06: the "Photo closed · Undo" offer while it waits (not saved: a process death ends it). */
    private var undo: kotlinx.coroutines.Job? = null

    fun offerUndo(job: kotlinx.coroutines.Job) {
        undo?.cancel()
        undo = job
    }

    /**
     * R3-01, R3-03: a new Snap or a Send ends the pending Undo — its snackbar leaves the shared queue (the hint shows
     * at once) and a held Undo (TalkBack) can never reopen an old photo later.
     */
    fun dropUndo() {
        undo?.cancel()
        undo = null
    }

    /** A-11: the sheet, the camera/picker or the preview is up — KalilApp's Snap guard ignores another Snap. */
    val open: Boolean get() = sourceSheet || preview != null || picking
}

@Composable
fun rememberSnapHandoffState(): SnapHandoffState {
    val sourceSheet = rememberSaveable { mutableStateOf(false) }
    val sheetAfterAsk = rememberSaveable { mutableStateOf(false) }
    val preview = rememberSaveable { mutableStateOf<String?>(null) }
    val previewNoClaude = rememberSaveable { mutableStateOf(false) }
    return remember { SnapHandoffState(sourceSheet, sheetAfterAsk, preview, previewNoClaude) }
}

/**
 * 005 T472 (A-4, A-9, A-11, A-14, A-15), P-02: the photo handoff after a Snap with the experiment on — the source
 * sheet, the camera/picker, the preview, the share after the hint, and "זה עבד?". Every Snap still enters through
 * KalilApp's `openClaude`; [classicSnap] is the 1.4.1 route (D-60) and [startOpening] is its SnapJobs guard (false =
 * a share is already on its way).
 */
@Composable
fun SnapHandoffHost(
    state: SnapHandoffState,
    claudeFood: ClaudeFoodViewModel,
    snackbar: androidx.compose.material3.SnackbarHostState,
    hintMs: Long,
    startOpening: (suspend kotlinx.coroutines.CoroutineScope.() -> Unit) -> Boolean,
    classicSnap: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val handoffWorked by claudeFood.handoffWorked.collectAsStateWithLifecycle()
    val askWorked by claudeFood.askWorked.collectAsStateWithLifecycle()
    val handoffHint = stringResource(app.kalil.R.string.handoff_hint)
    val photoFailed = stringResource(app.kalil.R.string.handoff_photo_failed)
    val copyLabel = stringResource(app.kalil.R.string.claude_copy)
    val photoClosed = stringResource(app.kalil.R.string.handoff_photo_closed)
    val undoLabel = stringResource(app.kalil.R.string.action_undo)
    val handoffSend = LocalHandoffSend.current
    val onPhoto: (app.kalil.food.HandoffPhoto) -> Unit = { photo ->
        state.picking = false
        when (photo) {
            is app.kalil.food.HandoffPhoto.Ready -> {
                state.previewNoClaude = false
                state.preview = photo.file.path
            }
            app.kalil.food.HandoffPhoto.Cancelled -> state.sourceSheet = true // back to Snap
            app.kalil.food.HandoffPhoto.Failed -> scope.launch {
                val r = snackbar.showSnackbar(photoFailed, actionLabel = copyLabel, withDismissAction = true)
                if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                    claudeFood.record(app.kalil.core.claude.LoopEventType.COPY_INSTRUCTIONS)
                    classicSnap()
                }
            }
        }
    }
    val fakeSource = LocalHandoffPhotoSource.current
    val photoSource = fakeSource?.invoke(claudeFood.photos, onPhoto)
        ?: rememberHandoffPhotoSource(claudeFood.photos, onPhoto)
    if (state.sourceSheet) {
        SnapSourceSheet(
            copyFirst = (state.answered ?: handoffWorked) == false,
            onCamera = {
                claudeFood.record(app.kalil.core.claude.LoopEventType.SOURCE_PICK)
                state.sourceSheet = false
                state.picking = true
                photoSource.camera()
            },
            onGallery = {
                claudeFood.record(app.kalil.core.claude.LoopEventType.SOURCE_PICK)
                state.sourceSheet = false
                state.picking = true
                photoSource.gallery()
            },
            onCopy = {
                claudeFood.record(app.kalil.core.claude.LoopEventType.COPY_INSTRUCTIONS)
                state.sourceSheet = false
                classicSnap()
            },
            onDismiss = { state.sourceSheet = false },
        )
    }
    // The share itself, after the hint (A-9 outcomes).
    val sendPhoto: (java.io.File) -> Unit = { file ->
        val uri = app.kalil.claude.ClaudeHandoff.uriFor(context, file)
        when (handoffSend(context, uri, app.kalil.claude.ClaudeInstructions.text(context))) {
            // Sent: the file stays until the 24 h sweep — Claude may still read it (A-14).
            app.kalil.claude.ClaudeHandoff.Outcome.CLAUDE,
            app.kalil.claude.ClaudeHandoff.Outcome.CHOOSER,
            -> {
                state.preview = null
                claudeFood.handoffSent()
            }
            // A-9: the Play Store opened; back here the photo waits with the 1.4.1 route.
            app.kalil.claude.ClaudeHandoff.Outcome.STORE -> {
                snackbar.currentSnackbarData?.dismiss()
                state.previewNoClaude = true
            }
            app.kalil.claude.ClaudeHandoff.Outcome.NONE -> {
                snackbar.currentSnackbarData?.dismiss()
                state.preview = null
                claudeFood.photos.discard(file)
                classicSnap()
            }
        }
    }
    state.preview?.let { path ->
        val file = java.io.File(path)
        // Swept, or gone after a process death: back to Today, nothing sent (F30 I1).
        androidx.compose.runtime.LaunchedEffect(path) { if (!file.isFile) state.preview = null }
        if (file.isFile && !state.sending) {
            HandoffPreviewDialog(
                file = file,
                notInstalled = state.previewNoClaude,
                onSend = {
                    // R1-01: the preview keeps its photo until the share really happened. Leaving Kalil during the
                    // hint cancels the share (R3-06) and the preview is there again on return.
                    state.dropUndo() // R3-01: the hint never waits behind an old "Photo closed · Undo"
                    startOpening {
                        state.sending = true
                        try {
                            // V2-05: the next step is said before Claude covers Kalil (the 1.4.1 hint's pause).
                            launch { snackbar.showSnackbar(handoffHint, withDismissAction = true) }
                            kotlinx.coroutines.delay(hintMs)
                            sendPhoto(file)
                        } finally {
                            state.sending = false
                        }
                    }
                },
                onNotNow = {
                    claudeFood.photos.discard(file) // FR-P03: an unsent photo goes at once
                    state.preview = null
                },
                // 008 FR-E20: kept for later — the same writer as Today's „צלם לאחר כך“; nothing goes to Claude.
                // F1-02: the preview closes once the photo is saved; on a closed day „ביטול“ keeps it open.
                onSaveLater = {
                    state.dropUndo()
                    claudeFood.saveForLater(file) { if (state.preview == path) state.preview = null }
                },
                // R1-12 (P9): Back only closes — the photo stays until the 24 h sweep, nothing is deleted on Back.
                // R2-06 (P9): "Photo closed · Undo" for 6 s brings the preview back; after that it waits for the sweep.
                // R3-02: never while "זה עבד?" is up or about to open the sheet.
                onBack = {
                    val noClaude = state.previewNoClaude
                    state.preview = null
                    state.offerUndo(
                        scope.launch {
                            val talkBack = app.kalil.ui.today.talkBackOn(context)
                            val undone = snackbar.showUndo(photoClosed, undoLabel, talkBack)
                            val busy = state.open || claudeFood.askWorked.value || state.sheetAfterAsk
                            if (undone && file.isFile && !busy) {
                                state.previewNoClaude = noClaude
                                state.preview = path
                            }
                        },
                    )
                },
                onCopy = {
                    claudeFood.record(app.kalil.core.claude.LoopEventType.COPY_INSTRUCTIONS)
                    claudeFood.photos.discard(file)
                    state.preview = null
                    classicSnap()
                },
            )
        }
    }
    if (askWorked || state.sheetAfterAsk) {
        val next: () -> Unit = {
            if (state.sheetAfterAsk) {
                state.sheetAfterAsk = false
                state.sourceSheet = true
            }
        }
        HandoffWorkedDialog(
            onAnswer = {
                state.answered = it
                claudeFood.answerWorked(it)
                next()
            },
            onLater = {
                claudeFood.askLater()
                next()
            },
        )
    }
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
