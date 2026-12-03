package app.kalil.core.med

import java.time.LocalDate
import java.time.ZoneId

/**
 * 010 T586 (FR-L44, K-10, A-12): which plan was in force on a day. Changing the weekday, time or schedule after the
 * start day records the plan before (from the start day, on the first change) and the new plan (from today), so the
 * visit summary counts each past due by the plan of its day — never a Thursday dose as "unmarked Monday + extra".
 */
object ScheduleTimeline {
    private fun ScheduleChange.same(p: MedPlan) = schedule == p.schedule && weekday == p.weekday && timeMin == p.timeMin

    private fun MedPlan.from(day: LocalDate) = ScheduleChange(day, schedule, weekday, timeMin)

    /** The rows after saving [new] over [old] on [today]; unchanged when nothing changed or there is no past yet. */
    fun append(existing: List<ScheduleChange>, old: MedPlan, new: MedPlan, today: LocalDate): List<ScheduleChange> {
        if (new.from(today).same(old)) return existing
        if (existing.isEmpty() && !old.startDay.isBefore(today)) return existing
        val base = existing.ifEmpty { listOf(old.from(old.startDay)) }
        return base.filterNot { it.fromDay == today } + new.from(today)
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
