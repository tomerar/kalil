package app.kalil.ui.claude

import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.components.CaptureFab
import app.kalil.ui.components.EntryRow
import app.kalil.ui.haptics.KalilHaptics
import app.kalil.ui.haptics.LocalKalilHaptics
import app.kalil.ui.haptics.TimePickerTicks
import app.kalil.ui.settings.AppearanceContent
import app.kalil.ui.settings.AppearanceUiState
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** T453 Claude feed polish: DR-03 focus card, DR-35 pull-to-refresh, DR-34 detail / true black / profile, DR-29. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T453ClaudeFeedPolishTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val played = mutableListOf<Int>()
    private val haptics = KalilHaptics(sdk = 35, clock = { System.nanoTime() / 1_000_000 }) {
        played += it
        true
    }

    private fun feed(state: ClaudeFeedUiState, actions: FeedActions = FeedActions()) = compose.setContent {
        KalilTheme { ClaudeFeedScreen(state, actions) }
    }

    @Test
    fun `DR03_focusCardShowsCoachNotes`() {
        feed(FeedSamples.full)
        compose.onNodeWithText("Claude's current focus").assertIsDisplayed()
        compose.onNodeWithText("Focus this week: protein at breakfast.", substring = true).assertIsDisplayed()
    }

    @Test
    fun `DR03_focusCardHiddenWhenEmpty`() {
        assertThat(ClaudeFeedViewModel.focusText(null)).isNull()
        assertThat(ClaudeFeedViewModel.focusText("  \n#  \n\n")).isNull()
        feed(FeedSamples.full.copy(focus = null))
        compose.onNodeWithTag(FOCUS_TAG).assertDoesNotExist()
    }

    @Test
    fun `DR03_focusTextIsPlain`() {
        val md = "# Focus this week\n\n- **Protein** at breakfast\n* _Water_ before lunch\n"
        assertThat(ClaudeFeedViewModel.focusText(md))
            .isEqualTo("Focus this week\n• Protein at breakfast\n• Water before lunch")
    }

    @Test
    fun `DR03_focusCardExpands`() {
        feed(FeedSamples.full.copy(focus = (1..10).joinToString("\n") { "Line $it of the plan" }))
        compose.onNodeWithText("Show more").performClick()
        compose.onNodeWithText("Show less").assertIsDisplayed()
        compose.onNodeWithText("Show less").performClick()
        compose.onNodeWithText("Show more").assertIsDisplayed()
    }

    @Test
    fun `DR35_pullToRefreshTriggersSync`() {
        var refreshed = 0
        feed(FeedSamples.full, FeedActions(onRefresh = { refreshed++ }))
        compose.onNodeWithTag(FOCUS_TAG).performTouchInput {
            swipeDown(startY = top, endY = top + PULL_PX, durationMillis = 600)
        }
        compose.waitForIdle()
        assertThat(refreshed).isEqualTo(1)
    }

    @Test
    fun `DR35_refreshIsAlsoAnAccessibilityAction`() {
        var refreshed = 0
        feed(FeedSamples.full.copy(days = emptyList(), pinned = emptyList()), FeedActions(onRefresh = { refreshed++ }))
        val node = compose.onNode(
            androidx.compose.ui.test.SemanticsMatcher("has refresh action") { node ->
                node.config.getOrElseNullable(SemanticsActions.CustomActions) { null }
                    ?.any { it.label == "Check for new messages" } == true
            },
        ).fetchSemanticsNode()
        compose.runOnUiThread {
            node.config[SemanticsActions.CustomActions].first { it.label == "Check for new messages" }.action()
        }
        assertThat(refreshed).isEqualTo(1)
    }

    @Test
    fun `DR34_cardOpensDetailAndBack`() {
        feed(FeedSamples.full)
        compose.onNodeWithText("Glass of water now").performClick()
        compose.onNodeWithText("Back to the feed").assertIsDisplayed()
        compose.onNodeWithText("Glass of water now").assertIsDisplayed()
        compose.onNodeWithText("Afternoon snacks").assertDoesNotExist()
        compose.onNodeWithText("Back to the feed").performClick()
        compose.onNodeWithTag(FOCUS_TAG).assertExists()
        compose.onNodeWithText("Back to the feed").assertDoesNotExist()
    }

    @Test
    fun `DR34_trueBlackToggleRemoved`() {
        compose.setContent {
            KalilTheme { AppearanceContent(AppearanceUiState(), dark = true, { _, _ -> }, {}, {}, {}) }
        }
        compose.onNodeWithText("True black", substring = true).assertDoesNotExist()
        // Old backups still carry the field: it decodes and is simply not used.
        val old = kotlinx.serialization.json.Json.decodeFromString(
            app.kalil.data.settings.PortableSettings.serializer(),
            """{"theme":"DARK","trueBlack":true}""",
        )
        assertThat(old.theme).isEqualTo("DARK")
    }

    @Test
    fun `DR34_baselineProfileShipped`() {
        val rules = File("src/main/baseline-prof.txt").readLines().filterNot { it.isBlank() || it.startsWith("#") }
        assertThat(rules).contains("HSPLapp/kalil/MainActivity;->**(**)**")
        assertThat(rules).contains("HSPLapp/kalil/ui/today/**;->**(**)**")
        assertThat(rules).contains("HSPLapp/kalil/ui/diary/**;->**(**)**")
        rules.forEach { assertThat(it).matches("^(H?S?P?L)[A-Za-z0-9_/$*]+;(->.+)?$") }
    }

    @Test
    fun `DR29_fabLongPressPlaysLongPress`() {
        var camera = 0
        compose.setContent {
            CompositionLocalProvider(LocalKalilHaptics provides haptics) {
                KalilTheme { CaptureFab(false, {}, onCamera = { camera++ }, actions = emptyList()) }
            }
        }
        compose.onNodeWithContentDescription("Log something").performTouchInput { longClick() }
        assertThat(camera).isEqualTo(1)
        assertThat(played).containsExactly(HapticFeedbackConstants.LONG_PRESS)
    }

    @Test
    fun `DR29_swipeDeletePlaysGestureEnd`() {
        var deleted = 0
        compose.setContent {
            CompositionLocalProvider(LocalKalilHaptics provides haptics) {
                KalilTheme { EntryRow("Toast", 120, 4, 20, 2, onDelete = { deleted++ }) }
            }
        }
        compose.onNodeWithText("Toast").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertThat(deleted).isEqualTo(1)
        assertThat(played).containsExactly(HapticFeedbackConstants.GESTURE_END)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun `DR29_timePickerTicks`() {
        compose.setContent {
            CompositionLocalProvider(LocalKalilHaptics provides haptics) {
                val state = rememberTimePickerState(initialHour = 8, initialMinute = 0, is24Hour = true)
                TimePickerTicks(state)
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(10)
                    state.hour = 9
                    kotlinx.coroutines.delay(10)
                    state.minute = 30
                }
            }
        }
        compose.mainClock.advanceTimeBy(100)
        compose.waitForIdle()
        assertThat(played).containsExactly(HapticFeedbackConstants.CLOCK_TICK, HapticFeedbackConstants.CLOCK_TICK)
    }
}

private const val PULL_PX = 1_500f
