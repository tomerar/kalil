package app.kalil.core.chart

import app.kalil.core.day.DayStateKind
import app.kalil.core.habits.WorkoutStats
import app.kalil.core.history.DayTotals
import app.kalil.core.logicalday.LogicalDay
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

/**
 * 014 T668 SC-G1 (FR-G03, FR-G04, plan §3.1, A-6, A-32): every chart's points come from `ChartSeries` — the four
 * ranges, the FR-G03 day kinds (008 A-4 for calories), per-day targets, the water goal, the rolling week, the logical
 * day start, DST, a year boundary, weight daily points and clean ticks.
 */
class ChartSeriesTest {
    private val today = LocalDate.of(2026, 12, 9) // a Wednesday

    private fun totals(
        day: LocalDate,
        kcal: Int = 1800,
        entries: Int = 3,
        state: DayStateKind? = null,
        pending: Int = 0,
    ) = DayTotals(
        day,
        kcal,
        meals = entries,
        entries = entries,
        markedComplete = false,
        state = state,
        pendingPhotos = pending,
    )

    private fun cal(t: DayTotals?, target: Double = 1950.0) = DayInput.calories(t, target)

    // ---- windows ---------------------------------------------------------------------------------------------------

    @Test
    fun `F81_G1 WEEK is the last 7 days and MONTH the last 30, oldest first, ending today`() {
        val week = ChartSeries.series(emptyMap(), today, ChartRange.WEEK)
        assertThat(week).hasSize(7)
        assertThat(week.first().start).isEqualTo(today.minusDays(6))
        assertThat(week.last().start).isEqualTo(today)
        assertThat(week.map { it.start }).isInStrictOrder()
        val month = ChartSeries.series(emptyMap(), today, ChartRange.MONTH)
        assertThat(month).hasSize(30)
        assertThat(month.first().start).isEqualTo(today.minusDays(29))
        assertThat(month.all { it.start == it.end && it.totalDays == 1 }).isTrue()
    }

    @Test
    fun `F81_G1 QUARTER is 13 rolling 7-day buckets ending today`() {
        val q = ChartSeries.series(emptyMap(), today, ChartRange.QUARTER)
        assertThat(q).hasSize(13)
        assertThat(q.last().end).isEqualTo(today)
        assertThat(q.last().start).isEqualTo(today.minusDays(6))
        assertThat(q.first().start).isEqualTo(today.minusDays(90))
        q.zipWithNext().forEach { (a, b) -> assertThat(b.start).isEqualTo(a.end.plusDays(1)) }
        assertThat(q.dropLast(1).all { it.totalDays == 7 }).isTrue()
        assertThat(q.last().totalDays).isEqualTo(6) // on purpose (BUG-189): today is not a day that can count
    }

    @Test
    fun `F81_G1 YEAR is the 12 calendar months ending this month - the last one ends today`() {
        val y = ChartSeries.series(emptyMap(), today, ChartRange.YEAR)
        assertThat(y).hasSize(12)
        assertThat(y.first().start).isEqualTo(LocalDate.of(2026, 1, 1))
        assertThat(y.first().end).isEqualTo(LocalDate.of(2026, 1, 31))
        assertThat(y.last().start).isEqualTo(LocalDate.of(2026, 12, 1))
        assertThat(y.last().end).isEqualTo(today)
        assertThat(y.last().totalDays).isEqualTo(8) // on purpose (BUG-189): 1-8 December, today (9th) left out
    }

    @Test
    fun `F81_E3 YEAR across January 1 - February last year to this January`() {
        val jan = LocalDate.of(2027, 1, 15)
        val y = ChartSeries.series(emptyMap(), jan, ChartRange.YEAR)
        assertThat(y.map { YearMonth.from(it.start) })
            .containsExactlyElementsIn((11 downTo 0).map { YearMonth.of(2027, 1).minusMonths(it.toLong()) })
            .inOrder()
        assertThat(y.first().start).isEqualTo(LocalDate.of(2026, 2, 1))
        assertThat(y.first().totalDays).isEqualTo(28)
        assertThat(ChartSeries.days(ChartRange.YEAR, jan).first()).isEqualTo(LocalDate.of(2026, 2, 1))
    }

    @Test
    fun `F81_E3 DST - a 25-hour day is one point, and the week still has 7 consecutive days`() {
        val zone = ZoneId.of("Asia/Jerusalem") // summer time ends 2026-10-25 02:00
        // The logical day 24.10 runs 24.10 04:00 → 25.10 04:00, across the change: 25 hours.
        val (start, end) = LogicalDay.bounds(LocalDate.of(2026, 10, 24), zone)
        assertThat(end - start).isEqualTo(25 * 3_600_000L)
        val after = LocalDate.of(2026, 10, 28)
        val week = ChartSeries.days(ChartRange.WEEK, after)
        assertThat(week).containsExactlyElementsIn((6 downTo 0).map { after.minusDays(it.toLong()) }).inOrder()
        assertThat(week).contains(LocalDate.of(2026, 10, 24))
    }

    @Test
    fun `F81_E3 the day start - 05 00 belongs to today with the default 4, to yesterday with a day start of 6`() {
        val zone = ZoneId.of("Asia/Jerusalem")
        val at = LocalDateTime.of(2026, 12, 9, 5, 0).atZone(zone).toInstant().toEpochMilli()
        val withFour = LogicalDay.of(at, zone, LogicalDay.DEFAULT_DAY_START_HOUR)
        val withSix = LogicalDay.of(at, zone, 6)
        assertThat(withFour).isEqualTo(today)
        assertThat(withSix).isEqualTo(today.minusDays(1))
        // The chart ends on the logical today it is given: with a day start of 6, 05:00 still shows yesterday as today.
        val input = mapOf(today.minusDays(1) to cal(totals(today.minusDays(1))))
        assertThat(ChartSeries.series(input, withSix, ChartRange.WEEK).last().kind).isEqualTo(ChartDayKind.TODAY)
        assertThat(ChartSeries.series(input, withFour, ChartRange.WEEK).last().kind).isEqualTo(ChartDayKind.TODAY)
        assertThat(ChartSeries.series(input, withFour, ChartRange.WEEK)[5].kind).isEqualTo(ChartDayKind.LOGGED)
    }

    @Test
    fun `G1 the rolling week is not the D-73 Sunday-to-Saturday week`() {
        val rolling = ChartSeries.days(ChartRange.WEEK, today)
        val d73Start = WorkoutStats.weekStart(today)
        assertThat(d73Start).isEqualTo(LocalDate.of(2026, 12, 6))
        assertThat(rolling.first()).isEqualTo(LocalDate.of(2026, 12, 3))
        assertThat(rolling.first()).isNotEqualTo(d73Start)
    }

    // ---- day kinds (FR-G03, A-6) -----------------------------------------------------------------------------------

    @Test
    fun `F81_M1 every day kind of the FR-G03 table, in A-6's order`() {
        val d = { n: Long -> today.minusDays(n) }
        val input = mapOf(
            d(6) to cal(totals(d(6), kcal = 1900)), // LOGGED
            d(5) to cal(totals(d(5), kcal = 0, entries = 0, state = DayStateKind.FASTED)), // FASTED
            d(4) to cal(totals(d(4), kcal = 900, state = DayStateKind.PARTIAL)), // PARTIAL
            d(3) to cal(totals(d(3), kcal = 600, pending = 1)), // PENDING
            // d(2) nothing at all → EMPTY
            d(1) to cal(totals(d(1), kcal = 2400)), // LOGGED, over target
            today to cal(totals(today, kcal = 1100, pending = 1)), // TODAY wins over PENDING
        )
        val points = ChartSeries.series(input, today, ChartRange.WEEK)
        assertThat(points.map { it.kind }).containsExactly(
            ChartDayKind.LOGGED,
            ChartDayKind.FASTED,
            ChartDayKind.PARTIAL,
            ChartDayKind.PENDING,
            ChartDayKind.EMPTY,
            ChartDayKind.LOGGED,
            ChartDayKind.TODAY,
        ).inOrder()
        assertThat(points.map { it.value }).containsExactly(1900.0, 0.0, 900.0, 600.0, null, 2400.0, 1100.0).inOrder()
    }

    @Test
    fun `F81_B1 a FASTED day is a real 0 and counts in the average as 0`() {
        val input = mapOf(
            today.minusDays(2) to cal(totals(today.minusDays(2), kcal = 2000)),
            today.minusDays(1) to cal(totals(today.minusDays(1), kcal = 0, entries = 0, state = DayStateKind.FASTED)),
        )
        val points = ChartSeries.series(input, today, ChartRange.WEEK)
        assertThat(points[5].value).isEqualTo(0.0)
        val s = ChartSeries.summary(points, ChartSeries::okCalories)
        assertThat(s.daysCounted).isEqualTo(2)
        assertThat(s.average).isEqualTo(1000.0)
        // on purpose (015 FR-D06, A-21): min/max come from LOGGED days only — a fast is never „הכי נמוך 0“.
        assertThat(s.min).isEqualTo(2000.0)
        assertThat(s.max).isEqualTo(2000.0)
    }

    @Test
    fun `F85_B1 a range of FASTED days only - average 0, no lowest, no highest`() {
        val input = (1L..3L).associate { n ->
            today.minusDays(n) to cal(totals(today.minusDays(n), kcal = 0, entries = 0, state = DayStateKind.FASTED))
        }
        val s = ChartSeries.summary(ChartSeries.series(input, today, ChartRange.WEEK), ChartSeries::okCalories)
        assertThat(s.average).isEqualTo(0.0)
        assertThat(s.daysCounted).isEqualTo(3)
        assertThat(s.min).isNull()
        assertThat(s.max).isNull()
    }

    @Test
    fun `F85_M1 min and max over LOGGED days only - buckets too, FASTED still in the average and the count`() {
        val d = { n: Long -> today.minusDays(n) }
        val input = mapOf(
            d(20) to cal(totals(d(20), kcal = 1500)),
            d(13) to cal(totals(d(13), kcal = 0, entries = 0, state = DayStateKind.FASTED)),
            d(9) to cal(totals(d(9), kcal = 400, state = DayStateKind.PARTIAL)),
            d(2) to cal(totals(d(2), kcal = 2100)),
        )
        val s = ChartSeries.summary(ChartSeries.series(input, today, ChartRange.QUARTER), ChartSeries::okCalories)
        assertThat(s.min).isEqualTo(1500.0)
        assertThat(s.max).isEqualTo(2100.0)
        assertThat(s.average).isEqualTo(1200.0) // (1,500 + 0 + 2,100) / 3
        assertThat(s.daysCounted).isEqualTo(3)
    }

    @Test
    fun `F81_G1 A-6 FASTED with an entry is LOGGED with its kcal - FASTED with a pending photo is PENDING`() {
        val withFood = cal(totals(today.minusDays(1), kcal = 450, entries = 1, state = DayStateKind.FASTED))
        val withPhoto = cal(totals(today.minusDays(2), kcal = 0, entries = 1, state = DayStateKind.FASTED, pending = 1))
        assertThat(ChartSeries.kind(withFood, today.minusDays(1), today)).isEqualTo(ChartDayKind.LOGGED)
        assertThat(withFood.value).isEqualTo(450.0)
        assertThat(ChartSeries.kind(withPhoto, today.minusDays(2), today)).isEqualTo(ChartDayKind.PENDING)
    }

    @Test
    fun `F81_B1 an unlogged day is EMPTY with no value - never a 0`() {
        val points = ChartSeries.series(emptyMap(), today, ChartRange.WEEK)
        assertThat(points.take(6).map { it.kind }.toSet()).containsExactly(ChartDayKind.EMPTY)
        assertThat(points.all { it.value == null }).isTrue()
        assertThat(ChartSeries.kind(cal(null), today.minusDays(1), today)).isEqualTo(ChartDayKind.EMPTY)
    }

    @Test
    fun `F81_M1 averages count LOGGED and FASTED only - PARTIAL, PENDING and TODAY are left out`() {
        val d = { n: Long -> today.minusDays(n) }
        val input = mapOf(
            d(4) to cal(totals(d(4), kcal = 2000)),
            d(3) to cal(totals(d(3), kcal = 500, state = DayStateKind.PARTIAL)),
            d(2) to cal(totals(d(2), kcal = 300, pending = 2)),
            d(1) to cal(totals(d(1), kcal = 1800)),
            today to cal(totals(today, kcal = 200)),
        )
        val s = ChartSeries.summary(ChartSeries.series(input, today, ChartRange.WEEK), ChartSeries::okCalories)
        assertThat(s.daysCounted).isEqualTo(2)
        assertThat(s.average).isEqualTo(1900.0)
        assertThat(s.min).isEqualTo(1800.0)
        assertThat(s.max).isEqualTo(2000.0)
        assertThat(s.daysOk).isEqualTo(2) // both within ±10 % of 1,950
    }

    @Test
    fun `nothing counted - no average, no min, no max`() {
        val s = ChartSeries.summary(ChartSeries.series(emptyMap(), today, ChartRange.WEEK), ChartSeries::okCalories)
        assertThat(s.average).isNull()
        assertThat(s.min).isNull()
        assertThat(s.max).isNull()
        assertThat(s.daysCounted).isEqualTo(0)
    }

    // ---- targets ---------------------------------------------------------------------------------------------------

    @Test
    fun `F81_E2 each point carries its own day's target`() {
        val d = { n: Long -> today.minusDays(n) }
        val input = (0L..6L).associate { n -> d(n) to cal(totals(d(n)), target = if (n >= 3) 2100.0 else 1950.0) }
        val points = ChartSeries.series(input, today, ChartRange.WEEK)
        assertThat(points.map { it.target })
            .containsExactly(2100.0, 2100.0, 2100.0, 2100.0, 1950.0, 1950.0, 1950.0).inOrder()
    }

    @Test
    fun `F81_E2 a bucket's target is the average of its days' targets`() {
        val input = (0L..90L).associate { n ->
            today.minusDays(n) to cal(totals(today.minusDays(n)), target = if (n < 3) 2000.0 else 1900.0)
        }
        val q = ChartSeries.series(input, today, ChartRange.QUARTER)
        assertThat(q.first().target).isEqualTo(1900.0)
        assertThat(q.last().target).isWithin(1e-9).of((3 * 2000.0 + 4 * 1900.0) / 7)
    }

    @Test
    fun `ok rules - calories within 10 percent, steps at or above the goal, protein at 90 percent`() {
        assertThat(ChartSeries.okCalories(1755.0, 1950.0)).isTrue()
        assertThat(ChartSeries.okCalories(2145.0, 1950.0)).isTrue()
        assertThat(ChartSeries.okCalories(2200.0, 1950.0)).isFalse()
        assertThat(ChartSeries.okCalories(1700.0, null)).isFalse()
        assertThat(ChartSeries.okSteps(8000.0, 8000.0)).isTrue()
        assertThat(ChartSeries.okSteps(7999.0, 8000.0)).isFalse()
        assertThat(ChartSeries.okProtein(126.0, 140.0)).isTrue()
        assertThat(ChartSeries.okProtein(125.0, 140.0)).isFalse()
    }

    // ---- buckets ---------------------------------------------------------------------------------------------------

    @Test
    fun `G1 a bucket averages its counted days and says how many were logged`() {
        val d = { n: Long -> today.minusDays(n) }
        val input = mapOf(
            d(1) to cal(totals(d(1), kcal = 2000)),
            d(2) to cal(totals(d(2), kcal = 0, entries = 0, state = DayStateKind.FASTED)),
            d(3) to cal(totals(d(3), kcal = 700, state = DayStateKind.PARTIAL)),
            today to cal(totals(today, kcal = 400)),
        )
        val last = ChartSeries.series(input, today, ChartRange.QUARTER).last()
        assertThat(last.kind).isEqualTo(ChartDayKind.LOGGED)
        assertThat(last.value).isEqualTo(1000.0)
        assertThat(last.loggedDays).isEqualTo(2)
        assertThat(last.totalDays).isEqualTo(6) // on purpose (BUG-189): today left out of M as of N
        val empty = ChartSeries.series(input, today, ChartRange.QUARTER).first()
        assertThat(empty.kind).isEqualTo(ChartDayKind.EMPTY)
        assertThat(empty.value).isNull()
        assertThat(empty.loggedDays).isEqualTo(0)
    }

    @Test
    fun `G1 BUG-161 the summary of buckets counts days, not buckets`() {
        // FR-G07 „ימים קרובים ליעד“ / „ממוצע ליום“ speak of days: 90 counted days (today never counts), not 13 weeks.
        val input = (0L..90L).associate { n -> today.minusDays(n) to cal(totals(today.minusDays(n), kcal = 2000)) }
        val q = ChartSeries.series(input, today, ChartRange.QUARTER)
        val s = ChartSeries.summary(q, ChartSeries::okCalories)
        assertThat(s.daysCounted).isEqualTo(90)
        assertThat(s.daysOk).isEqualTo(90) // 2,000 is within ±10 % of each day's 1,950
        assertThat(s.average).isEqualTo(2000.0)
    }

    @Test
    fun `G1 BUG-161 the bucketed average is over the logged days - a 1-day week weighs one day`() {
        // Review M1: a week with one 3,000 kcal day and a week with seven 1,500 kcal days → (3,000 + 7 × 1,500) / 8.
        val fullWeek = (7L..13L).map { today.minusDays(it) } // the bucket before today's: all 7 days at 1,500
        val oneDay = today.minusDays(14) // the bucket before that: one day at 3,000
        val input = buildMap {
            put(oneDay, cal(totals(oneDay, kcal = 3000)))
            fullWeek.forEach { put(it, cal(totals(it, kcal = 1500))) }
        }
        val q = ChartSeries.series(input, today, ChartRange.QUARTER)
        val s = ChartSeries.summary(q, ChartSeries::okCalories)
        assertThat(q.map { it.loggedDays }.takeLast(3)).containsExactly(1, 7, 0).inOrder()
        assertThat(s.daysCounted).isEqualTo(8)
        assertThat(s.average).isWithin(1e-9).of((3000.0 + 7 * 1500.0) / 8)
        assertThat(s.min).isEqualTo(1500.0)
        assertThat(s.max).isEqualTo(3000.0)
        // Each day meets its own target: 1,500 and 3,000 are both outside ±10 % of 1,950.
        assertThat(s.daysOk).isEqualTo(0)
    }

    // ---- other topics (A-6) ----------------------------------------------------------------------------------------

    @Test
    fun `F81_G1 water - each point carries the water goal, and a FASTED day keeps its real ml`() {
        val goal = 2500.0
        val input = mapOf(
            today.minusDays(1) to DayInput.measured(1800.0, goal), // a FASTED calorie day: water is still water
            today to DayInput.measured(900.0, goal),
        )
        val points = ChartSeries.series(input, today, ChartRange.WEEK)
        assertThat(points[5].kind).isEqualTo(ChartDayKind.LOGGED)
        assertThat(points[5].value).isEqualTo(1800.0)
        assertThat(points[6].kind).isEqualTo(ChartDayKind.TODAY)
        assertThat(points[0].kind).isEqualTo(ChartDayKind.EMPTY)
        assertThat(points.filter { it.value != null }.map { it.target }.toSet()).containsExactly(goal)
    }

    @Test
    fun `A-32 protein - an entry with kcal and no macros marks the day as partial data`() {
        assertThat(ChartSeries.missingProtein(kcal = 300.0, protein = 0.0, carbs = 0.0, fat = 0.0)).isTrue()
        assertThat(ChartSeries.missingProtein(kcal = 300.0, protein = 0.0, carbs = 40.0, fat = 5.0)).isFalse()
        assertThat(ChartSeries.missingProtein(kcal = 0.0, protein = 0.0, carbs = 0.0, fat = 0.0)).isFalse()
        val input = mapOf(today.minusDays(1) to DayInput.measured(95.0, 140.0, missingProtein = true))
        val p = ChartSeries.series(input, today, ChartRange.WEEK)[5]
        assertThat(p.partialData).isTrue()
        assertThat(p.kind).isEqualTo(ChartDayKind.LOGGED)
    }

    @Test
    fun `BUG-165 A-32 a protein day of quick calories only is unknown, not a counted 0`() {
        // Review L1: every item has kcal and no macros → 0 g summed; its protein is unknown, so no 0 bar, no average.
        val unknown = DayInput.protein(0.0, 140.0, missing = 2)
        assertThat(unknown.value).isNull()
        val known = DayInput.protein(95.0, 140.0, missing = 1)
        assertThat(known.value).isEqualTo(95.0)
        assertThat(known.missingProtein).isTrue()
        assertThat(DayInput.protein(0.0, 140.0, missing = 0).value).isEqualTo(0.0) // a real 0 (e.g. only fruit)
        val input = mapOf(
            today.minusDays(2) to DayInput.protein(120.0, 140.0, missing = 0),
            today.minusDays(1) to unknown,
        )
        val points = ChartSeries.series(input, today, ChartRange.WEEK)
        assertThat(points[5].kind).isEqualTo(ChartDayKind.EMPTY)
        val s = ChartSeries.summary(points, ChartSeries::okProtein)
        assertThat(s.daysCounted).isEqualTo(1)
        assertThat(s.average).isEqualTo(120.0)
    }

    // ---- weight ----------------------------------------------------------------------------------------------------

    @Test
    fun `F81_G1 weight - daily points, a trend on days without a weigh-in, today marked`() {
        val weighIns = mapOf(today.minusDays(6) to 93.0, today.minusDays(2) to 92.4, today to 92.5)
        val trend = (0L..6L).associate { n -> today.minusDays(n) to 92.4 + n * 0.1 }
        val points = ChartSeries.weight(weighIns, trend, today, ChartRange.WEEK)
        assertThat(points).hasSize(7)
        assertThat(points[1].value).isNull()
        assertThat(points[1].trend).isEqualTo(trend[today.minusDays(5)])
        assertThat(points[1].kind).isEqualTo(ChartDayKind.EMPTY)
        assertThat(points[4].kind).isEqualTo(ChartDayKind.LOGGED)
        assertThat(points[4].value).isEqualTo(92.4)
        assertThat(points[6].kind).isEqualTo(ChartDayKind.TODAY)
        assertThat(points[6].value).isEqualTo(92.5)
    }

    @Test
    fun `G1 weight plots daily points in every range - YEAR is one point per day of the 12 months`() {
        val trend = (0L..400L).associate { n -> today.minusDays(n) to 100.0 - (400 - n) * 0.02 }
        val y = ChartSeries.weight(emptyMap(), trend, today, ChartRange.YEAR)
        assertThat(y.first().start).isEqualTo(LocalDate.of(2026, 1, 1))
        assertThat(y.last().start).isEqualTo(today)
        assertThat(y.all { it.start == it.end }).isTrue()
        assertThat(ChartSeries.weight(emptyMap(), trend, today, ChartRange.QUARTER)).hasSize(91)
    }

    @Test
    fun `F81_B2 a falling weight is a falling series, oldest first, today last`() {
        val trend = (0L..29L).associate { n -> today.minusDays(n) to 90.0 + n * 0.1 }
        val points = ChartSeries.weight(emptyMap(), trend, today, ChartRange.MONTH)
        assertThat(points.map { it.trend }).isInStrictOrder(compareByDescending<Double?> { it })
        assertThat(points.last().trend).isEqualTo(90.0)
    }

    @Test
    fun `weight summary - trend now, change in the period, weigh-ins and the lowest`() {
        val weighIns = mapOf(today.minusDays(20) to 95.0, today.minusDays(10) to 93.1, today.minusDays(1) to 93.4)
        val trend = (0L..29L).associate { n -> today.minusDays(n) to 92.0 + n * 0.1 }
        val s = ChartSeries.weightSummary(ChartSeries.weight(weighIns, trend, today, ChartRange.MONTH))
        assertThat(s.trendNow).isEqualTo(92.0)
        assertThat(s.change).isWithin(1e-9).of(-2.9)
        assertThat(s.weighIns).isEqualTo(3)
        assertThat(s.lowest).isEqualTo(93.1)
    }

    // ---- ticks -----------------------------------------------------------------------------------------------------

    @Test
    fun `F81_E1 ticks are clean numbers - calories from 0`() {
        assertThat(ChartSeries.ticks(0.0, 2156.0, startAtZero = true)).containsExactly(0.0, 1000.0, 2000.0, 3000.0)
            .inOrder()
        assertThat(ChartSeries.ticks(0.0, 12_400.0, startAtZero = true))
            .containsExactly(0.0, 5000.0, 10_000.0, 15_000.0).inOrder()
    }

    @Test
    fun `F81_E1 F85 E2 ticks stay clean for spans of 0_1 to 100 kg and 0 to 40,000 steps - 4 on the card, 5 full`() {
        val cases = listOf(
            Triple(92.0, 92.1, false),
            Triple(91.95, 92.05, false),
            Triple(88.0, 95.0, false),
            Triple(60.0, 160.0, false),
            Triple(0.0, 40_000.0, true),
            Triple(0.0, 7.0, true),
            Triple(50.0, 50.0, false),
        )
        val clean = listOf(1.0, 2.0, 2.5, 5.0)
        // 015 FR-D02: the card allows 4 ticks, the full view 5.
        cases.flatMap { c -> listOf(4, 5).map { c to it } }.forEach { (case, most) ->
            val (min, max, zero) = case
            val t = ChartSeries.ticks(min, max, zero, maxTicks = most)
            assertThat(t.size).isAtLeast(2)
            assertThat(t.size).isAtMost(most)
            assertThat(t.first()).isAtMost(if (zero) 0.0 else min)
            assertThat(t.last()).isAtLeast(max)
            val step = t[1] - t[0]
            val mantissa = step / Math.pow(10.0, Math.floor(Math.log10(step)))
            assertThat(clean.any { kotlin.math.abs(it - mantissa) < 1e-6 }).isTrue()
            t.zipWithNext().forEach { (a, b) -> assertThat(b - a).isWithin(step * 1e-6).of(step) }
            t.forEach { v -> assertThat(kotlin.math.abs(v / step - Math.round(v / step))).isLessThan(1e-6) }
        }
    }

    // ---- fixtures --------------------------------------------------------------------------------------------------

    @Test
    fun `fixture 60 days - the month has 30 points and the quarter counts only what exists`() {
        val f = ChartFixtures.days60(today)
        assertThat(f).hasSize(60)
        val month = ChartSeries.series(f, today, ChartRange.MONTH)
        assertThat(month).hasSize(30)
        assertThat(month.map { it.kind }.toSet()).containsAtLeast(
            ChartDayKind.LOGGED,
            ChartDayKind.FASTED,
            ChartDayKind.PARTIAL,
            ChartDayKind.PENDING,
            ChartDayKind.EMPTY,
            ChartDayKind.TODAY,
        )
        val q = ChartSeries.series(f, today, ChartRange.QUARTER)
        assertThat(q.take(4).all { it.kind == ChartDayKind.EMPTY }).isTrue() // before the data
    }

    @Test
    fun `fixture 400 days - the year has 12 months and every bucket's days add up`() {
        val f = ChartFixtures.days400(today)
        assertThat(f).hasSize(400)
        val y = ChartSeries.series(f, today, ChartRange.YEAR)
        assertThat(y).hasSize(12)
        // on purpose (BUG-189): every day of the year but today, which never counts
        assertThat(y.sumOf { it.totalDays }).isEqualTo(ChartSeries.days(ChartRange.YEAR, today).size - 1)
        val counted = ChartSeries.days(ChartRange.YEAR, today).count { d ->
            ChartSeries.kind(f[d], d, today) in setOf(ChartDayKind.LOGGED, ChartDayKind.FASTED)
        }
        assertThat(y.sumOf { it.loggedDays }).isEqualTo(counted)
    }

    // ---- the first week (T680, FR-V41) -------------------------------------------------------------------------

    @Test
    fun `FR-V41 the first week - the days that exist, no average until a week of data`() {
        // on purpose (BUG-176): firstWeek reads his stored days, not a range's points — same cases, same answers.
        val cal = { t: DayTotals -> DayInput.calories(t, 1950.0) }
        val d = { n: Long -> today.minusDays(n) }
        assertThat(ChartSeries.firstWeek(emptyMap(), today)).isTrue()
        assertThat(ChartSeries.firstWeek(mapOf(today to cal(totals(today, kcal = 400))), today)).isTrue()
        val six = mapOf(d(5) to cal(totals(d(5))), d(1) to cal(totals(d(1))))
        assertThat(ChartSeries.firstWeek(six, today)).isTrue()
        val seven = mapOf(d(6) to cal(totals(d(6))), d(1) to cal(totals(d(1))))
        assertThat(ChartSeries.firstWeek(seven, today)).isFalse()
    }

    @Test
    fun `FR-V41 a fasted first day counts as a day that exists - and an empty gap does not`() {
        val cal = { t: DayTotals -> DayInput.calories(t, 1950.0) }
        val d = { n: Long -> today.minusDays(n) }
        val fasted = mapOf(d(9) to cal(totals(d(9), kcal = 0, entries = 0, state = DayStateKind.FASTED)))
        assertThat(ChartSeries.firstWeek(fasted, today)).isFalse()
        assertThat(ChartSeries.firstWeek(ChartFixtures.days60(today), today)).isFalse()
    }

    @Test
    fun `BUG-176 a gap in the last week is not a first week - and 3 days of history on a year is`() {
        val cal = { t: DayTotals -> DayInput.calories(t, 1950.0) }
        val d = { n: Long -> today.minusDays(n) }
        // A month of history, nothing on today-6 (the week's first day) nor today-2: still an average.
        val month = (1L..30L).filter { it != 6L && it != 2L }.associate { d(it) to cal(totals(d(it))) }
        assertThat(ChartSeries.firstWeek(month, today)).isFalse()
        assertThat(
            ChartSeries.summary(ChartSeries.series(month, today, ChartRange.WEEK), ChartSeries::okCalories).average,
        )
            .isNotNull()
        // A 3-day-old install on the year range: no average yet.
        val three = (0L..2L).associate { d(it) to cal(totals(d(it))) }
        assertThat(ChartSeries.firstWeek(three, today)).isTrue()
        // Days stored after today (planned) never start the history.
        assertThat(ChartSeries.firstWeek(mapOf(today.plusDays(3) to cal(totals(today.plusDays(3)))), today)).isTrue()
    }

    @Test
    fun `BUG-189 a bucket's M counts the days N can - today is in neither`() {
        val d = { n: Long -> today.minusDays(n) }
        val input = (1L..6L).associate { d(it) to cal(totals(d(it))) } + mapOf(today to cal(totals(today)))
        val q = ChartSeries.series(input, today, ChartRange.QUARTER)
        assertThat(q.last().end).isEqualTo(today)
        assertThat(q.last().loggedDays).isEqualTo(6)
        assertThat(q.last().totalDays).isEqualTo(6) // „6 מתוך 6“, never „6 מתוך 7“ with today left out of N
        assertThat(q.first().totalDays).isEqualTo(7) // a bucket without today keeps all its days
        assertThat(ChartSeries.series(input, today, ChartRange.YEAR).last().totalDays).isEqualTo(today.dayOfMonth - 1)
    }

    @Test
    fun `BUG-181 the last trend before the range when no day in it has one - never when one does`() {
        // His last weigh-in was 10 days ago, so the trend ends there (WeightTrend ends at the last weigh-in).
        val trend = (10L..20L).associate { today.minusDays(it) to 80.0 + it / 10.0 }
        val last = ChartSeries.lastTrend(trend, today, ChartRange.WEEK)!!
        assertThat(last.day).isEqualTo(today.minusDays(10))
        assertThat(last.kg).isEqualTo(81.0)
        assertThat(last.daysAgo).isEqualTo(10)
        // The month covers today-10: its own points carry the trend, nothing extra.
        assertThat(ChartSeries.lastTrend(trend, today, ChartRange.MONTH)).isNull()
        assertThat(ChartSeries.lastTrend(emptyMap(), today, ChartRange.WEEK)).isNull()
    }
}
