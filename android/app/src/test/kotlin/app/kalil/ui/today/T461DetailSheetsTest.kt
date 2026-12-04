package app.kalil.ui.today

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.screenshot.MovementSamples
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T461 (DR-31, Goldfish #7/#17) regression-first: a tile body opens its "today + 7 days" sheet; the sheet's primary
 * action keeps the tap the tile had in 1.4.0 (weight → Progress, workouts → log, micro → +1). These fail on 1.4.0.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T461DetailSheetsTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private var weight = 0
    private var movementOpened = 0
    private var captured: CaptureMethod? = null

    private fun show(movement: app.kalil.ui.movement.MovementUi = MovementSamples.week) = compose.setContent {
        KalilTheme {
            TodayScreen(
                TodaySamples.lunchtime,
                {},
                movement = movement,
                onCapture = { m, _ -> captured = m },
                onOpenWeight = { weight++ },
                onOpenMovement = { movementOpened++ },
            )
        }
    }

    /** Taps an area card's body (its spoken title + summary, not its pill). */
    private fun tapCard(label: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription(label, substring = true))
        compose.onNode(hasContentDescription(label, substring = true) and hasClickAction()).performClick()
    }

    // 011 T611 (FR-H01, ux §2.2): the 1.8 tiles and their 7-day sheets left home. A card opens its area — the week is
    // there (the Weight area's chart, the Movement area's workouts and steps); the sheets below stay as components.

    @Test
    fun `T461 T611 the Weight card opens the Weight area in 1 tap, no sheet`() {
        show()
        tapCard("Weight, ")
        assertThat(weight).isEqualTo(1)
        compose.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `T461 T611 the Movement card opens its area, its pill still logs a workout`() {
        show()
        tapCard("Movement, ")
        assertThat(movementOpened).isEqualTo(1)
        compose.onNode(hasText("+ Workout") and hasClickAction()).performScrollTo().performClick()
        assertThat(captured).isEqualTo(CaptureMethod.WORKOUT)
    }

    @Test
    fun `T461 T611 TalkBack - a card says what it is, its summary and that it opens the area`() {
        show()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("Weight, ", substring = true))
        compose.onNode(hasContentDescription("Opens Weight", substring = true) and hasClickAction()).assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `T461 T611 Hebrew RTL - the Weight card speaks Hebrew and opens the area`() {
        show()
        tapCard("משקל, ")
        compose.onNode(hasContentDescription("פותח את משקל", substring = true)).assertExists()
        assertThat(weight).isEqualTo(1)
    }

    @Test
    fun `T461 T611 at 200 percent text the workout pill is reachable`() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        try {
            show(TileSheetSamples.movement)
            compose.onNode(
                hasText("+ Workout") and hasClickAction(),
            ).performScrollTo().assertIsDisplayed().performClick()
            assertThat(captured).isEqualTo(CaptureMethod.WORKOUT)
        } finally {
            org.robolectric.RuntimeEnvironment.setFontScale(1f)
        }
    }

    @Test
    fun `T461 the weight sheet reads its 7 weigh-ins, gaps as none`() {
        compose.setContent {
            KalilTheme {
                TileSheetContent(TileSheet.WEIGHT, TileSheetSamples.today, TileSheetSamples.movement)
            }
        }
        compose.onNodeWithContentDescription(
            "Weight in the last 7 days, oldest first: 93, none, 92.8, 92.9, none, 92.5, 92.4 kg",
        ).assertExists()
        compose.onNodeWithText("Open weight chart").assertIsDisplayed()
        compose.onNodeWithText("Log weight").assertIsDisplayed()
    }

    @Test
    fun `T461 Today keeps the last weigh-in of each of the 7 days`() {
        val rig = TodayRig(tmp.newFolder())
        try {
            val weights = app.kalil.data.repo.WeightRepository(rig.t.db.weightEntryDao(), rig.t.dayClock)
            runBlocking {
                weights.logForDay("2026-11-04", 93.0)
                weights.logForDay("2026-11-07", 92.6)
                weights.logForDay("2026-11-07", 92.4) // fixed later the same day: the last one counts
                weights.logForDay("2026-10-30", 95.0) // outside the week
            }
            var week: List<Double?> = emptyList()
            compose.setContent {
                val s by rig.vm.state.collectAsStateWithLifecycle()
                week = s.weightWeek
            }
            val expected = listOf(null, null, null, 93.0, null, null, 92.4)
            compose.eventually { week == expected }
            assertThat(week).containsExactly(*expected.toTypedArray()).inOrder()
        } finally {
            rig.close()
        }
    }

    @Test
    fun `V1-11 on an earlier day the weight week still ends today, like the movement weeks`() {
        val rig = TodayRig(tmp.newFolder())
        try {
            val weights = app.kalil.data.repo.WeightRepository(rig.t.db.weightEntryDao(), rig.t.dayClock)
            runBlocking {
                weights.logForDay("2026-11-04", 93.0)
                weights.logForDay("2026-11-07", 92.4)
            }
            var week: List<Double?> = emptyList()
            var day = ""
            compose.setContent {
                val s by rig.vm.state.collectAsStateWithLifecycle()
                week = s.weightWeek
                day = s.day
            }
            val expected = listOf(null, null, null, 93.0, null, null, 92.4)
            compose.eventually { week == expected }
            val today = day
            rig.vm.previousDay()
            compose.eventually { day.isNotEmpty() && day != today }
            compose.waitForIdle()
            assertThat(week).containsExactly(*expected.toTypedArray()).inOrder()
        } finally {
            rig.close()
        }
    }
}
