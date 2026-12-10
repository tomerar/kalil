package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** 016 T731 (FR-MA41, A-17): which time chips the mark sheet offers and how far back its picker may go. */
class MarkTimeTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val min = 60_000L
    private val day = 24 * 60 * min

    private fun at(d: Int, h: Int, m: Int = 0) = ZonedDateTime.of(
        2026,
        12,
        d,
        h,
        m,
        0,
        0,
        zone,
    ).toInstant().toEpochMilli()

    private val thursday = DueDose("m", LocalDate.of(2026, 12, 10), at(10, 10))

    @Test
    fun `FR-MA41 DUE before the time - now and another time, no on-time chip`() {
        assertThat(MarkTime.chips(late = false, target = thursday, now = at(10, 9, 30)))
            .containsExactly(WhenChip.NOW, WhenChip.OTHER).inOrder()
        assertThat(MarkTime.preselected(late = false)).isEqualTo(WhenChip.NOW)
    }

    @Test
    fun `FR-MA41 DUE after the time - now, on time, another time`() {
        assertThat(MarkTime.chips(late = false, target = thursday, now = at(10, 10, 3)))
            .containsExactly(WhenChip.NOW, WhenChip.ON_TIME, WhenChip.OTHER).inOrder()
    }

    @Test
    fun `FR-MA41 LATE - the due day, today now, another day and time - the due day first`() {
        assertThat(MarkTime.chips(late = true, target = thursday, now = at(12, 9)))
            .containsExactly(WhenChip.DUE_DAY, WhenChip.TODAY_NOW, WhenChip.OTHER_DAY).inOrder()
        assertThat(MarkTime.preselected(late = true)).isEqualTo(WhenChip.DUE_DAY)
    }

    @Test
    fun `an early mark - now and another time only`() {
        assertThat(MarkTime.chips(late = false, target = thursday, now = at(8, 12)))
            .containsExactly(WhenChip.NOW, WhenChip.OTHER).inOrder()
    }

    @Test
    fun `A-17 the floor - six days before the due, or a minute after the previous dose, the later`() {
        // No previous dose: the due − 6 days.
        assertThat(MarkTime.floor(thursday, previousAt = null)).isEqualTo(thursday.at - 6 * day)
        // Last week's dose taken on Saturday 5.12 18:00 (late): a minute after it.
        assertThat(MarkTime.floor(thursday, previousAt = at(5, 18))).isEqualTo(at(5, 18) + min)
        // Last week's due unanswered on Thursday 3.12 10:00: the due − 6 days is later.
        assertThat(MarkTime.floor(thursday, previousAt = at(3, 10))).isEqualTo(thursday.at - 6 * day)
    }

    @Test
    fun `A-17 a chosen time is kept between the floor and now - never the future`() {
        val floor = MarkTime.floor(thursday, previousAt = null)
        val now = at(10, 10, 3)
        assertThat(MarkTime.clamp(at(10, 11), floor, now)).isEqualTo(now)
        assertThat(MarkTime.clamp(floor - day, floor, now)).isEqualTo(floor)
        assertThat(MarkTime.clamp(at(9, 22), floor, now)).isEqualTo(at(9, 22))
        // A floor after now (an early mark right after the previous dose): now wins.
        assertThat(MarkTime.clamp(at(9, 22), now + min, now)).isEqualTo(now)
    }

    @Test
    fun `each chip's time`() {
        val now = at(12, 9)
        assertThat(MarkTime.timeOf(WhenChip.NOW, thursday, now)).isEqualTo(now)
        assertThat(MarkTime.timeOf(WhenChip.TODAY_NOW, thursday, now)).isEqualTo(now)
        assertThat(MarkTime.timeOf(WhenChip.ON_TIME, thursday, now)).isEqualTo(thursday.at)
        assertThat(MarkTime.timeOf(WhenChip.DUE_DAY, thursday, now)).isEqualTo(thursday.at)
        assertThat(MarkTime.timeOf(WhenChip.OTHER, thursday, now)).isNull()
        assertThat(MarkTime.timeOf(WhenChip.OTHER_DAY, thursday, now)).isNull()
    }
}
