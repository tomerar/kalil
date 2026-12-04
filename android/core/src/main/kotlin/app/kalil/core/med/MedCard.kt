package app.kalil.core.med

import app.kalil.core.logicalday.LogicalDay
import java.time.ZoneId

/** One line of Today's medication card (FR-RX12, RX18). Words only — „החמצת“ is never a line. */
sealed interface MedCardLine {
    val medicationId: String

    /** Today's dose, not answered yet: „היום · 18:00 · <name>“ + „נלקח“. */
    data class Due(override val medicationId: String, val dose: DueDose) : MedCardLine

    /** Answered today: „נלקח 18:04 · הבא: חמישי · בטל“ for the rest of the logical day. */
    data class Answered(
        override val medicationId: String,
        val dose: DueDose,
        val status: DoseStatus?,
        val next: DueDose?,
    ) : MedCardLine

    /** FR-RX18: „<name> מחמישי עוד לא סומן“ + „לקחתי“ · „לא לקחתי“ and the leaflet line, until [until]. */
    data class Unmarked(override val medicationId: String, val dose: DueDose, val until: Long) : MedCardLine
}

/**
 * The card: [lines] when there is something to answer or just answered; otherwise the collapsed one-line door
 * (A-11) with the [next] dose; [noMedication] = no live medication → „הוסף תרופה“.
 */
data class MedCardModel(
    val lines: List<MedCardLine>,
    val next: DueDose?,
    val noMedication: Boolean,
) {
    val collapsed: Boolean get() = !noMedication && lines.isEmpty()
}

/** „לקחתי“ on an unmarked dose (FR-RX18): when — the due time first (the default), then yesterday / today. */
data class TakenChoice(val kind: Kind, val at: Long) {
    enum class Kind { DUE, YESTERDAY, TODAY }
}

/**
 * 009 T568 (FR-RX12, RX13, RX18; NC-8 (a), A-10, A-11): what Today's medication card shows. Kalil computes nothing
 * about the dose itself — only which question to ask and when (FR-RX70).
 */
object MedCard {
    fun of(
        plans: List<MedPlan>,
        marks: List<DoseMark>,
        now: Long,
        zone: ZoneId,
        dayStartHour: Int,
        off: List<OffRange> = emptyList(),
    ): MedCardModel {
        val live = plans.filter { it.endedDay == null }
        val today = LogicalDay.of(now, zone, dayStartHour)
        val lines = live.mapNotNull { plan ->
            when (val s = DoseSchedule.state(plan, marks, now, zone, dayStartHour, off)) {
                is DoseState.Due -> MedCardLine.Due(plan.id, s.dose)
                is DoseState.Unmarked -> MedCardLine.Unmarked(plan.id, s.dose, s.until)
                is DoseState.Answered -> {
                    val answeredOn = marks.firstOrNull { it.id == s.dose.id }?.answeredOn
                    // FR-L40: the due's own logical day (a Thursday 01:30 dose belongs to Wednesday night).
                    if (LogicalDay.of(s.dose.at, zone, dayStartHour) == today || answeredOn == today) {
                        MedCardLine.Answered(plan.id, s.dose, s.status, nextOpen(plan, marks, now, zone, dayStartHour))
                    } else {
                        null
                    }
                }
                DoseState.None -> null
            }
        }.sortedWith(compareBy({ rank(it) }, { due(it).at }))
        val next = live.mapNotNull { nextOpen(it, marks, now, zone, dayStartHour) }.minByOrNull { it.at }
        return MedCardModel(lines, next, noMedication = live.isEmpty())
    }

    /** The first due after [now] not already answered early (the notification, another device). */
    private fun nextOpen(plan: MedPlan, marks: List<DoseMark>, now: Long, zone: ZoneId, dsh: Int): DueDose? {
        val answered = marks.map { it.id }.toSet()
        return generateSequence(DoseSchedule.next(plan, now, zone, dsh)) { DoseSchedule.next(plan, it.at, zone, dsh) }
            .take(LOOK_AHEAD).firstOrNull { it.id !in answered }
    }

    private fun rank(l: MedCardLine) = when (l) {
        is MedCardLine.Unmarked -> 0
        is MedCardLine.Due -> 1
        is MedCardLine.Answered -> 2
    }

    private fun due(l: MedCardLine) = when (l) {
        is MedCardLine.Unmarked -> l.dose
        is MedCardLine.Due -> l.dose
        is MedCardLine.Answered -> l.dose
    }

    /** The due time, then yesterday and today at its clock time (never after [now]); no day twice. */
    fun takenChoices(due: DueDose, timeMin: Int, now: Long, zone: ZoneId, dayStartHour: Int): List<TakenChoice> {
        val today = LogicalDay.of(now, zone, dayStartHour)
        val days = listOf(TakenChoice.Kind.YESTERDAY to today.minusDays(1), TakenChoice.Kind.TODAY to today)
        // FR-L40: a day whose clock time is the due itself (a night dose) is not offered twice.
        return listOf(TakenChoice(TakenChoice.Kind.DUE, minOf(due.at, now))) +
            days.map { (kind, d) -> kind to DoseSchedule.atClock(d, timeMin, zone, dayStartHour) }
                .filter { (_, at) -> at != due.at }
                .map { (kind, at) -> TakenChoice(kind, minOf(at, now)) }
    }

    /** „שעה אחרת“: that clock time on today's logical day, or the day before when it is still ahead. */
    fun otherTime(minute: Int, now: Long, zone: ZoneId, dayStartHour: Int): Long {
        val today = LogicalDay.of(now, zone, dayStartHour)
        val at = DoseSchedule.atClock(today, minute, zone, dayStartHour)
        return if (at <= now) at else DoseSchedule.atClock(today.minusDays(1), minute, zone, dayStartHour)
    }

    private const val LOOK_AHEAD = 10
}
