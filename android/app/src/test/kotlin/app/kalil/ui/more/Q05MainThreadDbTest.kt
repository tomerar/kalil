package app.kalil.ui.more

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.ui.KalilApp
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.navigation.FoodRoute
import app.kalil.ui.navigation.MoreRoute
import app.kalil.ui.navigation.ProgressRoute
import app.kalil.ui.navigation.TodayRoute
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

/**
 * Q05 (1.9.1 finish, Phase 5): no database read on the main thread. The app's database is built as in production
 * (`KalilDatabaseFactory`, no `allowMainThreadQueries`), so Room itself refuses any query on the main thread; this
 * walks every tab and every place in More with real data and fails on the first such read. The phone's own StrictMode
 * check is a device step (ops/manual-tests.md › Q05).
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Q05MainThreadDbTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    private lateinit var nav: NavHostController

    @javax.inject.Inject lateinit var db: app.kalil.data.KalilDatabase

    @Before fun inject() = hilt.inject()

    private fun on(route: kotlin.reflect.KClass<*>) =
        compose.waitUntil(10_000) { nav.currentBackStackEntry?.destination?.hasRoute(route) == true }

    private fun tab(label: String) {
        val node = hasText(label) and isSelectable()
        compose.waitUntilAtLeastOneExists(node, 10_000)
        compose.onNode(node).performClick()
    }

    private fun back() {
        compose.mainClock.advanceTimeBy(BACK_MS)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.mainClock.advanceTimeBy(BACK_MS)
    }

    @Test
    fun `Q05 no database read on the main thread - every tab and every place in More with real data`() {
        runBlocking { BackupSeed.seed(db) } // food, water, weight, fasting, movement, a Claude message, life modes
        // The production database refuses a query on the main thread (what the walk below relies on).
        val refused = runCatching { compose.runOnUiThread { db.query("SELECT 1", null).close() } }.exceptionOrNull()
        assertThat(refused).isInstanceOf(IllegalStateException::class.java)
        assertThat(refused!!.message).contains("main thread")
        compose.setContent {
            nav = rememberNavController()
            KalilTheme { KalilApp(startInOnboarding = false, navController = nav) }
        }
        on(TodayRoute::class)
        compose.waitForIdle()
        tab("Food")
        on(FoodRoute::class)
        compose.waitForIdle()
        tab("Progress")
        on(ProgressRoute::class)
        compose.waitForIdle()
        tab("More")
        on(MoreRoute::class)
        // Changes is a sheet over the app (its own window takes Back on a phone): it is opened last.
        // 014 A-25: „צומות קודמים“ is a sheet over More too (T678MoreTest opens it); its rows are read by More's
        // view model, which this walk already runs whenever More shows.
        val places = MoreItem.entries - MoreItem.CLAUDE - MoreItem.MED - MoreItem.CHANGES - MoreItem.PAST_FASTS
        places.forEach { item ->
            compose.onNodeWithTag(moreTag(item)).performScrollTo().performClick()
            compose.mainClock.advanceTimeBy(BACK_MS)
            compose.waitForIdle()
            back()
            runCatching { on(MoreRoute::class) }.getOrElse {
                error("$item: " + nav.currentBackStack.value.map { e -> e.destination.route })
            }
        }
        // 013 A-6 (T648): About is a place now (above, with the places); its calc page reads his numbers too.
        compose.onNodeWithTag(moreTag(MoreItem.ABOUT)).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("about_open_calc"), 10_000)
        compose.onNodeWithTag("about_open_calc").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("calc_calories"), 10_000)
        back()
        back()
        on(MoreRoute::class)
        compose.onNodeWithTag(moreTag(MoreItem.CHANGES)).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Changes are kept for 30 days"), 10_000)
        compose.waitForIdle()
    }

    private companion object {
        const val BACK_MS = 1_000L
    }
}
