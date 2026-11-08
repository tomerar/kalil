package app.kalil.qa

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupErrorCode
import app.kalil.ui.settings.BackupSettingsContent
import app.kalil.ui.settings.BackupSettingsUiState
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** F03 (003 FR-E11/E13, U-S-15): the backup page says in one card whether he's protected, and the fix. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F03BackupCardTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(
        state: BackupSettingsUiState,
        now: () -> Unit = {
        },
        restore: () -> Unit = {},
    ) = compose.setContent {
        KalilTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                BackupSettingsContent(state, now, {}, {}, {}, onRestoreFolder = restore)
            }
        }
    }

    @Test
    fun `F03_U1 protected - one line says so, two visible actions, the rest under More options`() {
        show(BackupSettingsUiState(folderName = "Documents/Kalil", lastFolderBackup = 1_700_000_000_000))
        compose.onNodeWithText("✓ Your data is protected").assertIsDisplayed()
        compose.onNodeWithText("Documents/Kalil", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Back up now").assertIsDisplayed()
        compose.onNodeWithText("Save a backup file").assertDoesNotExist()
        compose.onNodeWithText("More options").performScrollTo().performTouchInput { click() }
        compose.onNodeWithText("Save a backup file").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `F03_U2 paused because much was deleted - keep backing up or restore, as buttons`() {
        var now = 0
        var restore = 0
        show(
            BackupSettingsUiState(folderName = "Documents/Kalil", lastError = BackupErrorCode.INTEGRITY_PAUSED),
            now = { now++ },
            restore = { restore++ },
        )
        compose.onNodeWithText("Keep backing up").performScrollTo().performTouchInput { click() }
        assertThat(now).isEqualTo(1)
        compose.onNodeWithText("Restore from folder", substring = true).performScrollTo().performTouchInput { click() }
        assertThat(restore).isEqualTo(1)
    }
}
