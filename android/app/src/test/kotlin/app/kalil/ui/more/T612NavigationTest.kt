package app.kalil.ui.more

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.KalilApp
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.navigation.ClaudeRoute
import app.kalil.ui.navigation.MoreRoute
import app.kalil.ui.navigation.ProgressRoute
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
 * 011 T612 (FR-H10…H12, ux §1, §8, §10): the bar is Today · Food · Progress · More; areas return to where they were
 * opened from; Back on a tab root goes to Today; Back on Today leaves; a Claude notification opens More › Claude.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class T612NavigationTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    private lateinit var nav: NavHostController

    @Before fun inject() = hilt.inject()

    private fun app(openFeed: Int = 0) = compose.setContent {
        nav = rememberNavController()
        KalilTheme { KalilApp(startInOnboarding = false, navController = nav, openFeedRequest = openFeed) }
    }

    private fun on(route: kotlin.reflect.KClass<*>) = runCatching {
        compose.waitUntil(10_000) { nav.currentBackStackEntry?.destination?.hasRoute(route) == true }
    }.getOrElse {
        error(
            "not on $route: " + nav.currentBackStack.value.map { e -> e.destination.route } +
                " callbacks=" + compose.activity.onBackPressedDispatcher.hasEnabledCallbacks() +
                " finishing=" + compose.activity.isFinishing,
        )
    }

    private fun tab(label: String) {
        val node = hasText(label) and isSelectable()
        compose.waitUntilAtLeastOneExists(node, 10_000)
        compose.onNode(node).performClick()
    }

    /** System Back; the pop lands when its (predictive) transition ends, so let the frames run. */
    private fun back() {
        compose.mainClock.advanceTimeBy(BACK_MS) // the screen's enter transition ends first (Back waits for it)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.mainClock.advanceTimeBy(BACK_MS)
    }

    @Test
    fun `F65_G2 FR-H10 the bar is Today, Food, Progress, More - no Claude or Diary tab`() {
        app()
        listOf("Today", "Food", "Progress", "More").forEach {
            compose.waitUntilAtLeastOneExists(hasText(it) and isSelectable(), 10_000)
        }
        compose.onNode(hasText("Claude") and isSelectable()).assertDoesNotExist()
        compose.onNode(hasText("Diary") and isSelectable()).assertDoesNotExist()
    }

    @Test
    fun `F65_I1 ux 1 an area opened from More returns to More, one opened from Today returns to Today`() {
        app()
        tab("More")
        on(MoreRoute::class)
        compose.onNodeWithTag(moreTag(MoreItem.WATER)).performScrollTo().performClick()
        on(WaterDest::class)
        compose.onNodeWithContentDescription("Back").performClick()
        on(MoreRoute::class)
        tab("Today")
        on(TodayRoute::class)
        val water = hasContentDescription("Water, ", substring = true)
        compose.waitUntilAtLeastOneExists(hasScrollToNodeAction(), 10_000)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(water)
        compose.onNode(water and hasClickAction()).performClick()
        on(WaterDest::class)
        back() // system Back (predictive back on Android 14+)
        on(TodayRoute::class)
    }

    @Test
    fun `F65_I1 ux 1 Back on a tab root goes to Today, Back on Today leaves the app`() {
        app()
        tab("Progress")
        on(ProgressRoute::class)
        back()
        on(TodayRoute::class)
        tab("More")
        on(MoreRoute::class)
        back()
        on(TodayRoute::class)
        back()
        compose.waitUntil(10_000) { compose.activity.isFinishing }
    }

    @Test
    fun `ux 8 Settings opens from More and Back returns to More`() {
        app()
        tab("More")
        on(MoreRoute::class)
        compose.onNodeWithTag(moreTag(MoreItem.SETTINGS)).performScrollTo().performClick()
        on(SettingsRoute::class)
        back()
        on(MoreRoute::class)
    }

    @Test
    fun `F65_B1 ux 10 OPEN_FEED opens More, then Claude - Back returns to More`() {
        app(openFeed = 1)
        on(ClaudeRoute::class)
        assertThat(nav.previousBackStackEntry?.destination?.hasRoute(MoreRoute::class)).isTrue()
        back()
        on(MoreRoute::class)
    }
}

private const val BACK_MS = 2_000L
