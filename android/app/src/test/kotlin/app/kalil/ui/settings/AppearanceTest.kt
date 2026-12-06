package app.kalil.ui.settings

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.hasText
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
import org.robolectric.annotation.Config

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

    /**
     * F14 U1 (added 1.9.1 finish): the first visit to Appearance — every theme is one radio button named by its theme,
     * exactly one (the current) reads as selected, and the reduce-motion switch is one named toggle; at 200 %.
     */
    private fun firstVisit(themes: List<String>, current: String, reduceMotion: String) {
        compose.setContent {
            KalilTheme {
                AppearanceContent(
                    AppearanceUiState(AppearanceSettings(theme = "KALIL")),
                    dark = false,
                    onTheme = { _, _ -> },
                    onMode = {},
                    onContrast = {},
                    onReduceMotion = {},
                )
            }
        }
        val radios = compose.onAllNodes(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton),
        ).fetchSemanticsNodes()
        assertThat(radios.map { it.config[SemanticsProperties.Text].joinToString() })
            .containsExactlyElementsIn(themes).inOrder()
        val selected = radios.filter { it.config.getOrElse(SemanticsProperties.Selected) { false } }
        assertThat(selected.map { it.config[SemanticsProperties.Text].joinToString() }).containsExactly(current)
        compose.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch) and hasText(reduceMotion),
        ).assertExists().assertIsToggleable()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F14_U1 first visit to Appearance at 200 percent - named themes, one selected, a named switch`() =
        firstVisit(listOf("Kalil", "Forest", "Ocean", "Sunset", "Mono"), "Kalil", "Reduce motion")

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F14_U1 Hebrew at 200 percent - named themes, one selected, a named switch`() =
        firstVisit(listOf("קליל", "יער", "אוקיינוס", "שקיעה", "מונו"), "קליל", "פחות תנועה")
}
