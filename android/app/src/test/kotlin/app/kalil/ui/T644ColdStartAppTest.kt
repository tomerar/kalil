package app.kalil.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.MainActivity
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
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * 013 T644 (FR-B03, A-14) in the real activity: the test rule starts MainActivity the way the launcher does
 * (`ACTION_MAIN` + `CATEGORY_LAUNCHER`). An onboarded app blinks once over Today and the overlay then goes away.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class T644ColdStartAppTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var settings: SettingsStore

    @get:Rule(order = 1)
    val onboarded = object : ExternalResource() {
        override fun before() {
            androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(
                ApplicationProvider.getApplicationContext(),
            )
            hilt.inject()
            runBlocking { settings.setOnboardingDone(true) }
            ColdStartBlink.resetForTest() // a fresh process
        }
    }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    private val overlay = hasTestTag(ColdStartBlink.TAG_OPEN) or hasTestTag(ColdStartBlink.TAG_CLOSED)

    @Test
    fun `F71_G4 A-14 a launcher cold start blinks once over Today, then the overlay is gone`() {
        compose.waitUntilAtLeastOneExists(overlay, WAIT_MS)
        compose.waitUntilDoesNotExist(overlay, WAIT_MS)
        compose.waitUntilAtLeastOneExists(hasContentDescription("Previous day"), WAIT_MS) // Today
        // A recreate (rotation, language) is not a cold start: no second blink.
        compose.activityRule.scenario.recreate()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Previous day"), WAIT_MS)
        val again = runCatching { compose.waitUntilAtLeastOneExists(overlay, QUIET_MS) }
        assertThat(again.isFailure).isTrue()
    }
}

/** 013 A-14: onboarding opens with the Welcome's own WELCOME bubble — the launcher start never blinks there. */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class T644ColdStartOnboardingTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val fresh = object : ExternalResource() {
        override fun before() {
            androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(
                ApplicationProvider.getApplicationContext(),
            )
            hilt.inject()
            ColdStartBlink.resetForTest()
        }
    }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `A-14 a first start in onboarding never blinks`() {
        compose.waitUntilAtLeastOneExists(hasText("Welcome to Kalil"), WAIT_MS)
        val blink = hasTestTag(ColdStartBlink.TAG_OPEN) or hasTestTag(ColdStartBlink.TAG_CLOSED)
        assertThat(runCatching { compose.waitUntilAtLeastOneExists(blink, QUIET_MS) }.isFailure).isTrue()
    }
}

private const val WAIT_MS = 10_000L
private const val QUIET_MS = 1_500L
