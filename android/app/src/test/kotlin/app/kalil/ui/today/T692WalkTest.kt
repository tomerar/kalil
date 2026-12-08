package app.kalil.ui.today

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.ui.SpatialFrames
import app.kalil.ui.components.KalilScaffold
import app.kalil.ui.navigation.TopLevelDestination
import app.kalil.ui.settings.WhatsNewDialog
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 014 T692 (FR-V51, D12-01, A-11; qa-flows F78 U1/U2; ux §15): the „הראה לי“ walk in the frame — three steps with the
 * 1.9.0 tips' words at their anchors (Today's Food part, the „אוכל“ nav item, a demo change bar above the pill),
 * „הבא“ and „הבנתי“ on each step, back ends it at any step, TalkBack reads only the walk while it shows and reaches
 * each anchor after its card, and under reduce motion nothing moves. T686 (owner #8): What's new offers it; About
 * does not.
 * SC-V9 (writes nothing) is proved in the real app by [T692WalkWritesNothingAppTest].
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T692WalkTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val ctx get() = compose.activity

    private fun s(id: Int) = ctx.getString(id)

    private val walk = WalkState()
    private var ended = 0

    /** Today in the frame: a hero Food part (the anchor) under a „מה זז“ card wired as TodayRoute wires it. */
    @Composable
    private fun Frame() = KalilScaffold(selected = TopLevelDestination.TODAY, onSelect = {}, walk = walk) { padding ->
        Column(Modifier.padding(padding)) {
            WhatMovedCard(onDone = { ended++ }, onShowMe = { walk.start { ended++ } })
            Button(onClick = {}, modifier = Modifier.height(64.dp).then(walkAnchor(WalkAnchor.FOOD_PART))) {
                Text("Food part")
            }
            BasicText("Under the walk")
        }
    }

    private fun show() = compose.setContent { KalilTheme { Frame() } }

    private fun card() = compose.onNodeWithTag(WALK_CARD_TAG).fetchSemanticsNode().boundsInRoot

    private fun anchor(a: WalkAnchor) = compose.runOnIdle { walk.anchors.getValue(a) }

    @Test
    fun `F78_U1 FR-V51 A-11 Show me walks three steps at their anchors with the tips' words, then ends once`() {
        show()
        compose.onNodeWithText(s(R.string.moved_show)).performClick()
        // Step 1: Today's Food part, the card under it (the anchor is in the upper half).
        compose.onNodeWithText(s(R.string.coach_1)).assertExists()
        // The counter is read with the words, as one line („טיפ 1 מתוך 3: …“).
        compose.onNodeWithContentDescription(s(R.string.coach_step).format("1", "3") + ": " + s(R.string.coach_1))
            .assertExists()
        assertThat(card().top).isAtLeast(anchor(WalkAnchor.FOOD_PART).bottom)
        compose.onNodeWithText(s(R.string.coach_next_tip)).performClick()
        // Step 2: the „אוכל“ nav item, the card above it.
        compose.onNodeWithText(s(R.string.coach_2)).assertExists()
        assertThat(card().bottom).isAtMost(anchor(WalkAnchor.FOOD_NAV).top)
        compose.onNodeWithText(s(R.string.coach_next_tip)).performClick()
        // Step 3: a demo change bar just above the pill, the card above the bar; only „הבנתי“ is left.
        compose.onNodeWithText(s(R.string.coach_3)).assertExists()
        compose.onNodeWithText(s(R.string.walk_demo_bar)).assertExists()
        val bar = anchor(WalkAnchor.DEMO_BAR)
        assertThat(bar.bottom).isAtMost(anchor(WalkAnchor.NAV_PILL).top)
        assertThat(card().bottom).isAtMost(bar.top)
        compose.onNodeWithText(s(R.string.coach_next_tip)).assertDoesNotExist()
        compose.onNodeWithTag(WALK_END_TAG).assertDoesNotExist()
        compose.onNodeWithText(s(R.string.coach_done)).performClick()
        compose.onNodeWithTag(WALK_TAG).assertDoesNotExist()
        compose.onNodeWithText(s(R.string.walk_demo_bar)).assertDoesNotExist()
        assertThat(ended).isEqualTo(1)
    }

    @Test
    fun `FR-V51 the end button on a step and back on another both end the walk at once`() {
        show()
        compose.runOnIdle { walk.start { ended++ } }
        compose.onNodeWithTag(WALK_END_TAG).performClick()
        compose.onNodeWithTag(WALK_TAG).assertDoesNotExist()
        assertThat(ended).isEqualTo(1)
        compose.runOnIdle { walk.start { ended++ } }
        compose.onNodeWithText(s(R.string.coach_next_tip)).performClick()
        compose.onNodeWithText(s(R.string.coach_2)).assertExists()
        compose.runOnIdle { ctx.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag(WALK_TAG).assertDoesNotExist()
        assertThat(ended).isEqualTo(2)
        assertThat(walk.step).isEqualTo(0)
    }

    @Test
    fun `F78_U2 SC-V9 TalkBack reads only the walk - the card announced, then its anchor`() {
        show()
        compose.onNodeWithText("Under the walk").assertExists()
        compose.runOnIdle { walk.start() }
        // The frame under the walk is out of the tree while it shows (modal), so every swipe stays in the walk.
        compose.onNodeWithText("Under the walk").assertDoesNotExist()
        compose.onNodeWithText(s(R.string.moved_title)).assertDoesNotExist()
        val announced = s(R.string.coach_step).format("1", "3") + ": " + s(R.string.coach_1)
        compose.onNode(hasContentDescription(announced))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        // The anchor is the next node: it covers the Food part and says what it is.
        val proxy = compose.onNodeWithContentDescription(s(R.string.area_quick_add_cd)).fetchSemanticsNode()
        val food = anchor(WalkAnchor.FOOD_PART)
        assertThat(proxy.boundsInRoot.top).isWithin(1f).of(food.top)
        assertThat(proxy.boundsInRoot.bottom).isWithin(1f).of(food.bottom)
        assertThat(proxy.config[SemanticsProperties.TraversalIndex])
            .isGreaterThan(
                compose.onNodeWithTag(WALK_CARD_TAG).fetchSemanticsNode().config[SemanticsProperties.TraversalIndex],
            )
        compose.onNodeWithText(s(R.string.coach_next_tip)).performClick()
        compose.onNodeWithContentDescription(s(R.string.nav_food)).assertExists()
        compose.onNodeWithText(s(R.string.coach_next_tip)).performClick()
        compose.onNodeWithTag(WALK_END_TAG).assertDoesNotExist()
        compose.onNodeWithText(s(R.string.coach_done)).performClick()
        compose.onNodeWithText("Under the walk").assertExists() // the frame comes back
    }

    @Test
    fun `FR-V51 A-11 alone (no frame) Show me keeps the in-place tips`() {
        compose.setContent { KalilTheme { WhatMovedCard(onDone = { ended++ }) } }
        compose.onNodeWithText(s(R.string.moved_show)).performClick()
        compose.onNodeWithText(s(R.string.coach_1)).assertExists()
        compose.onNodeWithTag(WALK_TAG).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FR-V51 Hebrew at 200 percent - the words, the demo bar, 48 dp buttons on the screen`() {
        show()
        compose.onNodeWithText("הראה לי").performClick()
        compose.onNodeWithText(s(R.string.coach_next_tip)).performClick()
        compose.onNodeWithText(s(R.string.coach_next_tip)).performClick()
        compose.onNodeWithText("לדוגמה: נוסף יוגורט · בטל").assertExists()
        val done = compose.onNodeWithText("הבנתי").fetchSemanticsNode().boundsInRoot
        val root = compose.onNodeWithTag(WALK_TAG).fetchSemanticsNode().boundsInRoot
        assertThat(done.height).isAtLeast(48f * ctx.resources.displayMetrics.density - 1f)
        assertThat(done.top).isAtLeast(root.top)
        assertThat(done.bottom).isAtMost(root.bottom)
    }

    @Test
    fun `SC-V3 reduce motion - the cards just appear, nothing moves`() {
        val frames = SpatialFrames(compose)
        frames.show { Frame() }
        frames.assertNoSpatialFrames { walk.start() }
        frames.assertNoSpatialFrames { walk.next() }
        frames.assertNoSpatialFrames { walk.next() }
    }

    @Test
    fun `T686 owner #8 What's new after an update offers the walk - About shows the notes alone`() {
        var walked = 0
        compose.setContent { KalilTheme { WhatsNewDialog(onDismiss = {}, onWalk = { walked++ }) } }
        compose.onNodeWithText("always logs for today", substring = true).assertExists()
        compose.onNodeWithText(s(R.string.whats_new_walk)).performClick()
        assertThat(walked).isEqualTo(1)
    }

    @Test
    fun `T686 Settings About's What's new has no walk offer`() {
        compose.setContent { KalilTheme { WhatsNewDialog(onDismiss = {}) } }
        compose.onNodeWithText("average after the first week", substring = true).assertExists()
        compose.onNodeWithText(s(R.string.whats_new_walk)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `T686 Hebrew - the three lines and the offer`() {
        compose.setContent { KalilTheme { WhatsNewDialog(onDismiss = {}, onWalk = {}) } }
        compose.onNodeWithText("• ה־+ תמיד רושם להיום, מכל לשונית.").assertExists()
        compose.onNodeWithText("להראות לך איפה הכל?").assertExists()
    }
}
