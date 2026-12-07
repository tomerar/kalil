package app.kalil.ui.onboarding

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.ui.theme.KalilTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment

/**
 * 013 T650 F74 U1 (FR-C02, copy.md §3): a stranger's first profile step — „יושבני/ת“ is already chosen, every level
 * shows its examples, and the hint („Most people pick one level too high…“) is on screen, in English and in Hebrew.
 */
@RunWith(AndroidJUnit4::class)
class F74SetupActivityTest {
    @get:Rule val compose = createComposeRule()

    private fun check() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        compose.setContent { KalilTheme { SetupScreen(SetupUiState()) {} } }
        compose.onNode(hasText(ctx.getString(R.string.act_sedentary)) and isSelectable()).performScrollTo()
            .assertIsSelected()
        listOf(R.string.act_light, R.string.act_moderate, R.string.act_active).forEach {
            compose.onNode(hasText(ctx.getString(it)) and isSelectable()).performScrollTo().assertIsNotSelected()
        }
        compose.onNodeWithText(ctx.getString(R.string.act_hint)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `F74_U1 English - Sedentary is chosen, the hint is visible`() = check()

    @Test
    fun `F74_U1 Hebrew - יושבני is chosen, the hint is visible`() {
        RuntimeEnvironment.setQualifiers("+iw")
        check()
    }
}
