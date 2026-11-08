package app.kalil.core.sync

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T050: sync schedule (contracts/data-repo-layout.md › Sync schedule). Times = minute of day. */
class SyncWindowTest {
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    @Test
    fun `a change during the day is pushed after the debounce`() {
        assertThat(SyncWindow.pushDelayMinutes(at(13, 5))).isEqualTo(SyncWindow.DEBOUNCE_MINUTES)
        assertThat(SyncWindow.pushDelayMinutes(at(7))).isEqualTo(SyncWindow.DEBOUNCE_MINUTES)
    }

    @Test
    fun `a change at night waits until 07 00 without exceeding the debounce near the start`() {
        assertThat(SyncWindow.pushDelayMinutes(at(23))).isEqualTo(8 * 60)
        assertThat(SyncWindow.pushDelayMinutes(at(2, 30))).isEqualTo(4 * 60 + 30)
        assertThat(SyncWindow.pushDelayMinutes(at(6, 58))).isEqualTo(SyncWindow.DEBOUNCE_MINUTES)
    }

    @Test
    fun `the state push lands at the next 50 between 06 50 and 22 50`() {
        assertThat(SyncWindow.minutesUntilStatePush(at(13, 5))).isEqualTo(45)
        assertThat(SyncWindow.minutesUntilStatePush(at(13, 50))).isEqualTo(60)
        assertThat(SyncWindow.minutesUntilStatePush(at(13, 55))).isEqualTo(55)
        assertThat(SyncWindow.minutesUntilStatePush(at(22, 50))).isEqualTo(8 * 60) // → 06:50 next day
        assertThat(SyncWindow.minutesUntilStatePush(at(1))).isEqualTo(5 * 60 + 50)
        assertThat(SyncWindow.minutesUntilStatePush(at(6, 49))).isEqualTo(1)
    }
}
