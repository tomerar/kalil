package app.kalil.core.notify

import app.kalil.core.model.MealSlot
import app.kalil.core.reminders.MealWindow
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** T447c (SM-T-14): widgets refresh at the logical day start and at meal-window edges. */
class WidgetEdgesTest {
    private val jerusalem = ZoneId.of("Asia/Jerusalem")
    private val lunch = MealWindow(MealSlot.LUNCH, 12 * 60 + 30, 14 * 60)

    private fun at(y: Int, m: Int, d: Int, h: Int, mi: Int = 0) =
        LocalDateTime.of(y, m, d, h, mi).atZone(jerusalem).toInstant().toEpochMilli()

    private fun next(
        now: Long,
        windows: List<MealWindow> = listOf(
            lunch,
        ),
    ) = WidgetEdges.next(now, jerusalem, 4, windows)

    @Test
    fun `SM-T-14 after the last edge of the day the next one is the 04 00 rollover`() {
        assertThat(next(at(2026, 11, 10, 22))).isEqualTo(at(2026, 11, 11, 4))
        assertThat(next(at(2026, 11, 11, 3, 59))).isEqualTo(at(2026, 11, 11, 4))
    }

    @Test
    fun `SM-T-14 a meal window opening and closing are edges`() {
        assertThat(next(at(2026, 11, 10, 9))).isEqualTo(at(2026, 11, 10, 12, 30))
        assertThat(next(at(2026, 11, 10, 12, 30))).isEqualTo(at(2026, 11, 10, 14))
    }

    @Test
    fun `no windows - the day start only, a window end after midnight wraps`() {
        assertThat(next(at(2026, 11, 10, 4), emptyList())).isEqualTo(at(2026, 11, 11, 4))
        val late = MealWindow(MealSlot.SNACK, 23 * 60, 24 * 60 + 30) // ends 00:30
        assertThat(next(at(2026, 11, 10, 23, 30), listOf(late))).isEqualTo(at(2026, 11, 11, 0, 30))
    }

    @Test
    fun `DST spring-forward night - 04 00 stays 04 00 on the wall clock`() {
        // Jerusalem 2026-03-27: 02:00 → 03:00.
        assertThat(next(at(2026, 3, 27, 1))).isEqualTo(at(2026, 3, 27, 4))
    }
}
