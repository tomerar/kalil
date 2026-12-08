package app.kalil.ui.progress

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.core.coach.WeeklyStats
import app.kalil.core.day.WeekBar
import app.kalil.core.target.Mode
import app.kalil.habits.PatternsUi
import app.kalil.ui.SpatialFrames
import app.kalil.ui.navigation.ChartFullDest
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 014 T675 (FR-V22, D-107, D-110, A-7, A-36; screen-map §3.3 P1–P17): Progress — the topic selector opens on Weight,
 * one chart per topic, every 1.9.3 card in its D-110 place, the „עוד“ rows on every topic at one tap each.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T675ProgressTest {
    @get:Rule val compose = createComposeRule()

    private val bars = (0 until 8).map { WeekBar(LocalDate.of(2026, 9, 13).plusWeeks(it.toLong()), 5, 0, 7, it == 7) }
    private val weekly = WeeklyReviewUi("2026-11-01", WeeklyStats(5, 1900, 4, 110, 6, "2/3", 7000, -0.4), null)
    private val patterns = PatternsUi(null, 3, 0, 0)
    private val opened = mutableListOf<String>()
    private val charts = mutableListOf<ChartFullDest>()
    private val loaded = mutableListOf<ChartTopic>()

    private fun show(
        state: ProgressUiState = ProgressSamples.sample,
        topic: ChartTopic = ChartTopic.WEIGHT,
        data: ChartFullData = ProgressSamples.calories,
    ) = compose.setContent {
        KalilTheme {
            ProgressScreen(
                state,
                onLogWeight = { opened.add("weigh") },
                onMaintenance = { opened.add("maintenance") },
                patterns = patterns,
                weekly = weekly,
                latestStory = "s1",
                onOpenStory = { opened.add("story") },
                onWeighIns = { opened.add("weighIns") },
                initialTopic = topic,
                consistency = bars,
                onOpenChart = { charts.add(it) },
                topicData = data,
                onTopic = { loaded.add(it) },
                onOpenWorkouts = { opened.add("workouts") },
            )
        }
    }

    private fun scrollTo(text: String) {
        compose.onNodeWithTag(PROGRESS_LIST_TAG).performScrollToNode(hasText(text))
    }

    private fun present(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun topic(name: String) = compose.onNodeWithText(name).performClick()

    @Test
    fun `F84_G3 P1 A-7 opens on Weight, the other topics one tap each, each topic loads its own days`() {
        show()
        compose.onNodeWithText("Weight").assertIsSelected()
        compose.onNodeWithText("Trend today").assertIsDisplayed()
        listOf("Calories" to ChartTopic.CALORIES, "Steps" to ChartTopic.STEPS, "Protein" to ChartTopic.PROTEIN)
            .forEach { (label, t) ->
                topic(label)
                compose.onNodeWithText(label).assertIsSelected()
                compose.waitForIdle()
                assertThat(loaded.last()).isEqualTo(t)
            }
        assertThat(loaded.first()).isEqualTo(ChartTopic.WEIGHT)
    }

    @Test
    fun `F84_G3 P10 P11 P12 P5 P6 A-7 A-36 the More rows on every topic, one tap each`() {
        show()
        listOf("Calories", "Weight", "Steps", "Protein").forEach { name ->
            compose.onNodeWithTag(PROGRESS_LIST_TAG).performScrollToNode(hasText(name))
            topic(name)
            listOf("All weigh-ins — fix or remove", "Past fasts", "Workouts", "How the target is set").forEach {
                scrollTo(it)
                compose.onNodeWithText(it).assertHeightIsAtLeast(48.dp)
            }
        }
        scrollTo("Workouts")
        compose.onNodeWithText("Workouts").performClick()
        scrollTo("How the target is set")
        compose.onNodeWithText("How the target is set").performClick()
        scrollTo("All weigh-ins — fix or remove")
        compose.onNodeWithText("All weigh-ins — fix or remove").performClick()
        assertThat(opened).containsExactly("workouts", "weighIns").inOrder()
        assertThat(charts).containsExactly(
            ChartFullDest(ChartTopic.CALORIES.name, ChartRange.MONTH.name, ChartFullDest.TARGET),
        )
        scrollTo("Past fasts")
        compose.onNodeWithText("Past fasts").performClick()
        compose.onNodeWithText("Your fasts").assertIsDisplayed()
    }

    @Test
    fun `F84_G3 F82_E1 P4 P7 P8 P9 the Weight topic - Weigh in, maintenance, regain and the unconfirmed note`() {
        val state = ProgressSamples.sample.copy(
            proposeMaintenance = true,
            unconfirmedDays = listOf(LocalDate.of(2026, 11, 2)),
        )
        show(state)
        scrollTo("Weigh in")
        compose.onNodeWithText("Weigh in").assertHeightIsAtLeast(48.dp).performClick()
        assertThat(opened).containsExactly("weigh")
        scrollTo("You're at your goal 🎉")
        scrollTo("imported weigh-ins", substring = true)
        // 015 FR-D21 (on purpose): the 2 × 2 tiles make the list longer — back to the topic chips first.
        compose.onNodeWithTag(PROGRESS_LIST_TAG).performScrollToNode(hasText("Calories"))
        topic("Calories")
        compose.waitForIdle()
        listOf("Weigh in", "You're at your goal 🎉").forEach { assertThat(present(it)).isFalse() }
    }

    @Test
    fun `F84_G3 P9 maintenance - the regain note under the Weight topic`() {
        show(ProgressSamples.sample.copy(mode = Mode.MAINTENANCE, regainAlert = true))
        scrollTo("Your trend has been over 1.5 kg", substring = true)
    }

    @Test
    fun `F84_G3 P13 P14 P15 P16 D-110 consistency and patterns on every topic, the Story under Calories`() {
        show()
        listOf("Weight", "Steps", "Protein", "Calories").forEach { name ->
            compose.onNodeWithTag(PROGRESS_LIST_TAG).performScrollToNode(hasText(name))
            topic(name)
            scrollTo("Days logged")
            scrollTo("Patterns appear after", substring = true)
            val calories = name == "Calories"
            assertThat(present("See your week")).isEqualTo(calories)
        }
        scrollTo("See your week")
        compose.onNodeWithText("See your week").performClick()
        assertThat(opened).containsExactly("story")
    }

    private fun scrollTo(text: String, substring: Boolean) {
        compose.onNodeWithTag(PROGRESS_LIST_TAG).performScrollToNode(hasText(text, substring = substring))
    }

    @Test
    fun `FR-V22 the header says the dates in view, and the chart opens its full view at the topic and range`() {
        show(topic = ChartTopic.CALORIES)
        // A week ending on the sample's today, Nov 7 (the dates are one isolated run).
        val subtitle = SemanticsMatcher("dates") { n ->
            n.config.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty()
                .any { it.text.filter { c -> c.isLetterOrDigit() || c == '.' || c == '–' } == "1.11–7.11" }
        }
        compose.onNode(subtitle).assertIsDisplayed()
        compose.onNodeWithText("Month").performClick()
        compose.onNode(
            SemanticsMatcher("open") {
                it.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }
                    ?.contains("Open the chart full screen") == true
            },
        ).performClick()
        assertThat(charts).containsExactly(ChartFullDest(ChartTopic.CALORIES.name, ChartRange.MONTH.name))
    }

    @Test
    fun `A-7 each topic keeps its own range in memory - Weight a month, the bars a week`() {
        var saved = ""
        assertThat(rangeOf(saved, ChartTopic.WEIGHT)).isEqualTo(ChartRange.MONTH)
        assertThat(rangeOf(saved, ChartTopic.CALORIES)).isEqualTo(ChartRange.WEEK)
        saved = withRange(saved, ChartTopic.CALORIES, ChartRange.YEAR)
        saved = withRange(saved, ChartTopic.WEIGHT, ChartRange.WEEK)
        saved = withRange(saved, ChartTopic.CALORIES, ChartRange.QUARTER)
        assertThat(rangeOf(saved, ChartTopic.CALORIES)).isEqualTo(ChartRange.QUARTER)
        assertThat(rangeOf(saved, ChartTopic.WEIGHT)).isEqualTo(ChartRange.WEEK)
        assertThat(rangeOf(saved, ChartTopic.STEPS)).isEqualTo(ChartRange.WEEK)
    }

    @Test
    fun `BUG-176 a month of history with the week's first day unlogged - the week shows its average`() {
        val today = ProgressSamples.calories.today!!
        val gap = ProgressSamples.calories.copy(
            days = ProgressSamples.calories.days - today.minusDays(6) - today.minusDays(5),
        )
        show(topic = ChartTopic.CALORIES, data = gap)
        compose.onNodeWithText("Daily average", substring = true).assertIsDisplayed()
        compose.onNodeWithText("After a week I'll show an average").assertDoesNotExist()
    }

    @Test
    fun `F81_B3 FR-V41 a bar topic with no days yet - the first-week line, no empty axes`() {
        show(topic = ChartTopic.PROTEIN, data = ChartFullData(loading = false, today = LocalDate.of(2026, 11, 7)))
        compose.onNodeWithText("After a week I'll show an average").assertIsDisplayed()
    }

    @Test
    fun `one topic's days are never drawn as another's while the new topic loads`() {
        show(topic = ChartTopic.STEPS, data = ProgressSamples.calories.copy(topic = ChartTopic.CALORIES))
        compose.onNodeWithText("After a week I'll show an average").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F84 FR-V02 at 200 percent the topics stand in two rows, whole, 48 dp each`() {
        show()
        val tops = listOf("Calories", "Weight", "Steps", "Protein").map {
            compose.onNodeWithText(it).assertHeightIsAtLeast(48.dp).getUnclippedBoundsInRoot().top
        }
        assertThat(tops[0]).isEqualTo(tops[1])
        assertThat(tops[2]).isEqualTo(tops[3])
        assertThat(tops[2]).isGreaterThan(tops[0])
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `Hebrew - the four topics and the More rows`() {
        show()
        listOf("קלוריות", "משקל", "צעדים", "חלבון").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("משקל").assertIsSelected()
        listOf("צומות קודמים", "אימונים", "איך נקבע היעד").forEach { scrollTo(it) }
    }

    @Test
    fun `F84_G1 SC-V3 reduce motion - switching the topic moves nothing spatially`() {
        var chosen by mutableStateOf(ChartTopic.WEIGHT)
        val frames = SpatialFrames(compose)
        frames.show { TopicSelector(chosen) { chosen = it } }
        frames.assertNoSpatialFrames { chosen = ChartTopic.PROTEIN }
    }

    @Test
    fun `FR-V22 the control - with motion on, the ink indicator slides to the chosen topic`() {
        var chosen by mutableStateOf(ChartTopic.WEIGHT)
        val frames = SpatialFrames(compose)
        frames.show(reduce = false) { TopicSelector(chosen) { chosen = it } }
        assertThat(frames.record { chosen = ChartTopic.PROTEIN }.moved).contains(TOPIC_INDICATOR_TAG)
    }
}
