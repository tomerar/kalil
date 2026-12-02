package app.kalil.core.habits

import app.kalil.core.model.FastKind
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** 004 T430: the persisted fast row's lifecycle (D-54, D-55, D-57, G15, B18). */
class FastLogTest {
    private val jerusalem = ZoneId.of("Asia/Jerusalem")
    private val bangkok = ZoneId.of("Asia/Bangkok")

    // 16:8, eating 12:00–20:00 → the planned fast runs 20:00 → 12:00.
    private val plan = FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 12 * 60, windowEndMin = 20 * 60)

    private fun zdt(local: String, zone: ZoneId = jerusalem): ZonedDateTime =
        ZonedDateTime.ofLocal(LocalDateTime.parse(local), zone, null)

    private fun ms(local: String, zone: ZoneId = jerusalem): Long = zdt(local, zone).toInstant().toEpochMilli()

    private fun food(local: String, kcal: Int = 300, zone: ZoneId = jerusalem) = FastFood(ms(local, zone), kcal)

    /** Recompute and write the changes, as the app does inside the food-write transaction. */
    private fun step(
        rows: List<FastRow>,
        now: ZonedDateTime,
        foods: List<FastFood> = emptyList(),
        p: FastingPlan = plan,
        threshold: Int = FastLog.DEFAULT_BREAK_KCAL,
    ): List<FastRow> {
        val input = FastLogInput(rows, foods, p, threshold)
        val changes = FastLog.recompute(input, now)
        val next = changes.applyTo(rows)
        // Idempotent: recomputing the saved result changes nothing.
        assertThat(FastLog.recompute(input.copy(rows = next), now).isEmpty).isTrue()
        return next
    }

    private fun List<FastRow>.active() = filter { it.status == FastStatus.ACTIVE }

    // ---- plan start, completion -------------------------------------------------------------------------------

    @Test
    fun `plan start - the window closing creates one PLANNED fast that ends when the window opens`() {
        val rows = step(emptyList(), zdt("2026-11-09T20:05"))
        assertThat(rows).hasSize(1)
        val fast = rows.single()
        assertThat(fast.kind).isEqualTo(FastKind.PLANNED)
        assertThat(fast.state).isEqualTo(FastLogState.Active)
        assertThat(fast.startAt).isEqualTo(ms("2026-11-09T20:00"))
        assertThat(fast.plannedEndAt).isEqualTo(ms("2026-11-10T12:00"))
    }

    @Test
    fun `inside the eating window nothing is created`() {
        assertThat(step(emptyList(), zdt("2026-11-09T15:00"))).isEmpty()
    }

    @Test
    fun `the window opening completes the fast at its planned end, not when the app noticed`() {
        val night = step(emptyList(), zdt("2026-11-09T21:00"))
        val rows = step(night, zdt("2026-11-10T18:00"))
        assertThat(rows.single().state).isEqualTo(FastLogState.Completed(ms("2026-11-10T12:00")))
    }

    // ---- SM-T-01: at most one ACTIVE ---------------------------------------------------------------------------

    @Test
    fun `SM-T-01 two ACTIVE rows left by a concurrent sync merge into one fast from the earliest start`() {
        val start = ms("2026-11-09T20:00")
        val end = ms("2026-11-10T12:00")
        val race = listOf(
            FastRow("a", FastKind.PLANNED, start, end),
            FastRow("b", FastKind.PLANNED, start + 60_000, end),
        )
        val rows = step(race, zdt("2026-11-09T23:00"))
        assertThat(rows).hasSize(1)
        assertThat(rows.single().id).isEqualTo("a")
        assertThat(rows.single().startAt).isEqualTo(start)
        assertThat(rows.active()).hasSize(1)
    }

    @Test
    fun `SM-T-01 two recomputes on the same saved state create the same row id - an upsert, never a second fast`() {
        val input = FastLogInput(emptyList(), emptyList(), plan)
        val first = FastLog.recompute(input, zdt("2026-11-09T20:01"))
        val second = FastLog.recompute(input, zdt("2026-11-09T20:03"))
        assertThat(first.upserts.single().id).isEqualTo(second.upserts.single().id)
        // Both writes land on one row.
        val rows = second.applyTo(first.applyTo(emptyList()))
        assertThat(rows.active()).hasSize(1)
    }

    @Test
    fun `SM-T-01 a second Start fast while one is running is refused`() {
        val early = FastLog.startEarly(emptyList(), plan, zdt("2026-11-09T18:00"))!!
        assertThat(FastLog.startEarly(listOf(early), plan, zdt("2026-11-09T18:01"))).isNull()
    }

    // ---- SM-T-02: breaking food removed → reopen ---------------------------------------------------------------

    @Test
    fun `F28_R1 SM-T-02 undoing the meal that broke the fast reopens it`() {
        val meal = food("2026-11-09T22:00")
        val night = step(emptyList(), zdt("2026-11-09T21:00"))
        val broken = step(night, zdt("2026-11-09T22:01"), listOf(meal))
        assertThat(broken.single().state).isEqualTo(FastLogState.BrokenByFood(meal.loggedAt))
        // Undo: the meal is gone → the fast is running again (1.3 left it BROKEN_EARLY forever).
        val reopened = step(broken, zdt("2026-11-09T22:02"))
        assertThat(reopened.single().state).isEqualTo(FastLogState.Active)
        assertThat(reopened.single().actualEndAt).isNull()
    }

    @Test
    fun `SM-T-02 deleting the breaking meal after the window opened completes the fast at its planned end`() {
        val night = step(emptyList(), zdt("2026-11-09T21:00"))
        val broken = step(night, zdt("2026-11-09T23:00"), listOf(food("2026-11-09T22:00")))
        val rows = step(broken, zdt("2026-11-10T19:00"))
        assertThat(rows.single().state).isEqualTo(FastLogState.Completed(ms("2026-11-10T12:00")))
    }

    @Test
    fun `SM-T-02 with another breaking meal left the fast ends at the earliest remaining one`() {
        val night = step(emptyList(), zdt("2026-11-09T21:00"))
        val both = listOf(food("2026-11-09T22:00"), food("2026-11-09T23:30"))
        val broken = step(night, zdt("2026-11-10T00:00"), both)
        val rows = step(broken, zdt("2026-11-10T00:01"), both.drop(1))
        assertThat(rows.single().state).isEqualTo(FastLogState.BrokenByFood(ms("2026-11-09T23:30")))
    }

    @Test
    fun `SM-T-02 a meal moved out of the fast reopens it - a back-dated meal inside a past fast breaks it`() {
        val completed = step(step(emptyList(), zdt("2026-11-09T21:00")), zdt("2026-11-10T13:00"))
        val backDated = step(completed, zdt("2026-11-10T13:05"), listOf(food("2026-11-10T07:00")))
        assertThat(backDated.single().state).isEqualTo(FastLogState.BrokenByFood(ms("2026-11-10T07:00")))
        val moved = step(backDated, zdt("2026-11-10T13:06"), listOf(food("2026-11-10T12:30")))
        assertThat(moved.single().state).isEqualTo(FastLogState.Completed(ms("2026-11-10T12:00")))
    }

    // ---- SM-T-08: zoned windows, DST, time-zone jumps ---------------------------------------------------------

    @Test
    fun `F28_E1 SM-T-08 fall-back night - the fast ends at 12-00 local after 17 real hours, not start + 16 h`() {
        // Israel leaves DST on 2026-10-25 at 02:00 → 01:00.
        val rows = step(emptyList(), zdt("2026-10-24T21:00"))
        val fast = rows.single()
        assertThat(fast.startAt).isEqualTo(ms("2026-10-24T20:00"))
        assertThat(fast.plannedEndAt).isEqualTo(ms("2026-10-25T12:00"))
        assertThat(Duration.ofMillis(fast.plannedEndAt - fast.startAt)).isEqualTo(Duration.ofHours(17))
    }

    @Test
    fun `SM-T-08 after the fall-back a fast that was ended does not come back`() {
        val night = step(emptyList(), zdt("2026-10-24T21:00"))
        val broken = step(night, zdt("2026-10-24T22:30"), listOf(food("2026-10-24T22:00")))
        // 09:00 after the clocks went back: 1.3 computed the start as now − 13 wall hours = 21:00 summer time,
        // missed the broken row and started a second fast.
        val foods = listOf(food("2026-10-24T22:00"))
        val later = step(broken, zdt("2026-10-25T09:00"), foods)
        assertThat(later).hasSize(1)
        assertThat(later.single().state).isEqualTo(FastLogState.BrokenByFood(ms("2026-10-24T22:00")))
    }

    @Test
    fun `F28_E1 SM-T-08 spring-forward night - the fast ends at 12-00 local after 15 real hours`() {
        // Israel enters DST on 2026-03-27 at 02:00 → 03:00.
        val fast = step(emptyList(), zdt("2026-03-26T23:00")).single()
        assertThat(fast.plannedEndAt).isEqualTo(ms("2026-03-27T12:00"))
        assertThat(Duration.ofMillis(fast.plannedEndAt - fast.startAt)).isEqualTo(Duration.ofHours(15))
        val done = step(listOf(fast), zdt("2026-03-27T12:30")).single()
        assertThat(done.state).isEqualTo(FastLogState.Completed(ms("2026-03-27T12:00")))
    }

    @Test
    fun `F28_E3 SM-T-08 a window closing inside the spring-forward gap starts the fast after the gap (B18)`() {
        // Eating 10:00–02:30: 02:30 does not exist on 2026-03-27 → the fast starts at 03:30 summer time.
        val gapPlan = FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 10 * 60, windowEndMin = 2 * 60 + 30)
        val fast = step(emptyList(), zdt("2026-03-27T04:00"), p = gapPlan).single()
        assertThat(fast.startAt).isEqualTo(ms("2026-03-27T03:30"))
        assertThat(fast.startAt).isEqualTo(java.time.Instant.parse("2026-03-27T00:30:00Z").toEpochMilli())
        assertThat(fast.plannedEndAt).isEqualTo(ms("2026-03-27T10:00"))
    }

    @Test
    fun `SM-T-08 a window closing in the fall-back overlap uses the earlier offset (B18)`() {
        val overlapPlan = FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 10 * 60, windowEndMin = 90)
        val fast = step(emptyList(), zdt("2026-10-25T03:00"), p = overlapPlan).single()
        // 01:30 happens twice; the first (summer time, +03:00) one counts.
        assertThat(fast.startAt).isEqualTo(java.time.Instant.parse("2026-10-24T22:30:00Z").toEpochMilli())
    }

    @Test
    fun `F28_E2 SM-T-08 Jerusalem to Bangkok mid-fast - one fast, same start, ends at noon Bangkok time`() {
        val night = step(emptyList(), zdt("2026-11-09T21:00"))
        val start = night.single().startAt
        // Lands in Bangkok at 06:00 local: Bangkok's own night window overlaps the running fast.
        val landed = step(night, zdt("2026-11-10T06:00", bangkok))
        assertThat(landed).hasSize(1)
        assertThat(landed.single().startAt).isEqualTo(start)
        assertThat(landed.single().state).isEqualTo(FastLogState.Active)
        assertThat(landed.single().plannedEndAt).isEqualTo(ms("2026-11-10T12:00", bangkok))
        val done = step(landed, zdt("2026-11-10T13:00", bangkok))
        assertThat(done.single().state).isEqualTo(FastLogState.Completed(ms("2026-11-10T12:00", bangkok)))
    }

    @Test
    fun `F28_E2 SM-T-08 Bangkok to Jerusalem mid-fast - no second fast, ends at noon Jerusalem time`() {
        val night = step(emptyList(), zdt("2026-11-09T21:00", bangkok))
        val landed = step(night, zdt("2026-11-10T06:00", jerusalem))
        assertThat(landed).hasSize(1)
        assertThat(landed.single().startAt).isEqualTo(ms("2026-11-09T20:00", bangkok))
        assertThat(landed.single().plannedEndAt).isEqualTo(ms("2026-11-10T12:00", jerusalem))
    }

    // ---- SM-T-09 / D-55: early and planned fasts ---------------------------------------------------------------

    @Test
    fun `SM-T-09 early start, meal in the eating window - tonight's planned fast still starts on time`() {
        val early = FastLog.startEarly(emptyList(), plan, zdt("2026-11-09T18:00"))!!
        val meal = food("2026-11-09T19:00")
        val broken = step(listOf(early), zdt("2026-11-09T19:01"), listOf(meal))
        assertThat(broken.single().state).isEqualTo(FastLogState.BrokenByFood(meal.loggedAt))
        // 1.3: the broken early row "covered" 20:00, so no planned fast that night.
        val night = step(broken, zdt("2026-11-09T20:01"), listOf(meal))
        val planned = night.single { it.kind == FastKind.PLANNED }
        assertThat(planned.startAt).isEqualTo(ms("2026-11-09T20:00"))
        assertThat(planned.state).isEqualTo(FastLogState.Active)
    }

    @Test
    fun `SM-T-09 early start ended by hand before 20-00 - tonight's planned fast still starts`() {
        val early = FastLog.startEarly(emptyList(), plan, zdt("2026-11-09T18:00"))!!
        val ended = FastLog.endNow(listOf(early), ms("2026-11-09T19:00"))!!
        assertThat(ended.state).isEqualTo(FastLogState.EndedByHand(ms("2026-11-09T19:00")))
        val night = step(listOf(ended), zdt("2026-11-09T20:30"))
        assertThat(night.active().single().kind).isEqualTo(FastKind.PLANNED)
    }

    @Test
    fun `G15 an early fast still running at the planned start continues as one EARLY fast`() {
        val early = FastLog.startEarly(emptyList(), plan, zdt("2026-11-09T18:30"))!!
        assertThat(early.kind).isEqualTo(FastKind.EARLY)
        assertThat(early.plannedEndAt).isEqualTo(ms("2026-11-10T12:00"))
        val night = step(listOf(early), zdt("2026-11-09T20:30"))
        assertThat(night).hasSize(1)
        assertThat(night.single().kind).isEqualTo(FastKind.EARLY)
        assertThat(night.single().plannedEndAt).isEqualTo(ms("2026-11-10T12:00"))
    }

    @Test
    fun `G15 reopening the early fast merges it with tonight's planned fast from the earliest start`() {
        val early = FastLog.startEarly(emptyList(), plan, zdt("2026-11-09T18:00"))!!
        val meal = food("2026-11-09T19:00")
        val broken = step(listOf(early), zdt("2026-11-09T19:01"), listOf(meal))
        val night = step(broken, zdt("2026-11-09T20:30"), listOf(meal))
        assertThat(night).hasSize(2)
        // The 19:00 meal is deleted → the early fast reopens → one fast from 18:00.
        val merged = step(night, zdt("2026-11-09T21:00"))
        assertThat(merged).hasSize(1)
        assertThat(merged.single().kind).isEqualTo(FastKind.EARLY)
        assertThat(merged.single().startAt).isEqualTo(ms("2026-11-09T18:00"))
        assertThat(merged.single().state).isEqualTo(FastLogState.Active)
    }

    @Test
    fun `G15 Start fast after a broken planned fast creates a new EARLY row`() {
        val meal = food("2026-11-09T22:00")
        val broken = step(step(emptyList(), zdt("2026-11-09T21:00")), zdt("2026-11-09T22:01"), listOf(meal))
        val early = FastLog.startEarly(broken, plan, zdt("2026-11-09T22:30"))!!
        assertThat(early.kind).isEqualTo(FastKind.EARLY)
        val rows = step(broken + early, zdt("2026-11-09T23:00"), listOf(meal))
        assertThat(rows).hasSize(2)
        assertThat(rows.active().single().id).isEqualTo(early.id)
    }

    @Test
    fun `D-57 a broken EARLY fast is not a failure, a broken PLANNED fast is recorded as one`() {
        val early = FastLog.startEarly(emptyList(), plan, zdt("2026-11-09T18:00"))!!
        val meal = food("2026-11-09T19:00")
        val rows = step(listOf(early), zdt("2026-11-09T19:30"), listOf(meal))
        assertThat(FastLog.countsAsFailure(rows.single())).isFalse()
        val night = step(emptyList(), zdt("2026-11-09T21:00"))
        val broken = step(night, zdt("2026-11-09T22:30"), listOf(food("2026-11-09T22:00")))
        assertThat(FastLog.countsAsFailure(broken.single())).isTrue()
        val completed = step(night, zdt("2026-11-10T12:30"))
        assertThat(FastLog.countsAsFailure(completed.single())).isFalse()
    }

    // ---- threshold (G15, D-57, B9) -----------------------------------------------------------------------------

    @Test
    fun `D4-01 G15 food up to the threshold does not break the fast - exactly 20 kcal keeps it, 21 breaks it`() {
        val night = step(emptyList(), zdt("2026-11-09T21:00"))
        val coffee = step(night, zdt("2026-11-09T22:30"), listOf(food("2026-11-09T22:00", kcal = 19)))
        assertThat(coffee.single().state).isEqualTo(FastLogState.Active)
        val boundary = step(night, zdt("2026-11-09T22:30"), listOf(food("2026-11-09T22:00", kcal = 20)))
        assertThat(boundary.single().state).isEqualTo(FastLogState.Active) // "up to 20 kcal" (G15, contract)
        val snack = step(night, zdt("2026-11-09T22:30"), listOf(food("2026-11-09T22:00", kcal = 21)))
        assertThat(snack.single().state).isEqualTo(FastLogState.BrokenByFood(ms("2026-11-09T22:00")))
        assertThat(FastLog.breaks(20, 20)).isFalse()
        assertThat(FastLog.breaks(21, 20)).isTrue()
    }

    @Test
    fun `D4-01 G15 threshold 0 is strict - anything with calories breaks the fast, 0 kcal does not`() {
        val night = step(emptyList(), zdt("2026-11-09T21:00"), threshold = 0)
        val water = step(night, zdt("2026-11-09T22:30"), listOf(food("2026-11-09T22:00", kcal = 0)), threshold = 0)
        assertThat(water.single().state).isEqualTo(FastLogState.Active)
        val tea = step(night, zdt("2026-11-09T22:30"), listOf(food("2026-11-09T22:00", kcal = 1)), threshold = 0)
        assertThat(tea.single().state).isEqualTo(FastLogState.BrokenByFood(ms("2026-11-09T22:00")))
    }

    @Test
    fun `B8 a planned future entry does not break the fast until its time comes`() {
        val night = step(emptyList(), zdt("2026-11-09T21:00"))
        val breakfast = listOf(food("2026-11-10T08:00"))
        assertThat(step(night, zdt("2026-11-09T23:00"), breakfast).single().state).isEqualTo(FastLogState.Active)
        val due = step(night, zdt("2026-11-10T08:00"), breakfast)
        assertThat(due.single().state).isEqualTo(FastLogState.BrokenByFood(ms("2026-11-10T08:00")))
    }

    // ---- manual end, plan change -------------------------------------------------------------------------------

    @Test
    fun `manual end sticks - removing food never reopens a fast ended by hand`() {
        val night = step(emptyList(), zdt("2026-11-09T21:00"))
        val ended = FastLog.endNow(night, ms("2026-11-10T06:00"))!!
        val rows = step(listOf(ended), zdt("2026-11-10T07:00"))
        assertThat(rows.single().state).isEqualTo(FastLogState.EndedByHand(ms("2026-11-10T06:00")))
        // Same night → no new planned fast either.
        assertThat(step(rows, zdt("2026-11-10T09:00"))).hasSize(1)
    }

    @Test
    fun `manual end with nothing running, or after the planned end, changes nothing`() {
        assertThat(FastLog.endNow(emptyList(), ms("2026-11-10T06:00"))).isNull()
        val night = step(emptyList(), zdt("2026-11-09T21:00"))
        assertThat(FastLog.endNow(night, ms("2026-11-10T12:00"))).isNull()
    }

    @Test
    fun `plan change mid-fast - the running fast ends at the new opening`() {
        val night = step(emptyList(), zdt("2026-11-09T21:00"))
        val later = FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60)
        val rows = step(night, zdt("2026-11-09T23:00"), p = later)
        assertThat(rows).hasSize(1)
        assertThat(rows.single().startAt).isEqualTo(ms("2026-11-09T20:00"))
        assertThat(rows.single().plannedEndAt).isEqualTo(ms("2026-11-10T14:00"))
    }

    @Test
    fun `plan turned off - the unfinished fast is removed, finished ones stay`() {
        val done = step(step(emptyList(), zdt("2026-11-08T21:00")), zdt("2026-11-09T13:00"))
        val night = step(done, zdt("2026-11-09T21:00"))
        assertThat(night).hasSize(2)
        val offPlan = FastingPlan(FastingMode.OFF)
        val off = FastLog.recompute(FastLogInput(night, emptyList(), offPlan), zdt("2026-11-09T22:00"))
        assertThat(off.removedIds).containsExactly(night.active().single().id)
        assertThat(off.applyTo(night).single().state).isInstanceOf(FastLogState.Completed::class.java)
        assertThat(FastLog.startEarly(emptyList(), FastingPlan(FastingMode.OFF), zdt("2026-11-09T18:00"))).isNull()
    }

    @Test
    fun `a stale ACTIVE row from an earlier night is closed and tonight's fast starts`() {
        val stale = FastRow("old", FastKind.PLANNED, ms("2026-11-07T20:00"), ms("2026-11-08T12:00"))
        val rows = step(listOf(stale), zdt("2026-11-09T21:00"))
        assertThat(rows.first { it.id == "old" }.state).isEqualTo(FastLogState.Completed(ms("2026-11-08T12:00")))
        assertThat(rows.active().single().startAt).isEqualTo(ms("2026-11-09T20:00"))
    }

    @Test
    fun `legacy 1-3 End fast rows without food at their end are marked as ended by hand`() {
        val start = ms("2026-11-08T20:00")
        val end = ms("2026-11-09T12:00")
        val byHand = FastRow("h", FastKind.PLANNED, start, end, ms("2026-11-09T06:00"), FastStatus.BROKEN_EARLY)
        val byFood = FastRow("f", FastKind.PLANNED, start, end, ms("2026-11-09T07:00"), FastStatus.BROKEN_EARLY)
        val marked = FastLog.markLegacyHandEnds(listOf(byHand, byFood), listOf(food("2026-11-09T07:00", kcal = 5)))
        assertThat(marked).containsExactly(byHand.copy(plannedEndAt = ms("2026-11-09T06:00")))
        assertThat(marked.single().state).isEqualTo(FastLogState.EndedByHand(ms("2026-11-09T06:00")))
    }

    @Test
    fun `F42_E4 A-1 a snapped photo (unknown kcal) breaks the fast at its time, finishing or deleting it recomputes`() {
        // The eating window closes at 20:00; a photo snapped at 21:30 with no details yet.
        val cutOff = plan
        val started = step(emptyList(), zdt("2026-11-09T20:05"), p = cutOff)
        val photo = FastFood(ms("2026-11-09T21:30"), kcal = 0, unknownKcal = true)
        val broken = step(started, zdt("2026-11-09T21:31"), listOf(photo), cutOff)
        assertThat(broken.single().status).isEqualTo(FastStatus.BROKEN_EARLY)
        assertThat(broken.single().actualEndAt).isEqualTo(ms("2026-11-09T21:30"))
        // Undo (the entry is gone): it runs again.
        val again = step(broken, zdt("2026-11-09T21:32"), emptyList(), cutOff)
        assertThat(again.single().state).isEqualTo(FastLogState.Active)
        // Finished as 20 kcal (under the threshold): the real kcal decide.
        val tea = FastFood(ms("2026-11-09T21:30"), kcal = 20)
        assertThat(step(broken, zdt("2026-11-09T21:33"), listOf(tea), cutOff).single().state)
            .isEqualTo(FastLogState.Active)
        assertThat(FastLog.breaks(photo.kcal, fastBreakKcal = 5000, unknownKcal = photo.unknownKcal)).isTrue()
    }
}
