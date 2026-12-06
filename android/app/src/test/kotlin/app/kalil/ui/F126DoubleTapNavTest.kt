package app.kalil.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.navigation.SettingsRoute
import app.kalil.ui.navigation.TodayRoute
import app.kalil.ui.navigation.WaterDest
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * F1-26 (H4-4): two quick taps on a home area card or on ⚙ open the screen once — one Back returns home.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class F126DoubleTapNavTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    private lateinit var nav: NavHostController

    @Before fun inject() = hilt.inject()

    private fun app() = compose.setContent {
        nav = rememberNavController()
        KalilTheme { KalilApp(startInOnboarding = false, navController = nav) }
    }

    private fun on(route: kotlin.reflect.KClass<*>) =
        compose.waitUntil(10_000) { nav.currentBackStackEntry?.destination?.hasRoute(route) == true }

    private fun copies(route: kotlin.reflect.KClass<*>): Int {
        compose.waitForIdle()
        return nav.currentBackStack.value.count { it.destination.hasRoute(route) }
    }

    /** Two taps inside one frame — the second lands while the screen is still home (the transition runs). */
    private fun doubleTap(matcher: androidx.compose.ui.test.SemanticsMatcher) {
        val click = compose.onNode(matcher).fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action!!
        compose.runOnUiThread {
            click()
            click()
        }
    }

    @Test
    fun `F126 a double tap on the Water card opens the Water area once`() {
        app()
        on(TodayRoute::class)
        val water = hasContentDescription("Water, ", substring = true)
        compose.waitUntilAtLeastOneExists(hasScrollToNodeAction(), 10_000)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(water)
        doubleTap(water and hasClickAction())
        on(WaterDest::class)
        assertThat(copies(WaterDest::class)).isEqualTo(1)
    }

    @Test
    fun `F126 a double tap on the gear opens Settings once`() {
        app()
        on(TodayRoute::class)
        val gear = hasContentDescription("Settings") and hasClickAction()
        compose.waitUntilAtLeastOneExists(gear, 10_000)
        doubleTap(gear)
        on(SettingsRoute::class)
        assertThat(copies(SettingsRoute::class)).isEqualTo(1)
    }
}
