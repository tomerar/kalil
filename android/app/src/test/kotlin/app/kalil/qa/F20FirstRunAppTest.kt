package app.kalil.qa

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.data.KalilDatabase
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.KalilApp
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.navigation.SettingsSection
import app.kalil.ui.theme.KalilTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/** F20 (003 US-E1, US-E3, US-E4): the first day works — or each missing piece says how to fix it, in one tap. */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class F20FirstRunAppTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var secrets: SecretStore

    @Before fun setUp() {
        hilt.inject()
        runBlocking {
            BackupSeed.seed(db)
            // F20_G1 saves a key: it must not leak into the "no key yet" cases (the store outlives one test).
            secrets.clear(SecretKey.GEMINI_API_KEY)
            // These cases are about photo setup, on the real clock: the seed's fasting plan would ask
            // "Break the fast now?" first at night (time-of-day flake) — no fast here.
            db.fastingConfigDao().clear()
        }
    }

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 10_000)

    @Test
    fun `F20_E1 a notification's fix opens the exact Settings section, not the top of Settings`() {
        compose.setContent {
            KalilTheme { KalilApp(startInOnboarding = false, settingsRequest = 1 to SettingsSection.REMINDERS) }
        }
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasTestTag("settings_REMINDERS"), 10_000)
        compose.waitForIdle()
        compose.onNodeWithTag("settings_REMINDERS").assertIsDisplayed()
    }

    @Test
    fun `F20_M1 camera before the photo key - long-press offers setup or logging without a photo`() {
        compose.setContent { KalilTheme { KalilApp(startInOnboarding = false) } }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Log something"), 10_000)
        compose.onNodeWithContentDescription("Log something").performTouchInput { longClick() }
        waitFor("Photo food recognition isn't on yet")
        compose.onNodeWithText("Log without a photo").performTouchInput { click() }
        compose.waitUntil(10_000) {
            runCatching { compose.onNodeWithText("Photo food recognition isn't on yet").assertDoesNotExist() }.isSuccess
        }
    }

    @Test
    fun `F20_G1 with the key saved the camera opens directly - and the Claude tab stays hidden until connected`() {
        runBlocking { secrets.set(SecretKey.GEMINI_API_KEY, "AIzaSyD" + "a".repeat(32)) }
        compose.setContent { KalilTheme { KalilApp(startInOnboarding = false) } }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Log something"), 10_000)
        compose.onNodeWithText("Claude").assertDoesNotExist() // FR-E10: hidden until set up
        compose.onNodeWithContentDescription("Log something").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("Photo food recognition isn't on yet").assertDoesNotExist()
    }

    @Test
    fun `F20_B3 'write what you ate' without a key - the same setup offer, not a pending entry`() {
        compose.setContent { KalilTheme { KalilApp(startInOnboarding = false) } }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Log something"), 10_000)
        compose.onNodeWithContentDescription("Log something").performTouchInput { click() }
        waitFor("Write what you ate")
        compose.onNodeWithText("Write what you ate").performTouchInput { click() }
        waitFor("Photo food recognition isn't on yet")
        // Close what this test opened (a dialog over a sheet would otherwise linger into the next test).
        compose.onNodeWithText("Log without a photo").performTouchInput { click() }
        compose.waitForIdle()
    }

    @Test
    fun `F20_U5 Settings - six places plus Advanced, each with its state in words`() {
        compose.setContent { KalilTheme { app.kalil.ui.settings.SettingsScreen(onBack = {}) } }
        waitFor("No folder chosen yet") // backup
        listOf(
            "My backup",
            "Reminders",
            "My day",
            "Workouts",
            "Photo food recognition",
            "Look and language",
            "Advanced",
        )
            .forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("Not set up — 2 minutes").assertIsDisplayed() // photo key
        compose.onNodeWithText("Wake 07:00", substring = true).assertIsDisplayed()
    }

    @Test
    fun `F22_U2 Settings - Reminders shows meal times and quiet hours, My day is the same Day setup`() {
        compose.setContent {
            KalilTheme {
                app.kalil.ui.settings.SettingsScreen(onBack = {}, section = SettingsSection.REMINDERS)
            }
        }
        waitFor("Lunch 12:30") // the seed's lunch window, not a rule to decode
        compose.onNodeWithText("Quiet hours", substring = true).assertExists()
        compose.onNodeWithText("Change wake-up and bedtime").performTouchInput { click() }
        waitFor("Wake up 07:00")
        compose.onNodeWithText("Off", substring = false).assertExists() // fasting choices under the meals
    }
}
