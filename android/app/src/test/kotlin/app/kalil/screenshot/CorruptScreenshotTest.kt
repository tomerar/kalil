package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.corrupt.CorruptDataScreen
import app.kalil.ui.corrupt.CorruptUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 012 T631 (FR-W71): the recovery screen after a damaged database — he/en, light/dark, 100/200 %, and no backup. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CorruptScreenshotTest {
    @Test
    fun corrupt() = captureMatrix("corrupt") {
        CorruptDataScreen(CorruptUiState(canRestore = true, canShare = true), onEvent = {})
    }

    @Test
    fun corruptNoBackup() = captureMatrix("corrupt_no_backup", MATRIX.filter { it.fontScale == 1f && !it.dark }) {
        CorruptDataScreen(CorruptUiState(canRestore = false, canShare = true, shared = true), onEvent = {})
    }

    /** T634 R-1, R-4: no folder chosen (its own reason) and a copy that may hold medication data (no share). */
    @Test
    fun corruptNoFolder() = captureMatrix("corrupt_no_folder", MATRIX.filter { it.fontScale == 1f && !it.dark }) {
        CorruptDataScreen(CorruptUiState(canRestore = false, noFolder = true, canShare = false), onEvent = {})
    }
}
