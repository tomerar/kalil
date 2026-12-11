package app.kalil.core.med

import app.kalil.core.logicalday.LogicalDay
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * What the schedule needs of a medication (the `medication` row): [weekday] ISO 1–7 for WEEKLY, [timeMin] minutes of
 * the clock day, [startDay] and [endedDay] logical days. Kalil never reads the dose text (FR-RX70).
 */
data class MedPlan(
    val id: String,
    val schedule: MedSchedule,
    val weekday: Int?,
    val timeMin: Int?,
    val startDay: LocalDate,
    val endedDay: LocalDate? = null,
)

/** One due dose: the medication, its local due date (A-2) and the instant it is due. */
data class DueDose(val medicationId: String, val date: LocalDate, val at: Long) {
    val id: String get() = DoseIds.scheduled(medicationId, date)
}

/**
 * A live dose row as the schedule sees it: [status] null = an unknown status from a newer Kalil (still answers);
 * [answeredOn] the logical day the answer was written (Today's answered line stays for that day, FR-RX12).
 */
data class DoseMark(
    val id: String,
    val medicationId: String,
    val status: DoseStatus?,
    val answeredOn: LocalDate? = null,
    /** 016 A-16: when he took it (TAKEN), the amount and the site — the hero's lines and the level read them. */
    val takenAt: Long? = null,
    val doseMg: Double? = null,
    val site: InjectionSite? = null,
    /** The dose text as recorded (the dose periods group by it when there is no mg, FR-MA77). */
    val doseText: String? = null,
    /** SC-MA2: a 1.8 dose note, shown read only on its History line. */
    val note: String? = null,
)

/** A-10: a stretch the module was off ([to] null = still off), epoch millis. */
data class OffRange(val from: Long, val to: Long?) {
    fun contains(t: Long): Boolean = t >= from && (to == null || t < to)
}

/** The Today card's state for one medication (FR-RX12, RX18). „החמצת“ is never a state: unmarked is neutral. */
sealed interface DoseState {
    /** Today's due, not answered yet (from the logical day's start until 4 h after the due time). */
    data class Due(val dose: DueDose) : DoseState

    /** The latest due has a row (any status, null included — A-2). */
    data class Answered(val dose: DueDose, val status: DoseStatus?) : DoseState

    /** 4 h after the due time and still no row: until the next due (weekly) or the logical day's end (daily). */
    data class Unmarked(val dose: DueDose, val until: Long) : DoseState

    data object None : DoseState
}

/**
 * T560 (FR-RX12, RX14, RX15, RX18; A-2, A-10): due times and the card state, DST-safe. A due's wall time is its due
 * date at [MedPlan.timeMin]. Daily: a time before the day start is the next calendar morning (like
 * `LogicalDay.restamp`; 1.8.0's instants and ids). 010 T584 (FR-L40, NC-4 (a)): weekly is the calendar day he chose —
 * Thursday 01:30 rings on Thursday 01:30 (the night between Wednesday and Thursday), never Friday. A time in a
 * spring-forward gap moves forward by the gap, an overlap takes the earlier offset, so every due date has exactly one
 * instant.
 */
object DoseSchedule {
    const val UNMARKED_AFTER_MIN = 4 * 60
    const val FOLLOW_UP_AFTER_MIN = 2 * 60

    /** 010 FR-L40: the card (and its „נלקח“) never answers a due more than this far ahead. */
    const val ANSWER_AHEAD_MIN = 12 * 60
    private const val MINUTE_MILLIS = 60_000L
    private const val MINUTES_PER_HOUR = 60
    private const val LOOK_BACK_DAYS = 8L
    private const val LOOK_AHEAD_DAYS = 10L // a night due's logical day is the day before (FR-L40)

    /** Is [date] a due date of [plan] (schedule, weekday, start and end)? */
    fun isDueDate(plan: MedPlan, date: LocalDate): Boolean {
        if (date.isBefore(plan.startDay)) return false
        if (plan.endedDay != null && !date.isBefore(plan.endedDay)) return false
        if (plan.timeMin == null) return false
        return when (plan.schedule) {
            MedSchedule.DAILY -> true
            MedSchedule.WEEKLY -> plan.weekday == date.dayOfWeek.value
            MedSchedule.NONE -> false
        }
    }

    /** The due on [date], or null when [date] isn't a due date. */
    fun dueOn(plan: MedPlan, date: LocalDate, zone: ZoneId, dayStartHour: Int): DueDose? {
        if (!isDueDate(plan, date)) return null
        val minute = plan.timeMin ?: return null
        val at = if (plan.schedule == MedSchedule.WEEKLY) {
            calendarAt(date, minute, zone) // FR-L40: the weekday he chose, even before the day start
        } else {
            atClock(date, minute, zone, dayStartHour)
        }
        return DueDose(plan.id, date, at)
    }

    /** [minute] on the calendar [date] (DST: a gap moves forward, an overlap takes the earlier offset). */
    internal fun calendarAt(date: LocalDate, minute: Int, zone: ZoneId): Long {
        val time = LocalTime.of(minute / MINUTES_PER_HOUR, minute % MINUTES_PER_HOUR)
        return ZonedDateTime.ofLocal(date.atTime(time), zone, null).toInstant().toEpochMilli()
    }

    /** The instant of [minute] on the logical day [date]: before the day start it is the next calendar morning. */
    fun atClock(date: LocalDate, minute: Int, zone: ZoneId, dayStartHour: Int): Long {
        val time = LocalTime.of(minute / MINUTES_PER_HOUR, minute % MINUTES_PER_HOUR)
        val calendar = if (time.hour < dayStartHour) date.plusDays(1) else date
        return ZonedDateTime.ofLocal(calendar.atTime(time), zone, null).toInstant().toEpochMilli()
    }

    /** Every due with `from <= at < to`, oldest first. */
    fun dues(plan: MedPlan, from: Long, to: Long, zone: ZoneId, dayStartHour: Int): List<DueDose> {
        if (to <= from) return emptyList()
        val first = LogicalDay.of(from, zone, dayStartHour).minusDays(1)
        val last = LogicalDay.of(to, zone, dayStartHour).plusDays(1)
        return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }
            .mapNotNull { dueOn(plan, it, zone, dayStartHour) }
            .filter { it.at in from until to }
            .toList()
    }

    /** The first due strictly after [now] (the reminder, „הבא: חמישי“); null for NONE or an ended medication. */
    fun next(plan: MedPlan, now: Long, zone: ZoneId, dayStartHour: Int): DueDose? {
        val today = LogicalDay.of(now, zone, dayStartHour)
        return generateSequence(today.minusDays(1)) { it.plusDays(1) }.take(LOOK_AHEAD_DAYS.toInt())
            .mapNotNull { dueOn(plan, it, zone, dayStartHour) }
            .firstOrNull { it.at > now }
    }

    /** The latest due at or before [now]. */
    fun previous(plan: MedPlan, now: Long, zone: ZoneId, dayStartHour: Int): DueDose? {
        val today = LogicalDay.of(now, zone, dayStartHour)
        return generateSequence(today.plusDays(1)) { it.minusDays(1) }.take(LOOK_BACK_DAYS.toInt() + 2)
            .mapNotNull { dueOn(plan, it, zone, dayStartHour) }
            .firstOrNull { it.at <= now }
    }

    /**
     * The card state at [now]. [marks] = the medication's live dose rows; a row answers the due date its id names
     * (A-2). A due inside an [off] range is never asked about (A-10, FR-RX05), nor one before the latest answered due
     * date (an answered dose under an earlier schedule closes the question). 010 FR-L40: today's due is the one whose
     * instant is in today's logical day, and it is asked about only from [ANSWER_AHEAD_MIN] before it — until then
     * the nearest past due is (a morning „נלקח“ never answers tonight's dose).
     */
    fun state(
        plan: MedPlan,
        marks: List<DoseMark>,
        now: Long,
        zone: ZoneId,
        dayStartHour: Int,
        off: List<OffRange> = emptyList(),
    ): DoseState {
        if (off.any { it.to == null && it.contains(now) }) return DoseState.None
        val answers = marks.filter { it.medicationId == plan.id }
            .mapNotNull { m -> DoseIds.dueDate(m.id, plan.id)?.let { it to m.status } }
            .toMap()
        val (dayFrom, dayTo) = LogicalDay.bounds(LogicalDay.of(now, zone, dayStartHour), zone, dayStartHour)
        val todayDue = dues(plan, dayFrom, dayTo, zone, dayStartHour).firstOrNull()
        val current = todayDue?.takeIf {
            answers.containsKey(it.date) ||
                (now < it.at + UNMARKED_AFTER_MIN * MINUTE_MILLIS && it.at - now <= ANSWER_AHEAD_MIN * MINUTE_MILLIS)
        }
        return when {
            current == null -> previousState(plan, answers, now, zone, dayStartHour, off)
            answers.containsKey(current.date) -> DoseState.Answered(current, answers[current.date])
            off.any { it.contains(current.at) } -> DoseState.None
            else -> DoseState.Due(current)
        }
    }

    /** The latest past due: answered, or unmarked inside its window — never before his latest answer or while off. */
    private fun previousState(
        plan: MedPlan,
        answers: Map<LocalDate, DoseStatus?>,
        now: Long,
        zone: ZoneId,
        dayStartHour: Int,
        off: List<OffRange>,
    ): DoseState {
        val prev = previous(plan, now, zone, dayStartHour) ?: return DoseState.None
        val latestAnswered = answers.keys.maxOrNull()
        val until = unmarkedUntil(plan, prev, zone, dayStartHour)
        return when {
            answers.containsKey(prev.date) -> DoseState.Answered(prev, answers[prev.date])
            latestAnswered != null && !prev.date.isAfter(latestAnswered) -> DoseState.None
            off.any { it.contains(prev.at) } -> DoseState.None
            now < prev.at + UNMARKED_AFTER_MIN * MINUTE_MILLIS || now >= until -> DoseState.None
            else -> DoseState.Unmarked(prev, until)
        }
    }

    /**
     * FR-RX18 + 010 FR-L40: until the next due is asked about ([ANSWER_AHEAD_MIN] before it), never before the end of
     * the due's logical day — a 02:00 dose is still answerable in the morning; a weekly one until the next is near.
     */
    fun unmarkedUntil(plan: MedPlan, due: DueDose, zone: ZoneId, dayStartHour: Int): Long {
        val dayEnd = LogicalDay.bounds(LogicalDay.of(due.at, zone, dayStartHour), zone, dayStartHour).second
        val asked = next(plan, due.at, zone, dayStartHour)?.at?.minus(ANSWER_AHEAD_MIN * MINUTE_MILLIS) ?: dayEnd
        return maxOf(dayEnd, asked)
    }
}
