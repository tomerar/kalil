package app.kalil.core.med

import app.kalil.core.logicalday.LogicalDay
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** 016 FR-MA20, FR-MA30, A-3: the hero's states, in rank order (FR-MA34). NONE = no state (as-needed, ended, off). */
enum class HeroKind { LATE, DUE, EVE, EARLY, TAKEN, SKIPPED, BETWEEN, NONE }

/**
 * One medication's hero (plan §3.1). [dose] = the due the state is about; [mark] = its row (TAKEN, EARLY, SKIPPED);
 * [target] = the due a mark from the area answers now (FR-MA40); [next] = the due after [dose]; [last] = the latest
 * TAKEN row (its site); [day] = k of 7 (weekly, A-3; null before the first due); [unmarkedUntil] = when a LATE dose
 * stops asking; [nextChangeAt] = the next boundary (A-31); [previousLate] = in DUE, the previous dose's mark when it
 * was taken after its due's logical day (A-26, the fact only).
 */
data class HeroState(
    val kind: HeroKind,
    val dose: DueDose? = null,
    val mark: DoseMark? = null,
    val target: DueDose? = null,
    val next: DueDose? = null,
    val last: DoseMark? = null,
    val day: Int? = null,
    val unmarkedUntil: Long? = null,
    val nextChangeAt: Long? = null,
    val previousLate: DoseMark? = null,
)

/** A medication's state with its order (FR-MA34 ties). */
data class MedHero(val id: String, val state: HeroState, val sortOrder: Int)

/**
 * A past due as History lists it: answered, still asking, or unmarked (it stopped asking; nothing written,
 * FR-MA22).
 */
enum class HistoryKind { TAKEN, SKIPPED, ANSWERED, ASKING, UNMARKED }

data class HistoryRow(val due: DueDose, val kind: HistoryKind, val mark: DoseMark?)

/**
 * 016 T724 (FR-MA20…MA34, MA40; A-3, A-4, A-23, A-24, A-25, A-26, A-27, A-31): the week of one medication, read from
 * the schedule timeline (A-23) and its live rows (A-32). Pure; every instant in [zone], DST-safe through
 * [DoseSchedule.calendarAt].
 *
 * For a due n: **eveAt(n)** = the day before its date at the evening minute, never later than due − 60 min (A-4);
 * **the DUE start** = min(its date at the day start, due − 60 min), never before eveAt (A-24); **unmarked after** =
 * due + 4 h; **asks until** = eveAt(next) weekly, the next DUE start daily (A-27); with no next (ended), its date + 6
 * days at the evening minute (A-23). A due inside an off range never asks (A-10), nor one on or before the latest
 * answered due's date.
 */
@Suppress("TooManyFunctions") // one rule per function, as the spec's table
object MedWeek {
    private const val MINUTE_MILLIS = 60_000L
    private const val BEFORE_DUE_MIN = 60L
    private const val LOOK_BACK_DAYS = 63L
    private const val LOOK_AHEAD_DAYS = 35L
    private const val DAY_MILLIS = 86_400_000L
    private const val WEEK = 7
    private const val ENDED_ASK_DAYS = 6L
    private const val MINUTES_PER_HOUR = 60

    /** The evening-before instant of [due] (A-4). */
    fun eveAt(due: DueDose, eveMin: Int, zone: ZoneId): Long {
        val evening = DoseSchedule.calendarAt(due.date.minusDays(1), eveMin, zone)
        val latest = due.at - BEFORE_DUE_MIN * MINUTE_MILLIS
        return if (evening >= latest) latest else evening
    }

    @Suppress("LongParameterList") // the medication, its rows and the clock, as the spec's inputs
    fun state(
        plan: MedPlan,
        schedules: List<ScheduleChange>,
        marks: List<DoseMark>,
        off: List<OffRange>,
        eveMin: Int,
        now: Long,
        zone: ZoneId,
        dayStartHour: Int,
    ): HeroState {
        val w = Week(plan, schedules, marks, off, eveMin, zone, dayStartHour, now - LOOK_BACK_DAYS * DAY_MILLIS, now)
        if (off.any { it.to == null && it.contains(now) }) return HeroState(HeroKind.NONE)
        val found = if (w.kindOn(LogicalDay.of(now, zone, dayStartHour)) == MedSchedule.DAILY) {
            w.dailyState(now)
        } else {
            w.weeklyState(now)
        } ?: return HeroState(HeroKind.NONE, last = w.last(now), nextChangeAt = w.nextChange(now))
        val (kind, dose) = found
        return HeroState(
            kind = kind,
            dose = dose,
            mark = w.markOf(dose).takeIf { kind in MARKED },
            target = if (kind in ASKING) dose else w.firstOpenAfter(now),
            next = w.nextOf(dose),
            last = w.last(now),
            day = w.k(now),
            unmarkedUntil = w.askUntil(dose).takeIf { kind == HeroKind.LATE },
            nextChangeAt = w.nextChange(now),
            previousLate = w.previousLate(dose).takeIf { kind == HeroKind.DUE },
        )
    }

    /** History's past dues (at ≤ [now]), newest first; dues inside an off range are not listed (A-10). */
    @Suppress("LongParameterList")
    fun history(
        plan: MedPlan,
        schedules: List<ScheduleChange>,
        marks: List<DoseMark>,
        off: List<OffRange>,
        eveMin: Int,
        now: Long,
        zone: ZoneId,
        dayStartHour: Int,
    ): List<HistoryRow> {
        val from = DoseSchedule.calendarAt(plan.startDay.minusDays(1), 0, zone)
        val w = Week(plan, schedules, marks, off, eveMin, zone, dayStartHour, from, now)
        return w.dues.filter { it.at <= now && !w.isOff(it) }.map { d ->
            val mark = w.markOf(d)
            val kind = when {
                mark?.status == DoseStatus.TAKEN -> HistoryKind.TAKEN
                mark?.status == DoseStatus.SKIPPED -> HistoryKind.SKIPPED
                mark != null -> HistoryKind.ANSWERED
                w.asks(d, now) -> HistoryKind.ASKING
                else -> HistoryKind.UNMARKED
            }
            HistoryRow(d, kind, mark)
        }.sortedByDescending { it.due.at }
    }

    /** A-25: whether the due on [date] can still be marked (a notification's actions check this first). */
    @Suppress("LongParameterList")
    fun canMark(
        plan: MedPlan,
        schedules: List<ScheduleChange>,
        marks: List<DoseMark>,
        off: List<OffRange>,
        eveMin: Int,
        date: LocalDate,
        now: Long,
        zone: ZoneId,
        dayStartHour: Int,
    ): Boolean {
        val from = DoseSchedule.calendarAt(date.minusDays(2), 0, zone)
        val w = Week(plan, schedules, marks, off, eveMin, zone, dayStartHour, from, now)
        val due = w.dues.firstOrNull { it.date == date } ?: return false
        return w.asks(due, now)
    }

    /**
     * A-25: when [due] can no longer be marked — eveAt(next) weekly, the next DUE start daily (A-27), its date + 6 days
     * at the evening minute when there is no next (A-23). DOSE and FOLLOW time out then.
     */
    @Suppress("LongParameterList")
    fun askUntil(
        plan: MedPlan,
        schedules: List<ScheduleChange>,
        eveMin: Int,
        due: DueDose,
        zone: ZoneId,
        dayStartHour: Int,
    ): Long {
        val from = DoseSchedule.calendarAt(due.date.minusDays(2), 0, zone)
        return Week(plan, schedules, emptyList(), emptyList(), eveMin, zone, dayStartHour, from, due.at).askUntil(due)
    }

    /** The schedule in force on [date] by the timeline rows (A-23), else the plan's. */
    fun kindOn(plan: MedPlan, schedules: List<ScheduleChange>, date: LocalDate): MedSchedule =
        (
            schedules.sortedBy { it.fromDay }
                .let { rows -> rows.lastOrNull { !it.fromDay.isAfter(date) } ?: rows.firstOrNull() }
        )
            ?.schedule ?: plan.schedule

    /** FR-MA34: the hero — the first state in rank order; ties to the nearest due, then [MedHero.sortOrder]. */
    fun rank(heroes: List<MedHero>, now: Long): String? = heroes.minWithOrNull(
        compareBy<MedHero> { it.state.kind.ordinal }
            .thenBy { h -> h.state.dose?.let { kotlin.math.abs(it.at - now) } ?: Long.MAX_VALUE }
            .thenBy { it.sortOrder },
    )?.id

    private val ASKING = setOf(HeroKind.LATE, HeroKind.DUE, HeroKind.EVE)
    private val MARKED = setOf(HeroKind.EARLY, HeroKind.TAKEN, HeroKind.SKIPPED)

    /** The dues of a window and the rules over them. */
    private class Week(
        val plan: MedPlan,
        val schedules: List<ScheduleChange>,
        marks: List<DoseMark>,
        val off: List<OffRange>,
        val eveMin: Int,
        val zone: ZoneId,
        val dsh: Int,
        from: Long,
        now: Long,
    ) {
        val dues: List<DueDose> =
            ScheduleTimeline.dues(plan, schedules, from, now + LOOK_AHEAD_DAYS * DAY_MILLIS, zone, dsh)
        private val own = marks.filter { it.medicationId == plan.id }
        private val answers: Map<LocalDate, DoseMark> =
            own.mapNotNull { m -> DoseIds.dueDate(m.id, plan.id)?.let { it to m } }.toMap()
        private val latestAnswered: LocalDate? = answers.keys.maxOrNull()
        private val sortedRows = schedules.sortedBy { it.fromDay }

        fun kindOn(date: LocalDate): MedSchedule =
            (sortedRows.lastOrNull { !it.fromDay.isAfter(date) } ?: sortedRows.firstOrNull())?.schedule
                ?: plan.schedule

        private fun weekly(d: DueDose) = kindOn(d.date) != MedSchedule.DAILY

        fun markOf(d: DueDose): DoseMark? = answers[d.date]

        fun isOff(d: DueDose) = off.any { it.contains(d.at) }

        private fun open(d: DueDose) = markOf(d) == null && (latestAnswered == null || d.date.isAfter(latestAnswered))

        fun nextOf(d: DueDose): DueDose? = dues.firstOrNull { it.at > d.at }

        private fun previousOf(d: DueDose): DueDose? = dues.lastOrNull { it.at < d.at }

        private fun eve(d: DueDose) = eveAt(d, eveMin, zone)

        fun dueStart(d: DueDose): Long {
            val start = minOf(
                DoseSchedule.calendarAt(d.date, dsh * MINUTES_PER_HOUR, zone),
                d.at - BEFORE_DUE_MIN * MINUTE_MILLIS,
            )
            return if (weekly(d)) maxOf(start, eve(d)) else start
        }

        private fun unmarkedAfter(d: DueDose) = d.at + DoseSchedule.UNMARKED_AFTER_MIN * MINUTE_MILLIS

        private fun dayEnd(date: LocalDate) = LogicalDay.bounds(date, zone, dsh).second

        fun askUntil(d: DueDose): Long {
            val next = nextOf(d)
            return when {
                !weekly(d) -> next?.let(::dueStart) ?: dayEnd(d.date)
                next != null -> eve(next)
                else -> DoseSchedule.calendarAt(d.date.plusDays(ENDED_ASK_DAYS), eveMin, zone)
            }
        }

        fun asks(d: DueDose, now: Long) = open(d) && !isOff(d) && now < askUntil(d)

        fun firstOpenAfter(now: Long): DueDose? = dues.firstOrNull { it.at > now && open(it) && !isOff(it) }

        /** FR-MA20, FR-MA34: the first state that holds, in rank order (each search runs only when reached). */
        fun weeklyState(now: Long): Pair<HeroKind, DueDose>? {
            val live = dues.filter { !isOff(it) }
            return listOf<Pair<HeroKind, () -> DueDose?>>(
                HeroKind.LATE to { live.lastOrNull { unmarkedAfter(it) <= now && asks(it, now) } },
                HeroKind.DUE to { live.firstOrNull { open(it) && now >= dueStart(it) && now < unmarkedAfter(it) } },
                HeroKind.EVE to {
                    live.firstOrNull { open(it) && weekly(it) && now >= eve(it) && now < dueStart(it) }
                },
                HeroKind.EARLY to { early(live, now) },
                HeroKind.TAKEN to { taken(live, now) },
                HeroKind.SKIPPED to {
                    live.lastOrNull { markOf(it)?.status == DoseStatus.SKIPPED && now < askUntil(it) }
                },
                HeroKind.BETWEEN to { firstOpenAfter(now) },
            ).firstNotNullOfOrNull { (kind, find) -> find()?.let { kind to it } }
        }

        /** EARLY: taken before its DUE start, shown until the end of the due's day. */
        private fun early(live: List<DueDose>, now: Long): DueDose? = live.firstOrNull { d ->
            val m = markOf(d)
            m?.status == DoseStatus.TAKEN &&
                m.takenAt != null &&
                m.takenAt < dueStart(d) &&
                m.takenAt <= now &&
                now < dayEnd(d.date)
        }

        private fun taken(live: List<DueDose>, now: Long): DueDose? {
            val today = LogicalDay.of(now, zone, dsh)
            return live.lastOrNull { d ->
                val m = markOf(d)
                m?.status == DoseStatus.TAKEN &&
                    m.takenAt != null &&
                    m.takenAt >= dueStart(d) &&
                    m.takenAt <= now &&
                    LogicalDay.of(m.takenAt, zone, dsh) == today
            }
        }

        /** FR-MA30, A-27: the day's due from its DUE start to the next one's. */
        fun dailyState(now: Long): Pair<HeroKind, DueDose>? {
            val current = dues.lastOrNull { !isOff(it) && dueStart(it) <= now && now < askUntil(it) }
            val m = current?.let(::markOf)
            return when {
                current == null -> firstOpenAfter(now)?.let { HeroKind.BETWEEN to it }
                m?.status == DoseStatus.TAKEN -> HeroKind.TAKEN to current
                m?.status == DoseStatus.SKIPPED -> HeroKind.SKIPPED to current
                !open(current) -> firstOpenAfter(now)?.let { HeroKind.BETWEEN to it }
                now < unmarkedAfter(current) -> HeroKind.DUE to current
                else -> HeroKind.LATE to current
            }
        }

        fun last(now: Long): DoseMark? = own
            .filter { it.status == DoseStatus.TAKEN && (it.takenAt ?: Long.MAX_VALUE) <= now }
            .maxByOrNull { it.takenAt!! }

        /** A-3: days since the previous scheduled due's date + 1, 1…7; weekly only; null before the first due. */
        fun k(now: Long): Int? {
            val today = LogicalDay.of(now, zone, dsh)
            if (kindOn(today) == MedSchedule.DAILY) return null
            val prev = dues.lastOrNull { !it.date.isAfter(today) } ?: return null
            return (ChronoUnit.DAYS.between(prev.date, today) + 1).toInt().coerceIn(1, WEEK)
        }

        /** A-26: the previous due's TAKEN mark when it was taken after that due's logical day. */
        fun previousLate(d: DueDose): DoseMark? {
            val p = previousOf(d) ?: return null
            val m = markOf(p)?.takeIf { it.status == DoseStatus.TAKEN } ?: return null
            val taken = m.takenAt ?: return null
            return m.takeIf { LogicalDay.of(taken, zone, dsh).isAfter(LogicalDay.of(p.at, zone, dsh)) }
        }

        /** A-31: the nearest instant after [now] at which some rule may change the state. */
        fun nextChange(now: Long): Long? {
            val today = LogicalDay.of(now, zone, dsh)
            val bounds = dues.flatMap { d ->
                listOfNotNull(
                    eve(d).takeIf { weekly(d) },
                    dueStart(d),
                    unmarkedAfter(d),
                    askUntil(d),
                    dayEnd(d.date),
                )
            } + dayEnd(today) + off.flatMap { listOfNotNull(it.from, it.to) }
            return bounds.filter { it > now }.minOrNull()
        }
    }
}
