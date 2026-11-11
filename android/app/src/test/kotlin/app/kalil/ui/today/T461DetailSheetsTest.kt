package app.kalil.ui.today

import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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

    private var progress = 0
    private var captured: CaptureMethod? = null
    private var micro = 0

    private fun show(movement: app.kalil.ui.movement.MovementUi = MovementSamples.week) = compose.setContent {
        KalilTheme {
            TodayScreen(
                TodaySamples.lunchtime,
                {},
                movement = movement,
                onMicroDone = { micro++ },
                onCapture = { m, _ -> captured = m },
                onOpenProgress = { progress++ },
            )
        }
    }

    /** Taps a tile's body (its spoken label + value, not its button). */
    private fun tapTile(label: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription(label, substring = true))
        compose.onNodeWithContentDescription(label, substring = true).performClick()
    }

    private fun sheetShown() = compose.onNode(isDialog()).assertExists()

    @Test
    fun `T461 weight tile body opens its 7-day sheet, its action still opens Progress`() {
        show()
        tapTile("Weight, ")
        assertThat(progress).isEqualTo(0)
        sheetShown()
        compose.onNodeWithText("Last 7 days").assertIsDisplayed()
        compose.onNodeWithText("Open weight chart").performScrollTo().performClick()
        assertThat(progress).isEqualTo(1) // tile → sheet → chart: 2 taps
    }

    @Test
    fun `T461 workouts tile body opens its 7-day sheet, its action still logs a workout`() {
        show()
        tapTile("Workouts this week, ")
        assertThat(captured).isNull()
        sheetShown()
        compose.onNodeWithText("Log workout").performScrollTo().performClick()
        assertThat(captured).isEqualTo(CaptureMethod.WORKOUT)
    }

    @Test
    fun `T461 micro tile body opens its 7-day sheet, its action still adds one`() {
        show()
        tapTile("Quick exercises, ")
        sheetShown()
        val plusOnes = compose.onAllNodesWithText("+1", substring = true).fetchSemanticsNodes().size
        assertThat(plusOnes).isAtLeast(2) // the tile's and the sheet's
        compose.onAllNodesWithText("+1", substring = true)[plusOnes - 1].performClick()
        assertThat(micro).isEqualTo(1)
    }

    @Test
    fun `T461 steps tile body opens its 7-day sheet when steps are on`() {
        show()
        tapTile("Steps, ")
        sheetShown()
        compose.onNodeWithText("Last 7 days").assertIsDisplayed()
    }

    @Test
    fun `T461 steps off - the steps tile opens no sheet`() {
        show(MovementSamples.week.copy(stepsOn = false))
        tapTile("Steps, ")
        compose.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `T461 micro target 0 - no quick-exercise tile and no sheet`() {
        show(MovementSamples.week.copy(microTarget = 0))
        compose.onNodeWithContentDescription("Quick exercises, ", substring = true).assertDoesNotExist()
        compose.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `T461 TalkBack hears what a tile tap does and reads the 7 values, a missing day is none`() {
        show(TileSheetSamples.movement)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("Steps, ", substring = true))
        val tile = compose.onNode(
            hasClickAction() and hasAnyDescendant(hasContentDescription("Steps, ", substring = true)),
        )
        assertThat(tile.fetchSemanticsNode().config[SemanticsActions.OnClick].label).isEqualTo("Show the last 7 days")
        tapTile("Steps, ")
        compose.onNodeWithContentDescription(
            "Steps in the last 7 days, oldest first: 7,400, 9,100, none, 8,300, 6,600, 10,200, 6,240",
            substring = true,
        ).assertExists()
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
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `T461 Hebrew RTL - the weight sheet opens and speaks Hebrew, its action opens Progress`() {
        compose.setContent {
            KalilTheme {
                TodayScreen(
                    TodaySamples.lunchtime.copy(weightWeek = TileSheetSamples.today.weightWeek),
                    {},
                    movement = TileSheetSamples.movement,
                    onOpenProgress = { progress++ },
                )
            }
        }
        tapTile("משקל, ")
        compose.onNodeWithContentDescription("משקל ב-7 הימים האחרונים, מהישן לחדש:", substring = true).assertExists()
        compose.onNodeWithText("פתח את גרף המשקל").performScrollTo().performClick()
        assertThat(progress).isEqualTo(1)
    }

    @Test
    fun `T461 at 200 percent text the workouts sheet action is reachable`() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        try {
            show(TileSheetSamples.movement)
            tapTile("Workouts this week, ")
            compose.onNodeWithText("Log workout").performScrollTo().assertIsDisplayed().performClick()
            assertThat(captured).isEqualTo(CaptureMethod.WORKOUT)
        } finally {
            org.robolectric.RuntimeEnvironment.setFontScale(1f)
        }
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
