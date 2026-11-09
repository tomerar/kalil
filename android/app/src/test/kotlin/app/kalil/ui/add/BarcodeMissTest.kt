package app.kalil.ui.add

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** T413 (G30): a barcode miss offers "Create from the label" — the My food form with the barcode only. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class BarcodeMissTest {
    @get:Rule val compose = createComposeRule()

    private fun show(onCreate: (String) -> Unit) = compose.setContent {
        KalilTheme {
            BarcodeScreen(
                BarcodeUiState(phase = BarcodePhase.NOT_FOUND, barcode = "7290001234567"),
                onBack = {},
                onScan = {},
                onEdit = {},
                onRetry = {},
                onLog = {},
                onCreateFromLabel = onCreate,
            )
        }
    }

    @Test
    fun `F25_G3 T413 L6 G30 barcode miss - one tap on Create from the label passes the barcode only`() {
        var asked: String? = null
        show { asked = it }
        compose.onNodeWithText("Create from the label").performClick()
        assertThat(asked).isEqualTo("7290001234567")
        compose.onNodeWithText("Scan again").assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `T413 Hebrew - the miss offers צור מהתווית`() {
        show {}
        compose.onNodeWithText("צור מהתווית").assertExists()
    }
}
