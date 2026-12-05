package app.kalil.ui

import android.content.Intent
import android.provider.MediaStore
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kalil.MainActivity
import app.kalil.core.day.DayStateKind
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.settings.SettingsStore
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * F1-19 (H2-4, D-94): „היום סגור. לפתוח ולהוסיף?“ asked in the app (here: „צלם ארוחה“ on a closed day) stays through a
 * rotation, and „פתח והוסף“ then reopens the day and goes on — the screen showing now takes the action over.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class F119DayLockAskRotationTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var clock: app.kalil.data.repo.DayClock

    @Inject lateinit var days: DayStatusRepository

    @get:Rule(order = 1)
    val onboarded = object : ExternalResource() {
        override fun before() {
            androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(
                ApplicationProvider.getApplicationContext(),
            )
            hilt.inject()
            runBlocking {
                settings.setOnboardingDone(true)
                days.setState(clock.today(), DayStateKind.COMPLETE)
            }
        }
    }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun snapShortcut() = compose.activityRule.scenario.onActivity {
        InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(
            it,
            Intent(it, MainActivity::class.java).setAction(app.kalil.ui.closeday.SnapShortcut.ACTION),
        )
    }

    /** F1-37 (H2-9): the question names its day („Saturday · 7.11 is closed. …“) — here the clock's today. */
    private val ask get() = java.time.LocalDate.parse(runBlocking { clock.today() }).let { day ->
        hasText(
            "${day.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)} · " +
                "${day.dayOfMonth}.${day.monthValue} is closed. Reopen it and add?",
        )
    }

    @Test
    fun `F1-19 the closed-day ask survives a rotation and its answer still opens the camera`() {
        compose.waitUntilAtLeastOneExists(hasContentDescription("Previous day"), WAIT_MS)
        snapShortcut()
        compose.waitUntilAtLeastOneExists(ask, WAIT_MS)

        compose.activityRule.scenario.recreate() // rotation
        compose.waitUntilAtLeastOneExists(hasContentDescription("Previous day"), WAIT_MS)
        compose.waitUntilAtLeastOneExists(ask, WAIT_MS)

        compose.onNodeWithText("Reopen and add").performClick()
        compose.waitUntil(WAIT_MS) { runBlocking { days.get(clock.today())?.state } == null }
        compose.waitUntil(WAIT_MS) {
            var action: String? = null
            compose.activityRule.scenario.onActivity {
                action = shadowOf(it).peekNextStartedActivityForResult()?.intent?.action
            }
            action == MediaStore.ACTION_IMAGE_CAPTURE
        }
        assertThat(compose.onAllNodes(ask).fetchSemanticsNodes()).isEmpty()
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
