package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * 010 T586 (FR-L44, K-10, A-12): a schedule change (weekday, time, schedule) is a timeline row `{fromDay, schedule,
 * weekday, timeMin}` with NO text, so 1.8.0 (which drops text-less rows) still reads exactly its dose-text rows. The
 * visit summary counts each past day with the plan that was in force then.
 */
class T586ScheduleTimelineTest {
    private val il = ZoneId.of("Asia/Jerusalem")
    private val start = LocalDate.of(2026, 11, 1) // a Sunday
    private val change = LocalDate.of(2026, 11, 15) // a Sunday

    private fun at(d: LocalDate, hh: Int) = LocalDateTime.of(
        d,
        LocalTime.of(hh, 0),
    ).atZone(il).toInstant().toEpochMilli()

    /** A frozen copy of 1.8.0's `DoseChanges` (the fixture A-12 asks for). */
    private object DoseChanges180 {
        @Serializable
        private data class Row(val fromDay: String? = null, val text: String? = null)

        private val json = Json { ignoreUnknownKeys = true }

        fun decode(text: String): List<DoseChange> = runCatching {
            json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(Row.serializer()), text)
        }.getOrDefault(emptyList()).mapNotNull { r ->
            val day = r.fromDay?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return@mapNotNull null
            DoseChange(day, r.text ?: return@mapNotNull null)
        }
    }

    private val texts = listOf(DoseChange(start, "as prescribed"), DoseChange(change, "more, as prescribed"))
    private val schedules = listOf(
        ScheduleChange(start, MedSchedule.WEEKLY, 4, 18 * 60), // Thursday 18:00
        ScheduleChange(change, MedSchedule.WEEKLY, 1, 9 * 60), // Monday 09:00
    )

    @Test
    fun `F55_I1 A-12 1_8_0's parser reads the new JSON and returns exactly the dose-text rows`() {
        val json = DoseChanges.encode(texts, schedules)
        assertThat(DoseChanges180.decode(json)).isEqualTo(texts)
        assertThat(DoseChanges.decode(json)).isEqualTo(texts)
        assertThat(DoseChanges.decodeSchedules(json)).isEqualTo(schedules)
        assertThat(json).doesNotContain("\"text\":null")
    }

    @Test
    fun `F55_I1 A-12 text-only JSON is byte-identical to 1_8_0's (backup goldens unchanged)`() {
        assertThat(DoseChanges.encode(texts)).isEqualTo(
            """[{"fromDay":"2026-11-01","text":"as prescribed"},""" +
                """{"fromDay":"2026-11-15","text":"more, as prescribed"}]""",
        )
        assertThat(DoseChanges.decodeSchedules(DoseChanges.encode(texts))).isEmpty()
    }

    @Test
    fun `F55_B1 FR-L44 the first change keeps the old plan from the start day, a second that day replaces it`() {
        val old = MedPlan("m", MedSchedule.WEEKLY, 4, 18 * 60, start)
        val new = old.copy(weekday = 1, timeMin = 9 * 60)
        assertThat(ScheduleTimeline.append(emptyList(), old, new, change)).isEqualTo(schedules)
        // Nothing changed → nothing appended; a second change the same day replaces that day's row.
        assertThat(ScheduleTimeline.append(schedules, new, new, change)).isEqualTo(schedules)
        val again = ScheduleTimeline.append(schedules, new, new.copy(timeMin = 10 * 60), change)
        assertThat(again.last()).isEqualTo(ScheduleChange(change, MedSchedule.WEEKLY, 1, 10 * 60))
        assertThat(again).hasSize(2)
        // Added today and changed today: no past to keep.
        assertThat(ScheduleTimeline.append(emptyList(), old.copy(startDay = change), new, change)).isEmpty()
    }

    @Test
    fun `F55_G1 FR-L44 past dues use the plan in force each day - Thursdays before, Mondays after`() {
        val plan = MedPlan("m", MedSchedule.WEEKLY, 1, 9 * 60, start) // the current plan: Monday 09:00
        val dues = ScheduleTimeline.dues(plan, schedules, at(start, 5), at(LocalDate.of(2026, 11, 30), 5), il, 4)
        assertThat(dues.map { it.date }).containsExactly(
            LocalDate.of(2026, 11, 5), // Thu
            LocalDate.of(2026, 11, 12), // Thu
            LocalDate.of(2026, 11, 16), // Mon
            LocalDate.of(2026, 11, 23), // Mon
        ).inOrder()
        assertThat(ScheduleTimeline.dues(plan, emptyList(), at(start, 5), at(LocalDate.of(2026, 11, 30), 5), il, 4))
            .isEqualTo(DoseSchedule.dues(plan, at(start, 5), at(LocalDate.of(2026, 11, 30), 5), il, 4))
    }

    @Test
    fun `F55_G1 FR-L44 the visit summary counts a Thursday answered before the change - n of n, no extra`() {
        val plan = MedPlan("m", MedSchedule.WEEKLY, 1, 9 * 60, start)
        val thu = LocalDate.of(2026, 11, 12)
        val mon = LocalDate.of(2026, 11, 16)
        val doses = listOf(thu to at(thu, 18), mon to at(mon, 9)).map { (d, t) ->
            SummaryDoseInput(DoseIds.scheduled("m", d), "m", d, t, t, DoseStatus.TAKEN, null)
        }
        val med = SummaryMedInput(plan, "Example", MedForm.INJECTION, texts, schedules)
        val s = VisitSummary.build(
            SummaryInput(thu.minusDays(1), mon, at(mon, 20), il, medications = listOf(med), doses = doses),
        )
        assertThat(s.medications.single().taken).isEqualTo(2)
        assertThat(s.medications.single().due).isEqualTo(2)
        assertThat(s.doses.map { it.kind }).doesNotContain(DoseLineKind.EXTRA)
    }

    @Test
    fun `F55_E1 changed on the due day after taking it - that dose counts under the old plan`() {
        val thu = LocalDate.of(2026, 11, 12)
        val old = MedPlan("m", MedSchedule.WEEKLY, 4, 18 * 60, start) // Thursday 18:00
        val new = old.copy(weekday = 1, timeMin = 9 * 60) // Monday 09:00
        val rows = ScheduleTimeline.append(emptyList(), old, new, thu, keepToday = true)
        assertThat(rows).containsExactly(
            ScheduleChange(start, MedSchedule.WEEKLY, 4, 18 * 60),
            ScheduleChange(thu.plusDays(1), MedSchedule.WEEKLY, 1, 9 * 60),
        ).inOrder()
        val taken =
            SummaryDoseInput(DoseIds.scheduled("m", thu), "m", thu, at(thu, 18), at(thu, 18), DoseStatus.TAKEN, null)
        val med = SummaryMedInput(new, "Example", MedForm.INJECTION, texts.take(1), rows)
        val s = VisitSummary.build(
            SummaryInput(thu.minusDays(1), thu, at(thu, 20), il, medications = listOf(med), doses = listOf(taken)),
        )
        assertThat(s.medications.single().taken).isEqualTo(1)
        assertThat(s.medications.single().due).isEqualTo(1)
        assertThat(s.doses.map { it.kind }).doesNotContain(DoseLineKind.EXTRA)
        // Added today, taken today, changed today: the old plan still owns today.
        assertThat(ScheduleTimeline.append(emptyList(), old.copy(startDay = thu), new, thu, keepToday = true))
            .containsExactly(
                ScheduleChange(thu, MedSchedule.WEEKLY, 4, 18 * 60),
                ScheduleChange(
                    thu.plusDays(1),
                    MedSchedule.WEEKLY,
                    1,
                    9 * 60,
                ),
            )
            .inOrder()
    }
}
