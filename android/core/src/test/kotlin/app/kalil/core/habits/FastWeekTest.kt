package app.kalil.core.habits

import app.kalil.core.model.FastKind
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 014 T690 (plan §3.5, A-17, ux §9): the fasting area's week — 7 pills for the logical days ending today, oldest first.
 * A fast belongs to the logical day it started; the day's best outcome wins (FULL > ACTIVE > SHORT).
 */
class FastWeekTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val today = LocalDate.of(2026, 12, 7)
    private var n = 0

    private fun item(start: String, outcome: FastResult, kind: FastKind = FastKind.PLANNED) = FastHistoryItem(
        id = "f${n++}",
        kind = kind,
        startAt = LocalDateTime.parse(start).atZone(zone).toInstant().toEpochMilli(),
        plannedMin = 16 * 60,
        actualMin = 16 * 60,
        outcome = outcome,
        countsAsFailure = false,
    )

    private fun week(vararg items: FastHistoryItem, dayStartHour: Int = 4) =
        FastWeek.of(items.toList(), today, zone, dayStartHour)

    @Test
    fun `no fasts - seven NONE pills and no counts`() {
        val w = week()
        assertThat(w.pills).hasSize(7)
        assertThat(w.pills.toSet()).containsExactly(FastPill.NONE)
        assertThat(w.full).isEqualTo(0)
        assertThat(w.short).isEqualTo(0)
    }

    @Test
    fun `A-17 FULL = completed, SHORT = broken or ended, ACTIVE = running - oldest first, today last`() {
        val w = week(
            item("2026-12-01T20:00", FastResult.COMPLETED),
            item("2026-12-02T20:00", FastResult.BROKEN),
            item("2026-12-03T20:00", FastResult.ENDED),
            item("2026-12-05T20:00", FastResult.COMPLETED),
            item("2026-12-07T13:00", FastResult.RUNNING),
        )
        assertThat(w.pills).containsExactly(
            FastPill.FULL,
            FastPill.SHORT,
            FastPill.SHORT,
            FastPill.NONE,
            FastPill.FULL,
            FastPill.NONE,
            FastPill.ACTIVE,
        ).inOrder()
        assertThat(w.full).isEqualTo(2)
        assertThat(w.short).isEqualTo(2)
    }

    @Test
    fun `A-17 a fast belongs to the logical day it started - 02 00 is still the day before`() {
        val w = week(item("2026-12-07T02:00", FastResult.COMPLETED))
        assertThat(w.pills[5]).isEqualTo(FastPill.FULL) // 6 December's logical day
        assertThat(w.pills[6]).isEqualTo(FastPill.NONE)
    }

    @Test
    fun `A-17 a non-default day start moves the boundary - day start 1 puts 02 00 on its own day`() {
        val w = week(item("2026-12-07T02:00", FastResult.COMPLETED), dayStartHour = 1)
        assertThat(w.pills[6]).isEqualTo(FastPill.FULL)
    }

    @Test
    fun `A-17 the day's best outcome wins - FULL over SHORT, in either order`() {
        val w = week(
            item("2026-12-06T08:00", FastResult.BROKEN),
            item("2026-12-06T20:00", FastResult.COMPLETED),
            item("2026-12-05T20:00", FastResult.COMPLETED, FastKind.EARLY),
            item("2026-12-05T21:00", FastResult.ENDED),
        )
        assertThat(w.pills[5]).isEqualTo(FastPill.FULL)
        assertThat(w.pills[4]).isEqualTo(FastPill.FULL)
        assertThat(w.full).isEqualTo(2)
        assertThat(w.short).isEqualTo(0)
    }

    @Test
    fun `today - a running fast beats an earlier shorter one, a completed one beats both`() {
        assertThat(
            week(item("2026-12-07T06:00", FastResult.ENDED), item("2026-12-07T13:00", FastResult.RUNNING)).pills[6],
        ).isEqualTo(FastPill.ACTIVE)
        assertThat(
            week(item("2026-12-07T05:00", FastResult.COMPLETED), item("2026-12-07T13:00", FastResult.RUNNING)).pills[6],
        ).isEqualTo(FastPill.FULL)
    }

    @Test
    fun `fasts older than the seven days and in the future are left out`() {
        val w = week(item("2026-11-30T20:00", FastResult.COMPLETED), item("2026-12-08T20:00", FastResult.COMPLETED))
        assertThat(w.pills.toSet()).containsExactly(FastPill.NONE)
        assertThat(w.full).isEqualTo(0)
    }

    @Test
    fun `the seven days cross a DST change without losing a day`() {
        val march = LocalDate.of(2027, 3, 28) // Israel moves to summer time on Friday 26 March 2027
        val items = listOf(item("2027-03-26T20:00", FastResult.COMPLETED))
        val w = FastWeek.of(items, march, zone, 4)
        assertThat(w.pills).hasSize(7)
        assertThat(w.pills[4]).isEqualTo(FastPill.FULL)
    }
}
