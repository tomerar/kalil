package app.kalil.core.med

import app.kalil.core.logicalday.LogicalDay
import java.time.LocalDate
import java.time.ZoneId

/**
 * 010 T585 (FR-L42, K-9, A-11): „כבר לקחת את המנה של <יום>?“ — asked once when a NEW medication is saved after its
 * due time today (daily) or after this week's due day (weekly). It is about *when*, never about the dose (D-80).
 */
object FirstDose {
    /** A weekly question looks back over today and the 6 days before (the same weekday a week ago is not asked). */
    private const val WEEK_BACK_DAYS = 6L
    private const val MINUTE_MILLIS = 60_000L
    private const val MINUTES_PER_HOUR = 60

    /** "Another time" may be at most this long before the due (and never after now). */
    const val EARLIEST_BEFORE_DUE_MIN = 12 * 60

    /**
     * The due to ask about, or null (no schedule, a start day ahead, or nothing passed yet). The start day doesn't
     * hide it — a medication added on Wednesday whose weekday is Monday asks about this Monday (A-11 then moves the
     * start day back to it).
     */
    fun question(plan: MedPlan, now: Long, zone: ZoneId, dayStartHour: Int): DueDose? {
        if (plan.schedule == MedSchedule.NONE || plan.timeMin == null) return null
        val today = LogicalDay.of(now, zone, dayStartHour)
        if (plan.startDay.isAfter(today)) return null
        val firstDay = if (plan.schedule == MedSchedule.DAILY) today else today.minusDays(WEEK_BACK_DAYS)
        val from = LogicalDay.bounds(firstDay, zone, dayStartHour).first
        val open = plan.copy(startDay = minOf(plan.startDay, LogicalDay.of(from, zone, dayStartHour)))
        return DoseSchedule.previous(open, now, zone, dayStartHour)?.takeIf { it.at >= from && it.at <= now }
    }

    /**
     * „רשום מנה שלקחתי“ (FR-L42): the latest due in the last week (the start day doesn't hide it), for a history
     * that is still empty; null for NONE or a start day ahead.
     */
    fun latest(plan: MedPlan, now: Long, zone: ZoneId, dayStartHour: Int): DueDose? {
        if (plan.schedule == MedSchedule.NONE || plan.timeMin == null) return null
        val today = LogicalDay.of(now, zone, dayStartHour)
        if (plan.startDay.isAfter(today)) return null
        val open = plan.copy(startDay = minOf(plan.startDay, today.minusDays(WEEK_BACK_DAYS + 1)))
        return DoseSchedule.previous(open, now, zone, dayStartHour)
    }

    /**
     * "Yes, at another time" (a clock [minute]): that time on the due's calendar day, the day before or after —
     * the one nearest the due that [acceptsTakenAt]; null when none is (a time later than now).
     */
    fun takenAtFor(due: DueDose, minute: Int, now: Long, zone: ZoneId): Long? {
        val day = java.time.Instant.ofEpochMilli(due.at).atZone(zone).toLocalDate()
        return listOf(day.minusDays(1), day, day.plusDays(1))
            .map { d ->
                java.time.ZonedDateTime.ofLocal(
                    d.atTime(minute / MINUTES_PER_HOUR, minute % MINUTES_PER_HOUR),
                    zone,
                    null,
                ).toInstant().toEpochMilli()
            }
            .filter { acceptsTakenAt(due, it, now) }
            .minByOrNull { kotlin.math.abs(it - due.at) }
    }

    /** "Yes, at another time": between 12 h before the due and now. */
    fun acceptsTakenAt(due: DueDose, takenAt: Long, now: Long): Boolean =
        takenAt <= now && takenAt >= due.at - EARLIEST_BEFORE_DUE_MIN * MINUTE_MILLIS

    /** A-11: answering a due before the start day moves the start day to it (so it is a due, never an extra). */
    fun startDayFor(plan: MedPlan, due: DueDose): LocalDate = minOf(plan.startDay, due.date)
}
