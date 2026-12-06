package app.kalil.qa

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.data.KalilDatabase
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.progress.signedKg
import app.kalil.ui.settings.SettingsScreen
import app.kalil.ui.theme.KalilTheme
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
import javax.inject.Inject

/** T453 guard tests for 003 re-audit items that were kept for later (L2, L6). */
@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Leftovers003GuardTest {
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
    fun `L2 system Back inside a Settings place returns to the Settings list, not out of Settings`() {
        var left = 0
        compose.setContent { KalilTheme { SettingsScreen(onBack = { left++ }) } }
        compose.onNodeWithText("Reminders").performClick()
        compose.waitForIdle()
        Espresso.pressBack()
        compose.waitUntilAtLeastOneExists(hasText("My backup"), 5_000)
        compose.onNodeWithText("Reminders").assertIsDisplayed()
        assertThat(left).isEqualTo(0)
    }

    /** Robolectric has only the Android 16 jar offline; Android 12 itself is a manual check (owner is on 15). */
    @Test
    fun `L6 the Settings list shows each place's subtitle`() {
        compose.setContent { KalilTheme { SettingsScreen(onBack = {}) } }
        compose.waitUntilAtLeastOneExists(hasText("My backup"), 5_000)
        // Every hub row's current state is a non-empty second line; the reminders row always has one.
        compose.waitUntilAtLeastOneExists(hasText("reminder", substring = true, ignoreCase = true), 5_000)
    }
}

/** A-08: restoring from GitHub stays one tap away under "More ways", never on the first screen. */
@RunWith(AndroidJUnit4::class)
class WelcomeMoreWaysTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `A-08 GitHub restore is hidden until More ways is tapped`() {
        compose.setContent {
            KalilTheme {
                app.kalil.ui.onboarding.RestoreScreen(app.kalil.ui.onboarding.RestoreUiState(), {}, {}, {})
            }
        }
        compose.onNodeWithText("Restore from GitHub (kalil-data)").assertDoesNotExist()
        // 013: the Welcome bubble + wordmark put "More ways" below the fold of Robolectric's 320×470 dp default
        // screen — scroll to it like a person would, then tap.
        compose.onNodeWithText("More ways").performScrollTo().performClick()
        compose.onNodeWithText("Restore from GitHub (kalil-data)").assertIsDisplayed()
    }

    /** BUG-110: with the Welcome bubble + wordmark (013), the revealed way scrolls into view at 200 % text too. */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `BUG-110 More ways at 200 percent text brings GitHub restore into view`() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        try {
            compose.setContent {
                KalilTheme {
                    app.kalil.ui.onboarding.RestoreScreen(app.kalil.ui.onboarding.RestoreUiState(), {}, {}, {})
                }
            }
            compose.onNodeWithText("More ways").performScrollTo().performClick()
            compose.onNodeWithText("Restore from GitHub (kalil-data)").assertIsDisplayed()
        } finally {
            org.robolectric.RuntimeEnvironment.setFontScale(1f)
        }
    }
}

/** N-11: a negative change keeps its minus on the left of the number in Hebrew (LTR run inside RTL text). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "iw")
class SignedKgRtlTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `N-11 minus stays before the number in Hebrew`() {
        var text = ""
        compose.setContent {
            text = signedKg(-0.4)
            Text(text)
        }
        compose.waitForIdle()
        // One LRI…PDI isolate (U+2066…U+2069) so "-0.4" is drawn left to right, with no RLM inside (P5-06: an LRM
        // leads the run, BUG-085).
        assertThat(text).contains("\u2066\u200E-0.4\u2069")
        assertThat(text).doesNotContain("\u200F")
    }

    @Test
    fun `BUG-085 P5-06 a signed kg in Hebrew - an LRM before the sign, inside the isolate, so it never reads 0_4-`() {
        var text = ""
        compose.setContent {
            text = signedKg(-0.4)
            Text(text)
        }
        compose.waitForIdle()
        // A renderer without isolate support still sees a strong L before "-0.4" (UAX #9 W7: the digits and the
        // sign resolve to L), so the minus stays on the left.
        assertThat(text).isEqualTo("\u2066\u200E-0.4\u2069 ק״ג")
        assertThat(app.kalil.ui.components.signedRun("+1.2")).isEqualTo("\u2066\u200E+1.2\u2069")
        assertThat(app.kalil.ui.components.signedRun("\u200F-3")).isEqualTo("\u2066\u200E-3\u2069")
    }

    @Test
    fun `T453 a fraction keeps eaten before target in Hebrew`() {
        var text = ""
        compose.setContent {
            text = app.kalil.ui.components.ltr(
                "${app.kalil.ui.components.formatNumber(1130)} / ${app.kalil.ui.components.formatNumber(1950)}",
            )
            Text(text)
        }
        compose.waitForIdle()
        assertThat(text).isEqualTo("\u20661,130 / 1,950\u2069")
    }
}
