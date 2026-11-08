package app.kalil.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 1.0.2 owner report: the keyboard stayed up with no way to leave the field. Robolectric runs views in
 * keyboard input mode (where Compose re-assigns focus after clearing it), so this checks the gesture
 * routing: a tap on empty space fires the dismiss action; taps on a field or a button do not.
 */
@RunWith(AndroidJUnit4::class)
class KeyboardDismissTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun onlyTapsOnEmptySpace_dismiss_buttonsStillWork() {
        var dismissed = 0
        var clicks = 0
        compose.setContent {
            KalilTheme {
                Box(Modifier.fillMaxSize().testTag("root").onTapOutside { dismissed++ }) {
                    Column {
                        var text by remember { mutableStateOf("") }
                        OutlinedTextField(text, { text = it }, Modifier.testTag("field"))
                        Button(onClick = { clicks++ }, Modifier.testTag("button")) { Text("Save") }
                    }
                }
            }
        }
        compose.onNodeWithTag("field").performTouchInput { click() }
        compose.onNodeWithTag("button").performTouchInput { click() }
        compose.waitForIdle()
        assertThat(dismissed).isEqualTo(0)
        assertThat(clicks).isEqualTo(1)

        compose.onNodeWithTag("root").performTouchInput { click(percentOffset(0.5f, 0.8f)) }
        compose.waitForIdle()
        assertThat(dismissed).isEqualTo(1)
    }
}
