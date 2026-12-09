package app.kalil.ui.progress

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.trend.WeightPoint
import app.kalil.core.trend.WeightTrend
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 005 T479 (US-P6, FR-P07, A-3, G-08, G-09): Progress keeps its two links in an "עוד" section of rows that look and act
 * like buttons, and the summary cards say short, true things.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T479ProgressMoreTest {
    @get:Rule val compose = createComposeRule()

    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    private fun show(state: ProgressUiState = ProgressSamples.sample, onWeighIns: () -> Unit = {}) =
        compose.setContent { KalilTheme { ProgressScreen(state, {}, {}, onWeighIns = onWeighIns) } }

    @Test
    fun `F32_G1 F32_U1 a More section - two labelled rows that are buttons, at least 48 dp`() {
        var weighIns = 0
        show(onWeighIns = { weighIns++ })
        compose.onNode(hasText("More") and isHeading()).performScrollTo().assertExists()
        listOf("All weigh-ins — fix or remove", "Past fasts").forEach {
            compose.onNodeWithText(it).performScrollTo()
                .assertHasClickAction()
                .assert(button)
                .assertHeightIsAtLeast(48.dp)
        }
        compose.onNodeWithText("All weigh-ins — fix or remove").performClick()
        assertThat(weighIns).isEqualTo(1)
    }

    /**
     * The tiles' tops: the trend tile, the 7-day tile and the 30-day tile (merged tile nodes). 015 FR-D01 (on
     * purpose): the chart is 50 dp taller; at 200 % the tiles start below the fold, so it scrolls to them first.
     */
    private fun tileTops(): List<Float> = listOf("ממוצע ללא תנודות", "7 ימים", "30 ימים").also {
        compose.onNode(androidx.compose.ui.test.hasScrollToKeyAction()).performScrollToKey("summary")
    }.map {
        compose.onNode(hasText(it)).getUnclippedBoundsInRoot().top.value
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F32_E1 015 FR-D21 at 100 percent the tiles sit two by two - trend and 7 days, then 30 days and pace`() {
        show()
        val (trend, week, month) = tileTops()
        assertThat(week).isEqualTo(trend)
        assertThat(month).isGreaterThan(trend)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F32_E1 at 200 percent the cards stack, so no card text wraps to 3-5 lines`() {
        show()
        val tops = tileTops()
        assertThat(tops).isInStrictOrder()
    }

    @Test
    fun `F32_E1 A-3 14 days of weigh-ins leave the 30-day change empty, 31 days fill it`() {
        fun days(n: Int) = (0 until n).map {
            WeightPoint(
                LocalDate.of(2026, 10, 1).plusDays(it.toLong()),
                90.0 - it * 0.1,
            )
        }
        assertThat(WeightTrend.change(WeightTrend.compute(days(14)), 30)).isNull()
        assertThat(WeightTrend.change(WeightTrend.compute(days(31)), 30)).isNotNull()
    }

    @Test
    fun `F32_E1 no weigh-ins - the weigh-ins row is hidden, Past fasts stays`() {
        show(ProgressUiState(loading = false))
        compose.onNodeWithText("All weigh-ins — fix or remove").assertDoesNotExist()
        compose.onNodeWithText("Past fasts").performScrollTo().assert(button)
    }

    @Test
    fun `F32_R1 back from weigh-ins after an edit - the new value shows and the More rows stay`() {
        var state by mutableStateOf(ProgressSamples.sample)
        compose.setContent { KalilTheme { ProgressScreen(state, {}, {}) } }
        state = state.copy(latestTrendKg = 91.2)
        compose.onNodeWithText("91.2", substring = true).assertExists()
        compose.onNodeWithText("Past fasts").performScrollTo().assert(button)
        compose.onNodeWithText("All weigh-ins — fix or remove").performScrollTo().assert(button)
    }

    /** The "Past fasts" row's top once the list is scrolled to it; the screen's title is then off-screen. */
    private fun scrolledToPastFasts(): Float {
        // The row is below the lazily composed part on a short screen: scroll the list to it.
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
            .performScrollToNode(hasText("Past fasts"))
        compose.waitForIdle()
        // Precondition: the list really scrolled (a reset to the top would bring the title back).
        assertThat(compose.onAllNodes(hasText("Progress") and isHeading()).fetchSemanticsNodes()).isEmpty()
        return compose.onNodeWithText("Past fasts").getUnclippedBoundsInRoot().top.value
    }

    private fun closeSheetWithBack() {
        compose.onNodeWithText("Your fasts").assertExists()
        Espresso.pressBack() // Back: the sheet's dismiss
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Your fasts")).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    @Config(qualifiers = "w411dp-h480dp-xxhdpi") // a short screen: "Past fasts" is below the fold
    fun `F32_I1 back from Past fasts - Progress keeps its scroll position`() {
        show()
        val before = scrolledToPastFasts()
        compose.onNodeWithText("Past fasts").performClick()
        closeSheetWithBack()
        assertThat(compose.onAllNodes(hasText("Progress") and isHeading()).fetchSemanticsNodes()).isEmpty()
        assertThat(compose.onNodeWithText("Past fasts").getUnclippedBoundsInRoot().top.value).isEqualTo(before)
    }

    @Test
    @Config(qualifiers = "w411dp-h480dp-xxhdpi") // a short screen: "Past fasts" is below the fold
    fun `F32_I1 recreated while Past fasts is open - the sheet and the scroll position come back`() {
        val restore = StateRestorationTester(compose)
        restore.setContent { KalilTheme { ProgressScreen(ProgressSamples.sample, {}, {}) } }
        val before = scrolledToPastFasts()
        compose.onNodeWithText("Past fasts").performClick()
        restore.emulateSavedInstanceStateRestore()
        closeSheetWithBack()
        assertThat(compose.onNodeWithText("Past fasts").getUnclippedBoundsInRoot().top.value).isEqualTo(before)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F32_U1 Hebrew - the More section and the short labels`() {
        show()
        compose.onNode(hasText("עוד") and isHeading()).performScrollTo().assertExists()
        compose.onNodeWithText("צומות קודמים").performScrollTo().assert(button)
        compose.onNodeWithText("ממוצע ללא תנודות").assertExists()
        compose.onNodeWithText("אחרי חודש של שקילות").assertExists()
    }

    @Test
    fun `R2-09 English - the trend tile and the 30-day tile say their short labels`() {
        show()
        compose.onNodeWithText("Average, no daily swings").assertExists()
        compose.onNodeWithText("30 days").assertExists()
        compose.onNodeWithText("After a month of weigh-ins").assertExists()
    }
}
