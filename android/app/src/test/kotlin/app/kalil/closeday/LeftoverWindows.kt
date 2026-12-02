package app.kalil.closeday

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule

/**
 * Dismisses a sheet left open at the end of a test. A sheet is a second window that keeps focus after the activity
 * ends; the next Roborazzi capture in the same JVM then draws an unfocused window without its sheet (T555).
 */
fun <A : ComponentActivity> AndroidComposeTestRule<*, A>.dismissOpenSheet() {
    runCatching {
        runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        waitForIdle()
    }
}
