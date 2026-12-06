package app.kalil.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performClick
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.navigation.AddFoodDest
import app.kalil.ui.navigation.FoodRoute
import app.kalil.ui.navigation.TodayRoute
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
 * F1-32 (H3-8, ux §13.1): a double tap on Add food's ✕ „סיום“ leaves the flow once — back to Food, where it started;
 * the second tap never pops Food too and lands on Today.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class F132DoubleDoneTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    private lateinit var nav: NavHostController

    @Before fun inject() = hilt.inject()

    private fun on(route: kotlin.reflect.KClass<*>) = runCatching {
        compose.waitUntil(10_000) { nav.currentBackStackEntry?.destination?.hasRoute(route) == true }
    }.getOrElse { error("not on $route: " + nav.currentBackStack.value.map { e -> e.destination.route }) }

    @Test
    fun `F132 a double tap on Done in Add food opened from Food returns to Food`() {
        compose.setContent {
            nav = rememberNavController()
            KalilTheme { KalilApp(startInOnboarding = false, navController = nav) }
        }
        on(TodayRoute::class)
        val food = hasText("Food") and isSelectable()
        compose.waitUntilAtLeastOneExists(food, 10_000)
        compose.onNode(food).performClick()
        on(FoodRoute::class)
        compose.runOnUiThread { nav.navigate(AddFoodDest()) }
        on(AddFoodDest::class)
        val done = hasContentDescription("Done") and hasClickAction()
        compose.waitUntilAtLeastOneExists(done, 10_000)
        val click = compose.onNode(done).fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action!!
        compose.runOnUiThread {
            click()
            click() // the second tap, in the same frame
        }
        on(FoodRoute::class)
        compose.waitForIdle()
        assertThat(nav.currentBackStackEntry?.destination?.hasRoute(FoodRoute::class)).isTrue()
    }
}
