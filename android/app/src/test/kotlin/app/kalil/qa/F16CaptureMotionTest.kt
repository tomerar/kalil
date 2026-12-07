package app.kalil.qa

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.screenshot.MovementSamples
import app.kalil.ui.add.ReviewPhase
import app.kalil.ui.add.ReviewProposalScreen
import app.kalil.ui.add.ReviewUiState
import app.kalil.ui.components.ConfirmMorphButton
import app.kalil.ui.haptics.KalilHaptics
import app.kalil.ui.haptics.LocalKalilHaptics
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import android.view.HapticFeedbackConstants as H

/** F16 (002 US-D4/US-D5): capture continuity, haptics on commit, rapid water taps, cancelled back. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F16CaptureMotionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val played = mutableListOf<Int>()
    private val haptics = KalilHaptics(sdk = 35, clock = { System.nanoTime() / 1_000_000 }) {
        played += it
        true
    }

    @Test
    fun `F16_G1 F16_U1 one tap on the main button lists every way to log, labelled (003 FR-E09)`() {
        // 014 T664 (D-109): the main button is the frame's; Food alone hosts it through the frame's FAB.
        compose.setContent {
            KalilTheme { app.kalil.ui.FabFrame { app.kalil.ui.food.FoodDayScreen(TodaySamples.lunchtime) } }
        }
        compose.onNodeWithContentDescription("Log something").performTouchInput { click() }
        listOf(
            "Snap in Claude",
            "Paste", // 007 T526: the split row's trailing part (TalkBack: "Paste from Claude")
            "Add food",
            "Barcode",
            "Manual entry",
            "snack",
            "Drinks", // FT-01: "+" › Drinks opens the drinks sheet
            "Weight",
            "Workout",
        ).forEach {
            compose.onAllNodesWithText(it, substring = true, useUnmergedTree = true).onFirst().assertExists()
        }
    }

    @Test
    fun `F16_G2 Confirm plays exactly one CONFIRM at commit`() {
        var confirmed by mutableStateOf(false)
        var done = 0
        compose.setContent {
            CompositionLocalProvider(LocalKalilHaptics provides haptics) {
                KalilTheme {
                    ConfirmMorphButton("Save", confirmed, onClick = { confirmed = true }, onFinished = { done++ })
                }
            }
        }
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(5_000) { done == 1 }
        assertThat(played.count { it == H.CONFIRM }).isEqualTo(1)
    }

    @Test
    fun `F16_B1 analysis failed - Confirm stays disabled, the manual path is offered, no haptic`() {
        compose.setContent {
            CompositionLocalProvider(LocalKalilHaptics provides haptics) {
                KalilTheme {
                    ReviewProposalScreen(ReviewUiState(phase = ReviewPhase.NEEDS_DETAILS), {
                    }, { _, _ -> }, {}, {}, {}, {}, {})
                }
            }
        }
        compose.onNodeWithText("Confirm", substring = true).assertIsNotEnabled()
        compose.onNodeWithText("Enter manually", substring = true).assertIsDisplayed()
        assertThat(played).isEmpty()
    }

    @Test
    fun `F16_M1 after logging dinner Food scrolls to it`() {
        val dinner = TodaySamples.lunchtime.meals.last()
        val entry = app.kalil.ui.today.EntryUi(
            "d1",
            "Lentil soup",
            380,
            20,
            50,
            8,
            null,
            app.kalil.ui.components.EntryBadge.NONE,
        )
        val state = TodaySamples.lunchtime.copy(
            meals =
                TodaySamples.lunchtime.meals.dropLast(1) +
                    dinner.copy(state = app.kalil.core.today.SlotState.LOGGED, entries = listOf(entry)),
        )
        compose.setContent {
            KalilTheme { app.kalil.ui.food.FoodDayScreen(state, focusEntryId = "d1") }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Lentil soup", substring = true).assertIsDisplayed()
    }

    @Test
    fun `F16_E1 ten rapid +250 taps - ten logs, ten ticks, none lost`() {
        var logs = 0
        compose.setContent {
            CompositionLocalProvider(LocalKalilHaptics provides haptics) {
                KalilTheme {
                    TodayScreen(TodaySamples.lunchtime, {}, movement = MovementSamples.week, onAddWater = { logs++ })
                }
            }
        }
        val plus = compose.onAllNodesWithText("+250", substring = true).onFirst()
        repeat(10) { plus.performClick() }
        compose.waitForIdle()
        assertThat(logs).isEqualTo(10)
        assertThat(played.count { it == H.SEGMENT_TICK }).isEqualTo(10)
    }

    @Test
    fun `F16_E2 a back gesture cancelled midway changes nothing`() {
        var backs = 0
        compose.setContent {
            KalilTheme {
                androidx.activity.compose.BackHandler { backs++ }
                androidx.compose.material3.Text("Draft: 150 g")
            }
        }
        val dispatcher = compose.activity.onBackPressedDispatcher
        compose.runOnIdle {
            dispatcher.dispatchOnBackStarted(BackEventCompat(10f, 400f, 0.1f, BackEventCompat.EDGE_LEFT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(80f, 400f, 0.5f, BackEventCompat.EDGE_LEFT))
            dispatcher.dispatchOnBackCancelled()
        }
        compose.onNodeWithText("Draft: 150 g").assertIsDisplayed()
        assertThat(backs).isEqualTo(0)
    }
}
