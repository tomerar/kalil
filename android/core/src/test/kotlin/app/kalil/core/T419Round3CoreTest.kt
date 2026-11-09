package app.kalil.core

import app.kalil.core.habits.FastingPlan
import app.kalil.core.habits.FastingStateMachine
import app.kalil.core.habits.ReminderKind
import app.kalil.core.model.FastingMode
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T419 round 3 rules in :core: a snoozed "closes soon" only within its lead time (CR3-05). */
class T419Round3CoreTest {
    private val window = FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 6 * 60, windowEndMin = 13 * 60 + 30)
    private val cutoff = FastingPlan(FastingMode.CUTOFF, cutoffMin = 20 * 60)

    @Test
    fun `CR3-05 a closes-soon Later is true only within 30 minutes of the close`() {
        val soon = ReminderKind.WINDOW_CLOSES_SOON
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(window, 13 * 60, soon)).isTrue() // 30 min left
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(window, 13 * 60 + 29, soon)).isTrue()
        // Pushed past quiet hours to 07:00: open, but the close is 6 h 30 min away.
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(window, 7 * 60, soon)).isFalse()
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(window, 13 * 60 + 30, soon)).isFalse() // closed
    }

    @Test
    fun `CR3-05 a cut-off-soon Later too - and an opens Later only needs the window open`() {
        val cut = ReminderKind.CUTOFF_SOON
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(cutoff, 19 * 60 + 45, cut)).isTrue()
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(cutoff, 8 * 60, cut)).isFalse() // 12 h early
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(cutoff, 20 * 60 + 10, cut)).isFalse() // closed
        val opens = ReminderKind.WINDOW_OPENS
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(window, 7 * 60, opens)).isTrue()
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(window, 14 * 60, opens)).isFalse()
    }
}
