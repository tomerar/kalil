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

    @Test
    fun `next Claude run - top of the next hour, 07 00 to 23 00`() {
        assertThat(SyncWindow.nextClaudeRunMinute(at(14, 5))).isEqualTo(at(15))
        assertThat(SyncWindow.nextClaudeRunMinute(at(14))).isEqualTo(at(15))
        assertThat(SyncWindow.nextClaudeRunMinute(at(6, 30))).isEqualTo(at(7))
        assertThat(SyncWindow.nextClaudeRunMinute(at(23))).isEqualTo(at(7) + 24 * 60) // tomorrow 07:00
        assertThat(SyncWindow.nextClaudeRunMinute(at(22, 59))).isEqualTo(at(23))
    }

    @Test
    fun `R10 review late - over 3 h during the day, never at night or right after 07 00`() {
        val h = 3_600_000L
        val now = 100 * 24 * h
        assertThat(SyncWindow.reviewLate(now - 2 * h, now, minuteOfDay = 14 * 60)).isFalse()
        assertThat(SyncWindow.reviewLate(now - 4 * h, now, minuteOfDay = 14 * 60)).isTrue()
        assertThat(SyncWindow.reviewLate(now - 9 * h, now, minuteOfDay = 8 * 60)).isFalse() // morning grace
        assertThat(SyncWindow.reviewLate(now - 9 * h, now, minuteOfDay = 23 * 60 + 30)).isFalse()
        assertThat(SyncWindow.reviewLate(null, now, 14 * 60)).isFalse() // not set up
        assertThat(SyncWindow.reviewLate(null, now, 14 * 60, setUpAt = now - 5 * h)).isTrue()
    }
}
