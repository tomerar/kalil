package app.kalil.ui.claudemeal

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import app.kalil.claude.ClaudeHandoff
import app.kalil.food.HandoffPhoto
import app.kalil.food.HandoffPhotos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 005 T471 (P8): the two ways to a handoff photo — the system camera and the photo picker. */
class HandoffPhotoSource(val camera: () -> Unit, val gallery: () -> Unit)

/**
 * How Snap gets the photo; tests provide their own (an activity result can't be produced there). The default is the
 * real one: [rememberHandoffPhotoSource].
 */
val LocalHandoffPhotoSource =
    staticCompositionLocalOf<((photos: HandoffPhotos, onPhoto: (HandoffPhoto) -> Unit) -> HandoffPhotoSource)?> {
        null
    }

/**
 * `TakePicture` into a raw file in `cache/capture/` (no CAMERA permission — the system camera takes it, A-21) and
 * `PickVisualMedia` (images only, no storage permission). Both are re-encoded by [HandoffPhotos] off the main thread;
 * a cancelled camera leaves nothing (A-14). The raw path is saved state, so a process death while the camera is open
 * still finds its file (or the 24 h sweep does).
 */
@Composable
fun rememberHandoffPhotoSource(photos: HandoffPhotos, onPhoto: (HandoffPhoto) -> Unit): HandoffPhotoSource {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var raw by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val file = raw?.let(::File)
        raw = null
        scope.launch {
            onPhoto(
                file?.let {
                    withContext(Dispatchers.IO) { photos.fromCamera(it, taken) }
                } ?: HandoffPhoto.Cancelled,
            )
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        scope.launch {
            onPhoto(
                if (uri == null) {
                    HandoffPhoto.Cancelled
                } else {
                    withContext(Dispatchers.IO) { photos.fromGallery { context.contentResolver.openInputStream(uri) } }
                },
            )
        }
    }
    return remember(photos, camera, picker) {
        HandoffPhotoSource(
            camera = { launchCamera(context, photos, camera::launch, { raw = it }, onPhoto) },
            gallery = {
                val images = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                if (runCatching { picker.launch(images) }.isFailure) onPhoto(HandoffPhoto.Failed)
            },
        )
    }
}

/** No camera app at all (ActivityNotFound) → the raw file goes and Snap says so (F30 B3). */
private fun launchCamera(
    context: Context,
    photos: HandoffPhotos,
    launch: (android.net.Uri) -> Unit,
    remember: (String?) -> Unit,
    onPhoto: (HandoffPhoto) -> Unit,
) {
    val target = photos.newRawTarget()
    remember(target.path)
    if (runCatching { launch(ClaudeHandoff.uriFor(context, target)) }.isFailure) {
        remember(null)
        photos.fromCamera(target, taken = false)
        onPhoto(HandoffPhoto.Failed)
    }
}
