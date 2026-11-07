package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.onboarding.BackupFolderScreen
import app.kalil.ui.onboarding.BackupSummary
import app.kalil.ui.onboarding.RestorePhase
import app.kalil.ui.onboarding.RestoreScreen
import app.kalil.ui.onboarding.RestoreUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class OnboardingScreenshotTest {
    @Test
    fun restoreChoose() = captureMatrix("onboarding_restore") { RestoreScreen(RestoreUiState(), {}, {}, {}) }

    @Test
    fun restoreFoundWithLocalData() = captureMatrix("onboarding_found") {
        RestoreScreen(
            RestoreUiState(
                RestorePhase.Found(BackupSummary("2026-11-07T22:30:00+07:00", 152, 40, 2, false)),
                hasLocalData = true,
            ),
            {},
            {},
            {},
        )
    }

    @Test
    fun backupFolder() = captureMatrix("onboarding_folder") { BackupFolderScreen(folderChosen = false, {}, {}) }
}
