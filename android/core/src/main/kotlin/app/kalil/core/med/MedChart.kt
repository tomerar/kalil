package app.kalil.core.med

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.floor

/** 016 FR-MA70…MA80: the chart card's two views. */
enum class MedChartTab { LEVEL, WEIGHT }

/**
 * 016 T732 (FR-MA70…MA80, plan §6): the chart card's rules. Nothing here decides anything about a dose — it picks the
 * tab the card opens on, the span and axis it draws, and the daily table TalkBack reads (FR-MA73).
 */
object MedChart {
    /** FR-MA77: at least 28 days, today included. */
    const val MIN_WEIGHT_DAYS = 28L
    private const val MIN_MARKS_FOR_LEVEL = 2
    private const val TICKS = 3
    private const val NOON = 12

    /**
     * spec §G: weight when there is no curve (FR-MA70), when a dose is LATE or DUE (FR-MA73: the hero carries the job)
     * or with fewer than 2 marks with mg; otherwise the estimated level.
     */
    fun initialTab(level: Boolean, marksWithMg: Int, hero: HeroKind?): MedChartTab = when {
        !level -> MedChartTab.WEIGHT
        hero == HeroKind.LATE || hero == HeroKind.DUE -> MedChartTab.WEIGHT
        marksWithMg < MIN_MARKS_FOR_LEVEL -> MedChartTab.WEIGHT
        else -> MedChartTab.LEVEL
    }

    /** FR-MA77: from the medication's [startDay] or 28 days back, whichever is longer. */
    fun weightFrom(startDay: LocalDate?, today: LocalDate): LocalDate {
        val month = today.minusDays(MIN_WEIGHT_DAYS - 1)
        return if (startDay != null && startDay.isBefore(month)) startDay else month
    }

    /**
     * FR-MA72: 0 to the next whole mg above [peak], made even so the middle of the 3 ticks is a whole number too
     * (2.7 → 0 · 2 · 4).
     */
    fun levelTicks(peak: Double): List<Double> {
        val whole = floor(peak.coerceAtLeast(0.0)).toInt() + 1
        val top = if (whole % 2 == 0) whole else whole + 1
        return (0 until TICKS).map { top * it / (TICKS - 1.0) }
    }

    /** FR-MA72 („פתח את הטבלה“): the estimate at 12:00 of every day [from]..[today], oldest first. */
    fun dailyNoon(
        from: LocalDate,
        today: LocalDate,
        doses: List<Pair<Long, Double>>,
        p: PkParams,
        zone: ZoneId,
    ): List<Pair<LocalDate, Double>> = (0..ChronoUnit.DAYS.between(from, today)).map { from.plusDays(it) }
        .map { day ->
            val noon = day.atTime(LocalTime.of(NOON, 0)).atZone(zone).toInstant().toEpochMilli()
            day to DoseLevel.at(noon, doses, p)
        }

    /**
     * plan §2.1: the one-time row „כדי לראות רמה משוערת, הוסף חומר פעיל ומינון במ״ג“ — a weekly injection with no
     * listed ingredient or no mg in today's dose, until he dismisses it.
     */
    fun levelHint(
        form: MedForm,
        schedule: MedSchedule,
        ingredient: Ingredient?,
        mg: Double?,
        hidden: Boolean,
    ): Boolean =
        !hidden && form == MedForm.INJECTION && schedule == MedSchedule.WEEKLY && (ingredient == null || mg == null)
}
