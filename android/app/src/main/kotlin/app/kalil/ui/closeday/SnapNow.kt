package app.kalil.ui.closeday

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.DayClock
import app.kalil.food.PhotoStore
import java.io.File

/** What the camera gave for „צלם לאחר כך“ (008 FR-E21). */
sealed interface SnapShot {
    /** A raw photo in `cache/capture/` for [slot]; [entryId] was fixed before the camera opened (saved state). */
    data class Taken(val entryId: String, val slot: MealSlot, val raw: File) : SnapShot

    /** He backed out (or the camera wrote nothing): nothing is written and nothing is said. */
    data object Cancelled : SnapShot

    /** No camera app, or nothing could be read: a kind line, nothing written. */
    data object Failed : SnapShot
}

/** Opens the system camera for a meal. */
fun interface SnapNow {
    fun launch(slot: MealSlot)
}

/** Tests provide their own (an activity result can't be produced there); null = the real camera. */
val LocalSnapNow = staticCompositionLocalOf<((onShot: (SnapShot) -> Unit) -> SnapNow)?> { null }

/**
 * 008 FR-E21: `TakePicture` into `cache/capture/` (no CAMERA permission — the system camera takes it). The raw path,
 * the entry id and the meal are saved state, so a process death while the camera is open still logs the photo, once
 * (the id). A cancel leaves no file.
 */
@Composable
fun rememberSnapNow(onShot: (SnapShot) -> Unit): SnapNow {
    LocalSnapNow.current?.let { fake -> return remember(fake) { fake(onShot) } }
    val context = LocalContext.current
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val p = pending?.let(Pending::decode)
        pending = null
        if (p != null) onShot(p.shot(taken))
    }
    return remember(camera) {
        SnapNow { slot ->
            val p = Pending(DayClock.newId(), slot, newTarget(context).path)
            pending = p.encode()
            if (runCatching { camera.launch(PhotoStore.captureUri(context, File(p.path))) }.isFailure) {
                pending = null
                File(p.path).delete()
                onShot(SnapShot.Failed)
            }
        }
    }
}

private fun newTarget(context: Context) =
    File(PhotoStore.captureDir(context).apply { mkdirs() }, "snap-${DayClock.newId()}.jpg")

/** The saved state while the camera is open: "entryId|SLOT|path". */
private data class Pending(val entryId: String, val slot: MealSlot, val path: String) {
    fun encode() = "$entryId|${slot.name}|$path"

    fun shot(taken: Boolean): SnapShot {
        val file = File(path)
        if (!taken || !file.isFile || file.length() == 0L) {
            file.delete()
            return SnapShot.Cancelled
        }
        return SnapShot.Taken(entryId, slot, file)
    }

    companion object {
        private const val PARTS = 3

        fun decode(s: String): Pending? {
            val parts = s.split('|', limit = PARTS)
            val slot = MealSlot.entries.firstOrNull { it.name == parts.getOrNull(1) } ?: return null
            return if (parts.size == PARTS) Pending(parts[0], slot, parts[2]) else null
        }
    }
}
