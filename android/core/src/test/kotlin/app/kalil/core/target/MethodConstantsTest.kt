package app.kalil.core.target

import app.kalil.core.habits.WalkMinutes
import app.kalil.core.trend.WeightPace
import app.kalil.core.trend.WeightTrend
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.jupiter.api.Test
import java.io.File
import java.time.LocalDate

/**
 * 013 SC-C3 (FR-C04, A-23, F76 E1): every number in the Constants table of `docs/nutrition-method.md`
 * equals the `:core` constant it names. The doc is the single source of the in-app „איך קליל מחשב“ page;
 * if the code and the document drift apart, the build fails. The file is a declared test input
 * (`kalil.methodDoc`, like `kalil.bankCsv`).
 */
class MethodConstantsTest {
    /** Each constant the table may name — a row naming anything else fails, and so does a constant with no row. */
    private val known: Map<String, Number> = mapOf(
        "Bmr.KG" to Bmr.KG,
        "Bmr.CM" to Bmr.CM,
        "Bmr.AGE" to Bmr.AGE,
        "Bmr.MALE" to Bmr.MALE,
        "Bmr.FEMALE" to Bmr.FEMALE,
        "TargetCalculator.KCAL_PER_KG" to TargetCalculator.KCAL_PER_KG,
        "TargetCalculator.MAX_DEFICIT_KCAL" to TargetCalculator.MAX_DEFICIT_KCAL,
        "TargetCalculator.MAX_WEEKLY_LOSS_FRACTION" to TargetCalculator.MAX_WEEKLY_LOSS_FRACTION,
        "TargetCalculator.PROTEIN_G_PER_KG" to TargetCalculator.PROTEIN_G_PER_KG,
        "TargetCalculator.PROTEIN_ROUNDING" to TargetCalculator.PROTEIN_ROUNDING,
        "SafeTarget.MIN_DEFAULT_FLOOR" to SafeTarget.MIN_DEFAULT_FLOOR,
        "SafeTarget.FLOOR_MIN" to SafeTarget.FLOOR_MIN,
        "SafeTarget.FLOOR_MAX" to SafeTarget.FLOOR_MAX,
        "SafeTarget.FLOOR_STEP" to SafeTarget.FLOOR_STEP,
        "SafeTarget.FLOOR_WARN_BELOW" to SafeTarget.FLOOR_WARN_BELOW,
        "AdaptiveTdee.WINDOW_DAYS" to AdaptiveTdee.WINDOW_DAYS,
        "AdaptiveTdee.MIN_HISTORY_DAYS" to AdaptiveTdee.MIN_HISTORY_DAYS,
        "AdaptiveTdee.RECENT_DAYS" to AdaptiveTdee.RECENT_DAYS,
        "AdaptiveTdee.MIN_COMPLETE_RECENT" to AdaptiveTdee.MIN_COMPLETE_RECENT,
        "AdaptiveTdee.MIN_SPAN_DAYS" to AdaptiveTdee.MIN_SPAN_DAYS,
        "AdaptiveTdee.MAX_WEEKLY_CHANGE" to AdaptiveTdee.MAX_WEEKLY_CHANGE,
        "AdaptiveTdee.KEEP" to AdaptiveTdee.KEEP,
        "AdaptiveTdee.NEW" to AdaptiveTdee.NEW,
        "AdaptiveTdee.EARLY_SKIP_DAYS" to AdaptiveTdee.EARLY_SKIP_DAYS,
        "AdaptiveTdee.EARLY_WEEKS_DAYS" to AdaptiveTdee.EARLY_WEEKS_DAYS,
        "WeightTrend.ALPHA" to WeightTrend.ALPHA,
        "WeightTrend.OUTLIER_KG" to WeightTrend.OUTLIER_KG,
        "WalkMinutes.BRISK_STEPS" to WalkMinutes.BRISK_STEPS,
        "WalkMinutes.MAX_SUGGESTION_MIN" to WalkMinutes.MAX_SUGGESTION_MIN,
        "ChartSeries.NEAR_TARGET" to app.kalil.core.chart.ChartSeries.NEAR_TARGET,
        "ChartSeries.PROTEIN_OK" to app.kalil.core.chart.ChartSeries.PROTEIN_OK,
        // D15-06 (A-16): the compare thresholds.
        "ChartSeries.COMPARE_MIN_DAYS" to app.kalil.core.chart.ChartSeries.COMPARE_MIN_DAYS,
        "ChartSeries.COMPARE_MIN_PERCENT" to app.kalil.core.chart.ChartSeries.COMPARE_MIN_PERCENT,
        "GoalCheck.HEALTHY_BMI_MIN" to GoalCheck.HEALTHY_BMI_MIN,
        "GoalCheck.ADULT_AGE" to GoalCheck.ADULT_AGE,
        "SafetyCheck.KIDNEY_PROTEIN_G_PER_KG" to SafetyCheck.KIDNEY_PROTEIN_G_PER_KG,
        "SafetyCheck.BF_MAX_PACE" to SafetyCheck.BF_MAX_PACE,
        "SafetyCheck.BF_MIN_FLOOR" to SafetyCheck.BF_MIN_FLOOR,
        "WeightPace.MIN_WEIGH_INS" to WeightPace.MIN_WEIGH_INS,
        "WeightPace.MIN_SPREAD_DAYS" to WeightPace.MIN_SPREAD_DAYS,
        "GoalDate.MOVING_KG" to GoalDate.MOVING_KG,
        "GoalDate.FAR_WEEKS" to GoalDate.FAR_WEEKS,
    ) + ActivityLevel.entries.associate { "ActivityLevel.${it.name}" to it.factor }

    /** Date constants (D13-02): the value cell is an ISO date. */
    private val knownDates: Map<String, LocalDate> = mapOf(
        "AdaptiveTdee.EARLY_WEEKS_FROM" to AdaptiveTdee.EARLY_WEEKS_FROM,
    )

    private val doc: File = File(System.getProperty("kalil.methodDoc") ?: "../../docs/nutrition-method.md")

    /** The Constants table: (name, values in `where` order, constants named in backticks). */
    private fun rows(text: String): List<Triple<String, List<String>, List<String>>> {
        val table = text.substringAfter("## Constants").substringBefore("\n## ")
        return table.lines()
            .filter { it.startsWith("|") && !it.startsWith("| name") && !it.startsWith("|---") }
            .map { line ->
                val cells = line.trim().trim('|').split('|').map { it.trim() }
                val values = cells[1].split("–", " / ").map { it.trim() }
                val where = Regex("`([^`]+)`").findAll(cells[2]).map { it.groupValues[1] }.toList()
                Triple(cells[0], values, where)
            }
    }

    @Test
    fun `F76_E1 SC-C3 every constant in docs nutrition-method equals the core constant`() {
        val rows = rows(doc.readText())
        assertThat(rows).isNotEmpty()
        rows.forEach { (name, values, where) ->
            assertWithMessage("$name: one value per constant named in `where`").that(values).hasSize(where.size)
            values.zip(where).forEach { (text, constant) ->
                knownDates[constant]?.let { date ->
                    assertWithMessage("$name: `$constant` in the doc vs the code")
                        .that(LocalDate.parse(text))
                        .isEqualTo(date)
                    return@forEach
                }
                val code = known[constant]
                assertWithMessage("$name: `$constant` is not a constant the test knows").that(code).isNotNull()
                assertWithMessage("$name: `$constant` in the doc vs the code")
                    .that(text.replace(",", "").toDouble())
                    .isEqualTo(code!!.toDouble())
            }
        }
        val named = rows.flatMap { it.third }
        val unnamed = known.keys + knownDates.keys - named.toSet()
        assertWithMessage("constants with no row in the doc").that(unnamed).isEmpty()
        assertWithMessage("a constant named twice").that(named).containsNoDuplicates()
    }

    @Test
    fun `F76_E1 SC-C3 the parser catches drift`() {
        val drifted = """
            ## Constants
            | name | value | where |
            |---|---|---|
            | Mifflin kg factor | 10.5 | `Bmr.KG` |
            | breastfeeding max pace / min floor | 0.5 / 1800 | `SafetyCheck.BF_MAX_PACE`, `SafetyCheck.BF_MIN_FLOOR` |
            | floor range | 1000–3000 | `SafeTarget.FLOOR_MIN`, `SafeTarget.FLOOR_MAX` |

            ## Review
        """.trimIndent()
        val rows = rows(drifted)
        assertThat(rows.map { it.second }).containsExactly(
            listOf("10.5"),
            listOf("0.5", "1800"),
            listOf("1000", "3000"),
        ).inOrder()
        assertThat(rows.first().second.single().toDouble()).isNotEqualTo(known.getValue("Bmr.KG").toDouble())
    }
}
