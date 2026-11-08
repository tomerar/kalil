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
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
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

/** 1.0.1 owner report: the keyboard stayed up with no way to leave the field. */
@RunWith(AndroidJUnit4::class)
class KeyboardDismissTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun tapOnEmptySpace_clearsFocus_tapOnButton_stillWorks() {
        var clicks = 0
        compose.setContent {
            KalilTheme {
                Box(Modifier.fillMaxSize().testTag("root").dismissKeyboardOnTapOutside()) {
                    Column {
                        var text by remember { mutableStateOf("") }
                        OutlinedTextField(text, { text = it }, Modifier.testTag("field"))
                        Button(onClick = { clicks++ }, Modifier.testTag("button")) { Text("Save") }
                    }
                }
            }
        }
        // Real touches (not semantics clicks), so the focus system is in touch mode like on a phone.
        compose.onNodeWithTag("field").performTouchInput { click() }
        compose.onNodeWithTag("field").assertIsFocused()

        compose.onNodeWithTag("root").performTouchInput { click(percentOffset(0.5f, 0.8f)) }
        compose.waitForIdle()
        compose.onNodeWithTag("field").assertIsNotFocused()

        compose.onNodeWithTag("button").performTouchInput { click() }
        assertThat(clicks).isEqualTo(1)
    }
}
