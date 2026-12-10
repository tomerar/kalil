package app.kalil.core.med

import app.kalil.core.reminders.QuietHours
import java.time.Instant
import java.time.ZoneId

/** 016 FR-MA50…MA56: the module's three notices for one due. */
enum class ReminderKind { EVE, DOSE, FOLLOW }

/**
 * One planned notice: [at] when it posts, [until] when it times out (A-25: DOSE and FOLLOW when the dose can't be
 * marked any more; EVE at the due), [onlyOne] = a DOSE with no FOLLOW coming („זו התזכורת היחידה היום.“,
 * FR-MA55).
 */
data class PlannedReminder(
    val kind: ReminderKind,
    val medicationId: String,
    val due: DueDose,
    val at: Long,
    val until: Long?,
    val onlyOne: Boolean = false,
)

/** What the plan needs of one medication (the `medication` row). */
data class MedReminderInput(
    val plan: MedPlan,
    val schedules: List<ScheduleChange>,
    val reminderOn: Boolean,
    val eveOn: Boolean,
    val eveMin: Int,
)

/**
 * 016 T727 (FR-MA50…MA57, A-10, A-23, A-25; plan §5.1): per medication with its reminder on, the next [LOOK_AHEAD] open
 * dues (no row, after the latest answered one, not in an off range) by the schedule timeline:
 * - **EVE** at eveAt (weekly, the evening notice on, still ahead) — silent, on its own channel;
 * - **DOSE** at the due — rings, also in quiet hours (D-82);
 * - **FOLLOW** at due + 2 h, never at or after 22:00, before the morning edge (the quiet-hours end; 07:00 when off),
 *   inside quiet hours or inside an off range (A-10). Then silence: the area's LATE carries it.
 * Answering a due removes all three (FR-MA57): it is no longer open.
 */
object MedReminderPlan {
    const val LOOK_AHEAD = 3
    const val FOLLOW_CAP_MIN = 22 * 60
    const val MORNING_MIN = 7 * 60
    private const val MINUTE_MILLIS = 60_000L
    private const val DAY_MILLIS = 86_400_000L
    private const val AHEAD_DAYS = 35L
    private const val MINUTES_PER_HOUR = 60

    @Suppress("LongParameterList")
    fun plan(
        meds: List<MedReminderInput>,
        marks: List<DoseMark>,
        off: List<OffRange>,
        quiet: QuietHours?,
        now: Long,
        zone: ZoneId,
        dayStartHour: Int,
    ): List<PlannedReminder> = meds.filter { it.reminderOn }
        .flatMap { forMedication(it, marks, off, quiet, now, zone, dayStartHour) }
        .sortedWith(compareBy({ it.at }, { it.medicationId }))

    @Suppress("LongParameterList")
    private fun forMedication(
        m: MedReminderInput,
        marks: List<DoseMark>,
        off: List<OffRange>,
        quiet: QuietHours?,
        now: Long,
        zone: ZoneId,
        dsh: Int,
    ): List<PlannedReminder> {
        val follow = DoseSchedule.FOLLOW_UP_AFTER_MIN * MINUTE_MILLIS
        val dues = ScheduleTimeline.dues(m.plan, m.schedules, now - follow, now + AHEAD_DAYS * DAY_MILLIS, zone, dsh)
        val answered = marks.filter { it.medicationId == m.plan.id }.mapNotNull { DoseIds.dueDate(it.id, m.plan.id) }
        val latest = answered.maxOrNull()
        return dues.filter { d ->
            d.date !in answered && (latest == null || d.date.isAfter(latest)) && off.none { it.contains(d.at) }
        }.filter { it.at + follow > now }.take(LOOK_AHEAD).flatMap { d ->
            val until = MedWeek.askUntil(m.plan, m.schedules, m.eveMin, d, zone, dsh)
            val followAt = d.at + follow
            val followOk = followAllowed(followAt, quiet, off, zone)
            val weekly = MedWeek.kindOn(m.plan, m.schedules, d.date) == MedSchedule.WEEKLY
            val eve = MedWeek.eveAt(d, m.eveMin, zone)
            listOfNotNull(
                PlannedReminder(ReminderKind.EVE, m.plan.id, d, eve, d.at).takeIf { weekly && m.eveOn && eve > now },
                PlannedReminder(ReminderKind.DOSE, m.plan.id, d, d.at, until, onlyOne = !followOk)
                    .takeIf { d.at > now },
                PlannedReminder(ReminderKind.FOLLOW, m.plan.id, d, followAt, until)
                    .takeIf { followOk && followAt > now },
            )
        }
    }

    /** A-10: before 22:00, not before the morning edge, not inside quiet hours, not inside an off range. */
    fun followAllowed(at: Long, quiet: QuietHours?, off: List<OffRange>, zone: ZoneId): Boolean {
        val local = Instant.ofEpochMilli(at).atZone(zone)
        val minute = local.hour * MINUTES_PER_HOUR + local.minute
        val edge = quiet?.takeIf { it.startMin > it.endMin }?.endMin ?: MORNING_MIN
        return minute < FOLLOW_CAP_MIN &&
            minute >= edge &&
            quiet?.contains(minute) != true &&
            off.none { it.contains(at) }
    }
}
