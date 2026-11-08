package app.kalil.qa

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.handoff.HandoffStatus
import app.kalil.ui.handoff.SystemHandoffCard
import app.kalil.ui.handoff.SystemIntents
import app.kalil.ui.onboarding.NotificationAction
import app.kalil.ui.onboarding.ReminderAccess
import app.kalil.ui.onboarding.ReminderFixes
import app.kalil.ui.onboarding.RemindersStepScreen
import app.kalil.ui.onboarding.notificationAction
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** F21 (003 US-E3, FR-E05/E07): every hand-off explains, opens the right screen (or a fallback) and confirms. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F21SettingsHandoffTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun tap(text: String) = compose.onNodeWithText(text, substring = true).performTouchInput {
        click()
    }

    @Test
    fun `F21_G1 notifications already on - the card just confirms, no button to press`() {
        compose.setContent {
            KalilTheme {
                SystemHandoffCard("Notifications", "why", listOf("step"), "Allow notifications", {
                    HandoffStatus.DONE
                }, {})
            }
        }
        compose.onNodeWithText("Great — it's set up").assertIsDisplayed()
        compose.onNodeWithText("Allow notifications").assertDoesNotExist()
    }

    @Test
    fun `F21_B1 denied twice - the next tap goes to the app's notification settings, never a dead button`() {
        assertThat(
            notificationAction(granted = false, askedBefore = false, rationale = false),
        ).isEqualTo(NotificationAction.PROMPT)
        assertThat(
            notificationAction(granted = false, askedBefore = true, rationale = true),
        ).isEqualTo(NotificationAction.PROMPT)
        // Second "no": Android stops showing its dialog (no rationale) → Settings, with the steps already on screen.
        assertThat(
            notificationAction(granted = false, askedBefore = true, rationale = false),
        ).isEqualTo(NotificationAction.SETTINGS)
        val chain = SystemIntents.notifications(ctx)
        assertThat(chain.first().action).isEqualTo(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        assertThat(chain.first().getStringExtra(Settings.EXTRA_APP_PACKAGE)).isEqualTo(ctx.packageName)
    }

    @Test
    fun `F21_E1 a phone without the screen - falls back to App info, and nothing at all never crashes`() {
        val tried = mutableListOf<String?>()
        val opened = SystemIntents.launch(ctx, SystemIntents.battery(ctx)) { i ->
            tried += i.action
            if (i.action == Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS) throw ActivityNotFoundException()
        }
        assertThat(opened).isEqualTo(1)
        assertThat(tried.last()).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
    }

    @Test
    fun `F21_E1 nothing at all can open - never crashes, the steps stay on screen`() {
        assertThat(SystemIntents.launch(ctx, SystemIntents.battery(ctx)) { throw SecurityException() }).isEqualTo(-1)
        assertThat(SystemIntents.launch(ctx, listOf(Intent("x"))) { throw IllegalStateException() }).isEqualTo(-1)
    }

    @Test
    fun `F21_M1 opened but not on yet - 'not on yet' with try again and show me how`() {
        var opens = 0
        compose.setContent {
            KalilTheme {
                SystemHandoffCard("Battery", "why", listOf("In the window, tap Allow."), "Let Kalil run", {
                    HandoffStatus.NOT_YET
                }, { opens++ })
            }
        }
        // Steps are on screen before opening.
        compose.onNodeWithText("In the window, tap Allow.", substring = true).assertIsDisplayed()
        tap("Let Kalil run")
        compose.waitForIdle()
        assertThat(opens).isEqualTo(1)
        compose.onNodeWithText("Not on yet").assertIsDisplayed()
        tap("Show me how")
        compose.onNodeWithText("In the window, tap Allow.", substring = true).assertIsDisplayed()
        tap("Try again")
        assertThat(opens).isEqualTo(2)
    }

    @Test
    fun `F21_E2 OnePlus extras can't be read back - after opening it asks 'did it work', yes confirms`() {
        var remembered = 0
        compose.setContent {
            KalilTheme {
                SystemHandoffCard(
                    "OnePlus",
                    "why",
                    listOf("a", "b"),
                    "Open app info",
                    { HandoffStatus.UNKNOWN },
                    {},
                    onUserConfirmed = { remembered++ },
                )
            }
        }
        tap("Open app info")
        compose.onNodeWithText("Did it work?").assertIsDisplayed()
        tap("Yes, done")
        compose.onNodeWithText("Great — it's set up").assertIsDisplayed()
        assertThat(remembered).isEqualTo(1) // kept, so Settings shows it done next time (review M9)
    }

    @Test
    fun `F21_U1 first-time, Hebrew - the reminders step explains each fix, the fix is primary, skip says the cost`() {
        RuntimeEnvironment.setQualifiers("+iw")
        var continued = false
        compose.setContent {
            KalilTheme {
                RemindersStepScreen(
                    ReminderAccess(notificationsAllowed = false, batteryUnrestricted = false),
                    ReminderFixes({}, {}, {}),
                    onContinue = { continued = true },
                )
            }
        }
        assertThat(compose.onAllNodesWithText("בחלון שיופיע הקש", substring = true).fetchSemanticsNodes()).hasSize(2)
        compose.onNodeWithText("אפשר התראות").assertIsDisplayed()
        compose.onNodeWithText("דלג — ייתכן שתזכורות לא יגיעו").performScrollTo().performTouchInput { click() }
        assertThat(continued).isTrue()
    }
}
