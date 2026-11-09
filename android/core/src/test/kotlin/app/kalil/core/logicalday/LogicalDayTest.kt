package app.kalil.core.logicalday

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class LogicalDayTest {
    private val bangkok = ZoneId.of("Asia/Bangkok") // UTC+7, no DST
    private val telAviv = ZoneId.of("Asia/Jerusalem") // has DST

    private fun millis(zone: ZoneId, y: Int, m: Int, d: Int, h: Int, min: Int = 0) =
        ZonedDateTime.of(y, m, d, h, min, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `food at 00_30 counts toward the previous day with default 04_00 start`() {
        val t = millis(bangkok, 2026, 11, 8, 0, 30)
        assertThat(LogicalDay.of(t, bangkok)).isEqualTo(LocalDate.of(2026, 11, 7))
    }

    @Test
    fun `F04_E1 exactly at day start belongs to the new day, one minute before to the old`() {
        assertThat(LogicalDay.of(millis(bangkok, 2026, 11, 8, 4, 0), bangkok)).isEqualTo(LocalDate.of(2026, 11, 8))
        assertThat(LogicalDay.of(millis(bangkok, 2026, 11, 8, 3, 59), bangkok)).isEqualTo(LocalDate.of(2026, 11, 7))
    }

    @Test
    fun `midday is the calendar day`() {
        assertThat(LogicalDay.of(millis(bangkok, 2026, 11, 7, 13, 5), bangkok)).isEqualTo(LocalDate.of(2026, 11, 7))
    }

    @Test
    fun `offset-based overload matches zone-based and keeps original local date when travelling`() {
        val t = millis(bangkok, 2026, 11, 8, 1, 0)
        val offset = LogicalDay.offsetMinutes(t, bangkok)
        assertThat(offset).isEqualTo(420)
        assertThat(LogicalDay.of(t, offset)).isEqualTo(LocalDate.of(2026, 11, 7))
        // The same instant seen from UTC would be 18:00 on Nov 7 — still Nov 7, but via its own offset.
        assertThat(LogicalDay.of(t, 0)).isEqualTo(LocalDate.of(2026, 11, 7))
    }

    @Test
    fun `custom day start hour 0 means calendar days`() {
        val t = millis(bangkok, 2026, 11, 8, 0, 30)
        assertThat(LogicalDay.of(t, bangkok, dayStartHour = 0)).isEqualTo(LocalDate.of(2026, 11, 8))
    }

    @Test
    fun `bounds are day start inclusive to next day start exclusive`() {
        val (start, end) = LogicalDay.bounds(LocalDate.of(2026, 11, 7), bangkok)
        assertThat(start).isEqualTo(millis(bangkok, 2026, 11, 7, 4))
        assertThat(end).isEqualTo(millis(bangkok, 2026, 11, 8, 4))
    }

    @Test
    fun `DST zone - spring-forward day is 23 hours and entries still map correctly`() {
        // Israel 2026: clocks move 02:00 -> 03:00 on Friday March 27.
        val (start, end) = LogicalDay.bounds(LocalDate.of(2026, 3, 26), telAviv)
        assertThat(end - start).isEqualTo(23 * 3_600_000L)
        assertThat(LogicalDay.of(millis(telAviv, 2026, 3, 27, 3, 30), telAviv)).isEqualTo(LocalDate.of(2026, 3, 26))
        assertThat(LogicalDay.of(millis(telAviv, 2026, 3, 27, 4, 0), telAviv)).isEqualTo(LocalDate.of(2026, 3, 27))
    }

    @Test
    fun `invalid day start hour is rejected`() {
        assertThrows<IllegalArgumentException> { LogicalDay.of(0L, bangkok, dayStartHour = 24) }
        assertThrows<IllegalArgumentException> { LogicalDay.of(0L, 0, dayStartHour = -1) }
    }

    // ---- T401 (G18, B18): re-stamp on a time or day change [L3] ------------------------------------------------

    @Test
    fun `T401 G18 L3 a time after the day start is that day, before it is the next calendar morning`() {
        val day = LocalDate.of(2026, 11, 7)
        val lunch = LogicalDay.restamp(day, java.time.LocalTime.of(13, 30), bangkok)
        assertThat(lunch.epochMillis).isEqualTo(millis(bangkok, 2026, 11, 7, 13, 30))
        assertThat(lunch.offsetMinutes).isEqualTo(420)
        assertThat(lunch.logicalDay).isEqualTo(day)
        val late = LogicalDay.restamp(day, java.time.LocalTime.of(1, 15), bangkok)
        assertThat(late.epochMillis).isEqualTo(millis(bangkok, 2026, 11, 8, 1, 15)) // (D+1) at 01:15
        assertThat(late.logicalDay).isEqualTo(day) // still the day he picked
        val start = LogicalDay.restamp(day, java.time.LocalTime.of(4, 0), bangkok)
        assertThat(start.epochMillis).isEqualTo(millis(bangkok, 2026, 11, 7, 4, 0))
    }

    @Test
    fun `T401 G18 the offset comes from the zone on that date, not from today`() {
        // Israel: winter +02:00, summer +03:00 — a meal moved to a summer day takes the summer offset.
        val summer = LogicalDay.restamp(LocalDate.of(2027, 7, 1), java.time.LocalTime.of(20, 0), telAviv)
        assertThat(summer.offsetMinutes).isEqualTo(180)
        val winter = LogicalDay.restamp(LocalDate.of(2026, 12, 1), java.time.LocalTime.of(20, 0), telAviv)
        assertThat(winter.offsetMinutes).isEqualTo(120)
        assertThat(LogicalDay.minuteOfDay(summer.epochMillis, summer.offsetMinutes)).isEqualTo(20 * 60)
    }

    @Test
    fun `F24_E1 T401 B18 F28c a time in the spring-forward gap moves forward, an overlap takes the earlier offset`() {
        // 2027-03-26 02:00 → 03:00 in Israel: 02:30 does not exist; picked for the logical day 25.3 (after midnight).
        val gap = LogicalDay.restamp(LocalDate.of(2027, 3, 25), java.time.LocalTime.of(2, 30), telAviv)
        assertThat(gap.epochMillis).isEqualTo(millis(telAviv, 2027, 3, 26, 3, 30))
        assertThat(gap.offsetMinutes).isEqualTo(180)
        assertThat(gap.logicalDay).isEqualTo(LocalDate.of(2027, 3, 25))
        // 2027-10-31 02:00 → 01:00: 01:30 happens twice; the first (summer, +03:00) is used.
        val overlap = LogicalDay.restamp(LocalDate.of(2027, 10, 30), java.time.LocalTime.of(1, 30), telAviv)
        assertThat(overlap.offsetMinutes).isEqualTo(180)
        assertThat(overlap.logicalDay).isEqualTo(LocalDate.of(2027, 10, 30))
    }

    @Test
    fun `T401 G18 the local clock time of a stored moment, at its own offset`() {
        val t = millis(bangkok, 2026, 11, 8, 1, 15)
        assertThat(LogicalDay.localTime(t, 420)).isEqualTo(java.time.LocalTime.of(1, 15))
    }
}
