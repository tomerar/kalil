package app.kalil.core.chart

import app.kalil.core.day.DayStateKind
import app.kalil.core.history.DayHistory
import app.kalil.core.history.DayMark
import app.kalil.core.history.DayTotals
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong

/** 014 FR-G04: שבוע · חודש · 3 חודשים · שנה — 7 days, 30 days, 13 rolling weeks, the last 12 calendar months. */
enum class ChartRange { WEEK, MONTH, QUARTER, YEAR }

/** 014 D-107 (FR-V22): Progress's topics, plus water for the Water area (FR-V23) and 015 MICRO (FR-D40). */
enum class ChartTopic { CALORIES, WEIGHT, STEPS, PROTEIN, WATER, MICRO }

/** 014 FR-G03: how a day is drawn. `core/day/DayKind` is the day reading's own enum — this one is the chart's. */
enum class ChartDayKind { LOGGED, FASTED, PARTIAL, PENDING, TODAY, EMPTY }

/**
 * One stored day as a chart sees it (plan §3.1). [value] null = nothing counted. [state] and [entries] matter for
 * calories only (008 A-4: a FASTED state on a day with an entry reads as no state); the other topics come from
 * their own data ([measured]: a value → LOGGED, nothing → EMPTY, A-6).
 */
data class DayInput(
    val value: Double?,
    val target: Double?,
    val state: DayStateKind? = null,
    /** D-73's `LoggedDay.isLogged`, reused through `DayHistory.mark`. */
    val logged: Boolean = value != null,
    val pendingPhotos: Int = 0,
    val entries: Int = 0,
    /** A-32: some entry has kcal but no protein, carbs or fat (protein only). */
    val missingProtein: Boolean = false,
) {
    companion object {
        /** A-6: a calorie day from History's totals — the same marks as History ([DayHistory.mark]). */
        fun calories(t: DayTotals?, target: Double?, now: Long = Long.MAX_VALUE): DayInput {
            if (t == null) return DayInput(null, target, logged = false)
            val logged = DayHistory.mark(t, target?.toInt() ?: 0, now) != DayMark.NONE
            return DayInput(
                value = t.kcal.toDouble().takeIf { logged || t.entries > 0 || t.pendingPhotos > 0 },
                target = target,
                state = t.state,
                logged = logged,
                pendingPhotos = t.pendingPhotos,
                entries = t.entries,
            )
        }

        /** Water, steps, protein: the stored value, or nothing. A day state never zeroes them (A-6). */
        fun measured(value: Double?, target: Double?, missingProtein: Boolean = false): DayInput =
            DayInput(value, target, missingProtein = missingProtein)

        /**
         * A-32 protein: [grams] known, [missing] items with kcal and no macros. When nothing known adds protein and
         * some items are unknown, the day's protein is unknown — no value, never a counted 0 (BUG-165).
         */
        fun protein(grams: Double, target: Double?, missing: Int): DayInput =
            measured(grams.takeUnless { it == 0.0 && missing > 0 }, target, missing > 0)
    }
}

/** A day, or a bucket of days (QUARTER: 7 days, YEAR: a month). Buckets are LOGGED or EMPTY. */
data class ChartPoint(
    val start: LocalDate,
    val end: LocalDate,
    val value: Double?,
    val kind: ChartDayKind,
    /** That day's own target; a bucket's = the average of its days' targets. */
    val target: Double?,
    /** Days counted (LOGGED or FASTED) and the days the point covers that could count (before today, BUG-189). */
    val loggedDays: Int,
    val totalDays: Int,
    /** Protein: some entries had no protein (A-32) — the readout says so. */
    val partialData: Boolean = false,
    /** Weight only: that day's trend. */
    val trend: Double? = null,
    /** A bucket's own day points, oldest first (empty for a day point): the tiles and the table's rows read them. */
    val days: List<ChartPoint> = emptyList(),
)

/** FR-G07's tiles for bars. [daysOk] counts the counted points that meet the topic's rule. */
data class ChartSummary(
    val average: Double?,
    val min: Double?,
    val max: Double?,
    val daysOk: Int,
    val daysCounted: Int,
)

/** BUG-181: the last known trend [kg] on [day], [daysAgo] days before today. */
data class LastTrend(val day: LocalDate, val kg: Double, val daysAgo: Long)

/** FR-G07's weight tiles: מגמה עכשיו, שינוי בתקופה, שקילות, השקילה הנמוכה. */
data class WeightSummary(val trendNow: Double?, val change: Double?, val weighIns: Int, val lowest: Double?)

/** 015 FR-D32: the average intake and estimated burn over the same days, and intake − burn rounded to 10 kcal. */
data class Balance(val intake: Double, val burn: Double, val delta: Int)

/** 015 FR-D30: the visible period against the one before — [delta] = now − before, [before] = its average. */
sealed interface Comparison {
    data class Known(val delta: Double, val before: Double) : Comparison

    data object NotEnough : Comparison
}

/**
 * 014 T668 (FR-G03, FR-G04, plan §3.1): shapes stored days into chart points. It reads nothing itself — the day
 * totals, targets (`DayTarget.kcal`), water goal and trend come from their own owners; `today` is the logical day
 * (`LogicalDay` with the profile's day start).
 */
@Suppress("TooManyFunctions") // one home for the chart rules: every chart, readout and table reads them
object ChartSeries {
    /** FR-G07 (docs/nutrition-method.md §5): a calorie day "near the target" is within this share of its target. */
    const val NEAR_TARGET = 0.1

    /** FR-G07: a protein day counts at this share of the protein target. */
    const val PROTEIN_OK = 0.9

    private const val WEEK = 7L
    private const val MONTH_DAYS = 30L
    private const val QUARTER_WEEKS = 13L
    private const val YEAR_MONTHS = 12L

    /** The days [range] covers, oldest first, ending [today]. */
    fun days(range: ChartRange, today: LocalDate): List<LocalDate> {
        val first = when (range) {
            ChartRange.WEEK -> today.minusDays(WEEK - 1)
            ChartRange.MONTH -> today.minusDays(MONTH_DAYS - 1)
            ChartRange.QUARTER -> today.minusDays(QUARTER_WEEKS * WEEK - 1)
            ChartRange.YEAR -> YearMonth.from(today).minusMonths(YEAR_MONTHS - 1).atDay(1)
        }
        return (0..ChronoUnit.DAYS.between(first, today)).map { first.plusDays(it) }
    }

    /** FR-G03 in A-6's order: TODAY, PENDING, FASTED, PARTIAL, LOGGED, EMPTY. */
    fun kind(input: DayInput?, day: LocalDate, today: LocalDate): ChartDayKind {
        // 008 A-4: a FASTED row on a day with food reads as no state.
        val state = input?.state?.takeUnless { it == DayStateKind.FASTED && input.entries > 0 }
        return when {
            day == today -> ChartDayKind.TODAY
            input == null -> ChartDayKind.EMPTY
            input.pendingPhotos > 0 -> ChartDayKind.PENDING
            state == DayStateKind.FASTED -> ChartDayKind.FASTED
            state == DayStateKind.PARTIAL -> ChartDayKind.PARTIAL
            input.logged -> ChartDayKind.LOGGED
            else -> ChartDayKind.EMPTY
        }
    }

    /** WEEK and MONTH plot days; QUARTER and YEAR plot buckets. */
    fun series(days: Map<LocalDate, DayInput>, today: LocalDate, range: ChartRange): List<ChartPoint> = when (range) {
        ChartRange.WEEK, ChartRange.MONTH -> daily(days, today, range)
        ChartRange.QUARTER, ChartRange.YEAR -> bucketed(days, today, range)
    }

    /** One point per day of [range]. */
    fun daily(days: Map<LocalDate, DayInput>, today: LocalDate, range: ChartRange): List<ChartPoint> =
        days(range, today).map { day -> dayPoint(day, days[day], today) }

    /** QUARTER: 13 rolling weeks ending today; YEAR: the calendar months. A bucket = its counted days' average. */
    fun bucketed(days: Map<LocalDate, DayInput>, today: LocalDate, range: ChartRange): List<ChartPoint> {
        val all = days(range, today)
        val groups = when (range) {
            ChartRange.YEAR -> all.groupBy { YearMonth.from(it) }.values.toList()
            else -> all.reversed().chunked(WEEK.toInt()).map { it.reversed() }.reversed()
        }
        return groups.map { group ->
            val points = group.map { dayPoint(it, days[it], today) }
            val counted = points.filter { it.counted }
            val targets = points.mapNotNull { it.target }
            ChartPoint(
                start = group.first(),
                end = group.last(),
                value = counted.mapNotNull { it.value }.averageOrNull(),
                kind = if (counted.isEmpty()) ChartDayKind.EMPTY else ChartDayKind.LOGGED,
                target = targets.averageOrNull(),
                loggedDays = counted.size,
                totalDays = group.count { it != today }, // BUG-189: today never counts in N, so never in M
                partialData = counted.any { it.partialData },
                days = points,
            )
        }
    }

    /**
     * FR-G04: weight always plots days. [weighIns] = the confirmed weigh-ins (no outliers); [trend] = the trend on
     * every day it has one (also between weigh-ins).
     */
    fun weight(
        weighIns: Map<LocalDate, Double>,
        trend: Map<LocalDate, Double>,
        today: LocalDate,
        range: ChartRange,
    ): List<ChartPoint> = weightOn(days(range, today), weighIns, trend, today)

    private fun weightOn(
        days: List<LocalDate>,
        weighIns: Map<LocalDate, Double>,
        trend: Map<LocalDate, Double>,
        today: LocalDate,
    ): List<ChartPoint> = days.map { day ->
        val w = weighIns[day]
        ChartPoint(
            start = day,
            end = day,
            value = w,
            kind = when {
                day == today -> ChartDayKind.TODAY
                w != null -> ChartDayKind.LOGGED
                else -> ChartDayKind.EMPTY
            },
            target = null,
            loggedDays = if (w != null) 1 else 0,
            totalDays = 1,
            trend = trend[day],
        )
    }

    /** 016 FR-MA77: [weight]'s points for the days [from]..[today] (the medication's own span, not a range). */
    fun weightSpan(
        weighIns: Map<LocalDate, Double>,
        trend: Map<LocalDate, Double>,
        from: LocalDate,
        today: LocalDate,
    ): List<ChartPoint> {
        val days = (0..ChronoUnit.DAYS.between(from, today)).map { from.plusDays(it) }
        return weightOn(days, weighIns, trend, today)
    }

    /**
     * 015 FR-D40 (A-11(d), A-43): micro-workouts as day inputs from [since] to [today] — [done] holds one day per DONE
     * log. A count, not a measurement: from [firstLog] (his first micro log of any status) on, a day with none is a
     * real 0; before it the day is unknown (no input → EMPTY). No goal.
     */
    fun micro(
        done: List<LocalDate>,
        firstLog: LocalDate?,
        today: LocalDate,
        since: LocalDate,
    ): Map<LocalDate, DayInput> {
        if (firstLog == null) return emptyMap()
        val counts = done.groupingBy { it }.eachCount()
        val from = maxOf(firstLog, since)
        return (0..ChronoUnit.DAYS.between(from, today)).map { from.plusDays(it) }
            .associateWith { DayInput.measured((counts[it] ?: 0).toDouble(), target = null) }
    }

    /**
     * BUG-181 (acceptance #7): the trend ends at his last weigh-in, so a range after it has no trend at all. Then the
     * readout names the last trend before the range and how long ago it was; it is never plotted (no invented days).
     * Null when a day of the range has a trend, or there is none.
     */
    fun lastTrend(trend: Map<LocalDate, Double>, today: LocalDate, range: ChartRange): LastTrend? {
        val start = days(range, today).first()
        if (trend.keys.any { it in start..today }) return null
        val day = trend.keys.filter { it < start }.maxOrNull() ?: return null
        return LastTrend(day, trend.getValue(day), ChronoUnit.DAYS.between(day, today))
    }

    /**
     * 014 FR-V41 (T680): the chart's first week — fewer than 7 days from the first day with data in his stored
     * history ([days], up to today) to today. The chart shows the days that exist and the readout says
     * „אחרי שבוע אראה ממוצע“ instead of an average. BUG-176 (acceptance #2): decided from the history,
     * never from the range on screen — a gap in the last week is not a first week, and 3 days of data on a year is.
     */
    fun firstWeek(days: Map<LocalDate, DayInput>, today: LocalDate): Boolean {
        val first = days.keys.filter { it <= today }.sorted().firstOrNull { day ->
            dayPoint(day, days[day], today).let { it.value != null || it.loggedDays > 0 }
        } ?: return true
        return ChronoUnit.DAYS.between(first, today) + 1 < WEEK
    }

    /**
     * FR-G07's tiles: averages count LOGGED and FASTED days only (today, PARTIAL and PENDING never). A bucketed range
     * is summed over its days, not its buckets (BUG-161): „ממוצע ליום“ and „N מתוך M“ speak of days. 015 FR-D06: the
     * lowest and highest are real logged days — a fast counts in the average, never as „הכי נמוך 0“.
     */
    fun summary(points: List<ChartPoint>, ok: (value: Double, target: Double?) -> Boolean): ChartSummary {
        val counted = points.flatMap { it.days.ifEmpty { listOf(it) } }.filter { it.counted && it.value != null }
        val values = counted.mapNotNull { it.value }
        val logged = counted.filter { it.kind == ChartDayKind.LOGGED }.mapNotNull { it.value }
        return ChartSummary(
            average = values.averageOrNull(),
            min = logged.minOrNull(),
            max = logged.maxOrNull(),
            daysOk = counted.count { ok(it.value!!, it.target) },
            daysCounted = counted.size,
        )
    }

    /** FR-G07's weight tiles, over the days [points] cover. */
    fun weightSummary(points: List<ChartPoint>): WeightSummary {
        val trends = points.mapNotNull { it.trend }
        val weighIns = points.mapNotNull { it.value }
        return WeightSummary(
            trendNow = trends.lastOrNull(),
            change = if (trends.size > 1) trends.last() - trends.first() else null,
            weighIns = weighIns.size,
            lowest = weighIns.minOrNull(),
        )
    }

    /**
     * 015 FR-D31: the estimated burn on each point — a day takes the estimate of the latest learned week starting on
     * or before it ([learned] = (week start, `estimatedTdee`) of the learned weeks only); a bucket the average of its
     * days that have one. Null before the first learned week. Never a watch's calories (D-97).
     */
    fun energy(points: List<ChartPoint>, learned: List<Pair<LocalDate, Int>>): List<Double?> {
        val weeks = learned.sortedBy { it.first }

        fun on(day: LocalDate): Double? = weeks.lastOrNull { !it.first.isAfter(day) }?.second?.toDouble()
        return points.map { p ->
            if (p.days.isEmpty()) on(p.start) else p.days.mapNotNull { on(it.start) }.averageOrNull()
        }
    }

    /**
     * 015 FR-D32 (A-5, A-27): „מאזן משוער“ — the average intake and burn over the counted days that have an estimate,
     * and intake − burn rounded to 10. Null when no day has both.
     */
    fun balance(points: List<ChartPoint>, learned: List<Pair<LocalDate, Int>>): Balance? {
        val days = points.flatMap { it.days.ifEmpty { listOf(it) } }.filter { it.counted && it.value != null }
        val burns = energy(days, learned)
        val both = days.zip(burns).filter { it.second != null }
        if (both.isEmpty()) return null
        val intake = both.map { it.first.value!! }.average()
        val burn = both.map { it.second!! }.average()
        return Balance(intake, burn, (Math.round((intake - burn) / BALANCE_STEP) * BALANCE_STEP).toInt())
    }

    private const val BALANCE_STEP = 10.0

    /**
     * 015 FR-D30: the window just before [range]'s, of the same length — WEEK the 7 days, MONTH the 30, QUARTER the
     * 13 weeks, YEAR the 12 calendar months before. Oldest first.
     */
    fun previous(range: ChartRange, today: LocalDate): List<LocalDate> {
        val now = days(range, today)
        val end = now.first().minusDays(1)
        val start = if (range == ChartRange.YEAR) now.first().minusMonths(YEAR_MONTHS) else end.minusDays(now.size - 1L)
        return (0..ChronoUnit.DAYS.between(start, end)).map { start.plusDays(it) }
    }

    /** 015 FR-D30: the visible period against [previous], each averaged by the counted-day rule of [summary]. */
    fun compare(days: Map<LocalDate, DayInput>, today: LocalDate, range: ChartRange): Comparison {
        val now = days(range, today).map { dayPoint(it, days[it], today) }
        val before = previous(range, today).map { dayPoint(it, days[it], today) }
        val a = enoughAverage(now) ?: return Comparison.NotEnough
        val b = enoughAverage(before) ?: return Comparison.NotEnough
        return Comparison.Known(a - b, b)
    }

    /**
     * The counted days' average, or null under max([COMPARE_MIN_DAYS], [COMPARE_MIN_PERCENT] % of the days that could
     * count; today never can).
     */
    private fun enoughAverage(points: List<ChartPoint>): Double? {
        val values = points.filter { it.counted }.mapNotNull { it.value }
        val possible = points.count { it.kind != ChartDayKind.TODAY }
        // In integers, so 12 of 30 is exactly enough.
        val enough = values.size >= COMPARE_MIN_DAYS && values.size * PERCENT >= possible * COMPARE_MIN_PERCENT
        return if (enough) values.average() else null
    }

    /** 015 FR-D30 (A-16, docs/nutrition-method.md): a period compares only with at least this many counted days… */
    const val COMPARE_MIN_DAYS = 3

    /** …and at least this percent of the days that could count. */
    const val COMPARE_MIN_PERCENT = 40
    private const val PERCENT = 100

    /**
     * 015 FR-D33 (plan §3.4): the weight plot under [points] (calories) at the same x positions. A day point takes
     * that day's weight point ([weight] = daily, [weight]); a bucket takes the trend on its last day that has one, with
     * no weigh-in dot (a bucket is not a weigh-in).
     */
    fun weightAt(points: List<ChartPoint>, weight: List<ChartPoint>): List<ChartPoint> {
        val byDay = weight.associateBy { it.start }
        return points.map { p ->
            val inside = weight.filter { it.start in p.start..p.end }
            val last = inside.lastOrNull { it.trend != null }
            when {
                p.start == p.end -> byDay[p.start] ?: ChartPoint(p.start, p.end, null, ChartDayKind.EMPTY, null, 0, 1)
                else -> ChartPoint(
                    start = p.start,
                    end = p.end,
                    value = null,
                    kind = if (last != null) ChartDayKind.LOGGED else ChartDayKind.EMPTY,
                    target = null,
                    loggedDays = inside.count { it.value != null },
                    totalDays = p.totalDays,
                    trend = last?.trend,
                )
            }
        }
    }

    /** Calories: within ±[NEAR_TARGET] of that day's own target. */
    fun okCalories(value: Double, target: Double?): Boolean =
        target != null && target > 0 && abs(value - target) <= target * NEAR_TARGET + EPSILON

    /** Steps: at or above the goal. */
    fun okSteps(value: Double, target: Double?): Boolean = target != null && value >= target

    /** Protein: at least [PROTEIN_OK] of the target. */
    fun okProtein(value: Double, target: Double?): Boolean =
        target != null && target > 0 && value >= target * PROTEIN_OK - EPSILON

    /** A-32: an entry with kcal and no macros at all (quick calories) — its protein is unknown, not 0. */
    fun missingProtein(kcal: Double, protein: Double, carbs: Double, fat: Double): Boolean =
        kcal > 0 && protein + carbs + fat == 0.0

    /**
     * FR-G02: [MIN_TICKS]–[maxTicks] round ticks (1, 2, 2.5 or 5 × 10ⁿ apart) that cover [min]–[max]; bars start at
     * 0 ([startAtZero]). A flat series still gets a small span. Acceptance O-2 (BUG-174): never fewer than 3 labelled
     * values — one or two numbers cannot be read as a scale.
     */
    fun ticks(min: Double, max: Double, startAtZero: Boolean, maxTicks: Int = 4): List<Double> {
        require(maxTicks >= MIN_TICKS) { "a value axis needs at least $MIN_TICKS ticks" }
        val lo = if (startAtZero) minOf(0.0, min) else min
        var hi = maxOf(max, lo)
        if (hi - lo < EPSILON) hi = lo + if (lo == 0.0) 1.0 else maxOf(abs(lo) * FLAT_SPAN, MIN_SPAN)
        val rough = (hi - lo) / (maxTicks - 1)
        var exponent = floor(log10(rough)).toInt() - 1
        while (true) {
            for (m in MANTISSAS) {
                val step = m * TEN.pow(exponent)
                val first = floor(lo / step + EPSILON)
                val last = ceil(hi / step - EPSILON)
                val count = (last - first).roundToLong() + 1
                if (count in MIN_TICKS..maxTicks) return (0 until count).map { clean((first + it) * step) }
                // Never 2: one more step above still covers [lo]–[hi] (and ends the search for a small maxTicks).
                if (count < MIN_TICKS) return (0 until MIN_TICKS).map { clean((first + it) * step) }
            }
            exponent++
        }
    }

    private fun dayPoint(day: LocalDate, input: DayInput?, today: LocalDate): ChartPoint {
        val kind = kind(input, day, today)
        val value = when (kind) {
            ChartDayKind.FASTED -> 0.0
            ChartDayKind.EMPTY -> null
            else -> input?.value
        }
        return ChartPoint(
            start = day,
            end = day,
            value = value,
            kind = kind,
            target = input?.target,
            loggedDays = if (kind == ChartDayKind.LOGGED || kind == ChartDayKind.FASTED) 1 else 0,
            totalDays = 1,
            partialData = input?.missingProtein == true,
        )
    }

    /** Counted in averages (FR-G03): LOGGED and FASTED. */
    private val ChartPoint.counted: Boolean get() = kind == ChartDayKind.LOGGED || kind == ChartDayKind.FASTED

    private fun List<Double>.averageOrNull(): Double? = if (isEmpty()) null else average()

    private fun clean(v: Double): Double = (v * ROUND).roundToLong() / ROUND

    /** Acceptance O-2: the fewest labelled values a value axis shows. */
    const val MIN_TICKS = 3
    private val MANTISSAS = listOf(1.0, 2.0, 2.5, 5.0)
    private const val TEN = 10.0
    private const val ROUND = 1e9
    private const val EPSILON = 1e-9
    private const val FLAT_SPAN = 0.002
    private const val MIN_SPAN = 0.1
}
