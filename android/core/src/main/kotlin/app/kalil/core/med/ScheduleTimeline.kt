package app.kalil.core.med

import java.time.LocalDate
import java.time.ZoneId

/**
 * 010 T586 (FR-L44, K-10, A-12): which plan was in force on a day. Changing the weekday, time or schedule after the
 * start day records the plan before (from the start day, on the first change) and the new plan (from today), so the
 * visit summary counts each past due by the plan of its day — never a Thursday dose as "unmarked Monday + extra".
 */
object ScheduleTimeline {
    /** A-5: a weekly change never puts the next due closer than this to the latest answered one. */
    const val MIN_GAP_DAYS = 6L
    private const val LOOK_DAYS = 21L
    private const val DAY_MILLIS = 86_400_000L

    private fun ScheduleChange.same(p: MedPlan) = schedule == p.schedule && weekday == p.weekday && timeMin == p.timeMin

    private fun MedPlan.from(day: LocalDate) = ScheduleChange(day, schedule, weekday, timeMin)

    /**
     * The rows after saving [new] over [old] on [today]; unchanged when nothing changed or there is no past yet.
     * [keepToday] (QA F55 E1): today's due of [old] is already answered — the old plan keeps today and the new one
     * starts tomorrow, so that dose counts as taken, never as an extra.
     */
    fun append(
        existing: List<ScheduleChange>,
        old: MedPlan,
        new: MedPlan,
        today: LocalDate,
        keepToday: Boolean = false,
    ): List<ScheduleChange> {
        val from = if (keepToday) today.plusDays(1) else today
        if (new.from(from).same(old)) return existing
        if (existing.isEmpty() && !old.startDay.isBefore(from)) return existing
        val base = existing.ifEmpty { listOf(old.from(old.startDay)) }
        return base.filterNot { it.fromDay == from } + new.from(from)
    }

    /**
     * 016 A-5 / A-23: the day a changed plan starts — computed once, at save time. The first due of [new] whose instant
     * is after [now] and whose date is at least [MIN_GAP_DAYS] after the latest answered due's date (weekly; daily: the
     * day after it). Null when [new] has no dues (NONE) within [LOOK_DAYS].
     */
    fun startOf(new: MedPlan, latestAnswered: LocalDate?, now: Long, zone: ZoneId, dayStartHour: Int): LocalDate? {
        val gap = if (new.schedule == MedSchedule.WEEKLY) MIN_GAP_DAYS else 1L
        val earliest = latestAnswered?.plusDays(gap)
        val open = new.copy(
            startDay = minOf(new.startDay, LocalDate.ofInstant(java.time.Instant.ofEpochMilli(now), zone).minusDays(1)),
        )
        return DoseSchedule.dues(open, now + 1, now + LOOK_DAYS * DAY_MILLIS, zone, dayStartHour)
            .firstOrNull { earliest == null || !it.date.isBefore(earliest) }?.date
    }

    /**
     * 016 A-23: the rows after a plan change that starts on [from] (from [startOf]). The old plan stays in force until
     * [gapFrom] — the later of today and the day after the latest answered due, so an answered due keeps its plan
     * (F55 E1) — and from there to [from] nothing is due (a NONE row): a changed day never leaves an old-day dose
     * ringing in between. Rows from [gapFrom] on are replaced.
     */
    fun change(
        existing: List<ScheduleChange>,
        old: MedPlan,
        new: MedPlan,
        gapFrom: LocalDate,
        from: LocalDate,
    ): List<ScheduleChange> {
        if (new.from(from).same(old) && existing.isEmpty()) return existing
        val base = existing.ifEmpty { listOf(old.from(old.startDay)) }.filter { it.fromDay.isBefore(gapFrom) }
            .ifEmpty { listOf(old.from(minOf(old.startDay, gapFrom.minusDays(1)))) }
        val gap = if (gapFrom.isBefore(
                from,
            )
        ) {
            listOf(ScheduleChange(gapFrom, MedSchedule.NONE, null, null))
        } else {
            emptyList()
        }
        return base + gap + new.from(from)
    }

    /** Every due with `from <= at < to`, each date by the plan in force on it ([schedules] empty = [plan] always). */
    fun dues(
        plan: MedPlan,
        schedules: List<ScheduleChange>,
        from: Long,
        to: Long,
        zone: ZoneId,
        dayStartHour: Int,
    ): List<DueDose> {
        if (schedules.isEmpty()) return DoseSchedule.dues(plan, from, to, zone, dayStartHour)
        val sorted = schedules.sortedBy { it.fromDay }
        return sorted.flatMapIndexed { i, s ->
            val until = sorted.getOrNull(i + 1)?.fromDay
            val p = plan.copy(schedule = s.schedule, weekday = s.weekday, timeMin = s.timeMin)
            DoseSchedule.dues(p, from, to, zone, dayStartHour).filter { d ->
                (i == 0 || !d.date.isBefore(s.fromDay)) && (until == null || d.date.isBefore(until))
            }
        }.sortedBy { it.at }
    }
}
