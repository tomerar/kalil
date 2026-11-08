package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.settings.BackupSettingsContent
import app.kalil.ui.settings.BackupSettingsUiState
import app.kalil.ui.settings.ClaudeSyncContent
import app.kalil.ui.settings.ClaudeSyncUiState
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

    @Test
    fun claudeSyncSettings() = captureMatrix("settings_claude_sync", MATRIX.filter { it.fontScale == 1f }) {
        ClaudeSyncContent(
            ClaudeSyncUiState(
                repo = "tomerar/kalil-data",
                tokenSet = true,
                lastPush = 1_762_500_000_000L,
                error = "offline",
            ),
            { _, _ -> },
            {},
            {},
            {},
        )
    }

    @Test
    fun waterSheet() = captureMatrix("water_sheet", MATRIX.filter { it.fontScale == 1f || !it.dark }) {
        androidx.compose.material3.Surface {
            app.kalil.ui.today.WaterCard(
                1250,
                2500,
                listOf(
                    app.kalil.ui.today.WaterItem("a", "08:10", 250),
                    app.kalil.ui.today.WaterItem("b", "10:30", 500),
                    app.kalil.ui.today.WaterItem("c", "13:05", 500),
                ),
                {},
                {},
            )
        }
    }

    @Test
    fun reminderSettings() = captureMatrix("settings_reminders", MATRIX.filter { it.fontScale == 1f }) {
        androidx.compose.material3.Surface {
            app.kalil.ui.settings.ReminderSettingsContent(
                app.kalil.notify.ReminderRepository.TYPES.map { app.kalil.notify.ReminderRepository.default(it) },
                {},
                {},
            )
        }
    }

    @Test
    fun remindersStep() = captureMatrix("onboarding_reminders") {
        app.kalil.ui.onboarding.RemindersStepScreen(
            app.kalil.ui.onboarding.ReminderAccess(
                notificationsAllowed = true,
                batteryUnrestricted = false,
                missed = listOf(app.kalil.core.model.ReminderType.WATER),
            ),
            app.kalil.ui.onboarding.ReminderFixes({}, {}, {}),
            {},
        )
    }

    @Test
    fun progress() = captureMatrix("progress") {
        app.kalil.ui.progress.ProgressScreen(app.kalil.ui.progress.ProgressSamples.sample, {}, {})
    }

    @Test
    fun addFood() = captureMatrix("add_food", MATRIX.filter { it.fontScale == 1f }) {
        app.kalil.ui.add.AddFoodScreen(app.kalil.ui.add.AddFoodUiState(), {}, {}, {}, {}) { _, _ -> }
    }

    @Test
    fun manualEntry() = captureMatrix("manual_entry", MATRIX.filter { !it.dark }) {
        app.kalil.ui.add.ManualEntryScreen(
            app.kalil.ui.add.ManualEntryUiState(
                items = listOf(
                    app.kalil.ui.add.ItemForm(
                        name = "Rice",
                        grams = "200",
                        kcal = "260",
                        protein = "5",
                        carbs = "56",
                        fat = "1",
                    ),
                ),
            ),
            {},
            { _, _ -> },
            {},
            {},
            {},
            {},
            {},
            {},
        )
    }

    @Test
    fun reviewProposal() = captureMatrix("review_proposed") {
        app.kalil.ui.add.ReviewProposalScreen(app.kalil.ui.add.ReviewSamples.proposed, {
        }, { _, _ -> }, {}, {}, {}, {}, {})
    }

    @Test
    fun barcode() = captureMatrix("barcode", MATRIX.filter { it.fontScale == 1f }) {
        app.kalil.ui.add.BarcodeScreen(
            app.kalil.ui.add.BarcodeUiState(
                phase = app.kalil.ui.add.BarcodePhase.NOT_FOUND,
                barcode = "7290000066318",
                name = "Cottage 5%",
                kcal100 = "95",
            ),
            {},
            {},
            {},
            {},
            {},
        )
    }
}
