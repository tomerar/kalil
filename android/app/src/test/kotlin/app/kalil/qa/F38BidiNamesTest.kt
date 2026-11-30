package app.kalil.qa

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.library.ClashPrompt
import app.kalil.ui.library.SaveClashDialog
import app.kalil.ui.theme.KalilTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 007 review R6 / D7-08: a name he typed, shown inside a sentence, is one bidi-isolated run (FSI…PDI, `isolate()`), so
 * "Toast (2)" in a Hebrew sentence never trades places with the words around it. The stored name stays plain.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
class F38BidiNamesTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `F38_U2 the clash dialog shows the taken name isolated - he`() {
        compose.setContent { KalilTheme { SaveClashDialog(ClashPrompt("Toast (2)", true, "id")) {} } }
        compose.onNode(hasText("\u2068Toast (2)\u2069", substring = true)).assertExists()
    }
}
