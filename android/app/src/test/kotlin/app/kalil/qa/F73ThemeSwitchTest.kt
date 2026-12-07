package app.kalil.qa

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.settings.AppearanceSettings
import app.kalil.ui.settings.AppearanceViewModel
import app.kalil.ui.theme.KalilDataColors
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.KalilThemeName
import app.kalil.ui.theme.LocalKalilDataColors
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/**
 * 013 T650 F73 (FR-B06, A-9): the brand theme survives a round trip through another theme, and a switch back to it
 * mid-reveal is saved before the reveal plays. The contrast and data-colour checks are in `ThemeQualityTest`.
 */
@RunWith(AndroidJUnit4::class)
class F73ThemeSwitchTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    /** The roles a person sees most: buttons, screens, cards, chips. */
    private fun roles(s: androidx.compose.material3.ColorScheme): List<Color> = listOf(
        s.primary,
        s.onPrimary,
        s.primaryContainer,
        s.secondary,
        s.secondaryContainer,
        s.tertiary,
        s.background,
        s.onBackground,
        s.surface,
        s.onSurface,
        s.surfaceContainer,
        s.outline,
    )

    @Test
    fun `F73_M1 KALIL to Forest and back - the brand colours return exactly, the data colours never change`() {
        var theme by mutableStateOf(KalilThemeName.KALIL)
        var dark by mutableStateOf(false)
        val seen = mutableListOf<Pair<List<Color>, KalilDataColors>>()
        compose.setContent {
            KalilTheme(darkTheme = dark, theme = theme) {
                seen += roles(MaterialTheme.colorScheme) to LocalKalilDataColors.current
            }
        }
        listOf(false, true).forEach { night ->
            dark = night
            theme = KalilThemeName.KALIL
            compose.waitForIdle()
            val kalil = seen.last()
            theme = KalilThemeName.FOREST
            compose.waitForIdle()
            val forest = seen.last()
            theme = KalilThemeName.KALIL
            compose.waitForIdle()
            val back = seen.last()
            assertThat(forest.first).isNotEqualTo(kalil.first) // Forest really is another theme
            assertThat(back.first).isEqualTo(kalil.first) // KALIL comes back exactly, by day and by night
            assertThat(forest.second).isEqualTo(kalil.second) // data colours are not themed (F14_G2)
            assertThat(back.second).isEqualTo(kalil.second)
        }
    }

    @Test
    fun `F73_I1 back to KALIL during the reveal - saved before it plays, a process death keeps it`() = runTest {
        val settings = app.kalil.data.settings.SettingsStore(
            androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s.preferences_pb").also { it.delete() }
            },
        )
        settings.setAppearance(AppearanceSettings(theme = "FOREST"))
        val vm = AppearanceViewModel(settings)
        // A reveal that never ends = the process dies mid-animation.
        val job = launch { vm.pickTheme(KalilThemeName.KALIL) { kotlinx.coroutines.awaitCancellation() } }
        val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(5_000) { settings.appearanceFlow.first { it.theme == "KALIL" } }
        }
        assertThat(saved.theme).isEqualTo("KALIL")
        job.cancel()
    }
}
