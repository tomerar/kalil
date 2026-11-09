package app.kalil.qa

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.data.KalilDatabase
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.KalilApp
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.navigation.SettingsSection
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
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

    @Inject lateinit var inbox: app.kalil.claude.ClaudeMealInbox

    @Before fun setUp() {
        hilt.inject()
        runBlocking {
            BackupSeed.seed(db)
            // These cases run on the real clock: the seed's fasting plan would ask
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

    private val apples = "4 תפוחי Pink Lady — כ-380 קק״ל.\n\n```kalil\n" +
        "{\"kalil\":\"meal\",\"v\":1,\"slot\":\"snack\",\"time\":null,\"items\":[{\"name\":\"Pink Lady apple\"," +
        "\"qty\":4,\"unit\":\"piece\",\"grams\":720,\"kcal\":380,\"proteinG\":2,\"carbsG\":100,\"fatG\":1," +
        "\"confidence\":0.85}],\"hiddenFatLikely\":false,\"notes\":\"4 medium apples\"}\n```"

    /** The save resumes on the main looper: idle it between checks (waitUntil alone would starve it). */
    private fun eventually(check: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (true) {
            compose.waitForIdle()
            if (check()) return
            check(System.currentTimeMillis() < end) { "still not true after 10 s" }
            Thread.sleep(20)
        }
    }

    /** Claude isn't installed here; the Play Store can take its page. */
    private fun playStore() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        org.robolectric.Shadows.shadowOf(app.packageManager).addResolveInfoForIntent(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(STORE)),
            android.content.pm.ResolveInfo().apply {
                activityInfo = android.content.pm.ActivityInfo().apply {
                    packageName = "com.android.vending"
                    name = "Store"
                }
            },
        )
    }

    /** The sheet's "Snap in Claude" (Today's next-step card has a button with the same words, composed first). */
    private fun sheetSnap() = compose.onAllNodesWithText("Snap in Claude").onLast()

    private fun startedUrl() = org.robolectric.Shadows.shadowOf(
        androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>(),
    ).nextStartedActivity?.data?.toString()

    @Test
    fun `F20_U8 F20_B1 F20_G1 first time - Snap in Claude shows the 3 steps once, then Claude opens straight away`() {
        playStore()
        compose.setContent { KalilTheme { KalilApp(startInOnboarding = false) } }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Log something"), 10_000)
        compose.onNodeWithText("Claude").assertDoesNotExist() // FR-E10: the Claude tab stays hidden until set up
        compose.onNodeWithContentDescription("Log something").performTouchInput { longClick() }
        waitFor("Log food with Claude")
        compose.onNodeWithText("Share and choose Kalil", substring = true).assertExists()
        compose.onNodeWithText("Got it — open Claude").performTouchInput { click() }
        compose.waitForIdle()
        // Claude isn't installed under Robolectric → its Play Store page.
        assertThat(startedUrl()).isEqualTo(STORE)
        // Once the guide is closed and remembered, the next long-press goes straight to Claude.
        eventually {
            runCatching { compose.onNodeWithText("Log food with Claude").assertDoesNotExist() }.isSuccess &&
                runBlocking { settings.claudeGuideSeen.first() }
        }
        playStore()
        compose.onNodeWithContentDescription("Log something").performTouchInput { click() }
        waitFor("Paste from Claude")
        compose.waitForIdle() // the sheet has finished sliding in
        sheetSnap().performTouchInput { click() }
        compose.waitForIdle()
        compose.onNodeWithText("Log food with Claude").assertDoesNotExist()
        assertThat(startedUrl()).isEqualTo(STORE)
    }

    @Test
    fun `F05_G1 the logging sheet - Snap in Claude first, Paste from Claude next, no in-app photo or text AI`() {
        compose.setContent { KalilTheme { KalilApp(startInOnboarding = false) } }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Log something"), 10_000)
        compose.onNodeWithContentDescription("Log something").performTouchInput { click() }
        waitFor("Paste from Claude")
        val top = sheetSnap().fetchSemanticsNode().boundsInRoot.top
        val next = compose.onNodeWithText("Paste from Claude").fetchSemanticsNode().boundsInRoot.top
        assertThat(top).isLessThan(next)
        compose.onNodeWithText("Write what you ate").assertDoesNotExist()
        compose.onNodeWithText("Snap a meal").assertDoesNotExist()
        compose.onNodeWithText("Paste from Claude").performTouchInput { click() } // empty clipboard
        waitFor("Nothing to import")
        compose.onNodeWithText("Enter manually").assertIsDisplayed()
        compose.onNodeWithText("Open Claude").assertIsDisplayed()
    }

    @Test
    fun `F05_G2 Share to Kalil - review, Confirm saves it once, the same share again says it's already there`() {
        inbox.put(apples)
        var request by androidx.compose.runtime.mutableIntStateOf(1)
        compose.setContent { KalilTheme { KalilApp(startInOnboarding = false, claudeMealRequest = request) } }
        waitFor("Meal from Claude")
        compose.onNodeWithText("Pink Lady apple").assertIsDisplayed()
        compose.onNodeWithText("4 pieces").assertIsDisplayed()
        compose.onNodeWithText("4 medium apples").assertIsDisplayed()
        compose.onNodeWithText("Snack").assertIsDisplayed()
        compose.onNodeWithText("Confirm · 380 kcal", substring = true).performTouchInput { click() }
        eventually { runBlocking { db.foodEntryDao().all().any { it.note == "4 medium apples" } } }
        val saved = runBlocking { db.foodEntryDao().all().single { it.note == "4 medium apples" } }
        assertThat(saved.aiStatus).isEqualTo(app.kalil.core.model.AiStatus.CONFIRMED)
        assertThat(saved.mealSlot).isEqualTo(app.kalil.core.model.MealSlot.SNACK)
        eventually { runCatching { compose.onNodeWithText("Meal from Claude").assertDoesNotExist() }.isSuccess }
        inbox.put(apples)
        compose.runOnIdle { request = 2 }
        waitFor("You already added this meal")
        compose.onNodeWithText("Add it again").assertIsDisplayed()
        compose.onNodeWithText("Close").performTouchInput { click() }
        compose.waitForIdle()
        assertThat(runBlocking { db.foodEntryDao().all().count { it.note == "4 medium apples" } }).isEqualTo(1)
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
            "Food recognition",
            "Look and language",
            "Advanced",
        )
            .forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("With Claude").assertIsDisplayed() // D-52: no key to set up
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

    private companion object {
        const val STORE = "market://details?id=com.anthropic.claude"
    }
}
