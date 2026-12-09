package app.kalil.ui.progress

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MeasureSource
import app.kalil.core.target.GoalDate
import app.kalil.core.target.Mode
import app.kalil.core.trend.Pace
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.Locale

/**
 * 015 T709 (FR-D20…D23, A-1, A-3, A-4, A-30, G-17): Progress › Weight gets the pace (computed in `build()` from the
 * `TrendPoint`s), the projected date or why there is none, and the too-fast line — never in MAINTENANCE.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T709PaceTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 7)

    private fun w(day: LocalDate, kg: Double) =
        WeightEntryEntity("w$day", 0, 0, null, day.toString(), kg, MeasureSource.MANUAL)

    /** A weigh-in every day for [days] days ending today, losing [kgPerWeek] from [startKg] (the trend lags weeks). */
    private fun rows(days: Int, startKg: Double, kgPerWeek: Double) = (0 until days).map { i ->
        w(today.minusDays((days - 1 - i).toLong()), startKg + kgPerWeek / 7 * i)
    }

    @Test
    fun `FR-D20 FR-D22 three weeks of daily weigh-ins - a pace and a date, no too-fast line`() {
        val s = ProgressViewModel.build(rows(70, 90.0, -0.5), goalKg = 85.0, mode = Mode.LOSS, emptyList(), today)
        val pace = s.pace as Pace.Known
        assertThat(pace.kgPerWeek).isWithin(0.05).of(-0.5)
        assertThat(s.goalDate).isInstanceOf(GoalDate.OnDate::class.java)
        assertThat((s.goalDate as GoalDate.OnDate).day.dayOfWeek).isEqualTo(java.time.DayOfWeek.SUNDAY)
        assertThat(s.paceTooFast).isFalse()
    }

    @Test
    fun `FR-D21 FR-D22 three weigh-ins - no pace yet, the date says what is needed`() {
        val few = listOf(w(today.minusDays(4), 90.0), w(today.minusDays(2), 89.8), w(today, 89.7))
        val s = ProgressViewModel.build(few, 85.0, Mode.LOSS, emptyList(), today)
        assertThat(s.pace).isEqualTo(Pace.NotEnough(weighInsNeeded = 3, daysNeeded = 10))
        assertThat(s.goalDate).isEqualTo(GoalDate.NotEnough(3, 10))
    }

    @Test
    fun `FR-D23 A-4 faster than 1 percent a week in both windows - the line in LOSS, never in MAINTENANCE`() {
        val fast = rows(35, 80.0, -1.2) // 1.5 % a week of 80 kg
        assertThat(ProgressViewModel.build(fast, 70.0, Mode.LOSS, emptyList(), today).paceTooFast).isTrue()
        val maintenance = ProgressViewModel.build(fast, 70.0, Mode.MAINTENANCE, emptyList(), today)
        assertThat(maintenance.paceTooFast).isFalse()
        assertThat(maintenance.goalDate).isEqualTo(GoalDate.None)
        assertThat(maintenance.pace).isInstanceOf(Pace.Known::class.java) // the drift is still shown
    }

    @Test
    fun `FR-D22 every state has its line - None has none`() {
        var state by mutableStateOf(ProgressUiState(loading = false, today = today, goalKg = 78.0))
        compose.setContent { KalilTheme { GoalDateLines(state) } }
        val lines = mapOf(
            GoalDate.OnDate(LocalDate.of(2027, 3, 14), 14.0, false, 7.0, 0.5) to "around March 14, 2027",
            GoalDate.OnDate(LocalDate.of(2026, 12, 27), 3.0, false, 1.5, 0.5) to "around December 27",
            GoalDate.Far to "more than two years",
            GoalDate.NotDown to "isn't going down right now",
            GoalDate.NotEnough(2, 5) to "after 2 more weigh-ins",
            GoalDate.NotEnough(0, 1) to "after one more day of weigh-ins",
            GoalDate.Reached to "You're at your goal",
        )
        lines.forEach { (date, text) ->
            state = state.copy(goalDate = date)
            compose.waitForIdle()
            compose.onNodeWithText(text, substring = true).assertExists()
        }
        state = state.copy(goalDate = GoalDate.None)
        compose.waitForIdle()
        compose.onNodeWithTag(GOAL_DATE_TAG).assertDoesNotExist()
        state = state.copy(paceTooFast = true)
        compose.waitForIdle()
        compose.onNodeWithText("losing more than 1% a week", substring = true).assertExists()
    }

    @Test
    fun `FR-D21 A-3 the pace tile - signed kg a week, the share unsigned, or what is still needed`() {
        var pace by mutableStateOf<Pace?>(Pace.Known(-0.47, -0.52, 90.0, today))
        compose.setContent {
            KalilTheme {
                paceTile(pace).let {
                    androidx.compose.material3.Text(
                        plain(
                            it.value + " | " + it.detail,
                        ),
                    )
                }
            }
        }
        compose.onNodeWithText("0.5 kg a week | 0.5% of your weight", substring = true).assertExists()
        assertThat(compose.onAllNodesWithText("−0.5", substring = true).fetchSemanticsNodes()).isNotEmpty()
        pace = Pace.Known(-0.01, -0.01, 90.0, today)
        compose.waitForIdle()
        assertThat(compose.onAllNodesWithText("−", substring = true).fetchSemanticsNodes()).isEmpty() // −0.0 → 0.0
        pace = Pace.NotEnough(0, 3)
        compose.waitForIdle()
        compose.onNodeWithText("— | 3 more days").assertExists()
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun `F87 B2 a flat or gaining trend - NotDown, no date, no red, no warning icon`() {
        val flat = ProgressViewModel.build(rows(35, 90.0, 0.2), goalKg = 85.0, mode = Mode.LOSS, emptyList(), today)
        assertThat(flat.goalDate).isEqualTo(GoalDate.NotDown)
        compose.setContent { KalilTheme { GoalDateLines(flat) } }
        compose.onNodeWithText("isn't going down right now", substring = true).assertExists()
        // No date in the line, and nothing but text in it: no icon, no image, no button.
        assertThat(compose.onAllNodesWithText("around", substring = true).fetchSemanticsNodes()).isEmpty()
        val inLines = androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag(GOAL_DATE_TAG))
        val notText = compose.onAllNodes(inLines).fetchSemanticsNodes().filterNot {
            it.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Text)
        }
        assertThat(notText).isEmpty()
        assertThat(
            compose.onAllNodes(
                inLines.and(
                    androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(
                        androidx.compose.ui.semantics.SemanticsProperties.ContentDescription,
                    ),
                ),
            ).fetchSemanticsNodes(),
        ).isEmpty()
        // No red anywhere in the line: every ink pixel is the weight area's green or the card behind it.
        val img = compose.onNodeWithTag(GOAL_DATE_TAG).captureToImage().toPixelMap()
        val red = (0 until img.width).sumOf { x ->
            (0 until img.height).count { y ->
                val c = img[x, y]
                c.red - c.green > RED_MARGIN && c.red - c.blue > RED_MARGIN
            }
        }
        assertThat(red).isEqualTo(0)
        assertThat((0 until img.width).any { x -> (0 until img.height).any { y -> img[x, y].green > img[x, y].red } })
            .isTrue() // the line was drawn, in the weight area's green text
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F87 E3 Hebrew - at or below the goal the line says הגעת ליעד`() {
        val done = ProgressViewModel.build(rows(35, 80.0, -0.5), goalKg = 85.0, mode = Mode.LOSS, emptyList(), today)
        assertThat(done.goalDate).isEqualTo(GoalDate.Reached)
        compose.setContent { KalilTheme { GoalDateLines(done) } }
        compose.onNodeWithText("הגעת ליעד", substring = true).assertExists()
    }

    @Test
    fun `F87 E3 no goal or maintenance - no line at all`() {
        val noGoal = ProgressViewModel.build(rows(35, 90.0, -0.5), goalKg = null, mode = Mode.LOSS, emptyList(), today)
        val maint = ProgressViewModel.build(rows(35, 90.0, -0.5), 85.0, Mode.MAINTENANCE, emptyList(), today)
        for (s in listOf(noGoal, maint)) assertThat(s.goalDate).isEqualTo(GoalDate.None)
        var state by mutableStateOf(noGoal)
        compose.setContent { KalilTheme { GoalDateLines(state) } }
        compose.onNodeWithTag(GOAL_DATE_TAG).assertDoesNotExist()
        state = maint
        compose.waitForIdle()
        compose.onNodeWithTag(GOAL_DATE_TAG).assertDoesNotExist()
    }

    /** The text without its bidi isolates and marks, as a reader sees it. */
    private fun plain(s: String) = s.filterNot { it in "⁦⁧⁨⁩‎‏" }

    @Test
    fun `FR-D22 the date - day and month in his language, the year only in another year`() {
        val he = Locale.forLanguageTag("iw")
        assertThat(goalDay(LocalDate.of(2026, 12, 27), today, Locale.US)).isEqualTo("December 27")
        assertThat(goalDay(LocalDate.of(2027, 3, 14), today, Locale.US)).isEqualTo("March 14, 2027")
        assertThat(goalDay(LocalDate.of(2027, 3, 14), today, he)).isEqualTo("14 במרץ 2027")
        assertThat(goalDay(LocalDate.of(2026, 12, 27), today, he)).isEqualTo("27 בדצמבר")
    }

    private companion object {
        const val RED_MARGIN = 0.25f
    }
}
