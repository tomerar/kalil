package app.kalil.ui.claude

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.components.BubbleKind
import app.kalil.ui.components.BubbleKindKey
import app.kalil.ui.components.Feedback
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 014 T681 (FR-V42, ux-flows §13, qa-flows F83 G3/G4/M1): the Claude screen — the THINKING bubble with the connection
 * line, the chips in the screen's order, data chips from `cardJson` only, cards that keep their actions, quick replies
 * and feedback, „עדכן“ / „השאר“ on a correction (nothing saved without „עדכן“), the typing row and the stale line.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T681ClaudeScreenTest {
    @get:Rule val compose = createComposeRule()

    private val accepted = mutableListOf<String>()
    private val dismissed = mutableListOf<String>()
    private val replies = mutableListOf<String>()
    private val feedback = mutableListOf<Feedback>()
    private var setUp = 0
    private var filter: FeedFilter? = null

    private val actions = FeedActions(
        onFilter = { filter = it },
        onAccept = { id, _ -> accepted += id },
        onDismiss = { dismissed += it },
        onReply = { _, r -> replies += r },
        onFeedback = { _, f -> feedback += f },
        onSetUp = { setUp++ },
    )

    private val at2130 = LocalDateTime.of(2026, 11, 7, 21, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun show(state: ClaudeFeedUiState = FeedSamples.full) {
        compose.setContent { KalilTheme { ClaudeFeedScreen(state, actions) } }
        compose.waitForIdle()
    }

    private fun kinds() = compose.onAllNodes(SemanticsMatcher.keyIsDefined(BubbleKindKey), true)
        .fetchSemanticsNodes().map { it.config[BubbleKindKey] }

    /** The feed (the vertical list), not the chips' row. */
    private fun scrollTo(text: String) = compose.onNode(
        androidx.compose.ui.test.hasScrollToNodeAction() and
            SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange),
    ).performScrollToNode(hasText(text, substring = true))

    @Test
    fun `FR-V42 the header - THINKING bubble, Claude, connected and updated at 21-30`() {
        show(FeedSamples.full.copy(lastRunAt = at2130))
        assertThat(kinds()).containsExactly(BubbleKind.THINKING)
        // the phone's short time format (21:30 or 9:30 PM)
        compose.onNodeWithText("Connected · updated at ", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Ask Claude").assertIsDisplayed() // its 1.9.3 place, 1 tap
    }

    @Test
    fun `FR-V42 not connected - the large THINKING bubble, connect in 2 minutes, no header bubble, no status line`() {
        show(ClaudeFeedUiState(syncConfigured = false, nextRun = "15:00"))
        assertThat(kinds()).containsExactly(BubbleKind.THINKING)
        compose.onNodeWithText("Connected", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Claude isn't connected yet.").assertIsDisplayed()
        compose.onNodeWithText("Connect Claude (2 minutes)").performClick()
        assertThat(setUp).isEqualTo(1)
    }

    @Test
    fun `FR-V42 the chips in the screen's order - All, Summaries, Corrections, Insights`() {
        show()
        val xs = listOf("All", "Summaries", "Corrections", "Insights").map {
            compose.onNode(hasText(it) and hasClickAction()).fetchSemanticsNode().boundsInRoot.left
        }
        assertThat(xs).isInOrder()
        compose.onNode(hasText("Summaries") and hasClickAction()).performClick()
        assertThat(filter).isEqualTo(FeedFilter.SUMMARIES)
    }

    @Test
    fun `FR-V42 data chips come from the card only - water from progress, calories and protein from the table`() {
        show()
        scrollTo("Glass of water now")
        compose.onNode(hasContentDescription("Water: 900")).assertExists()
        scrollTo("Today in short")
        compose.onNode(hasContentDescription("Calories: 1820")).assertExists()
        compose.onNode(hasContentDescription("Protein g: 122")).assertExists()
        // a card with no numbered rows (the checklist) has no chip
        scrollTo("Afternoon snacks")
        compose.onNode(hasContentDescription("Add protein to lunch:", substring = true)).assertDoesNotExist()
    }

    @Test
    fun `F83_G4 cards keep their quick replies and feedback`() {
        show()
        scrollTo("Glass of water now")
        compose.onNodeWithText("Done").performClick()
        compose.onAllNodes(hasContentDescription("Helpful", substring = true) and hasClickAction())
            .fetchSemanticsNodes().let { assertThat(it).isNotEmpty() }
        assertThat(replies).containsExactly("Done")
    }

    @Test
    fun `F83_G3 a correction - Update and Keep, Edit stays, nothing saved before Update`() {
        show()
        scrollTo("Lunch looks a bit oilier")
        compose.onNodeWithText("Edit").assertExists()
        assertThat(accepted).isEmpty()
        compose.onNodeWithText("Keep").performClick()
        assertThat(accepted).isEmpty()
        assertThat(dismissed).containsExactly("c")
        compose.onNodeWithText("Update").performClick()
        assertThat(accepted).containsExactly("c")
    }

    @Test
    fun `F83_M1 a stale correction and a new message - the stale line on the old one only`() {
        val stale = FeedSamples.full.pinned.single().copy(staleAt = "14:02")
        show(FeedSamples.full.copy(pinned = listOf(stale)))
        scrollTo("Lunch looks a bit oilier")
        compose.onNodeWithText("Based on data from 14:02").assertIsDisplayed()
        compose.onAllNodes(hasText("Based on data from", substring = true)).fetchSemanticsNodes()
            .let { assertThat(it).hasSize(1) }
    }

    @Test
    fun `FR-V42 while a pull runs - Claude is writing on top, then gone`() {
        var state by androidx.compose.runtime.mutableStateOf(FeedSamples.full.copy(refreshing = true))
        compose.setContent { KalilTheme { ClaudeFeedScreen(state, actions) } }
        compose.waitForIdle()
        compose.onNodeWithTag(TYPING_TAG).assertExists()
        compose.onNodeWithText("Claude is writing").assertIsDisplayed()
        state = state.copy(refreshing = false)
        compose.waitForIdle()
        compose.onNodeWithTag(TYPING_TAG).assertDoesNotExist()
    }

    @Test
    fun `FR-V42 the empty synced feed keeps one bubble - the large THINKING, no header bubble`() {
        show(ClaudeFeedUiState(syncConfigured = true, nextRun = "15:00"))
        assertThat(kinds()).containsExactly(BubbleKind.THINKING)
        compose.onNodeWithContentDescription("Helpful", substring = true).assertDoesNotExist()
    }
}
