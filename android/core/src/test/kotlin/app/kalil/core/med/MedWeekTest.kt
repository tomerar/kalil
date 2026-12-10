package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 016 T724 (FR-MA20…MA34, MA40; A-3, A-4, A-23, A-24, A-25, A-26, A-27, A-31, A-33; plan §3.1): the hero's state for
 * one medication, its mark target, when it changes next, and which medication is the hero. Asia/Jerusalem, day start
 * 04:00, evening at 20:00 unless a case says otherwise. 10.12.2026 is a Thursday.
 */
class MedWeekTest {
    private val il = ZoneId.of("Asia/Jerusalem")
    private val dsh = 4
    private val eve = 20 * 60

    private fun at(m: Int, d: Int, h: Int, min: Int = 0, y: Int = 2026) =
        LocalDateTime.of(y, m, d, h, min).atZone(il).toInstant().toEpochMilli()

    private fun day(m: Int, d: Int, y: Int = 2026) = LocalDate.of(y, m, d)

    private val thursday = MedPlan("w", MedSchedule.WEEKLY, 4, 10 * 60, day(11, 5))
    private val daily = MedPlan("d", MedSchedule.DAILY, null, 8 * 60, day(11, 5))

    private fun taken(plan: MedPlan, due: LocalDate, takenAt: Long, site: InjectionSite? = null) =
        DoseMark(DoseIds.scheduled(plan.id, due), plan.id, DoseStatus.TAKEN, takenAt = takenAt, site = site)

    private fun skipped(plan: MedPlan, due: LocalDate) =
        DoseMark(DoseIds.scheduled(plan.id, due), plan.id, DoseStatus.SKIPPED)

    /** Every Thursday up to 3.12 taken on time (so nothing older asks). */
    private val upTo3 = (0..4).map { w -> day(11, 5).plusWeeks(w.toLong()) }
        .map { taken(thursday, it, it.atTime(10, 3).atZone(il).toInstant().toEpochMilli()) }

    private fun state(
        now: Long,
        marks: List<DoseMark> = upTo3,
        plan: MedPlan = thursday,
        off: List<OffRange> = emptyList(),
        schedules: List<ScheduleChange> = emptyList(),
        eveMin: Int = eve,
        zone: ZoneId = il,
    ) = MedWeek.state(plan, schedules, marks, off, eveMin, now, zone, dsh)

    private val ms = 1L

    @Test
    fun `F91_G1 every weekly boundary at -1 ms, 0 and +1 ms`() {
        assertThat(state(at(12, 9, 19, 59)).kind).isEqualTo(HeroKind.BETWEEN)
        assertThat(state(at(12, 9, 20) - ms).kind).isEqualTo(HeroKind.BETWEEN)
        assertThat(state(at(12, 9, 20)).kind).isEqualTo(HeroKind.EVE)
        assertThat(state(at(12, 9, 20) + ms).kind).isEqualTo(HeroKind.EVE)
        assertThat(state(at(12, 10, 4) - ms).kind).isEqualTo(HeroKind.EVE)
        assertThat(state(at(12, 10, 4)).kind).isEqualTo(HeroKind.DUE)
        assertThat(state(at(12, 10, 4) + ms).kind).isEqualTo(HeroKind.DUE)
        assertThat(state(at(12, 10, 14) - ms).kind).isEqualTo(HeroKind.DUE)
        assertThat(state(at(12, 10, 14)).kind).isEqualTo(HeroKind.LATE)
        assertThat(state(at(12, 16, 20) - ms).kind).isEqualTo(HeroKind.LATE)
        val after = state(at(12, 16, 20))
        assertThat(after.kind).isEqualTo(HeroKind.EVE)
        assertThat(after.dose!!.date).isEqualTo(day(12, 17))
        // The old dose stops asking and is listed as unmarked — nothing written.
        val history = MedWeek.history(thursday, emptyList(), upTo3, emptyList(), eve, at(12, 16, 20), il, dsh)
        assertThat(history.single { it.due.date == day(12, 10) }.kind).isEqualTo(HistoryKind.UNMARKED)
        val asking = MedWeek.history(thursday, emptyList(), upTo3, emptyList(), eve, at(12, 16, 19), il, dsh)
        assertThat(asking.single { it.due.date == day(12, 10) }.kind).isEqualTo(HistoryKind.ASKING)
    }

    @Test
    fun `F91_G1 the states name their dose, the target and the next`() {
        val due = state(at(12, 10, 9))
        assertThat(due.dose!!.date).isEqualTo(day(12, 10))
        assertThat(due.target!!.date).isEqualTo(day(12, 10))
        assertThat(due.next!!.date).isEqualTo(day(12, 17))
        val late = state(at(12, 12, 9))
        assertThat(late.kind).isEqualTo(HeroKind.LATE)
        assertThat(late.target!!.date).isEqualTo(day(12, 10))
        assertThat(late.unmarkedUntil).isEqualTo(at(12, 16, 20))
        val between = state(at(12, 8, 9))
        assertThat(between.dose!!.date).isEqualTo(day(12, 10))
        assertThat(between.target!!.date).isEqualTo(day(12, 10))
        assertThat(between.last!!.id).isEqualTo(DoseIds.scheduled("w", day(12, 3)))
    }

    @Test
    fun `F91_E1 F91_E7 an early mark - EARLY through the end of Thursday, then BETWEEN with the next target`() {
        val marks = upTo3 + taken(thursday, day(12, 10), at(12, 10, 10, 2)) +
            taken(thursday, day(12, 17), at(12, 15, 9, 10))
        assertThat(state(at(12, 15, 9, 11), marks).kind).isEqualTo(HeroKind.EARLY)
        assertThat(state(at(12, 16, 21), marks).kind).isEqualTo(HeroKind.EARLY) // no EVE: it's answered
        assertThat(state(at(12, 17, 23), marks).kind).isEqualTo(HeroKind.EARLY)
        assertThat(state(at(12, 18, 4) - ms, marks).kind).isEqualTo(HeroKind.EARLY)
        val then = state(at(12, 18, 4), marks)
        assertThat(then.kind).isEqualTo(HeroKind.BETWEEN)
        assertThat(then.target!!.date).isEqualTo(day(12, 24))
        // A-3: marked in the evening before (Wed 21:00) — still EARLY, through Thursday.
        val wed = upTo3 + taken(thursday, day(12, 10), at(12, 10, 10, 2)) +
            taken(thursday, day(12, 17), at(12, 16, 21))
        assertThat(state(at(12, 16, 21, 1), wed).kind).isEqualTo(HeroKind.EARLY)
        assertThat(state(at(12, 17, 15), wed).kind).isEqualTo(HeroKind.EARLY)
        // While EARLY, a mark answers the next open due.
        assertThat(state(at(12, 17, 15), wed).target!!.date).isEqualTo(day(12, 24))
    }

    @Test
    fun `F91_E2 a late mark on Saturday - TAKEN on Saturday, k = 3, the weekday stays Thursday`() {
        val marks = upTo3 + taken(thursday, day(12, 10), at(12, 12, 11))
        val sat = state(at(12, 12, 11, 5), marks)
        assertThat(sat.kind).isEqualTo(HeroKind.TAKEN)
        assertThat(sat.day).isEqualTo(3) // A-33: schedule-based
        assertThat(sat.next!!.date).isEqualTo(day(12, 17))
        val sun = state(at(12, 13, 9), marks)
        assertThat(sun.kind).isEqualTo(HeroKind.BETWEEN)
        assertThat(sun.day).isEqualTo(4)
        assertThat(sun.dose!!.date.dayOfWeek.value).isEqualTo(4)
    }

    @Test
    fun `k is 1 on the due's day, 7 the day before, and not shown before the first due`() {
        assertThat(state(at(12, 10, 5)).day).isEqualTo(1)
        assertThat(state(at(12, 16, 12)).day).isEqualTo(7)
        assertThat(state(at(12, 16, 3)).day).isEqualTo(6) // 03:00 Wednesday is still Tuesday's logical day
        val fresh = thursday.copy(startDay = day(12, 7))
        val before = state(at(12, 8, 12), emptyList(), fresh)
        assertThat(before.day).isNull()
        assertThat(before.kind).isEqualTo(HeroKind.BETWEEN)
        assertThat(before.last).isNull()
    }

    @Test
    fun `R1 a SKIPPED dose - SKIPPED until the next evening`() {
        val marks = upTo3 + skipped(thursday, day(12, 10))
        assertThat(state(at(12, 10, 11), marks).kind).isEqualTo(HeroKind.SKIPPED)
        assertThat(state(at(12, 16, 20) - ms, marks).kind).isEqualTo(HeroKind.SKIPPED)
        assertThat(state(at(12, 16, 20), marks).kind).isEqualTo(HeroKind.EVE)
    }

    @Test
    fun `TAKEN on time shows for the logical day, then BETWEEN`() {
        val marks = upTo3 + taken(thursday, day(12, 10), at(12, 10, 10, 3), InjectionSite.THIGH_R)
        val t = state(at(12, 10, 12), marks)
        assertThat(t.kind).isEqualTo(HeroKind.TAKEN)
        assertThat(t.mark!!.site).isEqualTo(InjectionSite.THIGH_R)
        assertThat(state(at(12, 11, 4) - ms, marks).kind).isEqualTo(HeroKind.TAKEN)
        assertThat(state(at(12, 11, 4), marks).kind).isEqualTo(HeroKind.BETWEEN)
    }

    @Test
    fun `F91_E4 a due inside an off range - no state, not unmarked - and the module off now is NONE`() {
        val off = listOf(OffRange(at(12, 9, 0), at(12, 11, 0)))
        val s = state(at(12, 10, 15), off = off)
        assertThat(s.kind).isEqualTo(HeroKind.BETWEEN)
        assertThat(s.target!!.date).isEqualTo(day(12, 17))
        val history = MedWeek.history(thursday, emptyList(), upTo3, off, eve, at(12, 17, 12), il, dsh)
        assertThat(history.map { it.due.date }).doesNotContain(day(12, 10))
        assertThat(state(at(12, 10, 15), off = listOf(OffRange(at(12, 9, 0), null))).kind).isEqualTo(HeroKind.NONE)
    }

    @Test
    fun `F91_E5 A-24 a Thursday 01_30 dose with day start 4 - EVE Wed 20_00 to 00_30, DUE from 00_30`() {
        val night = thursday.copy(timeMin = 90)
        val marks = (0..4).map { w -> day(11, 5).plusWeeks(w.toLong()) }
            .map { taken(night, it, it.atTime(1, 35).atZone(il).toInstant().toEpochMilli()) }
        assertThat(state(at(12, 9, 20) - ms, marks, night).kind).isEqualTo(HeroKind.BETWEEN)
        assertThat(state(at(12, 9, 20), marks, night).kind).isEqualTo(HeroKind.EVE)
        assertThat(state(at(12, 10, 0, 30) - ms, marks, night).kind).isEqualTo(HeroKind.EVE)
        val due = state(at(12, 10, 0, 30), marks, night)
        assertThat(due.kind).isEqualTo(HeroKind.DUE)
        assertThat(due.dose!!.at).isEqualTo(at(12, 10, 1, 30))
        assertThat(state(at(12, 10, 5, 30), marks, night).kind).isEqualTo(HeroKind.LATE)
    }

    @Test
    fun `A-4 an evening time after the due's hour less 60 minutes moves the evening to due - 60 min`() {
        val early = thursday.copy(timeMin = 30) // Thursday 00:30; evening 23:30 the day before would be after 23:30
        val marks = emptyList<DoseMark>()
        val p = early.copy(startDay = day(12, 7))
        assertThat(MedWeek.eveAt(DueDose("w", day(12, 10), at(12, 10, 0, 30)), 23 * 60 + 45, il))
            .isEqualTo(at(12, 9, 23, 30))
        assertThat(state(at(12, 9, 23, 31), marks, p, eveMin = 23 * 60 + 45).kind).isEqualTo(HeroKind.DUE)
    }

    @Test
    fun `F91_E3 the DST weeks - every boundary holds (zone rules, not literal dates)`() {
        val rules = il.rules
        val spring = rules.nextTransition(at(1, 1, 0).let { java.time.Instant.ofEpochMilli(it) })
        val autumn = rules.nextTransition(spring.instant)
        listOf(spring, autumn).forEach { t ->
            val date = t.dateTimeBefore.toLocalDate()
            val plan = MedPlan("w", MedSchedule.WEEKLY, date.dayOfWeek.value, 10 * 60, date.minusWeeks(3))
            val prior = (1..3).map { w -> date.minusWeeks(w.toLong()) }
                .map { taken(plan, it, ZonedDateTime.of(it.atTime(10, 3), il).toInstant().toEpochMilli()) }

            fun z(d: LocalDate, h: Int, m: Int = 0) = ZonedDateTime.ofLocal(d.atTime(h, m), il, null)
                .toInstant().toEpochMilli()
            assertThat(state(z(date.minusDays(1), 20) - ms, prior, plan).kind).isEqualTo(HeroKind.BETWEEN)
            assertThat(state(z(date.minusDays(1), 20), prior, plan).kind).isEqualTo(HeroKind.EVE)
            assertThat(state(z(date, 4) - ms, prior, plan).kind).isEqualTo(HeroKind.EVE)
            assertThat(state(z(date, 4), prior, plan).kind).isEqualTo(HeroKind.DUE)
            assertThat(state(z(date, 14) - ms, prior, plan).kind).isEqualTo(HeroKind.DUE)
            assertThat(state(z(date, 14), prior, plan).kind).isEqualTo(HeroKind.LATE)
            assertThat(state(z(date, 10), prior, plan).dose!!.at).isEqualTo(z(date, 10))
        }
    }

    @Test
    fun `A-3 F91_E7 a three-week-old unmarked due is never the hero or the mark target`() {
        val marks = upTo3.take(3) // taken through 19.11; 26.11 and 3.12 open
        val s = state(at(12, 9, 21), marks)
        assertThat(s.kind).isEqualTo(HeroKind.EVE)
        assertThat(s.target!!.date).isEqualTo(day(12, 10))
        val history = MedWeek.history(thursday, emptyList(), marks, emptyList(), eve, at(12, 9, 21), il, dsh)
        assertThat(history.filter { it.kind == HistoryKind.UNMARKED }.map { it.due.date })
            .containsExactly(day(11, 26), day(12, 3))
        assertThat(MedWeek.canMark(thursday, emptyList(), marks, emptyList(), eve, day(11, 26), at(12, 9, 21), il, dsh))
            .isFalse()
    }

    @Test
    fun `A-25 canMark - open and still asking only`() {
        val marks = upTo3

        fun can(date: LocalDate, now: Long, m: List<DoseMark> = marks) =
            MedWeek.canMark(thursday, emptyList(), m, emptyList(), eve, date, now, il, dsh)
        assertThat(can(day(12, 10), at(12, 10, 10))).isTrue()
        assertThat(can(day(12, 10), at(12, 16, 20) - ms)).isTrue()
        assertThat(can(day(12, 10), at(12, 16, 20))).isFalse()
        assertThat(can(day(12, 3), at(12, 4, 9))).isFalse() // answered
        assertThat(can(day(12, 11), at(12, 10, 10))).isFalse() // not a due date
        val off = listOf(OffRange(at(12, 9, 0), at(12, 11, 0)))
        assertThat(MedWeek.canMark(thursday, emptyList(), marks, off, eve, day(12, 10), at(12, 11, 9), il, dsh))
            .isFalse()
    }

    @Test
    fun `A-23 an ended medication's last dose asks until its date + 6 days at the evening time`() {
        val ended = thursday.copy(endedDay = day(12, 11))
        assertThat(state(at(12, 16, 20) - ms, plan = ended).kind).isEqualTo(HeroKind.LATE)
        assertThat(state(at(12, 16, 20), plan = ended).kind).isEqualTo(HeroKind.NONE)
    }

    @Test
    fun `A-23 the dues follow the schedule rows - a NONE gap asks nothing, the new day starts after it`() {
        val rows = listOf(
            ScheduleChange(day(11, 5), MedSchedule.WEEKLY, 4, 10 * 60),
            ScheduleChange(day(12, 11), MedSchedule.NONE, null, null),
            ScheduleChange(day(12, 21), MedSchedule.WEEKLY, 1, 10 * 60),
        )
        // Thursday 10.12 marked early on Tuesday, then the weekday → Monday (ScheduleTimeline.change rows).
        val monday = thursday.copy(weekday = 1)
        val marks = upTo3 + taken(thursday, day(12, 10), at(12, 8, 9))
        val s = state(at(12, 11, 12), marks, monday, schedules = rows)
        assertThat(s.kind).isEqualTo(HeroKind.BETWEEN)
        assertThat(s.target!!.date).isEqualTo(day(12, 21))
        assertThat(state(at(12, 14, 12), marks, monday, schedules = rows).target!!.date).isEqualTo(day(12, 21))
        assertThat(state(at(12, 20, 20), marks, monday, schedules = rows).kind).isEqualTo(HeroKind.EVE)
    }

    @Test
    fun `A-26 a DUE after a late mark carries the previous mark`() {
        val marks = upTo3 + taken(thursday, day(12, 10), at(12, 12, 11))
        val due = state(at(12, 17, 9), marks)
        assertThat(due.kind).isEqualTo(HeroKind.DUE)
        assertThat(due.previousLate!!.takenAt).isEqualTo(at(12, 12, 11))
        val onTime = upTo3 + taken(thursday, day(12, 10), at(12, 10, 23))
        assertThat(state(at(12, 17, 9), onTime).previousLate).isNull() // the same logical day
    }

    @Test
    fun `A-31 nextChangeAt is the next boundary`() {
        assertThat(state(at(12, 9, 10)).nextChangeAt).isEqualTo(at(12, 9, 20))
        assertThat(state(at(12, 9, 21)).nextChangeAt).isEqualTo(at(12, 10, 4))
        assertThat(state(at(12, 10, 9)).nextChangeAt).isEqualTo(at(12, 10, 14))
        // LATE: k moves at the day start before the evening ends it.
        assertThat(state(at(12, 12, 9)).nextChangeAt).isEqualTo(at(12, 13, 4))
    }

    @Test
    fun `FR-MA30 A-27 daily - DUE from the day start, LATE after 4 h until the next DUE, TAKEN, SKIPPED`() {
        val marks = emptyList<DoseMark>()

        fun s(now: Long, m: List<DoseMark> = marks) =
            MedWeek.state(daily, emptyList(), m, emptyList(), eve, now, il, dsh)
        assertThat(s(at(12, 11, 4) - ms).kind).isEqualTo(HeroKind.LATE) // yesterday's, until today's DUE starts
        assertThat(s(at(12, 11, 4) - ms).dose!!.date).isEqualTo(day(12, 10))
        assertThat(s(at(12, 11, 4)).kind).isEqualTo(HeroKind.DUE)
        assertThat(s(at(12, 11, 12) - ms).kind).isEqualTo(HeroKind.DUE)
        assertThat(s(at(12, 11, 12)).kind).isEqualTo(HeroKind.LATE)
        assertThat(s(at(12, 11, 12)).day).isNull()
        val took = listOf(taken(daily, day(12, 11), at(12, 11, 8, 10)))
        assertThat(s(at(12, 11, 9), took).kind).isEqualTo(HeroKind.TAKEN)
        assertThat(s(at(12, 12, 4) - ms, took).kind).isEqualTo(HeroKind.TAKEN)
        assertThat(s(at(12, 12, 4), took).kind).isEqualTo(HeroKind.DUE)
        val skip = listOf(skipped(daily, day(12, 11)))
        assertThat(s(at(12, 11, 9), skip).kind).isEqualTo(HeroKind.SKIPPED)
        assertThat(s(at(12, 12, 4), skip).kind).isEqualTo(HeroKind.DUE)
        assertThat(MedWeek.canMark(daily, emptyList(), marks, emptyList(), eve, day(12, 10), at(12, 11, 4), il, dsh))
            .isFalse()
    }

    @Test
    fun `as-needed and no-time plans have no state`() {
        val prn = MedPlan("p", MedSchedule.NONE, null, null, day(11, 5))
        assertThat(MedWeek.state(prn, emptyList(), emptyList(), emptyList(), eve, at(12, 10, 9), il, dsh).kind)
            .isEqualTo(HeroKind.NONE)
    }

    @Test
    fun `F91_M1 FR-MA34 the hero ranks LATE over DUE, then the nearest due, then sort order`() {
        val weeklyLate = state(at(12, 12, 9))
        val dailyDue = MedWeek.state(daily, emptyList(), emptyList(), emptyList(), eve, at(12, 12, 6), il, dsh)
        assertThat(
            MedWeek.rank(listOf(MedHero("d", dailyDue, 0), MedHero("w", weeklyLate, 1)), at(12, 12, 9)),
        ).isEqualTo("w")
        val b1 = state(at(12, 8, 9))
        val b2 = state(at(12, 8, 9), emptyList(), thursday.copy(id = "x", weekday = 3, startDay = day(12, 8)))
        assertThat(MedWeek.rank(listOf(MedHero("w", b1, 0), MedHero("x", b2, 1)), at(12, 8, 9))).isEqualTo("x")
        assertThat(MedWeek.rank(listOf(MedHero("b", b1, 2), MedHero("a", b1, 1)), at(12, 8, 9))).isEqualTo("a")
        assertThat(MedWeek.rank(emptyList(), at(12, 8, 9))).isNull()
        val order = listOf(
            HeroKind.LATE,
            HeroKind.DUE,
            HeroKind.EVE,
            HeroKind.EARLY,
            HeroKind.TAKEN,
            HeroKind.SKIPPED,
            HeroKind.BETWEEN,
            HeroKind.NONE,
        )
        assertThat(HeroKind.entries.toList()).containsExactlyElementsIn(order).inOrder()
    }
}
