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

    @Test
    fun setupProfileWithErrors() = captureMatrix("onboarding_setup_profile") {
        app.kalil.ui.onboarding.SetupScreen(
            app.kalil.ui.onboarding.SetupUiState(
                birthYear = "1988",
                errors = mapOf(
                    app.kalil.ui.onboarding.SetupViewModel.HEIGHT to app.kalil.ui.onboarding.FieldError.REQUIRED,
                ),
            ),
        ) {}
    }

    @Test
    fun setupGoal() = captureMatrix("onboarding_setup_goal") {
        app.kalil.ui.onboarding.SetupScreen(
            app.kalil.ui.onboarding.SetupUiState(
                step = 1,
                birthYear = "1988",
                heightCm = "178",
                weightKg = "92",
                goalWeightKg = "80",
                maxPace = 0.92,
                weeksToGoal = 24,
                goalDate = java.time.LocalDate.of(2027, 4, 24),
                preview = app.kalil.core.target.TargetResult(1848, 2540, 550, 1990, app.kalil.core.target.Limit.PACE),
            ),
        ) {}
    }
}
