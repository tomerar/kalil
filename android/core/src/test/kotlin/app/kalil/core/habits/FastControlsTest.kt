package app.kalil.core.habits

import app.kalil.core.model.FastingMode
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 003 T319 (U-D-18): "Start fast" / "End fast" on the Today card. */
class FastControlsTest {
    // 16:8, eating 12:00–20:00.
    private val plan = FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 12 * 60, windowEndMin = 20 * 60)

    @Test
    fun `no manual action - the plan decides`() {
        assertThat(FastControls.state(plan, 18 * 60, null)).isEqualTo(FastState.Eating(closesInMin = 120))
        assertThat(
            FastControls.state(plan, 22 * 60, null),
        ).isEqualTo(FastState.Fasting(opensInMin = 14 * 60, fastedMin = 120))
    }

    @Test
    fun `started early at 18-30 - fasting now, opens at the usual time tomorrow`() {
        val s = FastControls.state(plan, 19 * 60, FastControls.Manual.StartedEarly(minutesAgo = 30))
        assertThat(s).isEqualTo(FastState.Fasting(opensInMin = 17 * 60, fastedMin = 30))
    }

    @Test
    fun `started early, then the window would have closed - the fast keeps counting from the early start`() {
        val s = FastControls.state(plan, 22 * 60, FastControls.Manual.StartedEarly(minutesAgo = 210))
        assertThat(s).isEqualTo(FastState.Fasting(opensInMin = 14 * 60, fastedMin = 210))
    }

    @Test
    fun `ended early at 6-00 - eating until the window would normally close`() {
        val s = FastControls.state(plan, 6 * 60, FastControls.Manual.EndedEarly)
        // 06:00 → 20:00 = 14 h; the plan's window then carries on as usual.
        assertThat(s).isEqualTo(FastState.Eating(closesInMin = 14 * 60))
    }

    @Test
    fun `manual actions never apply to a cut-off plan or when fasting is off`() {
        val cutoff = FastingPlan(FastingMode.CUTOFF, cutoffMin = 21 * 60)
        assertThat(FastControls.state(cutoff, 22 * 60, FastControls.Manual.EndedEarly))
            .isEqualTo(FastingStateMachine.state(cutoff, 22 * 60))
        assertThat(FastControls.state(FastingPlan(FastingMode.OFF), 22 * 60, FastControls.Manual.EndedEarly))
            .isEqualTo(FastState.Off)
    }

    @Test
    fun `which button the card shows`() {
        assertThat(FastControls.button(FastState.Eating(60))).isEqualTo(FastControls.Button.START)
        assertThat(FastControls.button(FastState.Fasting(60, 60))).isEqualTo(FastControls.Button.END)
        assertThat(FastControls.button(FastState.Open(60))).isNull()
        assertThat(FastControls.button(FastState.KitchenClosed(60))).isNull()
        assertThat(FastControls.button(FastState.Off)).isNull()
    }

    @Test
    fun `an early start ends at the next window opening`() {
        // 19:00 start → next opening 12:00 tomorrow = 17 h.
        assertThat(FastControls.minutesUntilOpen(plan, 19 * 60)).isEqualTo(17 * 60)
        assertThat(FastControls.minutesUntilOpen(plan, 13 * 60)).isEqualTo(23 * 60)
    }
}
