package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * 016 T734a (FR-MA94, MA95, G-20): Tools' lists — History by Sun–Sat week (dues with their answer, extras, the
 * schedule-change lines) and the symptoms of the last 28 days, one line per day.
 */
class T734MedToolsTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val dsh = 4

    private fun day(m: Int, d: Int) = LocalDate.of(2026, m, d)

    private fun at(m: Int, d: Int, h: Int = 10) = day(m, d).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    private fun due(m: Int, d: Int) = DueDose("med", day(m, d), at(m, d))

    private fun mark(id: String, status: DoseStatus?, takenAt: Long? = null) =
        DoseMark(id, "med", status, takenAt = takenAt)

    @Test
    fun `History - Sun-Sat weeks newest first, dues and extras newest first, each with its kind`() {
        // Thursdays 3.12 (taken), 26.11 (not taken), 19.11 (unmarked); an extra on Saturday 28.11.
        val rows = listOf(
            HistoryRow(due(12, 3), HistoryKind.TAKEN, mark("d3", DoseStatus.TAKEN, at(12, 3, 11))),
            HistoryRow(due(11, 26), HistoryKind.SKIPPED, mark("d26", DoseStatus.SKIPPED)),
            HistoryRow(due(11, 19), HistoryKind.UNMARKED, null),
        )
        val extra = mark("x1", DoseStatus.TAKEN, at(11, 28, 20))
        val weeks = MedHistory.weeks(rows, listOf(extra), emptyList(), zone, dsh)
        assertThat(weeks.map { it.start }).containsExactly(day(11, 29), day(11, 22), day(11, 15)).inOrder()
        val nov22 = weeks[1].lines
        assertThat(nov22.map { it.kind }).containsExactly(HistoryLineKind.EXTRA, HistoryLineKind.SKIPPED).inOrder()
        assertThat(nov22[0].day).isEqualTo(day(11, 28))
        assertThat(nov22[0].at).isEqualTo(at(11, 28, 20))
        // A taken dose shows when he took it; one not taken or unmarked shows its due.
        assertThat(weeks[0].lines.single().at).isEqualTo(at(12, 3, 11))
        assertThat(nov22[1].at).isEqualTo(at(11, 26))
        assertThat(weeks[2].lines.single().kind).isEqualTo(HistoryLineKind.UNMARKED)
        assertThat(weeks[2].lines.single().mark).isNull()
    }

    @Test
    fun `History - a due still asking and an answer from a newer Kalil keep their own kinds`() {
        val rows = listOf(
            HistoryRow(due(12, 3), HistoryKind.ASKING, null),
            HistoryRow(due(11, 26), HistoryKind.ANSWERED, mark("d26", null)),
        )
        val kinds = MedHistory.weeks(rows, emptyList(), emptyList(), zone, dsh).flatMap { w -> w.lines.map { it.kind } }
        assertThat(kinds).containsExactly(HistoryLineKind.ASKING, HistoryLineKind.ANSWERED).inOrder()
    }

    @Test
    fun `G-20 History - a schedule change shows in the week it starts, the first plan and a gap never do`() {
        val changes = listOf(
            ScheduleChange(day(11, 1), MedSchedule.WEEKLY, 4, 600), // the first plan: no line
            ScheduleChange(day(12, 10), MedSchedule.NONE, null, null), // the gap until the new day: no line
            ScheduleChange(day(12, 14), MedSchedule.WEEKLY, 1, 540), // Monday 09:00 from 14.12
        )
        val rows = listOf(HistoryRow(due(12, 3), HistoryKind.TAKEN, mark("d3", DoseStatus.TAKEN, at(12, 3))))
        val weeks = MedHistory.weeks(rows, emptyList(), changes, zone, dsh)
        assertThat(weeks.map { it.start }).containsExactly(day(12, 13), day(11, 29)).inOrder()
        assertThat(weeks[0].lines).isEmpty()
        assertThat(weeks[0].changes).containsExactly(changes[2])
        assertThat(weeks[1].changes).isEmpty()
    }

    @Test
    fun `History - nothing at all is an empty list`() {
        assertThat(MedHistory.weeks(emptyList(), emptyList(), emptyList(), zone, dsh)).isEmpty()
    }

    @Test
    fun `FR-MA94 symptoms - one line per day of the last 28, newest first, chip order inside, older days out`() {
        val today = day(12, 10)
        val rows = listOf(
            SymptomEntry("a", day(12, 9), Symptom.FATIGUE, Severity.MODERATE),
            SymptomEntry("b", day(12, 9), Symptom.NAUSEA, Severity.MILD),
            SymptomEntry("c", day(12, 1), Symptom.CONSTIPATION, Severity.SEVERE),
            SymptomEntry("d", day(11, 13), Symptom.NAUSEA, Severity.MILD), // 27 days back, the 28th day: in
            SymptomEntry("e", day(11, 12), Symptom.NAUSEA, Severity.MILD), // 28 days back: out
        )
        val days = SymptomDays.of(rows, today)
        assertThat(days.map { it.day }).containsExactly(day(12, 9), day(12, 1), day(11, 13)).inOrder()
        assertThat(days[0].rows.map { it.symptom }).containsExactly(Symptom.NAUSEA, Symptom.FATIGUE).inOrder()
        assertThat(SymptomDays.of(emptyList(), today)).isEmpty()
    }
}
