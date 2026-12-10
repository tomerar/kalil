package app.kalil.core.med

import app.kalil.core.logicalday.LogicalDay
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** What a History line says: „נלקח“, „לא נלקח“, „לא סומן“, still open, „נוספת“, or an answer from a newer Kalil. */
enum class HistoryLineKind { TAKEN, SKIPPED, ASKING, UNMARKED, EXTRA, ANSWERED }

/**
 * One History line: [day] the due's date (an extra: the day he took it), [at] when he took it (TAKEN, EXTRA) or the
 * due's time, [due] the due it answers (null for an extra), [mark] the live row (null = nothing written).
 */
data class HistoryLine(
    val day: LocalDate,
    val at: Long,
    val kind: HistoryLineKind,
    val due: DueDose?,
    val mark: DoseMark?,
)

/** One Sun–Sat week of History: its lines newest first and the schedule changes that start in it (G-20). */
data class HistoryWeek(val start: LocalDate, val lines: List<HistoryLine>, val changes: List<ScheduleChange>)

/**
 * 016 T734a (FR-MA94 row 1, FR-MA95, G-20): „היסטוריית מנות“ — every due by Sun–Sat week (D-73 weeks), newest first,
 * with the extras he logged and a line where the plan changed („מ-14.12: שני 09:00“). The first plan has no line, nor
 * the gap a change leaves until its new day (A-23's NONE row).
 */
object MedHistory {
    fun weeks(
        rows: List<HistoryRow>,
        extras: List<DoseMark>,
        schedules: List<ScheduleChange>,
        zone: ZoneId,
        dayStartHour: Int,
    ): List<HistoryWeek> {
        val dues = rows.map { r ->
            val taken = r.mark?.takenAt.takeIf { r.kind == HistoryKind.TAKEN }
            HistoryLine(r.due.date, taken ?: r.due.at, kindOf(r.kind), r.due, r.mark)
        }
        val logged = extras.mapNotNull { m ->
            m.takenAt?.let { HistoryLine(LogicalDay.of(it, zone, dayStartHour), it, HistoryLineKind.EXTRA, null, m) }
        }
        val lines = (dues + logged).groupBy { MedHunger.weekStart(it.day) }
        val changes = schedules.sortedBy { it.fromDay }.drop(1).filter { it.schedule != MedSchedule.NONE }
            .groupBy { MedHunger.weekStart(it.fromDay) }
        return (lines.keys + changes.keys).distinct().sortedDescending().map { start ->
            HistoryWeek(
                start = start,
                lines = lines[start].orEmpty().sortedByDescending { it.at },
                changes = changes[start].orEmpty(),
            )
        }
    }

    private fun kindOf(kind: HistoryKind) = when (kind) {
        HistoryKind.TAKEN -> HistoryLineKind.TAKEN
        HistoryKind.SKIPPED -> HistoryLineKind.SKIPPED
        HistoryKind.ANSWERED -> HistoryLineKind.ANSWERED
        HistoryKind.ASKING -> HistoryLineKind.ASKING
        HistoryKind.UNMARKED -> HistoryLineKind.UNMARKED
    }
}

/** One logged symptom as Tools reads it ([id] the row, so a day's sheet can change or remove it). */
data class SymptomEntry(val id: String, val day: LocalDate, val symptom: Symptom, val severity: Severity)

/** One day with symptoms: its rows in the chips' order. */
data class SymptomDay(val day: LocalDate, val rows: List<SymptomEntry>)

/**
 * 016 T734a (FR-MA94 row 3): „תסמינים“ — a dated table of the last 28 days (today and 27 before), one line per day
 * with a symptom, newest first. It replaces the 1.8 unlabeled dot strip.
 */
object SymptomDays {
    const val DAYS = 28L

    fun of(rows: List<SymptomEntry>, today: LocalDate): List<SymptomDay> =
        rows.filter { ChronoUnit.DAYS.between(it.day, today) in 0 until DAYS }
            .groupBy { it.day }
            .map { (day, list) -> SymptomDay(day, list.sortedWith(compareBy({ it.symptom.ordinal }, { it.id }))) }
            .sortedByDescending { it.day }
}
