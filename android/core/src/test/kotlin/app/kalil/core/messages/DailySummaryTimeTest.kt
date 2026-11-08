package app.kalil.core.messages

import app.kalil.core.reminders.QuietHours
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T251 (A2): the daily Claude summary at 22:00, or 30 min before quiet hours start if that is earlier. */
class DailySummaryTimeTest {
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    private fun summary(qStart: Int) = DailySummaryTime.minuteOfDay(QuietHours(qStart, at(7)))

    @Test
    fun `default quiet hours 22 30 - summary at 22 00`() {
        assertThat(summary(at(22, 30))).isEqualTo(at(22))
    }

    @Test
    fun `F07_G4 owner moved quiet hours earlier - 30 min before them`() {
        assertThat(summary(at(21))).isEqualTo(at(20, 30))
        assertThat(summary(at(20, 15))).isEqualTo(at(19, 45))
    }

    @Test
    fun `quiet hours later or after midnight - still 22 00`() {
        assertThat(summary(at(23, 30))).isEqualTo(at(22))
        assertThat(summary(at(0, 30))).isEqualTo(at(22))
        assertThat(summary(at(3, 30))).isEqualTo(at(22))
    }

    @Test
    fun `exactly 22 30 boundary and 22 00 start`() {
        assertThat(summary(at(22))).isEqualTo(at(21, 30))
        assertThat(summary(at(22, 31))).isEqualTo(at(22))
    }

    @Test
    fun `night shift - quiet from 05 00 - the summary stays at 22 00, never right after the day starts`() {
        assertThat(DailySummaryTime.minuteOfDay(QuietHours(at(5), at(13)))).isEqualTo(at(22))
        assertThat(DailySummaryTime.minuteOfDay(QuietHours(at(9), at(17)))).isEqualTo(at(22))
    }

    @Test
    fun `the summary is never inside quiet hours`() {
        for (start in 0 until 24 * 60 step 15) {
            val q = QuietHours(start, Math.floorMod(start + 8 * 60, 24 * 60))
            assertThat(q.contains(DailySummaryTime.minuteOfDay(q))).isFalse()
        }
    }
}
