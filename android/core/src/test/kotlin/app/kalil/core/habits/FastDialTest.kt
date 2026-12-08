package app.kalil.core.habits

import app.kalil.core.model.FastingMode
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * 014 T691 (ux §9, FR-V23): the fasting area's ring clock — which side of the window he is on, how far the ring is,
 * the countdown in seconds („7:18:21“) and the window's open and close times. Display only; nothing is stored.
 */
class FastDialTest {
    private val window = FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 12 * 60, windowEndMin = 20 * 60)
    private val cutoff = FastingPlan(FastingMode.CUTOFF, cutoffMin = 20 * 60)

    private fun dial(plan: FastingPlan, minute: Int) = FastDial.of(FastingStateMachine.state(plan, minute), plan)!!

    @Test
    fun `the window just opened - an empty ring and the whole window left`() {
        val d = dial(window, 12 * 60)
        assertThat(d.fasting).isFalse()
        assertThat(d.progress).isEqualTo(0f)
        assertThat(d.remainingMin).isEqualTo(8 * 60)
        assertThat(d.opensMin).isEqualTo(12 * 60)
        assertThat(d.closesMin).isEqualTo(20 * 60)
    }

    @Test
    fun `half the window - half the ring`() {
        assertThat(dial(window, 16 * 60).progress).isEqualTo(0.5f)
    }

    @Test
    fun `fasting - the ring is the fast so far of the whole fast`() {
        val d = dial(window, 4 * 60) // fasted 8 h of 16
        assertThat(d.fasting).isTrue()
        assertThat(d.progress).isEqualTo(0.5f)
        assertThat(d.remainingMin).isEqualTo(8 * 60)
    }

    @Test
    fun `a fast across midnight counts on`() {
        val d = dial(window, 23 * 60 + 30) // fasted 3.5 h of 16
        assertThat(d.fasting).isTrue()
        assertThat(d.remainingMin).isEqualTo(12 * 60 + 30)
        assertThat(d.progress).isWithin(1e-6f).of(3.5f / 16f)
    }

    @Test
    fun `a kitchen cut-off - open from the day start until the cut-off, then closed until the day start`() {
        val open = dial(cutoff, 12 * 60)
        assertThat(open.fasting).isFalse()
        assertThat(open.opensMin).isEqualTo(FastingPlan.DEFAULT_DAY_START)
        assertThat(open.closesMin).isEqualTo(20 * 60)
        assertThat(open.progress).isEqualTo(0.5f) // 8 of 16 h
        val closed = dial(cutoff, 22 * 60)
        assertThat(closed.fasting).isTrue()
        assertThat(closed.remainingMin).isEqualTo(6 * 60)
        assertThat(closed.progress).isEqualTo(0.25f) // 2 of 8 h
    }

    @Test
    fun `a fast ended early inside the planned fast - the ring never goes below empty`() {
        // FastControls: the fast ended by hand at 22:00 → "eating" until the window would have closed (22 h away).
        val d = FastDial.of(FastState.Eating(closesInMin = 22 * 60), window)!!
        assertThat(d.progress).isEqualTo(0f)
        assertThat(d.remainingMin).isEqualTo(22 * 60)
    }

    @Test
    fun `a fast started early - the ring never passes full`() {
        val d = FastDial.of(FastState.Fasting(opensInMin = 0, fastedMin = 0), window)!!
        assertThat(d.progress).isEqualTo(1f)
    }

    @Test
    fun `no plan - no dial`() {
        assertThat(FastDial.of(FastState.Off, FastingPlan(FastingMode.OFF))).isNull()
    }

    @Test
    fun `the countdown runs in seconds inside the current minute and never below zero`() {
        val d = dial(window, 12 * 60 + 41) // 7 h 19 min left by the minute
        assertThat(d.remainingSeconds(secondOfMinute = 39)).isEqualTo(7 * 3600 + 18 * 60 + 21)
        assertThat(FastDial.clock(d.remainingSeconds(39))).isEqualTo("7:18:21")
        assertThat(FastDial.of(FastState.Eating(0), window)!!.remainingSeconds(30)).isEqualTo(0)
    }

    @Test
    fun `the clock is H MM SS with two-digit minutes and seconds, hours unpadded`() {
        assertThat(FastDial.clock(0)).isEqualTo("0:00:00")
        assertThat(FastDial.clock(59)).isEqualTo("0:00:59")
        assertThat(FastDial.clock(16 * 3600 + 5 * 60 + 9)).isEqualTo("16:05:09")
        assertThat(FastDial.clock(-5)).isEqualTo("0:00:00")
    }
}
