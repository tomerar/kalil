package app.kalil.ui

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kalil.MainActivity
import app.kalil.data.settings.SettingsStore
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * F1-09 (H4-1): the widget / shortcut / evening-check requests are counters in MainActivity that Today compares with
 * the last one it handled (saved). A recreated activity (rotation, language, theme) must not start them again from 0 —
 * the next tap after it would look "already handled" and be ignored. A tap while Today is showing must not be lost
 * either (navigating to Today with launchSingleTop replaced its entry and dropped the weight dialog).
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
// No w411dp qualifier: a dialog with a text field under it never idles in Robolectric (build-log T604).
@Config(application = HiltTestApplication::class)
class F109RequestCountersTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var clock: app.kalil.data.repo.DayClock

    /** Onboarding is done before MainActivity starts (it decides Today or onboarding in onCreate). */
    @get:Rule(order = 1)
    val onboarded = object : ExternalResource() {
        override fun before() {
            androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(
                ApplicationProvider.getApplicationContext(),
            )
            hilt.inject()
            runBlocking { settings.setOnboardingDone(true) }
        }
    }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun intent(action: String) = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
        .setAction(action)

    /** The widget / shortcut / notification tap while Kalil is running (singleTop → onNewIntent). */
    private fun tap(action: String) = deliver(intent(action))

    private fun deliver(intent: Intent) = compose.activityRule.scenario.onActivity {
        InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, intent)
    }

    private fun waitForToday() = compose.waitUntilAtLeastOneExists(hasContentDescription("Previous day"), WAIT_MS)

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), WAIT_MS)

    private fun gone(text: String) =
        compose.waitUntil(WAIT_MS) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty() }

    private val closeDayHeading =
        hasText("Close the day") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    /** As the evening question's own open intent: stamped with Kalil's token (BUG-182, A-21). */
    private fun closeDayTap() = deliver(
        app.kalil.diagnostics.InternalIntents.stamp(
            ApplicationProvider.getApplicationContext(),
            intent(app.kalil.notify.CloseDayPlanner.ACTION_OPEN)
                .putExtra(app.kalil.notify.CloseDayPlanner.EXTRA_DAY, runBlocking { clock.today() }),
        ),
    )

    private fun back() = androidx.test.espresso.Espresso.pressBack() // the sheet's own window has the focus

    @Test
    fun `F1-09 a weight tap opens the weight dialog - on Today, and again after the activity was recreated`() {
        waitForToday()
        tap(app.kalil.widget.ACTION_LOG_WEIGHT)
        waitFor("Weight today")
        compose.onNodeWithText("Cancel").performClick()
        gone("Weight today")

        compose.activityRule.scenario.recreate() // rotation / language / theme
        waitForToday()

        tap(app.kalil.widget.ACTION_LOG_WEIGHT) // the widget again
        waitFor("Weight today")
        compose.onNodeWithText("Cancel").performClick()
    }

    @Test
    fun `F1-09 the evening check after the activity was recreated still opens the close-day sheet`() {
        waitForToday()
        closeDayTap()
        compose.waitUntilAtLeastOneExists(closeDayHeading, WAIT_MS)
        back()
        compose.waitUntil(WAIT_MS) { compose.onAllNodes(closeDayHeading).fetchSemanticsNodes().isEmpty() }

        compose.activityRule.scenario.recreate() // rotation / language / theme
        waitForToday()

        closeDayTap() // the evening check again
        compose.waitUntilAtLeastOneExists(closeDayHeading, WAIT_MS)
        back()
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
