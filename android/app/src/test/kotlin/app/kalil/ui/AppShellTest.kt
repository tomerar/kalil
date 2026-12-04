package app.kalil.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.MainActivity
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
// The real app (end-to-end fresh install); other unit tests use a plain Application.
@org.robolectric.annotation.Config(application = app.kalil.KalilApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class AppShellTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @Test
    fun `F01_U3 fresh install offers restore before anything else, GitHub under More ways`() {
        // FR-012 / D-05: restore choices first, no bottom bar, GitHub restore offered (T051).
        // The start gate reads DataStore off the main thread; wait for the first screen.
        compose.waitUntilAtLeastOneExists(hasText("Restore from backup folder"), timeoutMillis = 10_000)
        compose.onNodeWithText("Restore from backup folder").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Step 1 of 6").assertIsDisplayed() // 003 U-O-17
        // 003 U-O-15: the GitHub way is under "More ways", not on screen one.
        compose.onNodeWithText("Restore from GitHub (kalil-data)").assertDoesNotExist()
        compose.onNodeWithText("More ways").performScrollTo().performClick()
        compose.onNodeWithText("Restore from GitHub (kalil-data)").performScrollTo().assertIsEnabled()
        compose.onNode(hasText("Today") and isSelectable()).assertDoesNotExist()
        // Start fresh → backup folder step; Continue disabled until a folder is chosen.
        compose.onNodeWithText("Start fresh").performScrollTo().performClick()
        compose.onNodeWithText("Choose a backup folder").assertIsDisplayed()
        compose.onNodeWithText("Step 2 of 6").assertIsDisplayed()
        compose.onNodeWithText("Continue").assertIsNotEnabled()
    }
}

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@org.robolectric.annotation.Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class MainShellTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @Test
    fun bottomBarShowsFourDestinations_andAvatarOpensSettings() {
        compose.setContent { app.kalil.ui.theme.KalilTheme { KalilApp(startInOnboarding = false) } }
        // Bottom-bar items are selectable tabs; the Today title is plain text.
        // 011 T608: the Food area replaces the Diary tab (its past days live behind 📅 „ימים קודמים“).
        listOf("Today", "Food", "Progress").forEach {
            compose.onNode(hasText(it) and isSelectable()).assertExists()
        }
        // 003 FR-E10: the Claude tab appears only once Claude is connected.
        compose.onNode(hasText("Claude") and isSelectable()).assertDoesNotExist()
        // No backup folder yet → the Today banner offers a fix that opens Settings › Backups.
        compose.waitUntilAtLeastOneExists(
            hasText("Backup paused — the data on your phone is safe."),
            timeoutMillis = 10_000,
        )
        compose.onNodeWithText("Fix the backup").performClick()
        compose.onNodeWithText("My backup").assertIsDisplayed() // straight to the backup place (003 FR-E06/E11)
        compose.onNodeWithText("No backup folder chosen").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("More options").performScrollTo().performClick() // the rest, one tap away (U-S-15)
        compose.onNodeWithText("Save a backup file").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("Previous day").assertIsDisplayed()
        // 011 T608: the Food tab is the day's meals; past days open from its 📅.
        compose.onNode(hasText("Food") and isSelectable()).performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Past days"), timeoutMillis = 10_000)
        compose.onNodeWithContentDescription("Changes").assertIsDisplayed()
    }
}
