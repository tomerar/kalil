package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * T568 (009 FR-RX12, RX13, RX18; NC-8 (a), A-11): what Today's medication card shows — the full card on a dose
 * day while the dose is open, the answered line for the rest of that day, the unmarked question, and otherwise the
 * collapsed one-line door. Invented names only.
 */
class MedCardTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val dsh = 4
    private val thursday = LocalDate.of(2026, 12, 3) // a Thursday

    private fun at(d: LocalDate, hh: Int, mm: Int = 0) =
        LocalDateTime.of(d, LocalTime.of(hh, mm)).atZone(zone).toInstant().toEpochMilli()

    private val weekly = MedPlan("m1", MedSchedule.WEEKLY, 4, 18 * 60, LocalDate.of(2026, 11, 1))
    private val daily = MedPlan("p1", MedSchedule.DAILY, null, 8 * 60, LocalDate.of(2026, 11, 1))
    private val asNeeded = MedPlan("n1", MedSchedule.NONE, null, null, LocalDate.of(2026, 11, 1))

    private fun taken(plan: MedPlan, date: LocalDate, on: LocalDate = date) =
        DoseMark(DoseIds.scheduled(plan.id, date), plan.id, DoseStatus.TAKEN, answeredOn = on)

    private fun card(plans: List<MedPlan>, marks: List<DoseMark>, now: Long, off: List<OffRange> = emptyList()) =
        MedCard.of(plans, marks, now, zone, dsh, off)

    @Test
    fun `F47_G1 a dose day from the day start - the full card with the due, then the answered line, then the door`() {
        // 010 FR-L40: the due is asked about from 12 h before it (06:00 for an 18:00 dose).
        val morning = card(listOf(weekly), emptyList(), at(thursday, 6, 30))
        assertThat(morning.lines.single()).isInstanceOf(MedCardLine.Due::class.java)
        assertThat(morning.collapsed).isFalse()
        val done = card(listOf(weekly), listOf(taken(weekly, thursday)), at(thursday, 19))
        val line = done.lines.single() as MedCardLine.Answered
        assertThat(line.status).isEqualTo(DoseStatus.TAKEN)
        assertThat(line.next?.date).isEqualTo(thursday.plusDays(7))
        // The next logical day: the answered line is gone, the collapsed door says when the next dose is (A-11).
        val friday = card(listOf(weekly), listOf(taken(weekly, thursday)), at(thursday.plusDays(1), 9))
        assertThat(friday.lines).isEmpty()
        assertThat(friday.collapsed).isTrue()
        assertThat(friday.next?.date).isEqualTo(thursday.plusDays(7))
    }

    @Test
    fun `F47_B3 four hours after the due the card asks, until the next due - then it is gone`() {
        val late = card(listOf(weekly), emptyList(), at(thursday, 22, 30))
        val q = late.lines.single() as MedCardLine.Unmarked
        assertThat(q.dose.date).isEqualTo(thursday)
        assertThat(card(listOf(weekly), emptyList(), at(thursday.plusDays(3), 12)).lines.single())
            .isInstanceOf(MedCardLine.Unmarked::class.java)
        // 12 h before the next Thursday's due (010 FR-L40): a new due, the old question is gone (history: „לא סומן“).
        val nextWeek = card(listOf(weekly), emptyList(), at(thursday.plusDays(7), 6))
        assertThat((nextWeek.lines.single() as MedCardLine.Due).dose.date).isEqualTo(thursday.plusDays(7))
    }

    @Test
    fun `F47_G2 a daily pill - due in the morning, answered line, back the next day`() {
        assertThat(card(listOf(daily), emptyList(), at(thursday, 7)).lines.single())
            .isInstanceOf(MedCardLine.Due::class.java)
        assertThat(card(listOf(daily), listOf(taken(daily, thursday)), at(thursday, 9)).lines.single())
            .isInstanceOf(MedCardLine.Answered::class.java)
        assertThat(card(listOf(daily), listOf(taken(daily, thursday)), at(thursday.plusDays(1), 5)).lines.single())
            .isInstanceOf(MedCardLine.Due::class.java)
    }

    @Test
    fun `an earlier dose answered today shows its line today only (the answer day, not the due day)`() {
        val marks = listOf(taken(weekly, thursday, on = thursday.plusDays(2)))
        assertThat(card(listOf(weekly), marks, at(thursday.plusDays(2), 10)).lines.single())
            .isInstanceOf(MedCardLine.Answered::class.java)
        assertThat(card(listOf(weekly), marks, at(thursday.plusDays(3), 10)).lines).isEmpty()
    }

    @Test
    fun `order - unmarked first, then due, then answered - and no medication says so`() {
        val both = card(listOf(daily, weekly), listOf(taken(daily, thursday.plusDays(7))), at(thursday.plusDays(7), 9))
        assertThat(both.lines.map { it::class }).containsExactly(MedCardLine.Due::class, MedCardLine.Answered::class)
            .inOrder()
        val q = card(listOf(daily, weekly), emptyList(), at(thursday, 13))
        assertThat(q.lines.map { it::class }).containsExactly(MedCardLine.Unmarked::class, MedCardLine.Due::class)
            .inOrder()
        val none = card(emptyList(), emptyList(), at(thursday, 9))
        assertThat(none.noMedication).isTrue()
        assertThat(none.collapsed).isFalse()
        // An as-needed medication only: no due ever, the door without a next dose.
        val quiet = card(listOf(asNeeded), emptyList(), at(thursday, 9))
        assertThat(quiet.collapsed).isTrue()
        assertThat(quiet.next).isNull()
        // An ended medication: gone from the card; the only one ended → „הוסף תרופה“ again.
        val ended = weekly.copy(endedDay = thursday.minusDays(1))
        assertThat(card(listOf(ended), emptyList(), at(thursday, 19)).noMedication).isTrue()
    }

    @Test
    fun `A-10 a due while the module was off is never asked about`() {
        val off = listOf(OffRange(at(thursday, 10), at(thursday, 23)))
        val c = card(listOf(weekly), emptyList(), at(thursday.plusDays(1), 9), off)
        assertThat(c.lines).isEmpty()
        assertThat(c.collapsed).isTrue()
    }

    @Test
    fun `F47_E2 the taken-at choices - the due time first, today and yesterday at its clock time, never ahead`() {
        // Thursday's 18:00 dose, asked about on Friday 10:00.
        val due = DoseSchedule.dueOn(weekly, thursday, zone, dsh)!!
        val now = at(thursday.plusDays(1), 10)
        val choices = MedCard.takenChoices(due, weekly.timeMin!!, now, zone, dsh)
        assertThat(choices.map { it.kind }).containsExactly(TakenChoice.Kind.DUE, TakenChoice.Kind.TODAY).inOrder()
        assertThat(choices[0].at).isEqualTo(due.at)
        // Friday 18:00 is still ahead at 10:00: „היום“ means now, never a future time.
        assertThat(choices[1].at).isEqualTo(now)
        // Asked on Saturday: the due (Thursday), yesterday (Friday 18:00), today (Saturday, now-capped).
        val sat = at(thursday.plusDays(2), 20)
        val later = MedCard.takenChoices(due, weekly.timeMin!!, sat, zone, dsh)
        assertThat(later.map { it.kind })
            .containsExactly(TakenChoice.Kind.DUE, TakenChoice.Kind.YESTERDAY, TakenChoice.Kind.TODAY).inOrder()
        assertThat(later[1].at).isEqualTo(at(thursday.plusDays(1), 18))
        assertThat(later[2].at).isEqualTo(at(thursday.plusDays(2), 18))
        // A daily dose asked about the same day: the due time is today's — no duplicate „היום“.
        val pill = DoseSchedule.dueOn(daily, thursday, zone, dsh)!!
        val same = MedCard.takenChoices(pill, daily.timeMin!!, at(thursday, 13), zone, dsh)
        assertThat(same.map { it.kind }).containsExactly(TakenChoice.Kind.DUE, TakenChoice.Kind.YESTERDAY).inOrder()
    }

    @Test
    fun `another time - the chosen clock time today, or yesterday when it is still ahead`() {
        val now = at(thursday, 13)
        assertThat(MedCard.otherTime(9 * 60, now, zone, dsh)).isEqualTo(at(thursday, 9))
        assertThat(MedCard.otherTime(20 * 60, now, zone, dsh)).isEqualTo(at(thursday.minusDays(1), 20))
        // 01:30 belongs to the logical day before (day start 04:00): at 02:00 it is tonight's 01:30.
        val night = at(thursday.plusDays(1), 2)
        assertThat(MedCard.otherTime(90, night, zone, dsh)).isEqualTo(at(thursday.plusDays(1), 1, 30))
    }
}
