package app.kalil.ui.progress

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate

/** T227 (US-D7 #1): range chips keep the last N days, re-indexed, dates shifted; All keeps everything. */
class ChartRangeTest {
    private val state = ProgressUiState(
        trend = (0 until 60).map { 95.0 - it * 0.05 },
        weighIns = listOf(5 to 95.1, 50 to 92.6, 59 to 92.0),
        firstDay = LocalDate.of(2026, 9, 10),
    )

    @Test
    fun `two weeks - last 14 days only, weigh-ins re-indexed, first day moved`() {
        val w = state.windowed(ChartRange.TWO_WEEKS)
        assertThat(w.trend).hasSize(14)
        assertThat(w.trend.first()).isEqualTo(state.trend[46])
        assertThat(w.weighIns).containsExactly(4 to 92.6, 13 to 92.0).inOrder()
        assertThat(w.firstDay).isEqualTo(LocalDate.of(2026, 9, 10).plusDays(46))
    }

    @Test
    fun `all, or a range longer than the data - unchanged`() {
        assertThat(state.windowed(ChartRange.ALL)).isEqualTo(state)
        assertThat(state.windowed(ChartRange.THREE_MONTHS)).isEqualTo(state)
    }

    @Test
    fun `goal line - shown when near the weights, left out when it would flatten the chart`() {
        assertThat(goalNear(90.0, listOf(95.0, 92.0))).isTrue()
        assertThat(goalNear(75.0, listOf(95.0, 92.0))).isFalse()
        assertThat(goalNear(75.0, emptyList())).isTrue()
    }
}
