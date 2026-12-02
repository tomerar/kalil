package app.kalil.core.claude

import app.kalil.core.claude.LoopEventType.ANSWER_IMPORTED
import app.kalil.core.claude.LoopEventType.COPY_INSTRUCTIONS
import app.kalil.core.claude.LoopEventType.CRAVING_OPEN
import app.kalil.core.claude.LoopEventType.HANDOFF_SENT
import app.kalil.core.claude.LoopEventType.SAVED
import app.kalil.core.claude.LoopEventType.SNAP_TAP
import app.kalil.core.claude.LoopEventType.SOURCE_PICK
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 005 T473 (D-63, FR-P04, A-10 rules 1–8): the Snap loop, measured on the phone, from a fake clock. */
class SnapLoopStatsTest {
    /** The fake clock: 10:00:00 on some day, in ms. */
    private val t0 = 1_800_000_000_000L
    private val sec = 1_000L
    private val hour = 3_600_000L

    private fun e(type: LoopEventType, at: Long) = LoopEvent(type, at)

    private fun handoffLoop(start: Long, seconds: Long) = listOf(
        e(SNAP_TAP, start),
        e(SOURCE_PICK, start + 3 * sec),
        e(HANDOFF_SENT, start + 21 * sec),
        e(ANSWER_IMPORTED, start + (seconds - 25) * sec),
        e(SAVED, start + seconds * sec),
    )

    private fun clipboardLoop(start: Long, seconds: Long) = listOf(
        e(SNAP_TAP, start),
        e(ANSWER_IMPORTED, start + (seconds - 20) * sec),
        e(SAVED, start + seconds * sec),
    )

    @Test
    fun `F33_G1 one loop - Snap, handoff, import, Confirm - 95 s, handoff, 5 Kalil events`() {
        val loops = SnapLoopStats.loops(handoffLoop(t0, 95))
        assertThat(loops).containsExactly(LoopRecord(t0, 95 * sec, LoopRoute.HANDOFF, kalilEvents = 5))
    }

    @Test
    fun `F33_G1 the 1_4_1 route - Snap, import, Confirm - a clipboard loop of 3 Kalil events`() {
        assertThat(SnapLoopStats.loops(clipboardLoop(t0, 80)))
            .containsExactly(LoopRecord(t0, 80 * sec, LoopRoute.CLIPBOARD, kalilEvents = 3))
    }

    @Test
    fun `F33_B1 a saved with no open loop is ignored - it opens and closes nothing`() {
        val events = listOf(e(SAVED, t0)) + clipboardLoop(t0 + 60 * sec, 50) + e(SAVED, t0 + 200 * sec)
        assertThat(
            SnapLoopStats.loops(events),
        ).containsExactly(LoopRecord(t0 + 60 * sec, 50 * sec, LoopRoute.CLIPBOARD, 3))
    }

    @Test
    fun `F30_M1 rule 1 - a second Snap while a loop is open counts in that loop, paired by the first snap_tap`() {
        val events = listOf(
            e(SNAP_TAP, t0),
            e(SNAP_TAP, t0 + 30 * sec),
            e(COPY_INSTRUCTIONS, t0 + 31 * sec),
            e(ANSWER_IMPORTED, t0 + 90 * sec),
            e(SAVED, t0 + 100 * sec),
        )
        assertThat(SnapLoopStats.loops(events)).containsExactly(LoopRecord(t0, 100 * sec, LoopRoute.CLIPBOARD, 5))
    }

    @Test
    fun `R1-02 A-10 rule 1 amended - a Snap after an import, a send or a copy starts a new loop`() {
        // An abandoned import (water only, or a D-59 replace: no new meal saved), then a real meal.
        val afterImport = listOf(
            e(SNAP_TAP, t0),
            e(ANSWER_IMPORTED, t0 + 40 * sec),
            e(SNAP_TAP, t0 + 600 * sec),
            e(ANSWER_IMPORTED, t0 + 650 * sec),
            e(SAVED, t0 + 660 * sec),
        )
        assertThat(SnapLoopStats.loops(afterImport))
            .containsExactly(LoopRecord(t0 + 600 * sec, 60 * sec, LoopRoute.CLIPBOARD, 3))
        // A sent photo he never brought back, then the next meal.
        val afterSend = listOf(
            e(SNAP_TAP, t0),
            e(SOURCE_PICK, t0 + sec),
            e(HANDOFF_SENT, t0 + 5 * sec),
            e(SNAP_TAP, t0 + 900 * sec),
            e(ANSWER_IMPORTED, t0 + 950 * sec),
            e(SAVED, t0 + 960 * sec),
        )
        assertThat(SnapLoopStats.loops(afterSend))
            .containsExactly(LoopRecord(t0 + 900 * sec, 60 * sec, LoopRoute.CLIPBOARD, 3))
        // "Copy instructions" ends the Snap part too.
        val afterCopy = listOf(
            e(SNAP_TAP, t0),
            e(COPY_INSTRUCTIONS, t0 + sec),
            e(SNAP_TAP, t0 + 300 * sec),
            e(SAVED, t0 + 320 * sec),
        )
        assertThat(SnapLoopStats.loops(afterCopy))
            .containsExactly(LoopRecord(t0 + 300 * sec, 20 * sec, LoopRoute.CLIPBOARD, 2))
    }

    @Test
    fun `A-10 rule 4 - Copy instructions after a send ends on the clipboard route, and the other way round`() {
        val copyLast = listOf(
            e(SNAP_TAP, t0),
            e(HANDOFF_SENT, t0 + sec),
            e(COPY_INSTRUCTIONS, t0 + 2 * sec),
            e(
                SAVED,
                t0 + 9 * sec,
            ),
        )
        assertThat(SnapLoopStats.loops(copyLast).single().route).isEqualTo(LoopRoute.CLIPBOARD)
        val sendLast = listOf(
            e(SNAP_TAP, t0),
            e(COPY_INSTRUCTIONS, t0 + sec),
            e(HANDOFF_SENT, t0 + 2 * sec),
            e(
                SAVED,
                t0 + 9 * sec,
            ),
        )
        assertThat(SnapLoopStats.loops(sendLast).single().route).isEqualTo(LoopRoute.HANDOFF)
    }

    @Test
    fun `F33_M1 medians and the last seven are per route, never mixed`() {
        val events = handoffLoop(t0, 60) + clipboardLoop(t0 + hour, 200) + handoffLoop(t0 + 2 * hour, 100) +
            clipboardLoop(t0 + 3 * hour, 400) + handoffLoop(t0 + 4 * hour, 80)
        val loops = SnapLoopStats.loops(events)
        assertThat(SnapLoopStats.median(loops, LoopRoute.HANDOFF)).isEqualTo(80 * sec)
        assertThat(SnapLoopStats.median(loops, LoopRoute.CLIPBOARD)).isEqualTo(300 * sec) // even count: the middle two
        assertThat(SnapLoopStats.lastSeven(loops, LoopRoute.HANDOFF).map { it.durationMs / sec })
            .containsExactly(80L, 100L, 60L).inOrder() // newest first
    }

    @Test
    fun `A-10 rule 6 - the last seven are the seven newest`() {
        val events = (0 until 9).flatMap { clipboardLoop(t0 + it * hour, 30L + it) }
        val last = SnapLoopStats.lastSeven(SnapLoopStats.loops(events), LoopRoute.CLIPBOARD)
        assertThat(last.map { it.durationMs / sec }).containsExactly(38L, 37L, 36L, 35L, 34L, 33L, 32L).inOrder()
    }

    @Test
    fun `F33_R1 no loops - no median (no zero pretending to be data)`() {
        assertThat(SnapLoopStats.median(emptyList(), LoopRoute.HANDOFF)).isNull()
        assertThat(SnapLoopStats.lastSeven(emptyList(), LoopRoute.CLIPBOARD)).isEmpty()
    }

    @Test
    fun `F33_E1 an orphan Snap older than 3 h is dropped - never a 3-hour meal`() {
        val events = listOf(e(SNAP_TAP, t0)) + clipboardLoop(t0 + 3 * hour + sec, 40)
        assertThat(SnapLoopStats.loops(events))
            .containsExactly(LoopRecord(t0 + 3 * hour + sec, 40 * sec, LoopRoute.CLIPBOARD, 3))
        // A Confirm 3 h + 1 s after the Snap closes nothing.
        assertThat(SnapLoopStats.loops(listOf(e(SNAP_TAP, t0), e(SAVED, t0 + 3 * hour + sec)))).isEmpty()
    }

    @Test
    fun `F30_I2 back from Claude without sending - the loop stays open up to 3 h, then is dropped`() {
        val open = listOf(e(SNAP_TAP, t0), e(SOURCE_PICK, t0 + sec))
        assertThat(SnapLoopStats.loops(open)).isEmpty()
        assertThat(SnapLoopStats.loops(open + e(SAVED, t0 + 2 * hour)).single().kalilEvents).isEqualTo(3)
        assertThat(SnapLoopStats.loops(open + e(SAVED, t0 + 4 * hour))).isEmpty()
    }

    @Test
    fun `F33_E2 the clock moved back - a negative loop is dropped`() {
        val events = listOf(e(SNAP_TAP, t0), e(ANSWER_IMPORTED, t0 - 10 * sec), e(SAVED, t0 - 5 * sec))
        assertThat(SnapLoopStats.loops(events)).isEmpty()
        // and the next loop is measured normally
        assertThat(SnapLoopStats.loops(events + clipboardLoop(t0 + hour, 30))).hasSize(1)
    }

    @Test
    fun `F33_E3 A-10 rule 8 - the store keeps the last 200 events, the 201st pushes out the oldest`() {
        var events = emptyList<LoopEvent>()
        repeat(201) { events = SnapLoopStats.append(events, e(SNAP_TAP, t0 + it * sec)) }
        assertThat(events).hasSize(SnapLoopStats.MAX_EVENTS)
        assertThat(events.first().at).isEqualTo(t0 + sec)
        assertThat(events.last().at).isEqualTo(t0 + 200 * sec)
    }

    @Test
    fun `R2-03 an event stamped earlier but written later goes in time order - the loop still counts`() {
        // Each record is its own launch: the Snap tap's write can land after the source pick's.
        var events = emptyList<LoopEvent>()
        val loop = handoffLoop(t0, 95)
        listOf(loop[1], loop[0], loop[2], loop[4], loop[3]).forEach { events = SnapLoopStats.append(events, it) }
        assertThat(events).isEqualTo(loop)
        assertThat(SnapLoopStats.loops(events)).containsExactly(LoopRecord(t0, 95 * sec, LoopRoute.HANDOFF, 5))
        // equal stamps keep the order they were written in
        val same = SnapLoopStats.append(SnapLoopStats.append(emptyList(), e(SNAP_TAP, t0)), e(SOURCE_PICK, t0))
        assertThat(same.map { it.type }).containsExactly(SNAP_TAP, SOURCE_PICK).inOrder()
    }

    @Test
    fun `F33_I1 events survive encoding (process death between Snap and Confirm), junk is skipped`() {
        val events = handoffLoop(t0, 95) + e(CRAVING_OPEN, t0 + hour)
        val text = SnapLoopStats.encode(events)
        assertThat(SnapLoopStats.decode(text)).isEqualTo(events)
        assertThat(SnapLoopStats.decode("S@1,x@2,,Q@3,V@notanumber,A@5")).containsExactly(
            e(SNAP_TAP, 1),
            e(ANSWER_IMPORTED, 5),
        ).inOrder()
        assertThat(SnapLoopStats.decode(null)).isEmpty()
    }

    @Test
    fun `F33_G3 A-10 rule 7 - craving opens in the last 7 days, never part of a loop`() {
        val day = 24 * hour
        val events = listOf(e(CRAVING_OPEN, t0 - 8 * day), e(CRAVING_OPEN, t0 - 2 * day)) + clipboardLoop(t0, 40) +
            e(CRAVING_OPEN, t0 + 10 * sec) // inside a loop: not a Kalil event of it
        assertThat(SnapLoopStats.cravings(events, now = t0 + hour)).isEqualTo(2)
        assertThat(SnapLoopStats.loops(events).single().kalilEvents).isEqualTo(3)
    }

    @Test
    fun `F33_G2 the report holds the loops per route, the craving count and the answer - plain text`() {
        val events = handoffLoop(t0, 95) + clipboardLoop(t0 + hour, 150) + e(CRAVING_OPEN, t0 + 2 * hour)
        val report = SnapLoopStats.report(events, now = t0 + 3 * hour, handoffWorked = false, handoffOn = true)
        assertThat(report).contains("handoff: usually 1:35 (1 loop)")
        assertThat(report).contains("clipboard: usually 2:30 (1 loop)")
        assertThat(report).contains("1:35 · 5 Kalil events")
        assertThat(report).contains("craving opens, last 7 days: 1")
        assertThat(report).contains("did it work: no")
        assertThat(report).contains("handoff experiment: on")
        assertThat(SnapLoopStats.report(emptyList(), t0, null, false)).contains("did it work: not asked")
    }

    @Test
    fun `durations read as minutes and seconds`() {
        assertThat(SnapLoopStats.minutesSeconds(95 * sec)).isEqualTo(1 to 35)
        assertThat(SnapLoopStats.minutesSeconds(59_999)).isEqualTo(0 to 59)
    }

    @Test
    fun `T550 A-12 round_sent keeps its photo count through encode and decode, and hands the loop over`() {
        val round = LoopEvent(LoopEventType.ROUND_SENT, 5_000L, count = 3)
        val text = SnapLoopStats.encode(listOf(LoopEvent(SNAP_TAP, 1_000L), round))
        assertThat(text).isEqualTo("S@1000,R@5000#3")
        assertThat(SnapLoopStats.decode(text)).containsExactly(LoopEvent(SNAP_TAP, 1_000L), round).inOrder()
        // After the round left Kalil, a new Snap starts a new loop (rule 1, R1-02).
        val events = SnapLoopStats.decode(text) + LoopEvent(SNAP_TAP, 6_000L) + LoopEvent(SAVED, 9_000L)
        assertThat(SnapLoopStats.loops(events).single().start).isEqualTo(6_000L)
    }
}
