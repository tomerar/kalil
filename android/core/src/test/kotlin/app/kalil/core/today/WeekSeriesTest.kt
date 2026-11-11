package app.kalil.core.today

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** T461 (DR-31, Goldfish #7): the 7-day series behind every detail sheet — oldest first, a missing day is null. */
class WeekSeriesTest {
    private val day = LocalDate.parse("2026-11-07")

    @Test
    fun `T461 the week is the 7 days ending on the last day, oldest first`() {
        assertThat(WeekSeries.days(day).map { it.toString() })
            .containsExactly(
                "2026-11-01",
                "2026-11-02",
                "2026-11-03",
                "2026-11-04",
                "2026-11-05",
                "2026-11-06",
                "2026-11-07",
            ).inOrder()
    }

    @Test
    fun `T461 a day without a value is null, never 0, and days outside the week are ignored`() {
        val week = WeekSeries.of(mapOf(day to 6240, day.minusDays(2) to 0, day.minusDays(9) to 999), day)
        assertThat(week).containsExactly(null, null, null, null, 0, null, 6240).inOrder()
    }

    @Test
    fun `T461 weight is the last weigh-in of each day`() {
        val points = listOf(
            DayValue(day, at = 20, value = 92.1),
            DayValue(day, at = 10, value = 92.6),
            DayValue(day.minusDays(3), at = 5, value = 93.0),
            DayValue(day.minusDays(8), at = 1, value = 95.0),
        )
        assertThat(WeekSeries.lastPerDay(points, day))
            .containsExactly(null, null, null, 93.0, null, null, 92.1).inOrder()
    }

    @Test
    fun `T461 workouts and quick exercises are counted per day, a day without any is 0`() {
        val done = listOf(day, day, day.minusDays(6), day.minusDays(7), day.plusDays(1))
        assertThat(WeekSeries.counts(done, day)).containsExactly(1, 0, 0, 0, 0, 0, 2).inOrder()
    }
}
