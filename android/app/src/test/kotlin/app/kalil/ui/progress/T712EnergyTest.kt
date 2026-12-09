package app.kalil.ui.progress

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.history.DayTotals
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 015 T712 (FR-D31, FR-D32, A-5, A-27, A-57; qa F88 G2, B1, M1, E3): the estimated burn comes only from learned weeks;
 * „מאזן משוער“ shows the signed daily balance to 10 kcal with what he ate and the burn, „—“ before the first learned
 * week; its „איך חישבתי“ lands on „איך נקבע היעד“ with the backward-looking note; SC-D3 no "burned" / „שרפת“.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T712EnergyTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 7)
    private val days: Map<LocalDate, DayInput> = (0L until 60L).associate { back ->
        val d = today.minusDays(back)
        d to DayInput.calories(DayTotals(d, 1780, 3, 3, false), 1950.0)
    }

    private fun data(learned: List<Pair<LocalDate, Int>>) =
        ChartFullData(loading = false, today = today, days = days, topic = ChartTopic.CALORIES, learned = learned)

    private fun show(d: ChartFullData) {
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    ChartFullScreen(
                        ChartTopic.CALORIES,
                        ChartRange.MONTH,
                        null,
                        d,
                        ProgressUiState(loading = false, today = today),
                        emptyList(),
                        ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(FULL_TAG).performScrollToNode(hasText(TITLE))
        compose.waitForIdle()
    }

    private fun plain(s: String) = s.filterNot { it in "⁦⁧⁨⁩‎‏" }

    private fun texts(): List<String> = compose.onAllNodesWithText("", substring = true).fetchSemanticsNodes()
        .flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { plain(it.text) } }

    private fun row(id: String, week: LocalDate, tdee: Int, reason: String, deleted: Long? = null) =
        TargetHistoryEntity(id, 0, 0, deleted, week.toString(), tdee, 1900, 7, reason, 1)

    @Test
    fun `FR-D31 only learned weeks feed the line - early weeks, not-enough and deleted rows do not`() {
        val w = LocalDate.of(2026, 11, 1)
        val history = listOf(
            row("a", w.plusWeeks(2), 2350, "WEEKLY_OK;observed=2400;estimate=2350;trend=-0.40"),
            row("b", w, 2200, "EARLY_WEEKS;weighins=3;complete=6;required=28;history=12"),
            row("c", w.plusWeeks(1), 2300, "NOT_ENOUGH_DATA;weighins=1;complete=2;required=4;history=40"),
            row("d", w.plusWeeks(3), 2500, "WEEKLY_OK;observed=2600;estimate=2500;trend=-0.30", deleted = 5L),
            row("e", w.plusWeeks(1), 2380, "WEEKLY_OK;observed=2390;estimate=2380;trend=-0.50"),
        )
        assertThat(learnedWeeks(history)).containsExactly(w.plusWeeks(1) to 2380, w.plusWeeks(2) to 2350).inOrder()
    }

    @Test
    fun `F88 G2 the tile - signed balance a day, what he ate and the burn, no tilde`() {
        show(data(listOf(today.minusDays(90) to 2350)))
        val all = texts()
        assertThat(all).containsAtLeast(TITLE, "−570 a day", "Ate 1,780 · burn 2,350")
        assertThat(all.none { "~" in it }).isTrue()
    }

    @Test
    fun `F88 M1 eating above the estimate reads plus`() {
        show(data(listOf(today.minusDays(90) to 1660)))
        assertThat(texts()).contains("+120 a day")
    }

    @Test
    fun `F88 B1 before the first learned week - a dash and what is still needed`() {
        show(data(emptyList()))
        val all = texts()
        assertThat(all).contains("After 4 weeks of logging and weigh-ins")
        assertThat(compose.onAllNodesWithText("Ate", substring = true).fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun `A-57 how I calculated lands on how the target was set, with the backward-looking note`() {
        show(data(listOf(today.minusDays(90) to 2350)))
        compose.onNodeWithTag(HOW_ENERGY_TAG).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(HOW_TARGET_KEY).assertIsDisplayed()
        compose.onNodeWithText(NOTE).assertIsDisplayed()
    }

    @Test
    fun `SC-D3 no text says burned`() {
        show(data(listOf(today.minusDays(90) to 2350)))
        assertThat(texts().filter { "burned" in it.lowercase() }).isEmpty()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `SC-D3 Hebrew - the tile reads estimated, never שרפת`() {
        compose.setContent {
            KalilTheme {
                ChartFullScreen(
                    ChartTopic.CALORIES,
                    ChartRange.MONTH,
                    null,
                    data(listOf(today.minusDays(90) to 2350)),
                    ProgressUiState(loading = false, today = today),
                    emptyList(),
                    ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(FULL_TAG).performScrollToNode(hasText("מאזן משוער"))
        val all = texts()
        assertThat(all).containsAtLeast("מאזן משוער", "−570 ליום", "אכלת 1,780 · הוצאה 2,350")
        assertThat(all.filter { "שרפת" in it }).isEmpty()
    }

    /**
     * F88 G3 as built (Assumed #8, ops/questions.md): there is no energy sheet — „איך חישבתי“ on the balance tile
     * scrolls to „איך נקבע היעד“, whose cards list each learned week's estimated burn under the backward-looking note.
     */
    @Test
    fun `F88 G3 Assumed 8 - how I calculated lands on how_target, listing the last three learned weeks' burn`() {
        val w = LocalDate.of(2026, 11, 1)
        val history = listOf(
            row("a", w.minusWeeks(1), 2500, "UPDATED;observed=2500;trend=-0.30"),
            row("b", w, 2200, "EARLY_WEEKS;weighins=3;complete=6;required=28;history=12"),
            row("c", w.plusWeeks(1), 2440, "UPDATED;observed=2440;trend=-0.40"),
            row("d", w.plusWeeks(2), 2410, "UPDATED;observed=2410;trend=-0.50"),
            row("e", w.plusWeeks(3), 2380, "UPDATED;observed=2380;trend=-0.40"),
        )
        val weight = ProgressViewModel.build(emptyList(), null, app.kalil.core.target.Mode.LOSS, history, today)
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    ChartFullScreen(
                        ChartTopic.CALORIES,
                        ChartRange.MONTH,
                        null,
                        data(learnedWeeks(history)),
                        weight,
                        emptyList(),
                        ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(FULL_TAG).performScrollToNode(hasText(TITLE))
        compose.onNodeWithTag(HOW_ENERGY_TAG).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(HOW_TARGET_KEY).assertIsDisplayed() // the tap lands on the how_target item
        compose.onNodeWithText(NOTE).assertIsDisplayed()
        // The three newest learned weeks, each with its estimate, newest first under the note.
        val weeks = listOf("2,380", "2,410", "2,440").map { "You burn about $it kcal a day" }
        compose.onNodeWithTag(FULL_TAG).performScrollToNode(hasText(weeks.last(), substring = true))
        val tops = weeks.map { said ->
            compose.onNodeWithText(said, substring = true).assertIsDisplayed()
            compose.onNodeWithText(said, substring = true).fetchSemanticsNode().boundsInRoot.top
        }
        assertThat(tops).isInStrictOrder() // newest first, one card per learned week
    }

    /** SC-D3: every text and spoken description on a chart screen. */
    private fun said(): List<String> =
        compose.onAllNodes(androidx.compose.ui.test.SemanticsMatcher("any") { true }, useUnmergedTree = true)
            .fetchSemanticsNodes().flatMap { n ->
                n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { plain(it.text) } +
                    n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                    listOfNotNull(n.config.getOrNull(SemanticsProperties.StateDescription))
            }

    /** Every chart screen: Progress on each topic, every topic's full view, the Water, Weight and Movement areas. */
    private fun walkChartScreens(): List<String> {
        val learned = listOf(today.minusDays(90) to 2350)
        val weight = ProgressSamples.sample.copy(today = today)
        val seen = mutableListOf<String>()
        var screen by androidx.compose.runtime.mutableStateOf(0)
        val screens = PROGRESS_TOPICS.size + ChartTopic.entries.size + 3
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    val i = screen
                    when {
                        i < PROGRESS_TOPICS.size -> ProgressScreen(
                            weight,
                            onLogWeight = {},
                            onMaintenance = {},
                            initialTopic = PROGRESS_TOPICS[i],
                            topicData = data(learned).copy(topic = null),
                            onOpenChart = {},
                        )
                        i < PROGRESS_TOPICS.size + ChartTopic.entries.size -> ChartFullScreen(
                            ChartTopic.entries[i - PROGRESS_TOPICS.size],
                            ChartRange.MONTH,
                            null,
                            data(learned).copy(topic = null),
                            weight,
                            emptyList(),
                            ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                            pairData = data(learned),
                        )
                        i == screens - 3 -> app.kalil.ui.areas.WaterAreaScreen(
                            app.kalil.ui.today.TodaySamples.drinks,
                            app.kalil.ui.today.DrinksActions(onAdd = { _, _, _ -> }),
                            chart = data(learned).copy(topic = ChartTopic.WATER),
                        )
                        i == screens - 2 ->
                            app.kalil.ui.areas.WeightAreaScreen(weight, emptyList(), {}, {}, {}, { _, _ -> }, {})
                        else -> app.kalil.ui.areas.MovementAreaScreen(
                            app.kalil.screenshot.MovementSamples.area,
                            {},
                            {},
                            {},
                            chart = data(learned).copy(topic = ChartTopic.STEPS),
                        ) { _, _, _, _ -> }
                    }
                }
            }
        }
        repeat(screens) { i ->
            screen = i
            compose.waitForIdle()
            seen += said()
        }
        return seen
    }

    @Test
    @Config(qualifiers = "w411dp-h3000dp-xxhdpi")
    fun `F88 E3 SC-D3 no chart screen says burned - Progress topics, every full view, the areas`() {
        val all = walkChartScreens()
        assertThat(all.any { "Estimated balance" in it }).isTrue() // the walk reached the balance tile
        assertThat(all.filter { "burned" in it.lowercase() || "calories out" in it.lowercase() }).isEmpty()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h3000dp-xxhdpi")
    fun `F88 E3 SC-D3 Hebrew - no chart screen says שרפת`() {
        val all = walkChartScreens()
        assertThat(all.any { "מאזן משוער" in it }).isTrue()
        assertThat(all.filter { "שרפת" in it || "שריפ" in it || "נשרפ" in it }).isEmpty()
    }

    @Test
    fun `F88 E3 SC-D3 no Health Connect energy record type is requested`() {
        // The installed (merged) manifest: every permission the app can ever ask for.
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val asked = ctx.packageManager.getPackageInfo(
            ctx.packageName,
            android.content.pm.PackageManager.GET_PERMISSIONS,
        )
            .requestedPermissions.orEmpty().toList()
        assertThat(asked.filter { it.startsWith("android.permission.health.") }).isNotEmpty() // weight, steps, …
        val energy = listOf("CALORIES", "BASAL_METABOLIC_RATE", "NUTRITION", "POWER")
        assertThat(asked.filter { p -> p.startsWith("android.permission.health.") && energy.any { it in p } }).isEmpty()
        // And the runtime sets the code asks Health Connect for: no energy record class anywhere in the app.
        val records = java.io.File("src/main/kotlin").walkTopDown().filter { it.extension == "kt" }
            .flatMap { f ->
                Regex("""getReadPermission\((\w+)::class\)""").findAll(f.readText()).map { it.groupValues[1] }
            }
            .toSet()
        assertThat(records).containsExactly(
            "WeightRecord",
            "StepsRecord",
            "ExerciseSessionRecord",
            "DistanceRecord",
            "SleepSessionRecord",
        )
        assertThat(records.filter { "Calories" in it || "BasalMetabolic" in it }).isEmpty()
    }

    private companion object {
        const val TITLE = "Estimated balance"
        const val NOTE = "It's a backward-looking estimate. Kalil doesn't use calories from a watch."
    }
}
