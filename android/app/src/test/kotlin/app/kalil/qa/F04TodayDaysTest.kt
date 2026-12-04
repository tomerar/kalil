package app.kalil.qa

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 003 T318 (U-D-06, U-D-07): delete by swipe on Today; ‹ day › to fix an earlier day. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F04TodayDaysTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `F04_G4 swiping a meal row in Food never deletes it, its menu does (Undo comes from the snackbar)`() {
        var deleted: String? = null
        compose.setContent {
            KalilTheme { app.kalil.ui.food.FoodDayScreen(TodaySamples.lunchtime, onDeleteEntry = { deleted = it }) }
        }
        // Lazy list: bring the row into composition first (the header got a greeting row, DR-32).
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Shakshuka + 2 slices bread"))
        compose.onNodeWithText("Shakshuka + 2 slices bread")
            .performTouchInput { swipeLeft(startX = right - 8f, endX = left + 8f) }
        compose.waitForIdle()
        assertThat(deleted).isNull() // 011 FR-H50: a swipe never deletes
        compose.onNodeWithContentDescription("More options: Shakshuka + 2 slices bread").performClick()
        compose.onNodeWithText("Delete").performClick()
        compose.waitForIdle()
        assertThat(deleted).isEqualTo("e1")
    }

    @Test
    fun `F04_M3 the previous-day arrow and the past-day card add a meal to that day`() {
        var back = 0
        var addedTo: String? = null
        compose.setContent {
            KalilTheme {
                TodayScreen(
                    TodaySamples.lunchtime.copy(dayOffset = 1, day = "2026-11-06"),
                    {},
                    onPreviousDay = { back++ },
                    onAddToDay = { day, _ -> addedTo = day },
                )
            }
        }
        compose.onNodeWithContentDescription("Previous day").performClick()
        assertThat(back).isEqualTo(1)
        compose.onNodeWithText("Add a meal to this day").performScrollTo().performClick()
        assertThat(addedTo).isEqualTo("2026-11-06")
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F04_M3 in Hebrew the past-day card reads naturally`() {
        compose.setContent {
            KalilTheme { TodayScreen(TodaySamples.lunchtime.copy(dayOffset = 1, day = "2026-11-06"), {}) }
        }
        compose.onNodeWithContentDescription("יום קודם").assertExists()
        compose.onNodeWithText("הוסף ארוחה ליום הזה").performScrollTo().performClick()
    }

    @Test
    fun `F04_U1 CR-07 forward reaches a week ahead, and back only as far as History reaches (T416)`() {
        var s by androidx.compose.runtime.mutableStateOf(TodaySamples.lunchtime)
        compose.setContent { KalilTheme { TodayScreen(s, {}) } }
        compose.onNodeWithContentDescription("Previous day").assertIsEnabled()
        // CR-07: › reaches planned meals up to a week ahead, and stops there.
        compose.onNodeWithContentDescription("Next day").assertIsEnabled()
        s = TodaySamples.lunchtime.copy(dayOffset = -7)
        compose.onNodeWithContentDescription("Next day").assertDoesNotExistOrNotEnabled()
        s = TodaySamples.lunchtime.copy(dayOffset = app.kalil.ui.today.TodayViewModel.MAX_DAYS_BACK)
        compose.onNodeWithContentDescription("Previous day").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Next day").assertIsEnabled()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertDoesNotExistOrNotEnabled() {
        val nodes = compose.onAllNodesWithContentDescription("Next day").fetchSemanticsNodes()
        if (nodes.isNotEmpty()) assertIsNotEnabled()
    }
}
