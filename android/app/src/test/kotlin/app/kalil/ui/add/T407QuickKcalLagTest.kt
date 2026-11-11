package app.kalil.ui.add

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T407 root cause (v1.4.1 gate: "expected 250.0 but was 502.0"): the quick-calories field was fed from the view
 * model's combined `stateIn` flow, which reaches the screen a frame or more after a keystroke when the device (or the
 * test JVM) is busy. A recomposition with the stale text resets the caret to the start, so "2", "5", "0" typed fast
 * became "502". The field must keep what he typed, however late the view model's copy arrives.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T407QuickKcalLagTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `T407 quick calories typed fast keep their order when the view model lags a frame behind`() {
        var shown by mutableStateOf("")
        var latest = ""
        compose.setContent {
            KalilTheme {
                AddFoodScreen(
                    AddFoodUiState(quickKcal = shown),
                    onBack = {},
                    onQuery = {},
                    onSlot = {},
                    onLog = {},
                    more = AddFoodMore(onQuickKcal = { latest = it }),
                    onMethod = { _, _ -> },
                )
            }
        }
        val field = compose.onNode(hasSetTextAction() and hasText("Quick calories"))
        "250".forEach { c ->
            field.performTextInput(c.toString())
            compose.waitForIdle() // a frame with the old text: the view model has not caught up yet
            shown = latest
            compose.waitForIdle()
        }
        assertThat(latest).isEqualTo("250")
    }
}
