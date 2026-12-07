package app.kalil.qa

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.onboarding.OnboardingPath
import app.kalil.core.onboarding.OnboardingProgress
import app.kalil.core.onboarding.OnboardingStep
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.KalilApp
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.eventually
import app.kalil.ui.onboarding.onboardingStart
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

/**
 * T443 (SM-F-01, SM-F-02): onboarding is saved step by step. A swiped-away app opens at the same step, "done" is
 * written only when he leaves the last step, and Back to the profile step stays there.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class F01OnboardingResumeTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var settings: SettingsStore

    @Before fun setUp() = hilt.inject()

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), WAIT_MS)

    private fun tap(text: String) = compose.onNodeWithText(text).scrolled().performClick()

    /** 013 A-5: the safety step after the goal — the default „None of these“, then Continue (nothing stored). */
    private fun passSafetyCheck() {
        waitFor("Does any of these apply to you?")
        tap("Continue")
    }

    private fun SemanticsNodeInteraction.scrolled() = apply { runCatching { performScrollTo() } }

    private fun type(label: String, value: String) = compose.onNode(hasSetTextAction() and hasText(label, true))
        .scrolled().performTextReplacement(value)

    /** What MainActivity decides on the next start (the folder permission is fine here). */
    private fun nextStart() = runBlocking {
        onboardingStart(settings.current().onboardingDone, settings.onboardingProgress(), folderAccessOk = true)
    }

    private fun resumeAt(step: OnboardingStep) {
        runBlocking { settings.setOnboardingProgress(OnboardingProgress(OnboardingPath.FRESH, step)) }
        val start = nextStart()
        assertThat(start?.step).isEqualTo(step)
        compose.setContent { KalilTheme { KalilApp(startInOnboarding = true, onboardingResume = start) } }
    }

    private fun profileToDay() {
        type("Birth year", "1988")
        type("Height (cm)", "178")
        type("Weight today (kg)", "92")
        tap("Continue")
        waitFor("Your goal")
        type("Goal weight (kg)", "80")
        tap("Start using Kalil")
        passSafetyCheck() // 013 A-5: the safety step sits between the goal and „Your day“
        waitFor("Your day")
    }

    @Test
    fun `F28_I2 SM-F-01 swiped away at PROFILE resumes at PROFILE`() {
        resumeAt(OnboardingStep.PROFILE)
        waitFor("About you")
        assertThat(nextStart()?.step).isEqualTo(OnboardingStep.PROFILE)
        profileToDay()
        // The profile is saved, but onboarding isn't over: a swipe-away now reopens at Day, never Today.
        compose.eventually { nextStart()?.step == OnboardingStep.DAY }
        assertThat(runBlocking { settings.current().onboardingDone }).isFalse()
    }

    @Test
    fun `F28_I2 SM-F-01 done only when he leaves the last step - then the next start is Today`() {
        resumeAt(OnboardingStep.PHOTO)
        waitFor("Claude recognizes food for you")
        assertThat(nextStart()).isNotNull()
        tap("Continue")
        compose.eventually { nextStart() == null }
        assertThat(runBlocking { settings.onboardingProgress() }).isNull()
    }

    @Test
    fun `SM-F-01 resumed at PROFILE - Back walks to the folder step, the earlier steps are behind it`() {
        resumeAt(OnboardingStep.PROFILE)
        waitFor("About you")
        Espresso.pressBack()
        waitFor("Choose a backup folder")
    }

    @Test
    fun `SM-F-02 Back from DAY returns to the goal step and stays there`() {
        resumeAt(OnboardingStep.PROFILE)
        waitFor("About you")
        profileToDay()
        // 013 A-5: Back from DAY first passes the safety step (a fresh question), then the goal step.
        Espresso.pressBack()
        waitFor("Does any of these apply to you?")
        compose.onNodeWithText("None of these").assertIsOn()
        Espresso.pressBack()
        waitFor("Your goal")
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(SETTLE_MS)
        compose.waitForIdle()
        compose.onNodeWithText("Your goal").assertExists()
        compose.onNodeWithText("Your day").assertDoesNotExist()
        // He can still fix the goal and go on again.
        type("Goal weight (kg)", "79")
        tap("Start using Kalil")
        passSafetyCheck() // 013 A-5: the safety step sits between the goal and „Your day“
        waitFor("Your day")
    }

    private companion object {
        const val WAIT_MS = 10_000L
        const val SETTLE_MS = 2_000L
    }
}
