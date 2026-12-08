package app.kalil.ui.fasting

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.FastDial
import app.kalil.core.habits.FastPill
import app.kalil.core.habits.FastWeek
import app.kalil.core.habits.FastingPlan
import app.kalil.core.habits.FastingStateMachine
import app.kalil.core.model.FastingMode
import app.kalil.ui.areas.AREA_LIST_TAG
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 014 T691 (FR-V23, ux §9, D-110, A-5, A-17): the fasting area — the ring clock, the week's pills and line, one pill
 * by state (end asks first, as 1.9.3), the running fast's times editable, „צומות קודמים“, „הגדרות צום“.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T691FastingAreaTest {
    private companion object {
        /** The AlertDialog limit (F65): a Robolectric dialog never idles on the xxhdpi phone qualifiers. */
        const val DIALOG = "w320dp-h470dp-mdpi"
    }

    @get:Rule val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private val actions = FastingAreaActions(
        onOpenSettings = { calls += "settings" },
        onStart = { calls += "start" },
        onEnd = { calls += "end" },
        onEditStart = { calls += "editStart:$it" },
        onOpenLockScreen = { calls += "lock" },
    )

    private fun show(ui: FastingAreaUi) = compose.setContent { KalilTheme { FastingAreaScreen(ui, actions) } }

    private fun scrollTo(m: androidx.compose.ui.test.SemanticsMatcher) =
        compose.onNodeWithTag(AREA_LIST_TAG).performScrollToNode(m)

    @Test
    fun `F82_G2 eating - the clock counts down to the close, the pill starts a fast in one tap`() {
        show(FastingSamples.eating)
        // TalkBack reads the ring as one sentence (hours and minutes, never the ticking seconds).
        compose.onNodeWithContentDescription("Eating window open, 7 h 18 min until it closes").assertIsDisplayed()
        compose.onNodeWithTag(FAST_COUNTDOWN_TAG, useUnmergedTree = true).assertTextEquals("7:18:21")
        compose.onNodeWithText("until it closes", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Started 12:00").assertIsDisplayed()
        compose.onNodeWithText("Ends 20:00").assertIsDisplayed()
        compose.onNodeWithText("12:00–20:00").assertIsDisplayed()
        compose.onNode(hasText("Start fast now") and hasClickAction()).assertHeightIsAtLeast(60.dp).performClick()
        assertThat(calls).containsExactly("start")
    }

    @Test
    @Config(qualifiers = DIALOG)
    fun `F82_G2 A-5 fasting - the pill ends the fast only after the 1_9_3 question`() {
        show(FastingSamples.fasting)
        compose.onNodeWithContentDescription("Fasting, 7 h 50 min until it opens").assertExists()
        compose.onNodeWithText("until it opens", useUnmergedTree = true).assertExists()
        compose.onNode(hasText("End fast") and hasClickAction()).performClick()
        assertThat(calls).isEmpty()
        compose.onNodeWithText("Break the fast now?").assertExists()
        compose.onNodeWithText("Yes, log it").performClick()
        assertThat(calls).containsExactly("end")
    }

    @Test
    @Config(qualifiers = DIALOG)
    fun `DR-33 the running fast's start is a button that edits it, as on Today`() {
        show(FastingSamples.fasting)
        compose.onNode(hasText("Started 20:00") and hasClickAction()).performClick()
        compose.onNodeWithText("Save").performClick()
        assertThat(calls).containsExactly("editStart:${20 * 60}")
    }

    /** T687 F82 E3: a fast that crossed midnight — started 20:00 last night, counting to this morning's open. */
    @Test
    fun `F82_E3 a fast across midnight - started 20-00 last night, the clock counts to its open today`() {
        show(FastingSamples.fasting)
        compose.onNodeWithContentDescription("Fasting, 7 h 50 min until it opens").assertIsDisplayed()
        compose.onNode(hasText("Started 20:00") and hasClickAction()).assertIsDisplayed()
        compose.onNodeWithText("until it opens", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `F82_G2 A-17 the week - seven pills by outcome and one calm plural line`() {
        show(FastingSamples.fasting)
        listOf("FULL", "FULL", "SHORT", "FULL", "FULL", "FULL", "ACTIVE").forEachIndexed { i, kind ->
            compose.onNode(hasTestTag("$FAST_PILL_TAG$i:$kind"), useUnmergedTree = true).assertExists()
        }
        compose.onNodeWithText("5 full fasts, 1 shorter. That's fine.").assertIsDisplayed()
    }

    @Test
    fun `A-17 full fasts alone are counted, no fasts - no line`() {
        val none = FastWeek(List(7) { FastPill.NONE }, 0, 0)
        val full = FastWeek(List(6) { FastPill.NONE } + FastPill.FULL, 1, 0)
        var week by androidx.compose.runtime.mutableStateOf(full)
        compose.setContent { KalilTheme { FastingAreaScreen(FastingSamples.eating.copy(week = week), actions) } }
        compose.onNodeWithText("1 full fast", useUnmergedTree = true).assertExists()
        compose.onAllNodesWithText("That's fine", substring = true, useUnmergedTree = true).assertCountEquals(0)
        week = none
        compose.onAllNodesWithText("full fast", substring = true, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `F82_G2 tabular digits - the countdown never changes width as it ticks`() {
        var second by mutableIntStateOf(39)
        compose.setContent {
            KalilTheme { FastingAreaScreen(FastingSamples.eating, actions, secondOfMinute = second) }
        }
        val widths = listOf(39, 48, 50, 59).map {
            second = it
            compose.waitForIdle()
            compose.onNodeWithTag(FAST_COUNTDOWN_TAG, useUnmergedTree = true).fetchSemanticsNode().size.width
        }
        compose.onNodeWithTag(FAST_COUNTDOWN_TAG, useUnmergedTree = true).assertTextEquals("7:18:01")
        assertThat(widths.toSet()).hasSize(1)
    }

    @Test
    fun `a kitchen cut-off - the kitchen's words and no fast to start or end`() {
        val plan = FastingPlan(FastingMode.CUTOFF, cutoffMin = 20 * 60)
        val state = FastingStateMachine.state(plan, 22 * 60)
        show(FastingSamples.eating.copy(plan = plan, state = state, dial = FastDial.of(state, plan)))
        compose.onNodeWithText("Kitchen closed", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Kitchen closes 20:00").assertIsDisplayed()
        compose.onAllNodesWithText("Start fast now").assertCountEquals(0)
        compose.onAllNodesWithText("End fast").assertCountEquals(0)
    }

    @Test
    fun `F82_G2 the rows - past fasts opens the list, fasting settings and the lock screen open their places`() {
        show(FastingSamples.eating)
        scrollTo(hasTestTag(FAST_SETTINGS_TAG))
        compose.onNodeWithTag(FAST_SETTINGS_TAG).assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("On the lock screen").performClick()
        assertThat(calls).containsExactly("settings", "lock").inOrder()
        compose.onNodeWithText("Past fasts").performClick()
        compose.onNodeWithText("Your fasts will show here.").assertExists()
    }

    @Test
    @Config(qualifiers = "iw-$DIALOG")
    fun `Hebrew - the side, the line and the pill in Hebrew`() {
        compose.setContent { KalilTheme { FastingAreaScreen(FastingSamples.fasting, actions) } }
        compose.onNodeWithText("בצום", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("עד שהוא נפתח", useUnmergedTree = true).assertExists()
        scrollTo(hasText("5 צומות מלאים, אחד קצר יותר. זה בסדר."))
        compose.onNode(hasText("סיים צום") and hasClickAction()).assertExists()
    }
}
