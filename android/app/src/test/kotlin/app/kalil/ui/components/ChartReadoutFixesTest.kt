package app.kalil.ui.components

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartDayKind
import app.kalil.core.chart.ChartPoint
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 1.9.5 fix pass (acceptance 2026-12-08): what the chart readout says. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ChartReadoutFixesTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 9)

    private fun bucket(logged: Int, total: Int) =
        ChartPoint(today.minusDays(6), today, 1800.0, ChartDayKind.LOGGED, null, logged, total)

    /** The bucket readout's detail for each (N, M). */
    private fun bucketDetails(vararg counts: Pair<Int, Int>): List<String?> {
        val out = mutableListOf<String?>()
        compose.setContent {
            counts.forEach { (n, m) ->
                out += readoutText(ChartTopic.CALORIES, ChartRange.QUARTER, listOf(bucket(n, m)), null, 0).detail
            }
        }
        compose.waitForIdle()
        return out
    }

    @Test
    fun `BUG-188 en - a bucket of one day says 1 day, not 1 days`() {
        assertThat(bucketDetails(1 to 1, 2 to 2, 3 to 6)).containsExactly(
            "Daily average · 1 of 1 day logged",
            "Daily average · 2 of 2 days logged",
            "Daily average · 3 of 6 days logged",
        ).inOrder()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `BUG-188 he - יום אחד, יומיים and N ימים - never 1 ימים`() {
        val (one, two, six) = bucketDetails(1 to 1, 2 to 2, 3 to 6)
        assertThat(one).contains("יום אחד")
        assertThat(two).contains("יומיים")
        assertThat(six).contains("6 ימים")
        listOf(one, two, six).forEach { assertThat(it).doesNotContainMatch("\\b[12] ימים") }
    }
}
