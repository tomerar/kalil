package app.kalil.core.habits

import app.kalil.core.model.FastKind
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** 004 T445 / DR-05 (fast history, fasting streak), DR-33 (edit start/end), SM-T-13 (manual fast state). */
class FastHistoryTest {
    private val zone = ZoneId.of("Asia/Jerusalem")

    // 16:8, eating 12:00–20:00 → the planned fast runs 20:00 → 12:00.
    private val plan = FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 12 * 60, windowEndMin = 20 * 60)

    private fun zdt(local: String): ZonedDateTime = ZonedDateTime.ofLocal(LocalDateTime.parse(local), zone, null)

    private fun ms(local: String): Long = zdt(local).toInstant().toEpochMilli()

    private fun planned(day: String, next: String, status: FastStatus, end: String? = null) = FastRow(
        id = "p$day",
        kind = FastKind.PLANNED,
        startAt = ms("${day}T20:00"),
        plannedEndAt = ms("${next}T12:00"),
        actualEndAt = end?.let(::ms) ?: if (status == FastStatus.COMPLETED) ms("${next}T12:00") else null,
        status = status,
    )

    private fun handEnded(row: FastRow, at: String) = FastLog.endNow(listOf(row), ms(at))!!

    // ---- DR-05 fasting streak -----------------------------------------------------------------------------------

    @Test
    fun `DR-05 streak counts completed fasts in a row, newest first`() {
        val rows = listOf(
            planned("2026-11-05", "2026-11-06", FastStatus.COMPLETED),
            planned("2026-11-06", "2026-11-07", FastStatus.BROKEN_EARLY, "2026-11-07T09:00"),
            planned("2026-11-07", "2026-11-08", FastStatus.COMPLETED),
            planned("2026-11-08", "2026-11-09", FastStatus.COMPLETED),
        )
        assertThat(FastHistory.streak(rows)).isEqualTo(2)
    }

    @Test
    fun `DR-05 D-57 a broken early fast never counts against the streak`() {
        val early = FastRow("e", FastKind.EARLY, ms("2026-11-08T17:00"), ms("2026-11-09T12:00"))
        val brokenEarly = early.copy(actualEndAt = ms("2026-11-08T18:00"), status = FastStatus.BROKEN_EARLY)
        val endedEarly = handEnded(
            FastRow("e2", FastKind.EARLY, ms("2026-11-07T17:00"), ms("2026-11-08T12:00")),
            "2026-11-07T19:00",
        )
        val rows = listOf(
            planned("2026-11-05", "2026-11-06", FastStatus.COMPLETED),
            planned("2026-11-06", "2026-11-07", FastStatus.COMPLETED),
            endedEarly,
            brokenEarly,
            planned("2026-11-08", "2026-11-09", FastStatus.COMPLETED),
        )
        assertThat(FastHistory.streak(rows)).isEqualTo(3)
    }

    @Test
    fun `DR-05 a running fast neither counts nor breaks the streak, a hand-ended planned fast ends it`() {
        val running = FastRow("r", FastKind.PLANNED, ms("2026-11-09T20:00"), ms("2026-11-10T12:00"))
        val ended = handEnded(planned("2026-11-07", "2026-11-08", FastStatus.ACTIVE), "2026-11-08T08:00")
        val rows = listOf(ended, planned("2026-11-08", "2026-11-09", FastStatus.COMPLETED), running)
        assertThat(FastHistory.streak(rows)).isEqualTo(1)
        assertThat(FastHistory.streak(emptyList())).isEqualTo(0)
    }

    @Test
    fun `DR-05 a completed early fast counts once`() {
        val early = FastRow(
            "e",
            FastKind.EARLY,
            ms("2026-11-08T18:00"),
            ms("2026-11-09T12:00"),
            ms("2026-11-09T12:00"),
            FastStatus.COMPLETED,
        )
        assertThat(FastHistory.streak(listOf(early))).isEqualTo(1)
    }

    // ---- DR-05 history: planned vs actual -----------------------------------------------------------------------

    @Test
    fun `DR-05 history lists planned vs actual minutes and the outcome, newest first`() {
        val broken = planned("2026-11-07", "2026-11-08", FastStatus.BROKEN_EARLY, "2026-11-08T08:00")
        val completed = planned("2026-11-08", "2026-11-09", FastStatus.COMPLETED)
        val running = FastRow("r", FastKind.EARLY, ms("2026-11-09T19:00"), ms("2026-11-10T12:00"))
        val items = FastHistory.of(listOf(broken, completed, running), plan, zone, ms("2026-11-09T21:00"))
        assertThat(items.map { it.id }).containsExactly("r", completed.id, broken.id).inOrder()
        assertThat(items[0].outcome).isEqualTo(FastResult.RUNNING)
        assertThat(items[0].actualMin).isEqualTo(120)
        assertThat(items[0].plannedMin).isEqualTo(17 * 60)
        assertThat(items[1].outcome).isEqualTo(FastResult.COMPLETED)
        assertThat(items[1].plannedMin).isEqualTo(16 * 60)
        assertThat(items[1].actualMin).isEqualTo(16 * 60)
        assertThat(items[2].outcome).isEqualTo(FastResult.BROKEN)
        assertThat(items[2].actualMin).isEqualTo(12 * 60)
        assertThat(items[2].countsAsFailure).isTrue()
    }

    @Test
    fun `DR-05 a hand-ended fast shows its plan from the eating window, and an early one is no failure`() {
        val early = FastRow("e", FastKind.EARLY, ms("2026-11-08T18:00"), ms("2026-11-09T12:00"))
        val ended = handEnded(early, "2026-11-08T22:00")
        val item = FastHistory.of(listOf(ended), plan, zone, ms("2026-11-09T13:00")).single()
        assertThat(item.outcome).isEqualTo(FastResult.ENDED)
        assertThat(item.plannedMin).isEqualTo(18 * 60)
        assertThat(item.actualMin).isEqualTo(4 * 60)
        assertThat(item.countsAsFailure).isFalse()
    }

    @Test
    fun `DR-05 history keeps the newest fasts only`() {
        val rows = (1..40).map { i ->
            FastRow("f$i", FastKind.PLANNED, i * 1000L, i * 1000L + 500, i * 1000L + 500, FastStatus.COMPLETED)
        }
        val items = FastHistory.of(rows, plan, zone, 100_000L, limit = 30)
        assertThat(items).hasSize(30)
        assertThat(items.first().id).isEqualTo("f40")
    }

    // ---- DR-33 edit start / end ---------------------------------------------------------------------------------

    @Test
    fun `DR-33 the start of the running fast moves to an earlier time`() {
        val fast = FastRow("f", FastKind.PLANNED, ms("2026-11-09T20:00"), ms("2026-11-10T12:00"))
        val edited = FastLog.editTimes(listOf(fast), "f", ms("2026-11-09T19:30"), null, ms("2026-11-09T22:00"))
        assertThat(edited!!.startAt).isEqualTo(ms("2026-11-09T19:30"))
        assertThat(edited.status).isEqualTo(FastStatus.ACTIVE)
    }

    @Test
    fun `DR-33 an end time in the past ends the fast by hand there, so food never reopens it`() {
        val fast = FastRow("f", FastKind.PLANNED, ms("2026-11-09T20:00"), ms("2026-11-10T12:00"))
        val edited = FastLog.editTimes(listOf(fast), "f", null, ms("2026-11-10T10:30"), ms("2026-11-10T11:00"))!!
        assertThat(edited.state).isEqualTo(FastLogState.EndedByHand(ms("2026-11-10T10:30")))
    }

    @Test
    fun `DR-33 impossible edits are refused - start in the future, end before start or after now`() {
        val fast = FastRow("f", FastKind.PLANNED, ms("2026-11-09T20:00"), ms("2026-11-10T12:00"))
        val now = ms("2026-11-09T22:00")
        val rows = listOf(fast)
        assertThat(FastLog.editTimes(rows, "f", ms("2026-11-09T23:00"), null, now)).isNull()
        assertThat(FastLog.editTimes(rows, "f", null, ms("2026-11-09T19:00"), now)).isNull()
        assertThat(FastLog.editTimes(rows, "f", null, ms("2026-11-09T23:00"), now)).isNull()
        assertThat(FastLog.editTimes(rows, "missing", ms("2026-11-09T19:00"), null, now)).isNull()
        assertThat(FastLog.editTimes(rows, "f", fast.startAt, null, now)).isNull() // unchanged
    }

    @Test
    fun `DR-33 the start cannot move past the end of a finished fast`() {
        val ended = handEnded(
            FastRow("f", FastKind.PLANNED, ms("2026-11-09T20:00"), ms("2026-11-10T12:00")),
            "2026-11-09T23:00",
        )
        val now = ms("2026-11-10T09:00")
        assertThat(FastLog.editTimes(listOf(ended), "f", ms("2026-11-09T23:30"), null, now)).isNull()
        assertThat(FastLog.editTimes(listOf(ended), "f", ms("2026-11-09T21:00"), null, now)!!.startAt)
            .isEqualTo(ms("2026-11-09T21:00"))
    }

    @Test
    fun `DR-33 a picked time is the latest one at or before now - after midnight 22-00 is yesterday`() {
        assertThat(FastControls.latestAt(20 * 60, zdt("2026-11-09T22:00"))).isEqualTo(ms("2026-11-09T20:00"))
        assertThat(FastControls.latestAt(22 * 60, zdt("2026-11-10T01:00"))).isEqualTo(ms("2026-11-09T22:00"))
        assertThat(FastControls.latestAt(60, zdt("2026-11-10T01:00"))).isEqualTo(ms("2026-11-10T01:00"))
    }

    // ---- manual state for FastControls (SM-T-08: from instants, never "now − minutes") -------------------------

    @Test
    fun `an active fast is started early with its real elapsed minutes`() {
        val fast = FastRow("f", FastKind.EARLY, ms("2026-11-09T18:00"), ms("2026-11-10T12:00"))
        assertThat(FastControls.manualOf(listOf(fast), plan, zdt("2026-11-09T19:30")))
            .isEqualTo(FastControls.Manual.StartedEarly(90))
    }

    @Test
    fun `a fast ended inside tonight's planned window means ended early, a fast ended before it does not`() {
        val now = zdt("2026-11-09T21:00")
        val endedAfterStart = handEnded(
            FastRow("f", FastKind.EARLY, ms("2026-11-09T18:00"), ms("2026-11-10T12:00")),
            "2026-11-09T20:30",
        )
        assertThat(FastControls.manualOf(listOf(endedAfterStart), plan, now)).isEqualTo(FastControls.Manual.EndedEarly)
        val endedBefore = handEnded(
            FastRow("g", FastKind.EARLY, ms("2026-11-09T18:00"), ms("2026-11-10T12:00")),
            "2026-11-09T19:00",
        )
        assertThat(FastControls.manualOf(listOf(endedBefore), plan, now)).isNull()
    }

    @Test
    fun `in the eating window a finished fast changes nothing`() {
        val done = planned("2026-11-08", "2026-11-09", FastStatus.BROKEN_EARLY, "2026-11-09T08:00")
        assertThat(FastControls.manualOf(listOf(done), plan, zdt("2026-11-09T13:00"))).isNull()
    }

    @Test
    fun `SM-T-13 only an early fast that is running suppresses window closes soon`() {
        val early = FastRow("e", FastKind.EARLY, ms("2026-11-09T18:00"), ms("2026-11-10T12:00"))
        assertThat(FastControls.earlyFastRunning(listOf(early))).isTrue()
        assertThat(FastControls.earlyFastRunning(listOf(early.copy(kind = FastKind.PLANNED)))).isFalse()
        val ended = handEnded(early, "2026-11-09T19:00")
        assertThat(FastControls.earlyFastRunning(listOf(ended))).isFalse()
    }
}
