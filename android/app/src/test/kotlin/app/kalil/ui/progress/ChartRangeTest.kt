package app.kalil.ui.progress

import app.kalil.core.chart.ChartDayKind
import app.kalil.core.chart.ChartRange
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate

/**
 * T227 (US-D7 #1), rewritten for 014 T668 (FR-G04, plan §3.1: `ChartRange` and `windowed` are replaced by `:core`
 * `ChartSeries`): a range keeps the last N days of the trend with each weigh-in on its own day; a range longer than
 * the data shows the days before it as empty (no trend, no weigh-in), never shifted.
 */
class ChartRangeTest {
    private val first = LocalDate.of(2026, 9, 10)
    private val state = ProgressUiState(
        trend = (0 until 60).map { 95.0 - it * 0.05 },
        weighIns = listOf(5 to 95.1, 54 to 92.6, 59 to 92.0),
        firstDay = first,
        today = first.plusDays(59),
    )

    @Test
    fun `week - the last 7 days only, weigh-ins on their own days, the first day moved`() {
        val w = state.weightPoints(ChartRange.WEEK)
        assertThat(w).hasSize(7)
        assertThat(w.first().start).isEqualTo(first.plusDays(53))
        assertThat(w.first().trend).isEqualTo(state.trend[53])
        assertThat(w.mapIndexedNotNull { i, p -> p.value?.let { i to it } })
            .containsExactly(1 to 92.6, 6 to 92.0).inOrder()
        assertThat(w.last().kind).isEqualTo(ChartDayKind.TODAY)
    }

    @Test
    fun `a range longer than the data - the days before it are empty, the data keeps its days`() {
        val q = state.weightPoints(ChartRange.QUARTER)
        assertThat(q).hasSize(91)
        assertThat(q.take(31).all { it.trend == null && it.value == null }).isTrue()
        assertThat(q.drop(31).map { it.trend }).containsExactlyElementsIn(state.trend).inOrder()
        assertThat(q[31 + 5].value).isEqualTo(95.1)
    }

    @Test
    fun `no clock day - the chart ends on the trend's last day`() {
        val w = state.copy(today = null).weightPoints(ChartRange.MONTH)
        assertThat(w.last().start).isEqualTo(first.plusDays(59))
        assertThat(w).hasSize(30)
    }

    @Test
    fun `goal line - shown when near the weights, left out when it would flatten the chart`() {
        assertThat(goalNear(90.0, listOf(95.0, 92.0))).isTrue()
        assertThat(goalNear(75.0, listOf(95.0, 92.0))).isFalse()
        assertThat(goalNear(75.0, emptyList())).isTrue()
    }
}
