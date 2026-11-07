package app.kalil.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppShellTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun bottomBarShowsFourDestinations_andAvatarOpensSettings() {
        // Bottom-bar items are selectable tabs; the Today title is plain text.
        listOf("Today", "Diary", "Progress", "Claude").forEach {
            compose.onNode(hasText(it) and isSelectable()).assertExists()
        }
        compose.onNodeWithContentDescription("Open settings").performClick()
        compose.onNodeWithText("Settings").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNode(hasText("Diary") and isSelectable()).performClick()
        compose.onNodeWithText("Coming in a next version.").assertIsDisplayed()
    }
}
