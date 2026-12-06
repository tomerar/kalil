package app.kalil.qa

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.onboarding.OnboardingPath
import app.kalil.core.onboarding.OnboardingProgress
import app.kalil.core.onboarding.OnboardingStep
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.KalilApp
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.eventually
import app.kalil.ui.navigation.TopLevelDestination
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
 * F1-11 (H4-3): onboarding ends on Today with the onboarding graph still in place (its start is the onboarding route).
 * Tab switches pop up to the graph's start — not on the back stack then — so each tab used to stack on the last one.
 * A tab switch right after onboarding must behave as on any later start: one tab on top of Today, Back → Today.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class F111TabsAfterOnboardingTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var settings: SettingsStore

    private lateinit var nav: NavHostController

    @Before fun setUp() = hilt.inject()

    private fun tab(label: String) = compose.onNode(hasText(label) and isSelectable()).performClick()

    /** The tab destinations on the back stack, bottom first. */
    private fun tabsOnStack(): List<TopLevelDestination> = nav.currentBackStack.value.mapNotNull { e ->
        TopLevelDestination.entries.firstOrNull { e.destination.hasRoute(it.route::class) }
    }

    @Test
    fun `F1-11 tabs right after onboarding never stack - one tab over Today`() {
        runBlocking { settings.setOnboardingProgress(OnboardingProgress(OnboardingPath.FRESH, OnboardingStep.PHOTO)) }
        val start = runBlocking {
            onboardingStart(settings.current().onboardingDone, settings.onboardingProgress(), folderAccessOk = true)
        }
        compose.setContent {
            nav = rememberNavController()
            KalilTheme { KalilApp(startInOnboarding = true, onboardingResume = start, navController = nav) }
        }
        compose.waitUntilAtLeastOneExists(hasText("Claude recognizes food for you"), WAIT_MS)
        compose.onNodeWithText("Continue").apply { runCatching { performScrollTo() } }.performClick()
        compose.waitUntilAtLeastOneExists(hasText("Food") and isSelectable(), WAIT_MS)

        tab("Food")
        compose.eventually { tabsOnStack().lastOrNull() == TopLevelDestination.FOOD }
        tab("Progress")
        compose.eventually { tabsOnStack().lastOrNull() == TopLevelDestination.PROGRESS }
        assertThat(tabsOnStack()).containsExactly(TopLevelDestination.TODAY, TopLevelDestination.PROGRESS).inOrder()

        tab("Today")
        compose.eventually { tabsOnStack().lastOrNull() == TopLevelDestination.TODAY }
        assertThat(tabsOnStack()).containsExactly(TopLevelDestination.TODAY)
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
