package app.kalil.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.data.starredFrom
import app.kalil.food.LibraryRepository
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/** T047 / SC-001 / US1 scenarios 4–5 against the real Hilt graph and database. */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class LoggingFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var food: FoodRepository

    @Inject lateinit var library: LibraryRepository

    @Inject lateinit var dayClock: DayClock

    @Before fun inject() = hilt.inject()

    private fun start() = compose.setContent { KalilTheme { KalilApp(startInOnboarding = false) } }

    @Test
    fun `F04_G1 favorite logs in two taps from the capture menu`() {
        val favoriteId = runBlocking {
            val e = food.get(
                food.log(
                    FoodSource.MANUAL,
                    listOf(NewItem("Shakshuka", 300.0, 520.0, 24.0, 48.0, 26.0, ItemOrigin.MANUAL)),
                ),
            )!!
            food.softDelete(e.entry.id)
            library.starredFrom(e, "Shakshuka + bread").id
        }
        start()
        compose.toFoodTab() // 011 FR-H05: the "+" lives in Food
        // Open the capture menu (long-press) — then: tap 1 "Favorite", tap 2 the meal.
        compose.onNodeWithContentDescription("Log something").performTouchInput { click() }
        compose.onNodeWithText("Add food").performTouchInput { click() }
        // 014 FR-V31 (ux §3): the way tiles sit under the field now, so his list starts lower — scroll to it (no tap).
        compose.waitUntil(10_000) {
            runCatching {
                compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Shakshuka + bread"))
            }.isSuccess
        }
        // Shown under Favorites and Recent; T407: the Favorites row's "+" logs its usual amount (a tap on the name
        // opens the amount step instead).
        compose.onAllNodes(hasContentDescription("Log Shakshuka + bread, the usual amount"))[0].performClick()

        // 011 T609: Add food stays open — its tray counts the item; „סיום“ leaves (the item was saved at the "+").
        compose.waitUntilAtLeastOneExists(hasText("1 added · 520 kcal", substring = true), timeoutMillis = 10_000)
        compose.onNodeWithText("Done").performClick()
        // 011 T605: the change bar says it („נוסף: … · 520 קק״ל“), with its Undo — no snackbar.
        compose.waitUntilAtLeastOneExists(
            hasText("Added:", substring = true) and hasText("520 kcal", substring = true),
            timeoutMillis = 10_000,
        )
        val logged = runBlocking { food.observeDay(dayClock.today()).first() }
        assertThat(logged.single().items.single().libraryFoodId).isEqualTo(favoriteId)
        // Back on Today, the new entry is in the meal list (F04 G1 "Today updates").
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Shakshuka + bread"))
        compose.onNodeWithText("Shakshuka + bread").assertExists()
    }

    @Test
    fun `F05_R1 a photo still waiting from 1_2 is confirmed by manual entry`() {
        val id = runBlocking { food.log(FoodSource.PHOTO, emptyList(), aiStatus = AiStatus.PENDING) }
        start()
        compose.toFoodTab() // 011 T611: the meals live in Food
        // Food's list: scroll to the pending entry first.
        compose.waitUntilAtLeastOneExists(hasScrollToNodeAction(), timeoutMillis = 10_000)
        compose.waitUntil(10_000) {
            runCatching {
                compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Needs details"))
            }.isSuccess
        }
        // A pending photo does not count toward the day (Constitution II).
        assertThat(runBlocking { food.get(id)!!.counts }).isFalse()
        compose.onNodeWithText("Needs details").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Enter manually"), timeoutMillis = 10_000)
        compose.onNodeWithText("Enter manually").performClick()

        // T403 (G21): "Enter manually" opens Today's edit sheet for this meal. T409 (BUG-024): a pending photo has
        // no items, so the sheet opens on its "Add item" form; he types the food one character at a time and saves.
        compose.waitUntilAtLeastOneExists(hasText("Edit meal · 0 kcal"), timeoutMillis = 10_000)
        assertThat(runBlocking { food.get(id)!!.counts }).isFalse() // nothing confirmed by opening it

        fun type(label: String, text: String) {
            val field = compose.onNode(hasSetTextAction() and hasText(label))
            field.performScrollTo()
            text.forEach { field.performTextInput(it.toString()) }
        }
        type("Food", "Omelette")
        type("Calories", "310")
        type("Amount", "150")
        // FT-05 pinned Save under the scrolling fields: it is on screen, not inside a scroll container.
        compose.onNodeWithText("Save").assertIsDisplayed().performClick()

        // Back on Today once the save finished (Room works off the main thread).
        compose.eventually(30_000) { runBlocking { food.get(id)!!.entry.aiStatus } == AiStatus.CONFIRMED }
        val saved = runBlocking { food.get(id)!! }
        assertThat(saved.counts).isTrue()
        assertThat(saved.kcal).isEqualTo(310.0)
        assertThat(saved.items.single().name).isEqualTo("Omelette")
        assertThat(saved.items.single().grams).isEqualTo(150.0)
    }
}
