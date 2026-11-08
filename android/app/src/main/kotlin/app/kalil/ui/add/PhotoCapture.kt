package app.kalil.ui.add

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.model.MealSlot
import app.kalil.food.AnalysisService
import app.kalil.food.PhotoStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class PhotoCaptureViewModel
    @Inject
    constructor(
        private val photos: PhotoStore,
        private val analysis: AnalysisService,
    ) : ViewModel() {
        fun target() = photos.newCaptureTarget()

        private var busy = false

        /** A broken/unsupported image must never crash the app (review P4 #8). */
        fun captured(file: File, slot: MealSlot?, onEntry: (String) -> Unit, onFailed: () -> Unit = {}) =
            viewModelScope.launch {
                runCatching { analysis.startPhoto(file, slot) }
                    .onSuccess(onEntry)
                    .onFailure {
                        app.kalil.util.KLog.w("KalilPhoto", "Could not keep photo", it)
                        onFailed() // U-D-19: never a silent return
                    }
            }

        /** Ignores double taps on Analyze (one entry per description). */
        fun text(text: String, slot: MealSlot?, onEntry: (String) -> Unit) = viewModelScope.launch {
            if (busy) return@launch
            busy = true
            try {
                onEntry(analysis.startText(text, slot))
            } finally {
                busy = false
            }
        }
    }

/** Camera-first logging: system camera → PENDING entry → review screen opens immediately (ux-flows §3). */
class PhotoCaptureLauncher(val launch: (MealSlot?) -> Unit)

@Composable
fun rememberPhotoCapture(
    onEntry: (String) -> Unit,
    viewModel: PhotoCaptureViewModel = hiltViewModel(),
    /** 003 U-D-19: the camera said "saved" but there is no photo, or it couldn't be kept → tell him, offer a retry. */
    onFailed: (MealSlot?) -> Unit = {},
): PhotoCaptureLauncher {
    // Survive process death while the camera app is in front.
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSlot by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pendingPath?.let(::File)
        val slot = pendingSlot?.let { s -> MealSlot.entries.firstOrNull { it.name == s } }
        if (ok && file != null && file.length() > 0) {
            viewModel.captured(file, slot, onEntry, onFailed = { onFailed(slot) })
        } else {
            file?.delete()
            if (ok) onFailed(slot) // a cancelled camera (ok = false) is his choice: nothing to say
        }
        pendingPath = null
    }
    return PhotoCaptureLauncher { slot ->
        val (uri, file) = viewModel.target()
        pendingPath = file.path
        pendingSlot = slot?.name
        launcher.launch(uri)
    }
}
