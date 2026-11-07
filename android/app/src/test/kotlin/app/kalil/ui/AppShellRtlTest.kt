package app.kalil.ui

import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "iw")
class AppShellRtlTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun hebrewLocale_showsHebrewLabels_inRtl() {
        var direction: LayoutDirection? = null
        compose.setContent {
            direction = LocalLayoutDirection.current
            KalilTheme { KalilApp() }
        }
        listOf("היום", "יומן", "התקדמות", "Claude").forEach {
            compose.onNode(hasText(it) and isSelectable()).assertExists()
        }
        assertThat(direction).isEqualTo(LayoutDirection.Rtl)
    }
}
