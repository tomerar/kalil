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
    fun corrupt() = captureMatrix("corrupt") { CorruptDataScreen(CorruptUiState(canRestore = true), onEvent = {}) }

    @Test
    fun corruptNoBackup() = captureMatrix("corrupt_no_backup", MATRIX.filter { it.fontScale == 1f && !it.dark }) {
        CorruptDataScreen(CorruptUiState(canRestore = false, shared = true), onEvent = {})
    }
}
