package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** 010 T585 (FR-L42, K-9, A-11), QA F53: the first-dose question when a new medication is saved after its due. */
class T585FirstDoseTest {
    private val il = ZoneId.of("Asia/Jerusalem")
    private val wednesday = LocalDate.of(2026, 12, 2)
    private val monday = LocalDate.of(2026, 11, 30)

    private fun at(d: LocalDate, hh: Int, mm: Int = 0) =
        LocalDateTime.of(d, LocalTime.of(hh, mm)).atZone(il).toInstant().toEpochMilli()

    private fun daily(minute: Int, start: LocalDate = wednesday) = MedPlan("p", MedSchedule.DAILY, null, minute, start)

    private fun weekly(day: DayOfWeek, minute: Int, start: LocalDate = wednesday) =
        MedPlan("w", MedSchedule.WEEKLY, day.value, minute, start)

    @Test
    fun `F53_G1 a daily 09_00 med added at 14_00 asks about today's 09_00`() {
        val q = FirstDose.question(daily(9 * 60), at(wednesday, 14), il, 4)
        assertThat(q).isEqualTo(DueDose("p", wednesday, at(wednesday, 9)))
    }

    @Test
    fun `F53_E1 added before the due time - no question`() {
        assertThat(FirstDose.question(daily(18 * 60), at(wednesday, 14), il, 4)).isNull()
        assertThat(FirstDose.question(weekly(DayOfWeek.WEDNESDAY, 18 * 60), at(wednesday, 14), il, 4)).isNull()
    }

    @Test
    fun `F53_M1 a weekly Monday med added on Wednesday asks about this Monday, before the start day (A-11)`() {
        val plan = weekly(DayOfWeek.MONDAY, 9 * 60)
        val q = FirstDose.question(plan, at(wednesday, 14), il, 4)!!
        assertThat(q).isEqualTo(DueDose("w", monday, at(monday, 9)))
        assertThat(FirstDose.startDayFor(plan, q)).isEqualTo(monday)
    }

    @Test
    fun `F53_E1 a start day in the past - the latest due, a start day ahead - none, no schedule - none`() {
        val past = daily(9 * 60, start = wednesday.minusDays(10))
        assertThat(FirstDose.question(past, at(wednesday, 14), il, 4)!!.date).isEqualTo(wednesday)
        assertThat(FirstDose.question(daily(9 * 60, start = wednesday.plusDays(1)), at(wednesday, 14), il, 4)).isNull()
        val none = MedPlan("n", MedSchedule.NONE, null, null, wednesday)
        assertThat(FirstDose.question(none, at(wednesday, 14), il, 4)).isNull()
    }

    @Test
    fun `F53_B1 another time - 12 h before the due up to now, never in the future`() {
        val due = DueDose("p", wednesday, at(wednesday, 9))
        val now = at(wednesday, 14)
        assertThat(FirstDose.acceptsTakenAt(due, at(wednesday, 8), now)).isTrue()
        assertThat(FirstDose.acceptsTakenAt(due, at(wednesday, 15), now)).isFalse()
        assertThat(FirstDose.acceptsTakenAt(due, at(wednesday.minusDays(1), 20), now)).isFalse()
        assertThat(FirstDose.acceptsTakenAt(due, at(wednesday.minusDays(1), 21), now)).isTrue()
    }

    @Test
    fun `F53_R1 log a dose I took - the latest due of the last week, even before the start day`() {
        val plan = daily(18 * 60, start = wednesday)
        // 14:00: today's 18:00 is ahead, yesterday's 18:00 is the latest (before the start day).
        assertThat(FirstDose.latest(plan, at(wednesday, 14), il, 4))
            .isEqualTo(DueDose("p", wednesday.minusDays(1), at(wednesday.minusDays(1), 18)))
        assertThat(FirstDose.latest(MedPlan("n", MedSchedule.NONE, null, null, wednesday), at(wednesday, 14), il, 4))
            .isNull()
    }

    @Test
    fun `F53_B2 another time - the clock time nearest the due, never later than now`() {
        val due = DueDose("p", wednesday, at(wednesday, 9))
        val now = at(wednesday, 14)
        assertThat(FirstDose.takenAtFor(due, 8 * 60 + 30, now, il)).isEqualTo(at(wednesday, 8, 30))
        assertThat(FirstDose.takenAtFor(due, 23 * 60, now, il)).isEqualTo(at(wednesday.minusDays(1), 23))
        assertThat(FirstDose.takenAtFor(due, 15 * 60, now, il)).isNull() // later than now
    }
}
