package app.kalil.ui.add

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * F1-64 (BUG-098, drift D191-08, manual-tests I09): the barcode's photo way when the camera can't open (no camera
 * app, or it refuses) — no crash, the temp file goes, and the screen says so with the ways forward.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F164BarcodeNoCameraTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun `BUG-098 D191-08 a camera that cannot open never crashes - the temp file goes and he is told`() {
        val file = tmp.newFile("scan.jpg")
        var pending: String? = "unset"
        var told = false
        launchPhotoScan(
            target = { Uri.fromFile(file) to file },
            launch = { throw ActivityNotFoundException("no camera app") },
            pending = { pending = it },
            unavailable = { told = true },
        )
        assertThat(told).isTrue()
        assertThat(pending).isNull()
        assertThat(file.exists()).isFalse()
    }

    @Test
    fun `BUG-098 D191-08 the camera-off screen says what happened and offers a new scan`() {
        var scans = 0
        compose.setContent {
            KalilTheme {
                BarcodeScreen(
                    BarcodeUiState(phase = BarcodePhase.CAMERA_OFF),
                    onBack = {},
                    onScan = { scans++ },
                    onEdit = {},
                    onRetry = {},
                    onLog = {},
                )
            }
        }
        compose.onNodeWithText("The camera didn’t open", substring = true).assertExists()
        compose.onNodeWithText("Scan again").performClick()
        assertThat(scans).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `BUG-098 Hebrew - the camera-off line`() {
        compose.setContent {
            KalilTheme {
                BarcodeScreen(BarcodeUiState(phase = BarcodePhase.CAMERA_OFF), {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("המצלמה לא נפתחה", substring = true).assertExists()
    }
}
