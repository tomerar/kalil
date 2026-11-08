package app.kalil.ui.settings

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.settings.AppearanceSettings
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.KalilThemeName
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** T208 (US-D2 #1): the five themes, mode, contrast and reduce motion are selectable and announced. */
@RunWith(AndroidJUnit4::class)
class AppearanceTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `F12_G2 tapping a theme swatch picks it - selection is announced`() {
        var picked: KalilThemeName? = null
        var mode: String? = null
        var reduce: Boolean? = null
        compose.setContent {
            KalilTheme {
                AppearanceContent(
                    AppearanceUiState(AppearanceSettings(theme = "KALIL")),
                    dark = false,
                    onTheme = { name, _ -> picked = name },
                    onMode = { mode = it },
                    onContrast = {},
                    onReduceMotion = { reduce = it },
                    onTrueBlack = {},
                )
            }
        }
        compose.onNodeWithText("Ocean").performClick()
        compose.onNodeWithText("Dark").performClick()
        compose.onNodeWithText("Reduce motion").performClick()
        assertThat(picked).isEqualTo(KalilThemeName.OCEAN)
        assertThat(mode).isEqualTo("DARK")
        assertThat(reduce).isTrue()
        compose.onNodeWithText("Kalil").assertIsSelected()
    }
}
