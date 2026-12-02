package app.kalil.core.coach

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T090 (US7 #1, #5, FR-063): the weekly numbers are deterministic; the narrative is optional. */
class WeeklySummaryStatsTest {
    private fun day(i: Int, kcal: Int?, water: Int = 2500, steps: Int? = 8000) =
        CoachDay("2026-11-0$i", kcal ?: 0, 100, water, logged = kcal != null, workout = false, steps = steps)

    @Test
    fun `averages over logged days only, water days met, workouts, steps, trend change`() {
        val week =
            listOf(
                day(1, 1800),
                day(2, 2000),
                day(3, null),
                day(4, 1900, water = 1000),
                day(5, 2100),
                day(6, 1700),
                day(7, null, steps = null),
            )
        val s = WeeklySummaryStats.compute(
            week,
            waterGoalMl = 2500,
            targetKcal = 1950,
            workoutsDone = 2,
            workoutsPlanned = 3,
            trendStartKg = 93.1,
            trendEndKg = 92.5,
        )
        assertThat(s.daysLogged).isEqualTo(5)
        assertThat(s.avgKcal).isEqualTo(1900)
        assertThat(s.daysOnTarget).isEqualTo(3) // ≤ target: 1800, 1900, 1700
        assertThat(s.waterDaysMet).isEqualTo(6) // all but day 4; unlogged days count too
        assertThat(s.workouts).isEqualTo("2/3")
        assertThat(s.avgSteps).isEqualTo(8000)
        assertThat(s.trendChangeKg).isWithin(1e-9).of(-0.6)
    }

    @Test
    fun `an empty week has no averages, not zeros`() {
        val s = WeeklySummaryStats.compute(emptyList(), 2500, 1950, 0, 3, null, null)
        assertThat(s.daysLogged).isEqualTo(0)
        assertThat(s.avgKcal).isNull()
        assertThat(s.avgSteps).isNull()
        assertThat(s.trendChangeKg).isNull()
    }

    @Test
    fun `markdown has the numbers and the narrative only when there is one`() {
        val s = WeeklySummaryStats.compute(listOf(day(1, 1800)), 2500, 1950, 1, 3, 93.0, 92.8)
        val md = WeeklySummaryStats.markdown("2026-11-01", s, narrative = null)
        assertThat(md).contains("2026-11-01")
        assertThat(md).contains("1800")
        assertThat(md).doesNotContain("## Coach")
        val withText = WeeklySummaryStats.markdown("2026-11-01", s, "Good week.")
        assertThat(withText).contains("## Notes")
        assertThat(withText).doesNotContain("## Narrative") // Claude's section in the repo file
    }

    @Test
    fun `week file name is the ISO week of the Monday after the Sunday start`() {
        assertThat(WeeklySummaryStats.isoWeekName(java.time.LocalDate.of(2026, 11, 1))).isEqualTo("2026-W45")
        assertThat(WeeklySummaryStats.isoWeekName(java.time.LocalDate.of(2026, 12, 27))).isEqualTo("2026-W53")
    }

    @Test
    fun `a day under the floor is not on target`() {
        val s = WeeklySummaryStats.compute(
            listOf(day(1, 1800), day(2, 300)),
            2500,
            1950,
            0,
            3,
            null,
            null,
            floorKcal = 1500,
        )
        assertThat(s.daysOnTarget).isEqualTo(1)
    }

    @Test
    fun `stats saved by v0_7_0 still decode (fixture)`() {
        val v070 = """{"daysLogged":5,"avgKcal":1900,"daysOnTarget":4,"avgProteinG":110,"waterDaysMet":6,""" +
            """"workouts":"2/3","avgSteps":7000,"trendChangeKg":-0.4}"""
        val s = kotlinx.serialization.json.Json.decodeFromString(WeeklyStats.serializer(), v070)
        assertThat(s.avgKcal).isEqualTo(1900)
    }

    @Test
    fun `F44_M1 days logged by the one rule, averages over counted food only (G8-19)`() {
        val week = listOf(
            day(1, 1800),
            // Only a pending photo or only „לא אכלתי“: logged, nothing counted.
            CoachDay("2026-11-02", 0, 0, 2500, logged = true, workout = false, counted = false),
            CoachDay("2026-11-03", 0, 0, 2500, logged = true, workout = false, counted = false),
            day(4, 2200),
            day(5, null),
        )
        val s = WeeklySummaryStats.compute(week, 2500, 2000, 0, 3, null, null, floorKcal = 1200)
        assertThat(s.daysLogged).isEqualTo(4)
        assertThat(s.avgKcal).isEqualTo(2000)
        assertThat(s.daysOnTarget).isEqualTo(1)
        assertThat(s.avgProteinG).isEqualTo(100)
    }
}
