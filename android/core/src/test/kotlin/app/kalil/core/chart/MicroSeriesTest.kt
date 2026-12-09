package app.kalil.core.chart

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * 015 T702b (FR-D40, A-11(d), A-43; F85 E3): a micro-workouts day is the count of DONE logs. A day before his first
 * micro log of any status is EMPTY (unknown, a dot); from that day on, a day with no DONE log is a real 0.
 */
class MicroSeriesTest {
    private val today = LocalDate.of(2026, 12, 9)
    private val d = { n: Long -> today.minusDays(n) }

    @Test
    fun `F85_E3 before the first log EMPTY - from it a day without a DONE log is a real 0`() {
        val days = ChartSeries.micro(done = listOf(d(3), d(3), d(1)), firstLog = d(4), today = today, since = d(10))
        val points = ChartSeries.series(days, today, ChartRange.WEEK)
        assertThat(points.map { it.value }).containsExactly(null, null, 0.0, 2.0, 0.0, 1.0, 0.0).inOrder()
        assertThat(points[1].kind).isEqualTo(ChartDayKind.EMPTY)
        assertThat(points[2].kind).isEqualTo(ChartDayKind.LOGGED)
        assertThat(points.last().kind).isEqualTo(ChartDayKind.TODAY)
        assertThat(days.values.all { it.target == null }).isTrue() // no goal
    }

    @Test
    fun `no micro log ever - every day is EMPTY`() {
        val days = ChartSeries.micro(done = emptyList(), firstLog = null, today = today, since = d(10))
        assertThat(days).isEmpty()
    }

    @Test
    fun `a first log before the window - every day of the window counts`() {
        val days = ChartSeries.micro(done = listOf(d(2)), firstLog = d(40), today = today, since = d(5))
        assertThat(days.keys).containsExactlyElementsIn((0L..5L).map(d))
        assertThat(days[d(2)]?.value).isEqualTo(1.0)
    }

    @Test
    fun `MICRO is a chart topic`() {
        assertThat(ChartTopic.entries).contains(ChartTopic.MICRO)
    }
}
