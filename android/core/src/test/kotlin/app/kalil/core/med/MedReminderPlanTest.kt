package app.kalil.core.med

import app.kalil.core.reminders.QuietHours
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 016 T727 (FR-MA50…MA57, A-10, A-23, A-25; plan §5.1, §5.6): per medication with its reminder on, over the next 3 open
 * dues — the evening notice (weekly), the dose, and at most one follow-up at +2 h (never ≥ 22:00, never before the
 * quiet-hours end or inside quiet hours, never in an off range). 10.12.2026 is a Thursday.
 */
class MedReminderPlanTest {
    private val il = ZoneId.of("Asia/Jerusalem")
    private val dsh = 4

    private fun at(m: Int, d: Int, h: Int, min: Int = 0) =
        LocalDateTime.of(2026, m, d, h, min).atZone(il).toInstant().toEpochMilli()

    private fun day(m: Int, d: Int) = LocalDate.of(2026, m, d)

    private fun weekly(
        id: String = "w",
        weekday: Int = 4,
        min: Int = 10 * 60,
        eveOn: Boolean = true,
    ) = MedReminderInput(
        MedPlan(id, MedSchedule.WEEKLY, weekday, min, day(11, 5)),
        emptyList(),
        reminderOn = true,
        eveOn = eveOn,
        eveMin = 20 * 60,
    )

    private fun daily(min: Int) = MedReminderInput(
        MedPlan("d", MedSchedule.DAILY, null, min, day(11, 5)),
        emptyList(),
        reminderOn = true,
        eveOn = true,
        eveMin = 20 * 60,
    )

    private val q = QuietHours(22 * 60, 7 * 60)

    private fun plan(
        meds: List<MedReminderInput> = listOf(weekly()),
        marks: List<DoseMark> = emptyList(),
        now: Long = at(12, 9, 12),
        off: List<OffRange> = emptyList(),
        quiet: QuietHours? = q,
    ) = MedReminderPlan.plan(meds, marks, off, quiet, now, il, dsh)

    private fun List<PlannedReminder>.of(kind: ReminderKind) = filter { it.kind == kind }

    @Test
    fun `F92_G1 EVE at 20_00 the day before, DOSE at due, FOLLOW at +2 h - for the next 3 open dues`() {
        val p = plan()
        assertThat(p.of(ReminderKind.EVE).map { it.at }).containsExactly(at(12, 9, 20), at(12, 16, 20), at(12, 23, 20))
            .inOrder()
        assertThat(p.of(ReminderKind.DOSE).map { it.at })
            .containsExactly(at(12, 10, 10), at(12, 17, 10), at(12, 24, 10))
            .inOrder()
        assertThat(p.of(ReminderKind.FOLLOW).map { it.at })
            .containsExactly(at(12, 10, 12), at(12, 17, 12), at(12, 24, 12))
            .inOrder()
        assertThat(p.of(ReminderKind.DOSE).none { it.onlyOne }).isTrue()
        // A-25: DOSE and FOLLOW stop when the dose can't be marked any more (eveAt of the next).
        assertThat(p.of(ReminderKind.DOSE).first().until).isEqualTo(at(12, 16, 20))
        assertThat(p.of(ReminderKind.FOLLOW).first().until).isEqualTo(at(12, 16, 20))
        assertThat(p.of(ReminderKind.EVE).first().until).isEqualTo(at(12, 10, 10))
    }

    @Test
    fun `the evening notice only when weekly, on, open and still ahead`() {
        assertThat(plan(listOf(weekly(eveOn = false))).of(ReminderKind.EVE)).isEmpty()
        assertThat(plan(now = at(12, 9, 21)).of(ReminderKind.EVE).map { it.at }).doesNotContain(at(12, 9, 20))
        assertThat(plan(listOf(daily(8 * 60))).of(ReminderKind.EVE)).isEmpty()
        // A due already past but its follow-up still ahead: only the FOLLOW stays.
        val mid = plan(now = at(12, 10, 11))
        assertThat(mid.filter { it.due.date == day(12, 10) }.map { it.kind }).containsExactly(ReminderKind.FOLLOW)
    }

    @Test
    fun `F92_E1 the 22_00 cap - a FOLLOW at 21_59 yes, at 22_00 no - and the DOSE says it is the only one`() {
        val before = plan(listOf(weekly(min = 19 * 60 + 59)), quiet = null)
        assertThat(before.of(ReminderKind.FOLLOW).first().at).isEqualTo(at(12, 10, 21, 59))
        val capped = plan(listOf(weekly(min = 20 * 60)), quiet = null)
        assertThat(capped.of(ReminderKind.FOLLOW)).isEmpty()
        assertThat(capped.of(ReminderKind.DOSE).all { it.onlyOne }).isTrue()
        val late = plan(listOf(weekly(min = 20 * 60 + 30)), quiet = null)
        assertThat(late.of(ReminderKind.FOLLOW)).isEmpty()
    }

    @Test
    fun `F92_E2 quiet hours - 21_00 dose no FOLLOW, 06_00 with 22-07 FOLLOW at 08_00, with 22-09 none`() {
        assertThat(plan(listOf(weekly(min = 21 * 60))).of(ReminderKind.FOLLOW)).isEmpty()
        val six = plan(listOf(weekly(min = 6 * 60)))
        assertThat(six.of(ReminderKind.DOSE).first().at).isEqualTo(at(12, 10, 6)) // rings in quiet hours (D-82)
        assertThat(six.of(ReminderKind.FOLLOW).first().at).isEqualTo(at(12, 10, 8))
        assertThat(plan(listOf(weekly(min = 6 * 60)), quiet = QuietHours(22 * 60, 9 * 60)).of(ReminderKind.FOLLOW))
            .isEmpty()
    }

    @Test
    fun `F92_E6 A-10 due 23_00 and due 00_30 - no FOLLOW with quiet hours on and off`() {
        listOf(q, null).forEach { quiet ->
            assertThat(plan(listOf(weekly(min = 23 * 60)), quiet = quiet).of(ReminderKind.FOLLOW)).isEmpty()
            assertThat(plan(listOf(weekly(min = 30)), quiet = quiet).of(ReminderKind.FOLLOW)).isEmpty()
        }
        // With quiet hours off, 07:00 is the morning edge: 05:00 + 2 h = 07:00 → yes; 04:59 + 2 h → no.
        assertThat(plan(listOf(weekly(min = 5 * 60)), quiet = null).of(ReminderKind.FOLLOW)).isNotEmpty()
        assertThat(plan(listOf(weekly(min = 4 * 60 + 59)), quiet = null).of(ReminderKind.FOLLOW)).isEmpty()
    }

    @Test
    fun `an off range - nothing for a due inside it, and no FOLLOW inside it`() {
        val off = listOf(OffRange(at(12, 9, 0), at(12, 11, 0)))
        val p = plan(off = off)
        assertThat(p.map { it.due.date }).doesNotContain(day(12, 10))
        val followOff = listOf(OffRange(at(12, 10, 11), at(12, 10, 13)))
        assertThat(plan(off = followOff).of(ReminderKind.FOLLOW).map { it.at }).doesNotContain(at(12, 10, 12))
        assertThat(plan(off = followOff).single { it.kind == ReminderKind.DOSE && it.due.date == day(12, 10) }.onlyOne)
            .isTrue()
    }

    @Test
    fun `F91_E1 an early mark - EVE, DOSE and FOLLOW of that due all gone`() {
        val marks = listOf(
            DoseMark(DoseIds.scheduled("w", day(12, 10)), "w", DoseStatus.TAKEN, takenAt = at(12, 8, 9)),
        )
        val p = plan(marks = marks, now = at(12, 8, 9, 1))
        assertThat(p.map { it.due.date }).doesNotContain(day(12, 10))
        assertThat(p.of(ReminderKind.DOSE).map { it.due.date }).containsExactly(day(12, 17), day(12, 24), day(12, 31))
            .inOrder()
    }

    @Test
    fun `two medications - each its own, an as-needed one or one with the reminder off has none`() {
        val other = weekly("x", weekday = 1, min = 9 * 60)
        val prn =
            MedReminderInput(MedPlan("p", MedSchedule.NONE, null, null, day(11, 5)), emptyList(), true, true, 1200)
        val muted = weekly("m").copy(reminderOn = false)
        val p = plan(listOf(weekly(), other, prn, muted))
        assertThat(p.map { it.medicationId }.toSet()).containsExactly("w", "x")
        assertThat(p.filter { it.medicationId == "x" }.of(ReminderKind.DOSE).first().at).isEqualTo(at(12, 14, 9))
    }

    @Test
    fun `daily - DOSE and FOLLOW, the stop is the next DUE start, no evening`() {
        val p = plan(listOf(daily(8 * 60)), now = at(12, 10, 5))
        val first = p.of(ReminderKind.DOSE).first()
        assertThat(first.at).isEqualTo(at(12, 10, 8))
        assertThat(first.until).isEqualTo(at(12, 11, 4))
        assertThat(p.of(ReminderKind.DOSE)).hasSize(3)
    }

    @Test
    fun `DST - the evening and the dose on the transition days are the wall times`() {
        val rules = il.rules
        val spring = rules.nextTransition(java.time.Instant.ofEpochMilli(at(1, 1, 0) - 400L * 86_400_000L))
        listOf(spring, rules.nextTransition(spring.instant)).forEach { t ->
            val date = t.dateTimeBefore.toLocalDate()
            val med = MedReminderInput(
                MedPlan("w", MedSchedule.WEEKLY, date.dayOfWeek.value, 10 * 60, date.minusWeeks(2)),
                emptyList(),
                reminderOn = true,
                eveOn = true,
                eveMin = 20 * 60,
            )

            fun z(d: LocalDate, h: Int) = ZonedDateTime.ofLocal(d.atTime(h, 0), il, null).toInstant().toEpochMilli()
            val p = MedReminderPlan.plan(listOf(med), emptyList(), emptyList(), q, z(date.minusDays(2), 12), il, dsh)
            assertThat(p.of(ReminderKind.EVE).first().at).isEqualTo(z(date.minusDays(1), 20))
            assertThat(p.of(ReminderKind.DOSE).first().at).isEqualTo(z(date, 10))
            assertThat(p.of(ReminderKind.FOLLOW).first().at).isEqualTo(z(date, 12))
        }
    }

    @Test
    fun `A-23 the dues follow the schedule rows - nothing in a NONE gap`() {
        val med = weekly(weekday = 1).copy(
            schedules = listOf(
                ScheduleChange(day(11, 5), MedSchedule.WEEKLY, 4, 10 * 60),
                ScheduleChange(day(12, 11), MedSchedule.NONE, null, null),
                ScheduleChange(day(12, 21), MedSchedule.WEEKLY, 1, 10 * 60),
            ),
        )
        val marks = listOf(DoseMark(DoseIds.scheduled("w", day(12, 10)), "w", DoseStatus.TAKEN, takenAt = at(12, 8, 9)))
        val p = plan(listOf(med), marks, now = at(12, 11, 12))
        assertThat(p.of(ReminderKind.DOSE).first().due.date).isEqualTo(day(12, 21))
    }
}
