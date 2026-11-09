package app.kalil.core.claude

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import java.time.ZoneOffset

/** 003 T351: the block's "HH:MM" → when he ate (today, or last night when that time is still ahead). */
class ClaudeMealTimeTest {
    private val bangkok = 7 * 60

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
}
