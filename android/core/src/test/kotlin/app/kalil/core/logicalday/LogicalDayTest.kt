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
}
