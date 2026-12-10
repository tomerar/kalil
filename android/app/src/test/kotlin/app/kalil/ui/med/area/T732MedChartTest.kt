package app.kalil.ui.med.area

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.DoseLevel
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.HeroKind
import app.kalil.core.med.Ingredient
import app.kalil.core.med.MedChartTab
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedicationEntity
import app.kalil.ui.components.CHART_TAG
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 016 T732 (FR-MA70…MA80, F94, A-13, A-16, SC-MA6): the chart card — which medications and tabs it has, the level's
 * readout and ▲, the weight by dose with „מאז שהתחלת“ (the minus on the left), the per-period lines, the hint row, the
 * two „איך חישבתי“ sheets and the TalkBack table. Invented names, invented weights.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T732MedChartTest {
    @get:Rule val compose = createComposeRule()

    private val s = MedAreaSamples
    private val start = LocalDate.of(2026, 11, 5)

    private fun charted(
        now: Long = s.at(12, 7, 12),
        ingredient: Ingredient? = Ingredient.TIRZEPATIDE,
        mg: Double? = 2.5,
        doses: List<MedDoseEntity> = s.history.map { it.copy(doseMg = mg) },
        weights: Map<LocalDate, Double> = s.weighIns(),
        hintHidden: Boolean = true,
        meds: List<MedicationEntity> = listOf(s.med().copy(ingredient = ingredient, doseMg = mg)),
    ) = s.charted(now, ingredient, mg, doses, weights, hintHidden, meds)

    private fun weighIns() = s.weighIns()

    private fun screen(ui: MedAreaUi, actions: MedAreaActions = MedAreaActions()) =
        compose.setContent { KalilTheme { MedAreaScreen(ui, actions) } }

    private fun reads(text: String) = SemanticsMatcher("reads '$text'") { node ->
        val texts = if (SemanticsProperties.Text in node.config) node.config[SemanticsProperties.Text] else emptyList()
        texts.any { t -> t.text.filterNot { c: Char -> c in "⁦⁧⁨⁩‎" }.contains(text) }
    }

    private fun none(tag: String) = assertThat(
        compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.TestTag, tag), useUnmergedTree = true)
            .fetchSemanticsNodes(),
    ).isEmpty()

    @Test
    fun `F94 G1 the level - opens on it in BETWEEN, the readout is the model now, a ▲ per counted mark`() {
        val ui = charted()
        val chart = ui.charts.single()
        val level = chart.level!!
        assertThat(chart.initial).isEqualTo(MedChartTab.LEVEL)
        val doses = s.history.map { it.takenAt!! to 2.5 }
        assertThat(
            level.now,
        ).isWithin(1e-9).of(DoseLevel.at(ui.now, doses, DoseLevel.PARAMS.getValue(Ingredient.TIRZEPATIDE)))
        assertThat(level.series.last().first).isEqualTo(ui.now) // today on the right
        assertThat(doseIndices(level.series, level.doses)).hasSize(level.doses.size)
        assertThat(level.doses).hasSize(4) // 5.11 is before the 28-day window
        assertThat(level.ticks.first()).isEqualTo(0.0)
        assertThat(level.ticks.last()).isGreaterThan(level.series.maxOf { it.second })
        screen(ui)
        compose.onNodeWithTag(MED_CHART_TAG).performScrollTo()
        compose.onNodeWithTag(LEVEL_CHART_TAG).assertExists()
        val shown = compose.onNodeWithTag(
            MED_LEVEL_VALUE_TAG,
            useUnmergedTree = true,
        ).fetchSemanticsNode().config[SemanticsProperties.Text]
        assertThat(shown.joinToString().filter { it.isDigit() || it == '.' }).isEqualTo("%.1f".format(level.now))
        compose.onNode(reads("An estimate from an average model, not a measurement")).assertExists()
    }

    @Test
    fun `FR-MA73 a dose DUE or LATE - the card opens on weight, never the level`() {
        assertThat(charted(now = s.at(12, 10, 9)).hero!!.state.kind).isEqualTo(HeroKind.DUE)
        assertThat(charted(now = s.at(12, 10, 9)).charts.single().initial).isEqualTo(MedChartTab.WEIGHT)
        assertThat(charted(now = s.at(12, 10, 15)).charts.single().initial).isEqualTo(MedChartTab.WEIGHT)
        screen(charted(now = s.at(12, 10, 9)))
        compose.onNodeWithTag(MED_CHART_TAG).performScrollTo()
        compose.onNodeWithTag("med_tab_WEIGHT")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        none(LEVEL_CHART_TAG)
        compose.onNodeWithTag("med_tab_LEVEL").performClick()
        compose.onNodeWithTag(LEVEL_CHART_TAG).assertExists()
    }

    @Test
    fun `F94 B1 no ingredient - no tab, no level, no estimate anywhere, the hint once`() {
        val ui = charted(ingredient = null, hintHidden = false)
        assertThat(ui.charts.single().level).isNull()
        assertThat(ui.levelHint).isTrue()
        var hidden = false
        screen(ui, MedAreaActions(onHideHint = { hidden = true }))
        compose.onNodeWithTag(MED_CHART_TAG).performScrollTo()
        none("med_tab_LEVEL")
        none(LEVEL_CHART_TAG)
        none(MED_LEVEL_VALUE_TAG)
        assertThat(compose.onAllNodes(reads("Estimated level")).fetchSemanticsNodes()).isEmpty()
        compose.onNode(reads("To see an estimated level, add the active ingredient and the dose in mg")).assertExists()
        compose.onNodeWithTag(MED_HINT_OK_TAG).performScrollTo().performClick()
        assertThat(hidden).isTrue()
        // Dismissed: never again; a pill or a daily schedule never gets it.
        assertThat(charted(ingredient = null, hintHidden = true).levelHint).isFalse()
        assertThat(charted(ingredient = Ingredient.TIRZEPATIDE, mg = null, hintHidden = false).levelHint).isTrue()
        assertThat(charted(hintHidden = false).levelHint).isFalse()
    }

    @Test
    fun `F94 B1 marks without mg - no curve, the weight still shows with its band`() {
        val ui = charted(mg = null)
        val chart = ui.charts.single()
        assertThat(chart.level).isNull()
        assertThat(chart.weight.periods).hasSize(1)
        assertThat(chart.weight.periods.single().text).isEqualTo("2.5 mg")
    }

    @Test
    fun `F94 G2 G3 weight by dose - two periods, since the start with the minus on the left, one line per period`() {
        // 2.5 mg 5.11 and 12.11 → 5 mg from 19.11 (three marks): two periods, each ≥ 14 days with trend points.
        val doses = s.history.mapIndexed { i, d -> d.copy(doseMg = if (i < 2) 2.5 else 5.0) }
        val ui = charted(doses = doses)
        val w = ui.charts.single().weight
        assertThat(w.periods.map { it.mg }).containsExactly(2.5, 5.0).inOrder()
        assertThat(w.from).isEqualTo(start) // the start day is longer ago than 28 days
        assertThat(w.marks).hasSize(5)
        assertThat(w.sinceStart!!).isLessThan(0.0)
        assertThat(w.changes.map { it.first.mg }).containsExactly(5.0, 2.5).inOrder() // newest first
        screen(ui)
        compose.onNodeWithTag("med_tab_WEIGHT").performScrollTo().performClick()
        val since = compose.onNodeWithTag(
            MED_SINCE_TAG,
            useUnmergedTree = true,
        ).fetchSemanticsNode().config[SemanticsProperties.Text]
            .joinToString()
        // FR-MA78: signedRun in Hebrew; in English the plain real minus — never a hyphen, never a colour.
        assertThat(since).startsWith("−")
        val lines = compose.onAllNodes(
            SemanticsMatcher.expectValue(SemanticsProperties.TestTag, MED_PERIOD_LINE_TAG),
            useUnmergedTree = true,
        ).fetchSemanticsNodes().map { n ->
            n.config[SemanticsProperties.Text].joinToString().filterNot {
                it in
                    "\u2066\u2068\u2069\u200E"
            }
        }
        assertThat(lines).hasSize(2)
        assertThat(lines[0]).startsWith("5 mg · 2 weeks · −")
        assertThat(lines[1]).startsWith("2.5 mg · 2 weeks · −")
        compose.onNode(reads("Trend, not a single weigh-in")).assertExists()
    }

    @Test
    fun `F94 E1 fewer than 2 trend days since the start - the line, no number`() {
        val ui = charted(weights = mapOf(LocalDate.of(2026, 12, 6) to 97.0))
        assertThat(ui.charts.single().weight.sinceStart).isNull()
        screen(ui)
        compose.onNodeWithTag("med_tab_WEIGHT").performScrollTo().performClick()
        compose.onNode(reads("A few more weigh-ins are needed to show a change")).assertExists()
        none(MED_SINCE_TAG)
    }

    @Test
    fun `FR-MA11 the card hides when there is nothing to show`() {
        assertThat(charted(ingredient = null, weights = emptyMap()).charts).isEmpty()
        screen(charted(ingredient = null, weights = emptyMap()))
        none(MED_CHART_TAG)
    }

    @Test
    fun `FR-MA74 the level How sheet - his marks only, the model, A-13 accumulation, what it doesn't say`() {
        val level = charted().charts.single().level!!
        compose.setContent { KalilTheme { HowLevelContent(level) } }
        compose.onNode(reads("Only the injections you marked, with the mg you entered")).assertExists()
        compose.onNode(reads("Tirzepatide: half-life about 5 days, availability 80%, peak after about 30 hours"))
            .assertExists()
        compose.onNode(reads("Mounjaro / Zepbound US label, section 12.3")).assertExists()
        compose.onNode(reads("amounts add up. That's expected and says nothing about dosing.")).performScrollTo()
        compose.onNode(reads("what to do if a dose was not taken")).performScrollTo()
        compose.onNode(reads("there's no curve")).performScrollTo()
    }

    @Test
    fun `FR-MA72 TalkBack - an estimate in the summary, the table from its action, prev and next step a day`() {
        val ui = charted()
        var table: LevelUi? = null
        screen(ui, MedAreaActions(onOpenTable = { table = it }))
        compose.onNodeWithTag(MED_CHART_TAG).performScrollTo()
        val node = compose.onNodeWithTag(LEVEL_CHART_TAG).fetchSemanticsNode()
        assertThat(node.config[SemanticsProperties.ContentDescription].single())
            .startsWith("Estimated level from a model, now ")
        val actions = node.config[SemanticsActions.CustomActions]
        actions.first { it.label == "Open the table" }.action()
        assertThat(table).isSameInstanceAs(ui.charts.single().level)
        assertThat(table!!.table).hasSize(28)
        actions.first { it.label == "Previous day" }.action()
        compose.waitForIdle()
        val state = compose.onNodeWithTag(LEVEL_CHART_TAG).fetchSemanticsNode()
            .config[SemanticsProperties.StateDescription]
        assertThat(state).contains("mg")
    }

    @Test
    fun `spec Assumed 6 two medications - a chip each, the curve-eligible first`() {
        val pill = s.med(
            "d",
            "Example pill",
            app.kalil.core.med.MedForm.PILL,
            app.kalil.core.med.MedSchedule.DAILY,
            null,
            8 * 60,
            "1 tablet",
            sortOrder = 0,
        )
        val inj = s.med(sortOrder = 1).copy(ingredient = Ingredient.TIRZEPATIDE, doseMg = 2.5)
        val pillDose = s.dose("d", LocalDate.of(2026, 12, 6), DoseStatus.TAKEN, s.at(12, 6, 8, 5))
        val ui = charted(meds = listOf(pill, inj), doses = s.history.map { it.copy(doseMg = 2.5) } + pillDose)
        assertThat(ui.charts.map { it.med.id }).containsExactly("w", "d").inOrder()
        screen(ui)
        compose.onNodeWithTag("med_chart_chip_w").performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        compose.onNodeWithTag("med_chart_chip_d").performClick()
        none("med_tab_LEVEL") // the pill has no curve
        compose.onNodeWithTag(CHART_TAG).assertExists()
    }

    @Test
    fun `the change since the start never shows a plus for a loss and reads a gain with a plus`() {
        val gain = weighIns().mapValues { (d, v) -> 98.0 + (98.0 - v) }
        val ui = charted(weights = gain)
        assertThat(ui.charts.single().weight.sinceStart!!).isGreaterThan(0.0)
        screen(ui)
        compose.onNodeWithTag("med_tab_WEIGHT").performScrollTo().performClick()
        val since = compose.onNodeWithTag(
            MED_SINCE_TAG,
            useUnmergedTree = true,
        ).fetchSemanticsNode().config[SemanticsProperties.Text]
            .joinToString()
        assertThat(since).startsWith("+")
    }
}
