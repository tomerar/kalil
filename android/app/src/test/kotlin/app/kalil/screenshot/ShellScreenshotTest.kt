package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.settings.BackupSettingsContent
import app.kalil.ui.settings.BackupSettingsUiState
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
    fun todayEmptyWithBackupBanner() = captureMatrix("today_empty_banner") { TodayScreen(backupBroken = true) {} }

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
