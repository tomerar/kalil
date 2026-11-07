package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.settings.BackupSettingsContent
import app.kalil.ui.settings.BackupSettingsUiState
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi") // ~ OnePlus 10T (6.7", 1080×2412)
class ShellScreenshotTest {
    @Test
    fun todayLunchtime() = captureMatrix("today_lunch") { TodayScreen(TodaySamples.lunchtime, {}) }

    @Test
    fun todayOverTarget() = captureMatrix("today_over", MATRIX.filter { it.fontScale == 1f }) {
        TodayScreen(TodaySamples.overTarget, {})
    }

    @Test
    fun todayEmptyWithBackupBanner() = captureMatrix("today_empty_banner", MATRIX.filter { it.fontScale == 1f }) {
        TodayScreen(TodaySamples.emptyDay.copy(backupBroken = true), {})
    }

    @Test
    fun backupSettings() = captureMatrix("settings_backups") {
        BackupSettingsContent(
            BackupSettingsUiState(folderName = "Documents/Kalil", lastFolderBackup = 1_762_500_000_000L),
            {},
            {},
            {},
            {},
        )
    }
}
