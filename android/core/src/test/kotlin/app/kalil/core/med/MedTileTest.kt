package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 016 T730a (FR-MA02, FR-MA20, FR-MA23, FR-MA30, A-21 assumed #5): the More tile's short state line and the ring's
 * filled segments, from the hero state alone — never a name or a dose. Asia/Jerusalem, day start 04:00; 10.12.2026 is
 * a Thursday.
 */
class MedTileTest {
    private val il = ZoneId.of("Asia/Jerusalem")
    private val dsh = 4

    private fun at(m: Int, d: Int, h: Int, min: Int = 0) =
        LocalDateTime.of(2026, m, d, h, min).atZone(il).toInstant().toEpochMilli()

    private val thursday = MedPlan("w", MedSchedule.WEEKLY, 4, 10 * 60, LocalDate.of(2026, 11, 5))
    private val night = MedPlan("n", MedSchedule.WEEKLY, 4, 90, LocalDate.of(2026, 11, 5))
    private val daily = MedPlan("d", MedSchedule.DAILY, null, 8 * 60, LocalDate.of(2026, 11, 5))

    private fun taken(plan: MedPlan, due: LocalDate, takenAt: Long) =
        DoseMark(DoseIds.scheduled(plan.id, due), plan.id, DoseStatus.TAKEN, takenAt = takenAt)

    private fun skipped(plan: MedPlan, due: LocalDate) =
        DoseMark(DoseIds.scheduled(plan.id, due), plan.id, DoseStatus.SKIPPED)

    private fun weeks(plan: MedPlan, through: LocalDate): List<DoseMark> =
        generateSequence(LocalDate.of(2026, 11, 5)) { it.plusWeeks(1) }.takeWhile { !it.isAfter(through) }
            .map { taken(plan, it, DoseSchedule.calendarAt(it, plan.timeMin!!, il) + 3 * 60_000L) }.toList()

    private fun tile(plan: MedPlan, now: Long, marks: List<DoseMark>): MedTileLine? =
        MedTile.line(
            MedWeek.state(plan, emptyList(), marks, emptyList(), 20 * 60, now, il, dsh),
            plan.schedule,
            now,
            il,
        )

    private val upTo3 = weeks(thursday, LocalDate.of(2026, 12, 3))

    @Test
    fun `F91 tile - DUE is today with the time, LATE not marked yet`() {
        val due = tile(thursday, at(12, 10, 9), upTo3)!!
        assertThat(due.kind).isEqualTo(MedTileKind.TODAY)
        assertThat(due.at).isEqualTo(at(12, 10, 10))
        assertThat(tile(thursday, at(12, 10, 15), upTo3)!!.kind).isEqualTo(MedTileKind.LATE)
    }

    @Test
    fun `F91 tile - EVE is tomorrow with the time, BETWEEN the weekday and time`() {
        val eve = tile(thursday, at(12, 9, 21), upTo3)!!
        assertThat(eve.kind).isEqualTo(MedTileKind.TOMORROW)
        assertThat(eve.at).isEqualTo(at(12, 10, 10))
        val between = tile(thursday, at(12, 7, 12), upTo3)!!
        assertThat(between.kind).isEqualTo(MedTileKind.ON_DAY)
        assertThat(between.at).isEqualTo(at(12, 10, 10))
    }

    @Test
    fun `F91 tile - a night dose after midnight in EVE says today, not tomorrow (A-24)`() {
        val marks = weeks(night, LocalDate.of(2026, 12, 3))
        assertThat(tile(night, at(12, 9, 23), marks)!!.kind).isEqualTo(MedTileKind.TOMORROW)
        val afterMidnight = tile(night, at(12, 10, 0, 15), marks)!!
        assertThat(afterMidnight.kind).isEqualTo(MedTileKind.TODAY)
        assertThat(afterMidnight.at).isEqualTo(at(12, 10, 1, 30))
    }

    @Test
    fun `F91 tile - TAKEN and EARLY both read taken, SKIPPED not taken this week`() {
        val onTime = upTo3 + taken(thursday, LocalDate.of(2026, 12, 10), at(12, 10, 10, 3))
        assertThat(tile(thursday, at(12, 10, 12), onTime)!!.kind).isEqualTo(MedTileKind.TAKEN)
        val early = upTo3 + taken(thursday, LocalDate.of(2026, 12, 10), at(12, 8, 9, 10))
        assertThat(tile(thursday, at(12, 8, 12), early)!!.kind).isEqualTo(MedTileKind.TAKEN)
        val skip = upTo3 + skipped(thursday, LocalDate.of(2026, 12, 10))
        assertThat(tile(thursday, at(12, 11, 12), skip)!!.kind).isEqualTo(MedTileKind.SKIPPED_WEEK)
    }

    @Test
    fun `F91 tile - daily - due today, taken, not marked, and not taken today`() {
        val before = (5..9).map { d ->
            taken(daily, LocalDate.of(2026, 12, d), at(12, d, 8, 5))
        }
        assertThat(tile(daily, at(12, 10, 7), before)!!.kind).isEqualTo(MedTileKind.TODAY)
        assertThat(tile(daily, at(12, 10, 13), before)!!.kind).isEqualTo(MedTileKind.LATE)
        val took = before + taken(daily, LocalDate.of(2026, 12, 10), at(12, 10, 8, 2))
        assertThat(tile(daily, at(12, 10, 9), took)!!.kind).isEqualTo(MedTileKind.TAKEN)
        val skip = before + skipped(daily, LocalDate.of(2026, 12, 10))
        assertThat(tile(daily, at(12, 10, 9), skip)!!.kind).isEqualTo(MedTileKind.SKIPPED_TODAY)
    }

    @Test
    fun `F91 tile - nothing to say has no line`() {
        assertThat(MedTile.line(HeroState(HeroKind.NONE), MedSchedule.WEEKLY, at(12, 10, 9), il)).isNull()
    }

    @Test
    fun `FR-MA23 ring - DUE and LATE full, EVE day 7, after a mark day k, before any mark empty`() {
        fun fill(now: Long) =
            MedTile.ringFill(MedWeek.state(thursday, emptyList(), upTo3, emptyList(), 1200, now, il, dsh))
        assertThat(fill(at(12, 10, 9))).isEqualTo(7)
        assertThat(fill(at(12, 10, 15))).isEqualTo(7)
        assertThat(fill(at(12, 9, 21))).isEqualTo(7)
        // Taken Thursday 3.12 at 10:03: Monday 7.12 is day 5.
        assertThat(fill(at(12, 7, 12))).isEqualTo(5)
        assertThat(MedTile.ringFill(HeroState(HeroKind.BETWEEN))).isEqualTo(0)
        assertThat(MedTile.ringFill(HeroState(HeroKind.SKIPPED))).isEqualTo(0)
    }

    @Test
    fun `FR-MA30 assumed 5 - the ring only for a weekly hero`() {
        assertThat(MedTile.ringed(MedSchedule.WEEKLY)).isTrue()
        assertThat(MedTile.ringed(MedSchedule.DAILY)).isFalse()
        assertThat(MedTile.ringed(MedSchedule.NONE)).isFalse()
    }
}
