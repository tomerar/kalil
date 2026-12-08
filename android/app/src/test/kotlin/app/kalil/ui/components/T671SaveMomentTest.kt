package app.kalil.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.brand.BubbleEvent
import app.kalil.core.brand.BubbleMoods
import app.kalil.core.brand.SaveMomentEffects
import app.kalil.core.brand.SaveMoments
import app.kalil.core.model.MealSlot
import app.kalil.ui.SpatialFrames
import app.kalil.ui.add.MealTray
import app.kalil.ui.add.TrayActions
import app.kalil.ui.add.TrayUi
import app.kalil.ui.haptics.KalilHaptics
import app.kalil.ui.haptics.LocalKalilHaptics
import app.kalil.ui.navigation.TopLevelDestination
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import app.kalil.core.food.MealTray as CoreTray

/**
 * 014 T671 (FR-V40, FR-V13, D-105, A-5; qa-flows F80 G2, G3, E1): the save moment on screen — the FAB's „+“ → ✓ and
 * the header bubble's hop (NICE_JOB for 1.8 s; CLOSED after a closed day; the hop only for a fast), held in Add and
 * played once on return, one CONFIRM per save, and under reduce motion only the change bar.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T671SaveMomentTest {
    @get:Rule val compose = createComposeRule()

    private val moment = SaveMomentController()

    /** A tab in the frame: its „+“, the header with Today's companion bubble, a change bar. */
    @Composable
    private fun Tab() = KalilScaffold(
        selected = TopLevelDestination.TODAY,
        onSelect = {},
        saveMoment = moment,
        changeBar = { BasicText("Saved: yogurt", Modifier.testTag(BAR)) },
    ) { padding ->
        FrameFab(TopLevelDestination.TODAY) { _, _ -> }
        Column(Modifier.padding(padding)) { ScreenHeader("Good afternoon", tabBubble(BubbleKind.FOOD)) }
    }

    private fun kinds() = compose.onAllNodes(SemanticsMatcher.keyIsDefined(BubbleKindKey), true)
        .fetchSemanticsNodes().map { it.config[BubbleKindKey] }

    private fun fab(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)

    private fun step(millis: Long = 32) {
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    private fun showTab() {
        compose.mainClock.autoAdvance = false
        compose.setContent { KalilTheme { Tab() } }
        step()
    }

    @Test
    fun `F80_G2 a logging save - the FAB turns to a check and the bubble hops as NICE_JOB for 1_8 s, then back`() {
        showTab()
        assertThat(kinds()).containsExactly(BubbleKind.FOOD)
        fab(FAB_PLUS_TAG).assertExists()
        compose.runOnIdle { moment.fire(SaveMoments.LOGGED) }
        step()
        assertThat(kinds()).containsExactly(BubbleKind.NICE_JOB)
        fab(FAB_CHECK_TAG).assertExists()
        step(BubbleMoods.HOP_MILLIS - 200)
        assertThat(kinds()).containsExactly(BubbleKind.NICE_JOB)
        step(400)
        assertThat(kinds()).containsExactly(BubbleKind.FOOD)
        fab(FAB_PLUS_TAG).assertExists()
        compose.onNodeWithTag(BAR).assertIsDisplayed() // the change bar is the frame's, untouched
    }

    @Test
    fun `F80_G2 close day - CLOSED, no check on the FAB - and A-5 a fast start - the hop only`() {
        showTab()
        compose.runOnIdle { moment.fire(SaveMoments.CLOSED) }
        step()
        assertThat(kinds()).containsExactly(BubbleKind.CLOSED)
        fab(FAB_PLUS_TAG).assertExists()
        step(BubbleMoods.HOP_MILLIS + 100)
        compose.runOnIdle { moment.fast() }
        step()
        assertThat(kinds()).containsExactly(BubbleKind.NICE_JOB)
        fab(FAB_PLUS_TAG).assertExists()
    }

    @Test
    fun `F78_M1 SC-V5 the same save plays the same moment - the bubble's event carries no value`() {
        // BubbleEvent.Saved is an object: there is nothing to pass a number with.
        assertThat(SaveMoments.LOGGED.bubble).isSameInstanceAs(BubbleEvent.Saved)
        val fields = BubbleEvent.Saved::class.java.declaredFields
        assertThat(fields.filterNot { java.lang.reflect.Modifier.isStatic(it.modifiers) }).isEmpty()
    }

    @Test
    fun `FR-V40 inside Add - saves wait, and the hop plays once when the flow returns (no FAB check)`() {
        moment.holdForAdd(true)
        moment.fire(SaveMoments.LOGGED)
        moment.fire(SaveMoments.LOGGED)
        assertThat(moment.current).isNull()
        moment.holdForAdd(false)
        val back = moment.current!!
        assertThat(back.effects).isEqualTo(SaveMomentEffects(fab = false, bubble = BubbleEvent.Saved))
        moment.holdForAdd(false) // leaving again plays nothing more
        assertThat(moment.current).isSameInstanceAs(back)
        moment.holdForAdd(true)
        moment.holdForAdd(false) // Add opened and closed with no save: no hop
        assertThat(moment.current).isSameInstanceAs(back)
    }

    @Test
    fun `F80_E1 F84_G1 SC-V3 reduce motion - no hop, no check, no spatial frame - only the change bar shows`() {
        val frames = SpatialFrames(compose)
        frames.show { Tab() }
        frames.assertNoSpatialFrames(BubbleMoods.HOP_MILLIS) { moment.fire(SaveMoments.LOGGED) }
        assertThat(kinds()).containsExactly(BubbleKind.FOOD)
        fab(FAB_PLUS_TAG).assertExists()
        compose.onNodeWithTag(BAR).assertIsDisplayed()
    }

    /** T687 F84 M1: reduce motion on and the phone's haptics off — no frame, no haptic, the change bar still shows. */
    @Test
    fun `F84_M1 reduce motion and haptics off - no spatial frame, no haptic, the change bar still shows`() {
        val played = mutableListOf<Int>()
        // The system's haptics switch off: View.performHapticFeedback plays nothing and says false. Record every ask.
        val haptics = KalilHaptics(sdk = 35, clock = { 0L }) { played.add(it).let { false } }
        val frames = SpatialFrames(compose)
        frames.show { CompositionLocalProvider(LocalKalilHaptics provides haptics) { Tab() } }
        frames.assertNoSpatialFrames(BubbleMoods.HOP_MILLIS) { moment.fire(SaveMoments.LOGGED) }
        assertThat(played).isEmpty()
        assertThat(kinds()).containsExactly(BubbleKind.FOOD)
        compose.onNodeWithTag(BAR).assertIsDisplayed()
    }

    @Test
    fun `F80_E1 the helper sees the moment move without reduce motion`() {
        val frames = SpatialFrames(compose)
        frames.show(reduce = false) { Tab() }
        val r = frames.record(600) { moment.fire(SaveMoments.LOGGED) }
        assertThat(r.moved).isNotEmpty()
    }

    @Test
    fun `F80_G3 one CONFIRM per save - the save moment adds no haptic`() {
        val played = mutableListOf<Int>()
        var now = 0L
        val haptics = KalilHaptics(sdk = 35, clock = { now }) { played.add(it) }
        var confirmed by mutableStateOf(false)
        compose.setContent {
            CompositionLocalProvider(LocalKalilHaptics provides haptics) {
                KalilTheme {
                    Column {
                        Tab()
                        ConfirmMorphButton("Save", confirmed, onClick = {}, onFinished = {})
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.runOnIdle {
            confirmed = true // the save's own CONFIRM…
            moment.fire(SaveMoments.LOGGED) // …and its moment
            now += 2_000
        }
        compose.waitForIdle()
        assertThat(played.count { it == HapticFeedbackConstants.CONFIRM }).isEqualTo(1)
    }

    @Test
    fun `FR-V40 inside Add the row check turns in and the tray count pulses - neither under reduce motion`() {
        var count by mutableStateOf(1)
        var checked by mutableStateOf(false)
        val frames = SpatialFrames(compose)
        frames.show {
            Column {
                Box(Modifier.size(24.dp).checkTurn(checked).testTag("row-check"))
                MealTray(tray(count), TrayActions())
            }
        }
        frames.assertNoSpatialFrames {
            count = 2
            checked = true
        }
        compose.onNodeWithText("Lunch", substring = true).assertExists()
    }

    @Test
    fun `FR-V40 the check turn and the tray pulse move without reduce motion`() {
        var count by mutableStateOf(1)
        var checked by mutableStateOf(false)
        val frames = SpatialFrames(compose)
        frames.show(reduce = false) {
            Column {
                Box(Modifier.size(24.dp).checkTurn(checked).testTag("row-check"))
                MealTray(tray(count), TrayActions())
            }
        }
        val r = frames.record(600) {
            count = 2
            checked = true
        }
        assertThat(r.moved).contains("row-check")
        assertThat(r.moved.size).isAtLeast(2)
    }

    private fun tray(count: Int) = TrayUi(
        items = List(count) { CoreTray.Item("e$it", "Yogurt $it", 150.0) },
        summary = CoreTray.Summary(count, 150 * count),
        slot = MealSlot.LUNCH,
    )

    private companion object {
        const val BAR = "bar"
    }
}
