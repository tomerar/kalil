package app.kalil.ui

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kalil.MainActivity
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.settings.SettingsStore
import app.kalil.food.UndoEvents
import app.kalil.ui.add.TRAY_TAG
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
 * Review 3 RX1 (BUG-104, F1-71): Add food's step watch survives an activity recreate (rotation, dark mode, language).
 * Food › Add food › My foods, the activity recreated (a new NavHostController; Add food's view model and its open step
 * survive in the retained store, Add food itself is not composed under the step), then a notification's „open
 * progress“ saves the Food stack away and a lunch is logged elsewhere — back on Food, it is not in Add food's tray.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class F171TrayStepRecreateTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var food: FoodRepository

    @Inject lateinit var undo: UndoEvents

    @get:Rule(order = 1)
    val onboarded = object : ExternalResource() {
        override fun before() {
            androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(
                ApplicationProvider.getApplicationContext(),
            )
            hilt.inject()
            runBlocking { settings.setOnboardingDone(true) }
        }
    }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    private val addFood = hasTestTag("method-manual") // only Add food has its methods
    private val myFoods = hasText("My foods") and !hasClickAction() // My foods' title (Add food's „My foods“ is a button)

    private fun only(screen: SemanticsMatcher, other: SemanticsMatcher) = compose.waitUntil(WAIT_MS) {
        compose.onAllNodes(screen).fetchSemanticsNodes().isNotEmpty() &&
            compose.onAllNodes(other).fetchSemanticsNodes().isEmpty()
    }

    private fun tab(name: String) = compose.onNode(hasText(name) and isSelectable()).performClick()

    private suspend fun meal(name: String, slot: MealSlot) = food.log(
        LogRequest(FoodSource.MANUAL, listOf(NewItem(name, null, 120.0, 4.0, 20.0, 2.0, ItemOrigin.MANUAL)), slot),
    )

    private fun trayShown() = compose.onAllNodes(hasTestTag(TRAY_TAG)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `RX1 BUG-104 after a recreate with My foods open from Add food, a tab switch still ends its step`() {
        compose.waitUntilAtLeastOneExists(hasText("Food") and isSelectable(), WAIT_MS)
        tab("Food")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Log something"), WAIT_MS)
        compose.onNode(hasContentDescription("Log something")).performClick() // Food's „+“ sheet
        compose.waitUntilAtLeastOneExists(hasText("Add food") and hasClickAction(), WAIT_MS)
        compose.onNode(hasText("Add food") and hasClickAction()).performClick()
        compose.waitUntilAtLeastOneExists(addFood, WAIT_MS)
        compose.onAllNodes(hasText("My foods") and hasClickAction())[0].performClick() // the flow's step
        only(myFoods, addFood) // the transition ended: Add food left composition (still on the stack)

        compose.activityRule.scenario.recreate() // rotation
        only(myFoods, addFood)

        // A notification's „open progress“ on the new activity: the Food stack is saved away.
        compose.activityRule.scenario.onActivity {
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(
                it,
                Intent(it, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_PROGRESS),
            )
        }
        compose.waitUntilAtLeastOneExists(hasText("Progress") and isSelectable() and isSelected(), WAIT_MS)
        compose.waitForIdle()
        // A meal logged on another tab (home's chip), its Undo on the shared bus — one per meal, so whichever meal
        // Add food picked by the clock, one of them would be in its tray.
        runBlocking { MealSlot.entries.forEach { undo.emit(meal("Toast", it)) } }
        compose.waitForIdle()
        Thread.sleep(500) // the flow reads the entry on its own scope
        compose.waitForIdle()

        tab("Food") // Food's stack comes back: Food › Add food › My foods
        only(myFoods, addFood)
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        only(addFood, myFoods)
        compose.waitForIdle()
        Thread.sleep(500)
        compose.waitForIdle()
        assertThat(trayShown()).isFalse()
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
