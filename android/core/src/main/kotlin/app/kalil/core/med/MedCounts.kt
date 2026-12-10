package app.kalil.core.med

import app.kalil.core.logicalday.LogicalDay
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters

/**
 * 016 T726 (FR-MA63…MA66, A-36; plan §3.3): doses left in the pen or pack — counting only, never advice (FR-MA66).
 * The count is derived, never a running number: an undone mark gives its dose back by itself.
 */
object Supply {
    /** FR-MA63: the quiet line shows when what is left covers 14 days or less. */
    const val LINE_DAYS = 14

    /** A-36: an as-needed medication's line shows at 2 left or fewer. */
    const val AS_NEEDED_LINE = 2
    private const val WEEK_DAYS = 7

    /** The count − the TAKEN times (scheduled and extra) at or after it was set; shown never below 0. */
    fun left(count: Int, setAt: Long?, takenTimes: List<Long>): Int =
        maxOf(0, count - takenTimes.count { setAt == null || it >= setAt })

    /** FR-MA64 „קניתי עט“: added to what is left (owner round 6). */
    fun afterPurchase(left: Int, perPack: Int): Int = maxOf(left, 0) + perPack

    fun showLine(left: Int, schedule: MedSchedule): Boolean = when (schedule) {
        MedSchedule.WEEKLY -> left * WEEK_DAYS <= LINE_DAYS
        MedSchedule.DAILY -> left <= LINE_DAYS
        MedSchedule.NONE -> left <= AS_NEEDED_LINE
    }

    /** FR-MA65: the evening notice's supply line — 1 „נשארה מנה אחת“, 0 „העט נגמר“, else none (at fire time, A-36). */
    fun eveLine(left: Int): Int? = left.takeIf { it <= 1 }?.coerceAtLeast(0)
}

/** One Sun–Sat week of hunger answers: its whole-number mean and how many days were answered. */
data class HungerWeek(val start: LocalDate, val mean: Int, val count: Int)

/**
 * 016 T726 (FR-MA82, FR-MA83, A-21; plan §3.4): hunger 0–10 once a day. The line compares this week with his first
 * Sun–Sat week that had 3 answers (D-73 weeks); both need 3 answers, and the base week itself shows nothing.
 */
object MedHunger {
    const val MIN_ANSWERS = 3

    fun weekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))

    /** Half up, as the copy's whole numbers („4 בממוצע“). */
    fun round(mean: Double): Int = BigDecimal(mean.toString()).setScale(0, RoundingMode.HALF_UP).toInt()

    /** Weekly means, newest first (Tools › „רעב“). */
    fun weeks(answers: Map<LocalDate, Int>): List<HungerWeek> =
        answers.entries.groupBy { weekStart(it.key) }
            .map { (start, days) -> HungerWeek(start, round(days.map { it.value }.average()), days.size) }
            .sortedByDescending { it.start }

    /** (this week's mean, the base week's mean), or null — FR-MA83 with A-21's base. */
    fun weekLine(answers: Map<LocalDate, Int>, today: LocalDate): Pair<Int, Int>? {
        val weeks = weeks(answers)
        val base = weeks.lastOrNull { it.count >= MIN_ANSWERS } ?: return null
        val now = weeks.firstOrNull { it.start == weekStart(today) }?.takeIf { it.count >= MIN_ANSWERS } ?: return null
        return if (now.start == base.start) null else now.mean to base.mean
    }
}

/** A run of TAKEN marks with the same mg (or, with no mg, the same dose text), [start] to [end] (the next or today). */
data class DosePeriod(val start: LocalDate, val end: LocalDate, val mg: Double?, val text: String, val marks: Int)

/**
 * 016 T726 (FR-MA77…MA79; plan §3.5): weight by dose. A period's change is the trend at its end minus its start —
 * „בזמן“, never „בגלל“ — only for periods of 14 days or more with 2 trend points; a SKIPPED week never splits one.
 */
object DosePeriods {
    const val MIN_DAYS = 14L
    const val MIN_POINTS = 2

    fun periods(marks: List<DoseMark>, zone: ZoneId, dayStartHour: Int, today: LocalDate): List<DosePeriod> {
        val taken = marks.filter { it.status == DoseStatus.TAKEN && it.takenAt != null }.sortedBy { it.takenAt }
        val runs = mutableListOf<MutableList<DoseMark>>()
        taken.forEach { m ->
            val run = runs.lastOrNull()
            if (run != null && key(run.last()) == key(m)) run += m else runs += mutableListOf(m)
        }
        val starts = runs.map { LogicalDay.of(it.first().takenAt!!, zone, dayStartHour) }
        return runs.mapIndexed { i, run ->
            DosePeriod(
                start = starts[i],
                end = starts.getOrNull(i + 1) ?: maxOf(today, starts[i]),
                mg = run.first().doseMg,
                text = run.first().doseText.orEmpty(),
                marks = run.size,
            )
        }
    }

    private fun key(m: DoseMark): String = m.doseMg?.let { "mg:$it" } ?: "text:${m.doseText.orEmpty()}"

    /** The start of the latest period after the first (a dose change), or null (LearnPick's 28 days). */
    fun lastChange(periods: List<DosePeriod>): LocalDate? = periods.drop(1).lastOrNull()?.start

    /** FR-MA79: trend at the period's last point − its first, or null (under 14 days or 2 points). */
    fun change(trend: Map<LocalDate, Double>, period: DosePeriod): Double? {
        if (ChronoUnit.DAYS.between(period.start, period.end) < MIN_DAYS) return null
        val points = trend.filterKeys { !it.isBefore(period.start) && !it.isAfter(period.end) }.toSortedMap()
        if (points.size < MIN_POINTS) return null
        return points.getValue(points.lastKey()) - points.getValue(points.firstKey())
    }

    /** FR-MA78 „מאז שהתחלת“: trend today (its last point) − the first trend day on or after [startDay]. */
    fun sinceStart(trend: Map<LocalDate, Double>, startDay: LocalDate): Double? {
        val points = trend.filterKeys { !it.isBefore(startDay) }.toSortedMap()
        if (points.size < MIN_POINTS) return null
        return points.getValue(points.lastKey()) - points.getValue(points.firstKey())
    }
}

/**
 * 016 T726 (FR-MA92, A-15; plan §3.6): the one knowledge card the row names (`medx_learn_{n}`, copy §I). Cards 3–4 only
 * for tirzepatide or semaglutide (A-15); the site card only for an injection.
 */
object LearnPick {
    const val PROTEIN = 1
    const val SMALL_MEALS = 2
    const val NAUSEA = 3
    const val NO_NAUSEA = 4
    const val SITE = 5
    const val CONSTIPATION = 6
    const val LATE_WEEK_HUNGER = 7
    const val CHANGE_DAYS = 28L

    /** The cards he can see, in the copy's order. */
    fun cards(injection: Boolean, glp1: Boolean): List<Int> =
        (PROTEIN..LATE_WEEK_HUNGER).filter { n ->
            (glp1 || (n != NAUSEA && n != NO_NAUSEA)) && (injection || n != SITE)
        }

    /**
     * FR-MA92: DUE/EVE → the site card; a dose change in the last 28 days → nausea; the protein gap; else the
     * week's.
     */
    @Suppress("LongParameterList")
    fun pick(
        kind: HeroKind?,
        lastChange: LocalDate?,
        proteinGap: Boolean,
        today: LocalDate,
        injection: Boolean,
        glp1: Boolean,
    ): Int {
        val cards = cards(injection, glp1)
        val changed = lastChange != null && ChronoUnit.DAYS.between(lastChange, today) in 0 until CHANGE_DAYS
        return when {
            (kind == HeroKind.DUE || kind == HeroKind.EVE) && SITE in cards -> SITE
            changed && NAUSEA in cards -> NAUSEA
            proteinGap -> PROTEIN
            else -> cards[today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) % cards.size]
        }
    }
}
