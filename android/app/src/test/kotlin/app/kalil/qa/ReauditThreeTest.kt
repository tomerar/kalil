package app.kalil.qa

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.data.KalilDatabase
import app.kalil.ui.KalilApp
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.navigation.SettingsSection
import app.kalil.ui.navigation.TodayRoute
import app.kalil.ui.onboarding.ReminderAccess
import app.kalil.ui.onboarding.ReminderFixes
import app.kalil.ui.onboarding.RemindersStepScreen
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBuild
import javax.inject.Inject

/** 003 T323 re-audit #3 (A-01, A-03, A-04). */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ReauditThreeTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var db: KalilDatabase

    @Before fun setUp() {
        hilt.inject()
        runBlocking { BackupSeed.seed(db) }
    }

    @Test
    fun `F20_U7 right after onboarding (same app session) a notification's fix still opens its Settings place`() {
        var request by mutableStateOf(0 to null as SettingsSection?)
        lateinit var nav: NavHostController
        compose.setContent {
            nav = rememberNavController()
            KalilTheme { KalilApp(startInOnboarding = true, navController = nav, settingsRequest = request) }
        }
        compose.waitForIdle()
        // He finishes onboarding (the photo step's Continue) — this activity started in onboarding.
        compose.runOnIdle { nav.navigate(TodayRoute) { popUpTo(0) } }
        compose.waitForIdle()
        request = 1 to SettingsSection.BACKUP // e.g. "Backup paused · Fix" tapped in the notification shade
        compose.waitUntilAtLeastOneExists(hasText("My backup"), timeoutMillis = 10_000)
    }

    @Test
    fun `F21_U2 OnePlus - after the three cards are done, the big Continue shows at once`() {
        ShadowBuild.setManufacturer("OnePlus")
        var continued = 0
        compose.setContent {
            KalilTheme {
                RemindersStepScreen(
                    ReminderAccess(notificationsAllowed = true, batteryUnrestricted = true),
                    ReminderFixes({}, {}, {}),
                    onContinue = { continued++ },
                )
            }
        }
        compose.onNodeWithText("Open app info").performScrollTo().performTouchInput { click() }
        compose.onNodeWithText("Yes, done").performScrollTo().performTouchInput { click() }
        compose.onNodeWithText("Continue").performScrollTo().performClick()
        assertThat(continued).isEqualTo(1)
    }

    @Test
    fun `F06_U1 notifications off - Today says reminders can't reach him, Fix opens Reminders`() {
        var opened: SettingsSection? = null
        compose.setContent {
            KalilTheme {
                TodayScreen(TodaySamples.lunchtime, {}, remindersBlocked = true, onOpenSection = { opened = it })
            }
        }
        // 011 T611 (ux §2.4): the banner waits in the status sheet, behind the status line.
        compose.onNode(androidx.compose.ui.test.hasScrollAction())
            .performScrollToNode(androidx.compose.ui.test.hasTestTag(app.kalil.ui.today.STATUS_LINE_TAG))
        compose.onNode(androidx.compose.ui.test.hasTestTag(app.kalil.ui.today.STATUS_LINE_TAG)).performClick()
        compose.onNodeWithText("Reminders can't reach you", substring = true).assertExists()
        compose.onNodeWithText("Fix").performClick()
        assertThat(opened).isEqualTo(SettingsSection.REMINDERS)
    }
}
