package app.kalil.core.health

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** T622 (FR-W34): the home sleep line — under 6 h, on today only, until 14:00, ✕ hides it for the day. */
class SleepLineTest {
    private val today = LocalDate.of(2026, 12, 6)

    private fun show(
        minutes: Int? = 310,
        day: LocalDate = today,
        now: Int = 7 * 60 + 30,
        dismissed: LocalDate? = null,
    ) = SleepLine.show(minutes, day, today, now, dismissed)

    @Test
    fun `F68_G1 a 5_10 night in the morning - shown`() {
        assertThat(show()).isTrue()
    }

    @Test
    fun `F68_G2 under 6 h 00 min only - 359 shown, 360 and 440 not`() {
        assertThat(show(minutes = 359)).isTrue()
        assertThat(show(minutes = 360)).isFalse()
        assertThat(show(minutes = 440)).isFalse()
    }

    @Test
    fun `F68_B1 an unknown night - no line`() {
        assertThat(show(minutes = null)).isFalse()
    }

    @Test
    fun `F68_E3 until 14_00 - 13_59 shown, 14_00 and the evening not`() {
        assertThat(show(now = 13 * 60 + 59)).isTrue()
        assertThat(show(now = 14 * 60)).isFalse()
        assertThat(show(now = 22 * 60)).isFalse()
    }

    @Test
    fun `after midnight the logical day is long past 14_00 - not shown`() {
        assertThat(show(now = 60)).isFalse()
        assertThat(show(now = 3 * 60 + 59)).isFalse()
        assertThat(show(now = 4 * 60)).isTrue()
    }

    @Test
    fun `F68_E3 never on a past day, nor a future one`() {
        assertThat(show(day = today.minusDays(1))).isFalse()
        assertThat(show(day = today.plusDays(1))).isFalse()
    }

    @Test
    fun `F68_G1 the x hides it for that day - once a day`() {
        assertThat(show(dismissed = today)).isFalse()
    }

    @Test
    fun `yesterday's x does not hide today's line`() {
        assertThat(show(dismissed = today.minusDays(1))).isTrue()
    }

    // --- T634 R-2 (A-33): read again while a known night is short, until 14:00 ---

    @Test
    fun `R-2 no night yet - read again`() {
        assertThat(SleepLine.readAgain(null, 9 * 60)).isTrue()
        assertThat(SleepLine.readAgain(null, 20 * 60)).isTrue() // A-16: until a night is found
    }

    @Test
    fun `R-2 a short night may be partial - read again until 14_00`() {
        assertThat(SleepLine.readAgain(210, 5 * 60 + 10)).isTrue()
        assertThat(SleepLine.readAgain(359, 13 * 60 + 59)).isTrue()
        assertThat(SleepLine.readAgain(359, 14 * 60)).isFalse() // the line ends at 14:00 anyway
    }

    @Test
    fun `R-2 a full night of 6 h or more stops the reads`() {
        assertThat(SleepLine.readAgain(360, 6 * 60)).isFalse()
        assertThat(SleepLine.readAgain(480, 5 * 60 + 10)).isFalse()
    }
}
