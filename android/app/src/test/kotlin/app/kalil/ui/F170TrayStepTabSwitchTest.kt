package app.kalil.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.food.UndoEvents
import app.kalil.ui.add.TRAY_TAG
import app.kalil.ui.navigation.AddFoodDest
import app.kalil.ui.navigation.FoodRoute
import app.kalil.ui.navigation.MyFoodsDest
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
import javax.inject.Inject

/**
 * Review 2 RR1 (BUG-103, F1-57 route wiring): a step opened from Add food (My foods) is the flow's only while Add food
 * stays on the same stack. A notification's tab switch (`popUpToToday(save = true)`) saves the whole Food stack away —
 * Add food had already left composition under the step, so its own dispose never saw it go — and a lunch logged
 * elsewhere must not be in the tray when Food's stack comes back.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class F170TrayStepTabSwitchTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var food: FoodRepository

    @Inject lateinit var undo: UndoEvents

    private lateinit var nav: NavHostController

    @Before fun inject() = hilt.inject()

    private fun on(route: kotlin.reflect.KClass<*>) = runCatching {
        compose.waitUntil(10_000) { nav.currentBackStackEntry?.destination?.hasRoute(route) == true }
    }.getOrElse { error("not on $route, but ${nav.currentBackStackEntry?.destination?.route}") }

    private fun tab(route: Any) = compose.runOnUiThread {
        nav.navigate(route) {
            popUpTo<TodayRoute> { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    private fun openMyFoodsFromAddFood() {
        compose.setContent {
            nav = rememberNavController()
            KalilTheme { KalilApp(startInOnboarding = false, navController = nav) }
        }
        on(TodayRoute::class)
        tab(FoodRoute)
        on(FoodRoute::class)
        compose.runOnUiThread { nav.navigate(AddFoodDest(slot = MealSlot.LUNCH.name)) }
        on(AddFoodDest::class)
        val myFoods = hasText("My foods") and hasClickAction()
        compose.waitUntilAtLeastOneExists(myFoods, 10_000)
        compose.onAllNodes(myFoods)[0].performClick() // the step, opened from the flow
        on(MyFoodsDest::class)
        compose.waitForIdle() // the step's transition ends: Add food leaves composition (still on the stack)
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
    }

    /** The usual lunch logged on another tab (home's chip): its Undo on the shared bus. */
    private fun logLunchElsewhere() {
        runBlocking {
            val toast = NewItem("Toast", null, 120.0, 4.0, 20.0, 2.0, ItemOrigin.MANUAL)
            undo.emit(food.log(LogRequest(FoodSource.MANUAL, listOf(toast), MealSlot.LUNCH)))
        }
        compose.waitForIdle()
        Thread.sleep(500) // the flow reads the entry on its own scope
        compose.waitForIdle()
    }

    private fun trayShown() = compose.onAllNodes(hasTestTag(TRAY_TAG)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `BUG-103 RR1 with no tab switch, a log while My foods is open from Add food is in its tray`() {
        openMyFoodsFromAddFood()
        logLunchElsewhere() // stands in for the step's own log (F1-13): the step is still the flow's
        compose.runOnUiThread { nav.popBackStack() }
        on(AddFoodDest::class)
        compose.waitUntil(10_000) { trayShown() }
    }

    @Test
    fun `BUG-103 RR1 after a tab switch with My foods open, a lunch logged elsewhere is not in Add food's tray`() {
        openMyFoodsFromAddFood()
        tab(ProgressRoute) // a notification's „open progress“: the Food stack is saved away
        on(ProgressRoute::class)
        compose.waitForIdle()
        logLunchElsewhere()

        tab(FoodRoute) // Food's stack comes back: Food › Add food › My foods
        on(MyFoodsDest::class)
        compose.runOnUiThread { nav.popBackStack() }
        on(AddFoodDest::class)
        compose.waitForIdle()
        Thread.sleep(500)
        compose.waitForIdle()
        assertThat(trayShown()).isFalse()
    }
}
