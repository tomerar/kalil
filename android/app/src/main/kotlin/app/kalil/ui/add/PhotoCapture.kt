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

        fun captured(file: File, slot: MealSlot?, onEntry: (String) -> Unit) = viewModelScope.launch {
            onEntry(analysis.startPhoto(file, slot))
        }

        fun text(text: String, slot: MealSlot?, onEntry: (String) -> Unit) = viewModelScope.launch {
            onEntry(analysis.startText(text, slot))
        }
    }

/** Camera-first logging: system camera → PENDING entry → review screen opens immediately (ux-flows §3). */
class PhotoCaptureLauncher(val launch: (MealSlot?) -> Unit)

@Composable
fun rememberPhotoCapture(
    onEntry: (String) -> Unit,
    viewModel: PhotoCaptureViewModel = hiltViewModel(),
): PhotoCaptureLauncher {
    // Survive process death while the camera app is in front.
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSlot by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pendingPath?.let(::File)
        if (ok && file != null && file.length() > 0) {
            viewModel.captured(file, pendingSlot?.let { s -> MealSlot.entries.firstOrNull { it.name == s } }, onEntry)
        } else {
            file?.delete()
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
