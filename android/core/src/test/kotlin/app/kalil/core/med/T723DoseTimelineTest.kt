package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 016 T723 (FR-MA106, A-5, A-17, A-23, A-29, A-30): the dose timeline carries mg and ingredient; the entry in effect on
 * a due's date is the one a mark snapshots; a plan change starts once, at save time, and leaves no old-day dose
 * between.
 */
class T723DoseTimelineTest {
    private val il = ZoneId.of("Asia/Jerusalem")

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int = 0) =
        LocalDateTime.of(y, m, d, h, min).atZone(il).toInstant().toEpochMilli()

    @Test
    fun `old rows stay byte-identical - mg and ing are written only when given`() {
        val old = listOf(DoseChange(LocalDate.of(2026, 11, 1), "2.5 mg"))
        assertThat(DoseChanges.encode(old)).isEqualTo("""[{"fromDay":"2026-11-01","text":"2.5 mg"}]""")
        val withMg = listOf(DoseChange(LocalDate.of(2026, 11, 1), "2.5 mg", 2.5, Ingredient.TIRZEPATIDE))
        val text = DoseChanges.encode(withMg)
        assertThat(text).contains("\"mg\":2.5")
        assertThat(text).contains("\"ing\":\"TIRZEPATIDE\"")
        assertThat(DoseChanges.decode(text)).isEqualTo(withMg)
    }

    @Test
    fun `an unknown ingredient or a bad mg reads as null - never a wrong model`() {
        val text = """[{"fromDay":"2026-11-01","text":"x","mg":-1,"ing":"OTHERTIDE"},""" +
            """{"fromDay":"2026-11-08","text":"y","mg":1000}]"""
        assertThat(DoseChanges.decode(text).map { it.mg to it.ingredient }).containsExactly(null to null, null to null)
    }

    @Test
    fun `A-17 the entry in effect on a date - latest fromDay at or before it, else the first`() {
        val list = listOf(
            DoseChange(LocalDate.of(2026, 11, 1), "2.5", 2.5),
            DoseChange(LocalDate.of(2026, 12, 3), "5", 5.0),
        )
        assertThat(DoseChanges.inEffect(list, LocalDate.of(2026, 12, 2))!!.mg).isEqualTo(2.5)
        assertThat(DoseChanges.inEffect(list, LocalDate.of(2026, 12, 3))!!.mg).isEqualTo(5.0)
        assertThat(DoseChanges.inEffect(list, LocalDate.of(2026, 10, 20))!!.mg).isEqualTo(2.5)
        assertThat(DoseChanges.inEffect(emptyList(), LocalDate.of(2026, 12, 3))).isNull()
    }

    @Test
    fun `schedule rows keep their place when the text rows gain mg`() {
        val sched = listOf(ScheduleChange(LocalDate.of(2026, 11, 15), MedSchedule.WEEKLY, 3, 600))
        val text = DoseChanges.encode(listOf(DoseChange(LocalDate.of(2026, 11, 1), "a", 1.0)), sched)
        assertThat(DoseChanges.decodeSchedules(text)).isEqualTo(sched)
        assertThat(DoseChanges.decode(text).single().mg).isEqualTo(1.0)
    }

    private val start = LocalDate.of(2026, 11, 1)
    private val thursday = MedPlan("m", MedSchedule.WEEKLY, 4, 600, start)

    @Test
    fun `F91_E6 an early mark Tuesday for Thursday, then Wednesday - the first new due is next Wednesday`() {
        val now = at(2026, 12, 15, 12) // Tuesday; Thursday 17.12 already marked early
        val wednesday = thursday.copy(weekday = 3)
        val from = ScheduleTimeline.startOf(wednesday, LocalDate.of(2026, 12, 17), now, il, 4)
        assertThat(from).isEqualTo(LocalDate.of(2026, 12, 23))
        val rows = ScheduleTimeline.change(emptyList(), thursday, wednesday, LocalDate.of(2026, 12, 18), from!!)
        val dues = ScheduleTimeline.dues(thursday, rows, at(2026, 12, 14, 0), at(2027, 1, 1, 0), il, 4)
        assertThat(dues.map { it.date }).containsExactly(
            LocalDate.of(2026, 12, 17), // the answered Thursday keeps its plan
            LocalDate.of(2026, 12, 23),
            LocalDate.of(2026, 12, 30),
        ).inOrder()
    }

    @Test
    fun `A-23 Thursday to Monday after the Thursday mark - no old Thursday rings in the gap`() {
        val now = at(2026, 12, 18, 9) // Friday, Thursday 17.12 marked
        val monday = thursday.copy(weekday = 1)
        val from = ScheduleTimeline.startOf(monday, LocalDate.of(2026, 12, 17), now, il, 4)!!
        assertThat(from).isEqualTo(LocalDate.of(2026, 12, 28)) // ≥ 17.12 + 6 days
        val rows = ScheduleTimeline.change(emptyList(), thursday, monday, LocalDate.of(2026, 12, 18), from)
        val dues = ScheduleTimeline.dues(thursday, rows, at(2026, 12, 18, 0), at(2027, 1, 5, 0), il, 4)
        assertThat(dues.map { it.date }).containsExactly(LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 4)).inOrder()
    }

    @Test
    fun `A-23 nothing answered yet - the new plan starts at its first due after now`() {
        val now = at(2026, 12, 15, 12)
        val from = ScheduleTimeline.startOf(thursday.copy(weekday = 2, timeMin = 600), null, now, il, 4)
        assertThat(from).isEqualTo(LocalDate.of(2026, 12, 22)) // Tuesday 15.12 10:00 is already past
    }

    @Test
    fun `A-23 a daily time change starts the day after the latest answered day`() {
        val daily = MedPlan("p", MedSchedule.DAILY, null, 480, start)
        val now = at(2026, 12, 15, 7)
        val from = ScheduleTimeline.startOf(daily.copy(timeMin = 540), LocalDate.of(2026, 12, 14), now, il, 4)
        assertThat(from).isEqualTo(LocalDate.of(2026, 12, 15))
    }
}
