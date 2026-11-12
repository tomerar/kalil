package app.kalil.screenshot

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.claudemeal.HandoffPreview
import app.kalil.ui.claudemeal.HandoffSwitch
import app.kalil.ui.claudemeal.SnapSourceList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 005 T472 (FR-P09): the Snap source sheet, the preview and the Settings switch — he/en, light/dark, 100/200 %. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class HandoffScreenshotTest {
    /** A plate-like stand-in for his photo (no real photo in the repo). */
    private fun meal() = android.graphics.Bitmap.createBitmap(
        800,
        600,
        android.graphics.Bitmap.Config.ARGB_8888,
    ).apply {
        val canvas = android.graphics.Canvas(this)
        canvas.drawColor(android.graphics.Color.rgb(222, 205, 180))
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        paint.color = android.graphics.Color.WHITE
        canvas.drawCircle(400f, 300f, 240f, paint)
        paint.color = android.graphics.Color.rgb(196, 64, 52)
        canvas.drawCircle(330f, 260f, 70f, paint)
        paint.color = android.graphics.Color.rgb(96, 160, 72)
        canvas.drawCircle(470f, 330f, 80f, paint)
    }.asImageBitmap()

    @Test
    fun sourceSheet() = captureMatrix("handoff_source") {
        SnapSourceList(copyFirst = false, onCamera = {}, onGallery = {}, onCopy = {})
    }

    @Test
    fun sourceSheetAfterNo() = captureMatrix("handoff_source_copy_first", MATRIX.filter { it.fontScale == 1f }) {
        SnapSourceList(copyFirst = true, onCamera = {}, onGallery = {}, onCopy = {})
    }

    @Test
    fun preview() {
        val image = meal()
        captureMatrix("handoff_preview") { HandoffPreview(image, notInstalled = false, {}, {}, {}) }
    }

    @Test
    fun previewNoClaude() = captureMatrix(
        "handoff_preview_no_claude",
        MATRIX.filter {
            it.fontScale == 1f && !it.dark
        },
    ) {
        HandoffPreview(null, notInstalled = true, {}, {}, {})
    }

    @Test
    fun settingsSwitch() = captureMatrix("handoff_settings") {
        HandoffSwitch(on = false, onChange = {}, modifier = Modifier.padding(16.dp))
    }
}
