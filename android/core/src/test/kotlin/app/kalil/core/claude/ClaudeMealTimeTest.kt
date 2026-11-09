package app.kalil.core.claude

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import java.time.ZoneOffset

/** 003 T351: the block's "HH:MM" → when he ate (today, or last night when that time is still ahead). */
class ClaudeMealTimeTest {
    private val bangkok = java.time.ZoneId.of("Asia/Bangkok")

    private fun at(day: Int, h: Int, m: Int) =
        OffsetDateTime.of(2026, 11, day, h, m, 0, 0, ZoneOffset.ofHours(7)).toInstant().toEpochMilli()

    @Test
    fun `no time - now`() {
        val now = at(9, 13, 20)
        assertThat(ClaudeMealTime.eatenAt(null, now, bangkok)).isEqualTo(now)
    }

    @Test
    fun `earlier today - that time today`() {
        assertThat(ClaudeMealTime.eatenAt(8 * 60, at(9, 13, 20), bangkok)).isEqualTo(at(9, 8, 0))
    }

    @Test
    fun `a time still ahead - he means last night (shared after midnight)`() {
        assertThat(ClaudeMealTime.eatenAt(23 * 60 + 40, at(10, 0, 30), bangkok)).isEqualTo(at(9, 23, 40))
    }

    @Test
    fun `a few minutes ahead (clock skew) - now, not yesterday`() {
        val now = at(9, 13, 20)
        assertThat(ClaudeMealTime.eatenAt(13 * 60 + 25, now, bangkok)).isEqualTo(now)
    }

    @Test
    fun `L13 yesterday across a DST change uses yesterday's offset, not today's (Asia_Jerusalem)`() {
        val jerusalem = java.time.ZoneId.of("Asia/Jerusalem")
        // Israel leaves summer time on Sun 2026-10-25 at 02:00 (UTC+3 → UTC+2). Shared at 00:30 on Oct 26, "23:40" =
        // Oct 25 23:40 at UTC+2; and shared at 00:30 on Oct 25 (still UTC+3), "23:40" = Oct 24 23:40 at UTC+3.
        val now = java.time.ZonedDateTime.of(2026, 10, 25, 0, 30, 0, 0, jerusalem).toInstant().toEpochMilli()
        val expected = java.time.ZonedDateTime.of(2026, 10, 24, 23, 40, 0, 0, jerusalem).toInstant().toEpochMilli()
        assertThat(ClaudeMealTime.eatenAt(23 * 60 + 40, now, jerusalem)).isEqualTo(expected)
        // A "02:30" that day exists twice (fall-back): the earlier offset, never a crash.
        val later = java.time.ZonedDateTime.of(2026, 10, 25, 9, 0, 0, 0, jerusalem).toInstant().toEpochMilli()
        val twice = java.time.ZonedDateTime.ofLocal(
            java.time.LocalDateTime.of(2026, 10, 25, 1, 30),
            jerusalem,
            null,
        ).toInstant().toEpochMilli()
        assertThat(ClaudeMealTime.eatenAt(90, later, jerusalem)).isEqualTo(twice)
    }
}
