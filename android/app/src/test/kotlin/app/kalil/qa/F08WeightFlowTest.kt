package app.kalil.qa

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.components.WeightDialog
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** QA F08 (weight & adaptive target) — UI cases (qa-flows.md); core/integration cases live in their own tests. */
@RunWith(AndroidJUnit4::class)
class F08WeightFlowTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `F08_B2 typo jump asks before saving`() {
        var saved: Double? = null
        compose.setContent {
            KalilTheme { WeightDialog(initial = null, referenceKg = 90.0, onDismiss = {}) { saved = it } }
        }
        compose.onNodeWithText("Weight").performTextInput("93.5") // 3.5 kg off the trend
        compose.onNodeWithText("Save anyway").assertIsEnabled()
        compose.onNodeWithText("That's more than 2 kg", substring = true).assertExists()
        compose.onNodeWithText("Save anyway").performClick()
        assertThat(saved).isEqualTo(93.5) // saving = the owner's confirmation
    }

    @Test
    fun `F08_B2 normal value saves without warning`() {
        var saved: Double? = null
        compose.setContent {
            KalilTheme { WeightDialog(initial = null, referenceKg = 90.0, onDismiss = {}) { saved = it } }
        }
        compose.onNodeWithText("Weight").performTextInput("90.4")
        compose.onNodeWithText("That's more than 2 kg", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Save").performClick()
        assertThat(saved).isEqualTo(90.4)
    }
}
