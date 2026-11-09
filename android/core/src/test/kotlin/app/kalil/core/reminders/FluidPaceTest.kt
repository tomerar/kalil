package app.kalil.core.reminders

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class FluidPaceTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val day = LocalDate.of(2026, 11, 9)

    // 07:00–23:00, 2400 ml → 150 ml per hour.
    private val window = FluidPace.window(day, 7 * 60, 23 * 60, zone)
    private val quiet = DaySetup.quietHours(7 * 60, 23 * 60)

    private fun at(h: Int, m: Int = 0, d: LocalDate = day, z: ZoneId = zone): Instant =
        ZonedDateTime.of(d, LocalTime.of(h, m), z).toInstant()

    private fun input(
        drank: Int,
        now: Instant,
        last: Instant? = null,
        count: Int = 0,
        notBefore: Instant? = null,
        cup: Int = FluidPace.DEFAULT_CUP_ML,
        q: QuietHours = quiet,
    ) = PaceInput(2400, drank, window, now, q, zone, cup, last, count, notBefore)

    @Test
    fun `G14 expected fluid grows evenly from wake to sleep`() {
        assertThat(FluidPace.expectedMl(2400, window, at(15))).isEqualTo(1200)
        assertThat(FluidPace.expectedMl(2400, window, at(7))).isEqualTo(0)
        assertThat(FluidPace.expectedMl(2400, window, at(6))).isEqualTo(0)
        assertThat(FluidPace.expectedMl(2400, window, at(23, 30))).isEqualTo(2400)
        assertThat(FluidPace.expectedMl(0, window, at(15))).isEqualTo(0)
    }

    @Test
    fun `G14 behind means one usual cup below the expected amount`() {
        assertThat(FluidPace.isBehind(2400, 950, window, at(15))).isTrue()
        assertThat(FluidPace.isBehind(2400, 951, window, at(15))).isFalse()
        assertThat(FluidPace.isBehind(2400, 700, window, at(15), cupMl = 500)).isTrue()
        assertThat(FluidPace.isBehind(2400, 701, window, at(15), cupMl = 500)).isFalse()
        assertThat(FluidPace.isBehind(2400, 2400, window, at(23))).isFalse()
    }

    @Test
    fun `G14 t_behind is the first moment one cup behind`() {
        // 1000 + 250 = 1250 ml expected at 1250 / 150 h = 8 h 20 min after 07:00.
        assertThat(FluidPace.behindAt(2400, 1000, window)).isEqualTo(at(15, 20))
        assertThat(FluidPace.behindAt(2400, 1000, window, cupMl = 500)).isEqualTo(at(17, 0))
        assertThat(FluidPace.behindAt(2400, 0, window)).isEqualTo(at(8, 40))
    }

    @Test
    fun `G14 no reminder when the goal is met or less than a cup is left`() {
        assertThat(FluidPace.behindAt(2400, 2400, window)).isNull()
        assertThat(FluidPace.behindAt(2400, 2200, window)).isNull()
        assertThat(FluidPace.behindAt(0, 0, window)).isNull()
        assertThat(FluidPace.nextNudge(input(2400, at(12)))).isNull()
    }

    @Test
    fun `F27_G1 G14 on track the next nudge is t_behind, behind it is now`() {
        assertThat(FluidPace.nextNudge(input(1000, at(12)))).isEqualTo(at(15, 20))
        assertThat(FluidPace.nextNudge(input(500, at(15)))).isEqualTo(at(15))
        assertThat(FluidPace.shouldNudgeNow(input(500, at(15)))).isTrue()
        assertThat(FluidPace.shouldNudgeNow(input(1000, at(12)))).isFalse()
    }

    @Test
    fun `F27_E1 G14 at least 90 minutes between reminders`() {
        assertThat(FluidPace.nextNudge(input(500, at(15), last = at(14, 30)))).isEqualTo(at(16))
        assertThat(FluidPace.nextNudge(input(500, at(15), last = at(13)))).isEqualTo(at(15))
    }

    @Test
    fun `F27_E1 G14 at most 6 reminders a day`() {
        assertThat(FluidPace.nextNudge(input(500, at(15), count = 5))).isEqualTo(at(15))
        assertThat(FluidPace.nextNudge(input(500, at(15), count = 6))).isNull()
    }

    @Test
    fun `F27_E1 G14 none in the last 60 minutes before sleep`() {
        // 2000 + 250 = 2250 → 15 h after wake = 22:00 = sleep − 60 min: still allowed.
        assertThat(FluidPace.nextNudge(input(2000, at(21)))).isEqualTo(at(22))
        // 2050 + 250 = 2300 → 22:20: too late.
        assertThat(FluidPace.nextNudge(input(2050, at(21)))).isNull()
        assertThat(FluidPace.nextNudge(input(0, at(22, 1)))).isNull()
    }

    @Test
    fun `G14 quiet hours move the nudge to their end`() {
        val nap = QuietHours(14 * 60, 16 * 60)
        assertThat(FluidPace.nextNudge(input(1000, at(12), q = nap))).isEqualTo(at(16))
        assertThat(FluidPace.shouldNudgeNow(input(500, at(15), q = nap))).isFalse()
    }

    @Test
    fun `G14 quiet hours wrapping midnight push an early nudge to wake-up`() {
        // Woke at 05:00 by the day setup, but quiet until 07:00.
        val early = FluidPace.window(day, 5 * 60, 23 * 60, zone)
        val i = PaceInput(2400, 0, early, at(5, 30), quiet, zone, 250, null, 0, null)
        // 250 ml behind at 05:00 + 250/2400 × 18 h = 06:52:30 → in quiet hours → 07:00.
        assertThat(FluidPace.nextNudge(i)).isEqualTo(at(7))
    }

    @Test
    fun `G14 snooze 30 min and mute today`() {
        assertThat(FluidPace.nextNudge(input(500, at(15), notBefore = at(15, 30)))).isEqualTo(at(15, 30))
        val dayEnd = ZonedDateTime.of(day.plusDays(1), LocalTime.of(4, 0), zone).toInstant()
        assertThat(FluidPace.nextNudge(input(500, at(15), notBefore = dayEnd))).isNull()
    }

    @Test
    fun `G14 a sleep time after midnight belongs to the next date`() {
        val late = FluidPace.window(day, 9 * 60, 60, zone)
        assertThat(late.sleep).isEqualTo(at(1, 0, day.plusDays(1)))
        assertThat(FluidPace.expectedMl(1600, late, at(17))).isEqualTo(800)
    }

    @Test
    fun `F28 DST spring-forward day uses real elapsed time`() {
        val berlin = ZoneId.of("Europe/Berlin")
        val dst = LocalDate.of(2026, 3, 29) // 02:00 → 03:00
        val w = FluidPace.window(dst, 60, 5 * 60, berlin)
        assertThat(Duration.between(w.wake, w.sleep)).isEqualTo(Duration.ofHours(3))
        // 04:00 local is 2 real hours after 01:00.
        assertThat(FluidPace.expectedMl(3000, w, at(4, 0, dst, berlin))).isEqualTo(2000)
    }

    @Test
    fun `F28 DST fall-back day uses real elapsed time`() {
        val berlin = ZoneId.of("Europe/Berlin")
        val dst = LocalDate.of(2026, 10, 25) // 03:00 → 02:00
        val w = FluidPace.window(dst, 60, 5 * 60, berlin)
        assertThat(Duration.between(w.wake, w.sleep)).isEqualTo(Duration.ofHours(5))
        assertThat(FluidPace.behindAt(5000, 0, w, cupMl = 1000)).isEqualTo(w.wake.plus(Duration.ofHours(1)))
    }

    @Test
    fun `B18 a quiet end inside a DST gap moves forward`() {
        val berlin = ZoneId.of("Europe/Berlin")
        val dst = LocalDate.of(2026, 3, 29)
        val w = FluidPace.window(dst, 60, 23 * 60, berlin)
        val q = QuietHours(23 * 60, 2 * 60 + 30) // ends at 02:30, which doesn't exist that night
        // 250 / 21000 × 21 h = 15 min → 01:15, inside quiet hours.
        val i = PaceInput(21_000, 0, w, at(1, 0, dst, berlin), q, berlin, 250, null, 0, null)
        assertThat(FluidPace.nextNudge(i)).isEqualTo(at(3, 30, dst, berlin))
    }
}
