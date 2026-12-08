package app.kalil.ui.areas

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.WorkoutType
import app.kalil.screenshot.MovementSamples
import app.kalil.ui.movement.MovementUi
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 014 T677 (FR-V23, ux §8, D-97, A-7, A-22): the Movement area — the steps ring with one walk suggestion from
 * `WalkMinutes.forRemaining`, the steps chart, the workouts with „מהשעון“, „+ אימון“ as the pill; never calories
 * burned.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T677MovementAreaTest {
    private companion object {
        /** The AlertDialog limit (F65): a Robolectric dialog never idles on the xxhdpi phone qualifiers. */
        const val DIALOG = "w320dp-h470dp-mdpi"
    }

    @get:Rule val compose = createComposeRule()

    private val logged = mutableListOf<WorkoutType>()

    private fun show(m: MovementUi = MovementSamples.area) = compose.setContent {
        KalilTheme { MovementAreaScreen(m, {}, {}, {}) { type, _, _, _ -> logged += type } }
    }

    private fun scrollTo(matcher: androidx.compose.ui.test.SemanticsMatcher) =
        compose.onNodeWithTag(AREA_LIST_TAG).performScrollToNode(matcher)

    @Test
    fun `F82_G4 the ring and the walk - 1,760 to the goal, walk for 18 minutes`() {
        show()
        compose.onNode(hasContentDescription("6,240, Steps, of 8,000")).assertExists()
        // The number is one bidi-isolated run inside the words.
        compose.onNodeWithText("\u20681,760\u2069 to the goal").assertExists()
        compose.onNodeWithTag(WALK_SUGGEST_TAG).assertExists()
        compose.onNodeWithText("Walk for 18 minutes").assertExists()
    }

    @Test
    fun `F82_G4 no steps yet - the whole goal in minutes`() {
        show(MovementSamples.area.copy(summary = MovementSamples.area.summary!!.copy(steps = 0)))
        compose.onNodeWithText("Walk for 80 minutes").assertExists() // ⌈8,000 ÷ 100⌉
    }

    @Test
    fun `F82_G4 the suggestion is capped at 90 minutes`() {
        show(MovementSamples.area.copy(stepGoal = 12_000, summary = MovementSamples.area.summary!!.copy(steps = 100)))
        compose.onNodeWithText("Walk for 90 minutes").assertExists()
    }

    @Test
    fun `at the goal - no remaining line and no suggestion`() {
        show(MovementSamples.area.copy(summary = MovementSamples.area.summary!!.copy(steps = 9_000)))
        compose.onAllNodesWithText("to the goal", substring = true).assertCountEquals(0)
        compose.onNodeWithTag(WALK_SUGGEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `FR-V23 the steps chart against his goal, with a full view`() {
        var opened: app.kalil.ui.navigation.ChartFullDest? = null
        compose.setContent {
            KalilTheme {
                MovementAreaScreen(MovementSamples.area, {}, {}, {}, onOpenChart = { opened = it }) { _, _, _, _ -> }
            }
        }
        scrollTo(hasContentDescription("Open the chart full screen"))
        // 015 T715: the workouts card below has the micro-workouts chart's ⤢ too; the steps chart's is the first.
        compose.onAllNodes(hasContentDescription("Open the chart full screen"))[0].performClick()
        assertThat(opened?.topic).isEqualTo("STEPS")
    }

    @Test
    fun `F82_G4 D-97 no text on the Movement area says calories`() {
        show()
        listOf("kcal", "calorie", "Calorie", "burn", "Burn").forEach {
            compose.onAllNodesWithText(it, substring = true, useUnmergedTree = true).assertCountEquals(0)
        }
    }

    @Test
    @Config(qualifiers = DIALOG)
    fun `FR-V23 A-22 „+ אימון“ is the 60 dp pill and opens the workout dialog`() {
        show()
        compose.onNode(hasText("+ Workout") and hasClickAction()).assertHeightIsAtLeast(60.dp).performClick()
        compose.onNodeWithText("Save", substring = true).assertExists()
    }

    @Test
    fun `F82_B1 steps off - no ring and no chart, the way to connect them stays`() {
        show(MovementSamples.area.copy(stepsOn = false))
        compose.onNodeWithTag(STEPS_HERO_TAG).assertDoesNotExist()
        compose.onNode(hasText("Connect steps", substring = true) and hasClickAction()).assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `Hebrew - the line and the suggestion`() {
        show()
        compose.onNodeWithText("ליעד", substring = true).assertExists()
        compose.onNodeWithText("הליכה של 18 דקות").assertExists()
        scrollTo(hasTestTag("walk_bar"))
    }
}
