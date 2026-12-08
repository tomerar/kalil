package app.kalil.ui

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.navigation.ChartFullDest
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
 * BUG-190 (acceptance #16, H-5): a row in Water's full view goes back to the Water area under it — it never pushes a
 * second Water screen, so one Back leaves Water.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class BUG190WaterFullRowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    private lateinit var nav: NavHostController

    @javax.inject.Inject lateinit var water: app.kalil.data.repo.WaterRepository

    @Before fun inject() {
        hilt.inject()
        kotlinx.coroutines.runBlocking { water.add(500) } // a day with water: the table has a row
    }

    private fun on(route: kotlin.reflect.KClass<*>) =
        compose.waitUntil(10_000) { nav.currentBackStackEntry?.destination?.hasRoute(route) == true }

    private fun copies(route: kotlin.reflect.KClass<*>): Int {
        compose.waitForIdle()
        return nav.currentBackStack.value.count { it.destination.hasRoute(route) }
    }

    @Test
    fun `BUG-190 a Water full-view row returns to the one Water area`() {
        compose.setContent {
            nav = rememberNavController()
            KalilTheme { KalilApp(startInOnboarding = false, navController = nav) }
        }
        on(TodayRoute::class)
        compose.runOnUiThread { nav.navigate(WaterDest) }
        on(WaterDest::class)
        repeat(2) {
            compose.runOnUiThread { nav.navigate(ChartFullDest("WATER", "WEEK")) }
            on(ChartFullDest::class)
            compose.waitUntil(10_000) {
                runCatching {
                    compose.onNode(hasTestTag("chart_full")).performScrollToNode(hasTestTag("chart_full_row"))
                }.isSuccess
            }
            compose.onAllNodes(hasTestTag("chart_full_row")).onFirst().performClick()
            on(WaterDest::class)
        }
        assertThat(copies(WaterDest::class)).isEqualTo(1)
        assertThat(copies(ChartFullDest::class)).isEqualTo(0)
    }
}
