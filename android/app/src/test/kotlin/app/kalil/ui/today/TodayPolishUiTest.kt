package app.kalil.ui.today

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.today.NextAction
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** T453 Today polish on screen: DR-28 Claude note, DR-32 header, DR-B02 NextAction sources, DR-35 highlight. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class TodayPolishUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `DR28_claudeNoteSpotlightOpensTheFeed`() {
        var opened = 0
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.claudeNote, {}, onOpenClaude = { opened++ }) } }
        // 011 T611 (function table): Claude's note waits in the status sheet.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(
            androidx.compose.ui.test.hasTestTag(STATUS_LINE_TAG),
        )
        compose.onNode(androidx.compose.ui.test.hasTestTag(STATUS_LINE_TAG)).performClick()
        compose.onNodeWithText("Protein is on track").assertIsDisplayed()
        compose.onNodeWithText("All messages").performScrollTo().performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    fun `DR32_headerShowsGreetingAndConsistency`() {
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime, {}) } }
        compose.onNodeWithText("Good afternoon").assertIsDisplayed()
        // 008 FR-E61: consistency replaced the logging streak in the header.
        compose.onNodeWithContentDescription("This week: logged on 3 of 3 days").assertIsDisplayed()
    }

    @Test
    fun `DRB02_waterCardAddsACup`() {
        var water = 0
        compose.setContent {
            KalilTheme { TodayScreen(TodaySamples.claudeNote, {}, onAddWater = { water += it }) }
        }
        compose.onNodeWithText("500/2,500", substring = true).assertIsDisplayed()
        // The card comes first; the water tile below has its own +250.
        compose.onAllNodesWithText("+250", substring = true)[0].performClick()
        assertThat(water).isEqualTo(250)
    }

    @Test
    fun `DRB02_nudgeCardOpensTheFeed`() {
        var opened = 0
        compose.setContent {
            KalilTheme {
                TodayScreen(
                    TodaySamples.lunchtime.copy(nextAction = NextAction.ClaudeNudge("m9", "A 10-minute walk?")),
                    {},
                    onOpenClaude = { opened++ },
                )
            }
        }
        compose.onNodeWithText("A 10-minute walk?").assertIsDisplayed()
        compose.onNodeWithText("Read").performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    fun `DR35_newEntryIsHighlighted`() {
        // The highlighted row still reads and acts like any row (the tint is decoration only).
        var opened: String? = null
        compose.setContent {
            KalilTheme {
                app.kalil.ui.food.FoodDayScreen(TodaySamples.lunchtime, highlightIds = setOf("e1"), onOpenEntry = {
                    opened =
                        it.id
                })
            }
        }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Shakshuka + 2 slices bread"))
        compose.onNodeWithText("Shakshuka + 2 slices bread").performClick()
        assertThat(opened).isEqualTo("e1")
    }
}
