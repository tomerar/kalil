package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * T584 (010 FR-L40, K-2, NC-4 (a), A-10): a dose time before the day start (00:00–03:59). A weekly dose rings on the
 * calendar day he chose (Thursday 01:30 = the night between Wednesday and Thursday, the clock on Thursday), and the
 * Today card answers the due that is nearest — never a future one more than 12 h away. Daily plans keep their
 * instants and ids (a 02:00 daily due of logical day D is D+1 02:00, as in 1.8.0). Kalil never reads the dose.
 */
class T584NightDoseTest {
    private val il = ZoneId.of("Asia/Jerusalem")
    private val ny = ZoneId.of("America/New_York")
    private val wednesday = LocalDate.of(2026, 12, 2)
    private val thursday = LocalDate.of(2026, 12, 3)

    private fun at(d: LocalDate, hh: Int, mm: Int = 0, z: ZoneId = il) =
        LocalDateTime.of(d, LocalTime.of(hh, mm)).atZone(z).toInstant().toEpochMilli()

    private fun weekly(day: Int, minute: Int, start: LocalDate = LocalDate.of(2026, 1, 1)) =
        MedPlan("m1", MedSchedule.WEEKLY, day, minute, start)

    private fun daily(minute: Int) = MedPlan("p1", MedSchedule.DAILY, null, minute, LocalDate.of(2026, 1, 1))

    private fun mark(plan: MedPlan, date: LocalDate) =
        DoseMark(DoseIds.scheduled(plan.id, date), plan.id, DoseStatus.TAKEN)

    @Test
    fun `F54_G1 FR-L40 weekly Thursday 01_30 rings on Thursday 01_30, not Friday`() {
        val thu0130 = weekly(DayOfWeek.THURSDAY.value, 90)
        val next = DoseSchedule.next(thu0130, at(wednesday, 20), il, 4)!!
        assertThat(next.at).isEqualTo(at(thursday, 1, 30))
        assertThat(next.date).isEqualTo(thursday) // the id keeps the weekday he chose
        assertThat(DoseSchedule.dueOn(thu0130, thursday, il, 4)!!.at).isEqualTo(at(thursday, 1, 30))
    }

    @Test
    fun `F54_G1 FR-L40 the card at Wednesday 23_00 asks about Thursday 01_30, after it the dose is unmarked`() {
        val plan = weekly(DayOfWeek.THURSDAY.value, 90)
        val due = DoseSchedule.state(plan, emptyList(), at(wednesday, 23), il, 4)
        assertThat(due).isEqualTo(DoseState.Due(DueDose("m1", thursday, at(thursday, 1, 30))))
        val later = DoseSchedule.state(plan, emptyList(), at(thursday, 9), il, 4)
        assertThat(later).isInstanceOf(DoseState.Unmarked::class.java)
        assertThat((later as DoseState.Unmarked).dose.date).isEqualTo(thursday)
        // Answered from the card at 01:40: the answered line shows (the logical day it was answered on).
        val answered = DoseSchedule.state(plan, listOf(mark(plan, thursday)), at(thursday, 1, 40), il, 4)
        assertThat(answered).isInstanceOf(DoseState.Answered::class.java)
    }

    @Test
    fun `F54_B1 FR-L40 daily 02_00 - a morning answer is for last night's dose, never tonight's`() {
        val plan = daily(2 * 60)
        // 07:00 Thursday: last night's 02:00 (logical Wednesday) is unmarked; tonight's (Friday 02:00) is 19 h away.
        val morning = DoseSchedule.state(plan, emptyList(), at(thursday, 7), il, 4)
        assertThat(morning).isInstanceOf(DoseState.Unmarked::class.java)
        assertThat((morning as DoseState.Unmarked).dose.date).isEqualTo(wednesday)
        assertThat(morning.dose.at).isEqualTo(at(thursday, 2))
        // Answered in the morning → tonight is still open and still rings.
        val after = DoseSchedule.state(plan, listOf(mark(plan, wednesday)), at(thursday, 7, 5), il, 4)
        assertThat(after).isEqualTo(DoseState.Answered(morning.dose, DoseStatus.TAKEN))
        assertThat(DoseSchedule.next(plan, at(thursday, 7, 5), il, 4)!!.id).isEqualTo(DoseIds.scheduled("p1", thursday))
        // From 12 h before tonight's due (14:00) the card asks about tonight.
        val afternoon = DoseSchedule.state(plan, listOf(mark(plan, wednesday)), at(thursday, 14, 30), il, 4)
        assertThat(afternoon).isEqualTo(DoseState.Due(DueDose("p1", thursday, at(thursday.plusDays(1), 2))))
    }

    @Test
    fun `F54_B1 FR-L40 never a future due more than 12 h away - daily 22_00 at 05_00 answers last night`() {
        val plan = daily(22 * 60)
        val early = DoseSchedule.state(plan, emptyList(), at(thursday, 5), il, 4)
        assertThat(early).isInstanceOf(DoseState.Unmarked::class.java)
        assertThat((early as DoseState.Unmarked).dose.date).isEqualTo(wednesday)
        assertThat(DoseSchedule.state(plan, emptyList(), at(thursday, 10, 30), il, 4))
            .isEqualTo(DoseState.Due(DueDose("p1", thursday, at(thursday, 22))))
    }

    @Test
    fun `F54_E2 A-10 daily plans keep their 1_8_0 instants and ids, a morning daily is unchanged`() {
        val night = daily(2 * 60)
        assertThat(DoseSchedule.dueOn(night, wednesday, il, 4))
            .isEqualTo(DueDose("p1", wednesday, at(thursday, 2)))
        val morning = daily(8 * 60)
        assertThat(DoseSchedule.state(morning, emptyList(), at(thursday, 5), il, 4))
            .isEqualTo(DoseState.Due(DueDose("p1", thursday, at(thursday, 8))))
        // 22:00 the same evening: today's 08:00 is unmarked (as in 1.8.0), tomorrow's is never asked yet.
        assertThat(DoseSchedule.state(morning, emptyList(), at(thursday, 22), il, 4))
            .isInstanceOf(DoseState.Unmarked::class.java)
        // A weekly dose after the day start keeps its 1.8.0 instant.
        assertThat(DoseSchedule.dueOn(weekly(4, 18 * 60), thursday, il, 4)!!.at).isEqualTo(at(thursday, 18))
    }

    @Test
    fun `F54_E1 FR-L40 DST nights - Asia_Jerusalem spring forward and fall back`() {
        // Israel 2026: Friday 27 March 02:00 → 03:00; Sunday 25 October 02:00 → 01:00.
        val spring = LocalDate.of(2026, 3, 27)
        val gap = weekly(DayOfWeek.FRIDAY.value, 2 * 60 + 30)
        val due = DoseSchedule.dueOn(gap, spring, il, 4)!!
        assertThat(
            due.at,
        ).isEqualTo(LocalDateTime.of(2026, 3, 27, 3, 30).atOffset(ZoneOffset.ofHours(3)).toInstant().toEpochMilli())
        val fall = LocalDate.of(2026, 10, 25)
        val overlap = weekly(DayOfWeek.SUNDAY.value, 60 + 30)
        val once = DoseSchedule.dues(overlap, at(fall.minusDays(1), 12), at(fall, 12), il, 4)
        assertThat(once).hasSize(1) // the overlap hour never rings twice: the earlier offset
        assertThat(
            once.single().at,
        ).isEqualTo(LocalDateTime.of(2026, 10, 25, 1, 30).atOffset(ZoneOffset.ofHours(3)).toInstant().toEpochMilli())
    }

    @Test
    fun `F54_E1 FR-L40 DST nights - America_New_York, and a day start other than 04_00`() {
        // US 2026: Sunday 8 March 02:00 → 03:00; Sunday 1 November 02:00 → 01:00.
        val spring = LocalDate.of(2026, 3, 8)
        val gap = weekly(DayOfWeek.SUNDAY.value, 2 * 60 + 30)
        assertThat(DoseSchedule.dueOn(gap, spring, ny, 4)!!.at)
            .isEqualTo(LocalDateTime.of(2026, 3, 8, 3, 30).atOffset(ZoneOffset.ofHours(-4)).toInstant().toEpochMilli())
        val fall = LocalDate.of(2026, 11, 1)
        val overlap = weekly(DayOfWeek.SUNDAY.value, 60 + 30)
        assertThat(DoseSchedule.dueOn(overlap, fall, ny, 4)!!.at)
            .isEqualTo(LocalDateTime.of(2026, 11, 1, 1, 30).atOffset(ZoneOffset.ofHours(-4)).toInstant().toEpochMilli())
        // Day start 03:00: Thursday 02:30 still rings on Thursday; at Wednesday 22:00 the card asks about it.
        val plan = weekly(DayOfWeek.THURSDAY.value, 2 * 60 + 30)
        assertThat(DoseSchedule.next(plan, at(wednesday, 22, z = ny), ny, 3)!!.at).isEqualTo(at(thursday, 2, 30, ny))
        assertThat(DoseSchedule.state(plan, emptyList(), at(wednesday, 22, z = ny), ny, 3))
            .isInstanceOf(DoseState.Due::class.java)
    }

    @Test
    fun `F54_G1 FR-L40 the medication card shows the night dose and its answered line`() {
        val plan = weekly(DayOfWeek.THURSDAY.value, 90)
        val card = MedCard.of(listOf(plan), emptyList(), at(wednesday, 23), il, 4)
        assertThat(card.lines.single()).isInstanceOf(MedCardLine.Due::class.java)
        val marks = listOf(mark(plan, thursday).copy(answeredOn = wednesday))
        val answered = MedCard.of(listOf(plan), marks, at(thursday, 1, 45), il, 4)
        assertThat(answered.lines.single()).isInstanceOf(MedCardLine.Answered::class.java)
    }
}
