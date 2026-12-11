package app.kalil.ui.med.area

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartSeries
import app.kalil.core.chart.ChartTopic
import app.kalil.ui.components.ChartBand
import app.kalil.ui.components.KalilChart
import app.kalil.ui.components.PLOT_TAG
import app.kalil.ui.components.bandSpans
import app.kalil.ui.components.markIndices
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/**
 * 016 T732 (FR-MA73, SC-MA6, F94 E2/E3, plan §6.1): the estimate is never advice — only the chart card's files read
 * `DoseLevel`, the level chart has no threshold or band, nothing writes it; and the weight plot's new overlays leave
 * the
 * 1.9.6 plot as it was (the 015 goldens stay byte-identical: `verifyRoborazziDebug`) and keep the line's colour.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class T732NeverAdviceTest {
    @get:Rule val compose = createComposeRule()

    private val main = File("src/main/kotlin")

    @Test
    fun `SC-MA6 F94 E3 only the chart, its readout, TalkBack summary, table and How sheet read DoseLevel`() {
        val readers = main.walkTopDown().filter { it.extension == "kt" && "DoseLevel" in it.readText() }
            .map { it.name }.toList()
        assertThat(readers).containsExactly("MedCharts.kt", "MedChartCard.kt", "LevelChart.kt")
        // Nothing stores it: no repository, DAO, worker, notification or backup file names it.
        val level = File(main, "app/kalil/ui/med/area/LevelChart.kt").readText()
        listOf("HorizontalLine", "HorizontalBox", "BandDecoration", "ChartBand", "colorScale").forEach {
            assertWithMessage("the level chart draws $it").that(level).doesNotContain(it)
        }
        // One accent, never a colour by value (FR-MA73).
        assertThat(Regex("roles\\.(\\w+)").findAll(level).map { it.groupValues[1] }.toSet())
            .containsExactly("accent")
    }

    @Test
    fun `FR-MA77 bands and ▲ map to the points that hold their days, outside days drop`() {
        val today = LocalDate.of(2026, 12, 10)
        val points = ChartSeries.weightSpan(emptyMap(), emptyMap(), today.minusDays(9), today)
        val bands = listOf(
            ChartBand(today.minusDays(30), today.minusDays(6), "a"),
            ChartBand(today.minusDays(5), today, "b"),
            ChartBand(today.minusDays(60), today.minusDays(40), "gone"),
        )
        assertThat(bandSpans(points, bands)).containsExactly(Triple(0, 3, "a"), Triple(4, 9, "b")).inOrder()
        assertThat(markIndices(points, listOf(today.minusDays(20), today.minusDays(9), today, today)))
            .containsExactly(0, 9).inOrder()
    }

    @Test
    fun `plan 6_1 a band behind the line keeps the line's colour`() {
        val today = LocalDate.of(2026, 12, 10)
        val trend = (0..29L).associate { today.minusDays(it) to 95.0 - it * 0.05 }
        val points = ChartSeries.weightSpan(emptyMap(), trend, today.minusDays(29), today)
        var accent = 0
        var bands by mutableStateOf(emptyList<ChartBand>())
        compose.setContent {
            KalilTheme {
                accent = KalilTheme.area.weight.accent.toArgb()
                KalilChart(
                    ChartTopic.WEIGHT,
                    ChartRange.MONTH,
                    points,
                    goal = null,
                    firstWeek = false,
                    onRangeChange = {},
                    modifier = Modifier.width(380.dp),
                    bands = bands,
                    customFrom = points.first().start,
                )
            }
        }

        fun lineInk(): Int {
            compose.waitForIdle()
            val image = compose.onNodeWithTag(PLOT_TAG).captureToImage()
            val pixels = IntArray(image.width * image.height)
            image.readPixels(pixels)
            return pixels.count { it == accent }
        }
        val plain = lineInk()
        bands = listOf(ChartBand(today.minusDays(29), today, "On 2.5 mg"))
        val banded = lineInk()
        assertThat(plain).isGreaterThan(0)
        assertThat(banded.toDouble()).isWithin(plain * 0.15).of(plain.toDouble())
    }
}
