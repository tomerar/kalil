package app.kalil.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.navigation.AddFoodDest
import app.kalil.ui.navigation.BarcodeDest
import app.kalil.ui.navigation.FoodRoute
import app.kalil.ui.navigation.ManualEntryDest
import app.kalil.ui.navigation.TodayRoute
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 011 T609 (FR-H32, FR-H33): an item saved on a step of the add flow returns to Add food; „סיום“ leaves to where the
 * flow started — Food stays Food; only a flow begun on Today returns to Today.
 */
@RunWith(AndroidJUnit4::class)
class T609AddFlowNavTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var nav: NavHostController

    private fun host() = compose.setContent {
        nav = rememberNavController()
        NavHost(nav, TodayRoute) {
            composable<TodayRoute> {}
            composable<FoodRoute> {}
            composable<AddFoodDest> {}
            composable<ManualEntryDest> {}
            composable<BarcodeDest> {}
        }
    }

    private fun top() = nav.currentBackStackEntry?.destination

    private fun step(block: NavHostController.() -> Unit) = compose.runOnIdle { nav.block() }

    @Test
    fun `F63_G4 from Food - manual entry returns to Add food, Done returns to Food`() {
        host()
        step { navigate(FoodRoute) }
        step { navigate(AddFoodDest(slot = "LUNCH")) }
        step { navigate(ManualEntryDest(slot = "LUNCH")) }
        step { backToAdd() }
        compose.runOnIdle { assertThat(top()?.hasRoute(AddFoodDest::class)).isTrue() }
        step { navigate(BarcodeDest(slot = "LUNCH")) }
        step { backToAdd() }
        compose.runOnIdle { assertThat(top()?.hasRoute(AddFoodDest::class)).isTrue() }
        step { backToOrigin() }
        compose.runOnIdle { assertThat(top()?.hasRoute(FoodRoute::class)).isTrue() }
    }

    @Test
    fun `F63_G5 from Today - Done returns to Today`() {
        host()
        step { navigate(AddFoodDest()) }
        step { backToOrigin() }
        compose.runOnIdle { assertThat(top()?.hasRoute(TodayRoute::class)).isTrue() }
    }

    @Test
    fun `F63_E1 a step with no Add food under it (opened from the sheet) returns to its origin`() {
        host()
        step { navigate(FoodRoute) }
        step { navigate(ManualEntryDest()) }
        step { backToAdd() }
        compose.runOnIdle { assertThat(top()?.hasRoute(FoodRoute::class)).isTrue() }
    }
}
