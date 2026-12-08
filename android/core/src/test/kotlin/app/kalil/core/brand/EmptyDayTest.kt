package app.kalil.core.brand

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * 014 T680 (FR-V41, A-16, ux-flows §12): an empty Food day says one thing for the time band of the logical day — the
 * same bands as the header bubble ([BubbleMoods]). An earlier day is over (the evening page); a day ahead and a day
 * with a state (closed, fasted, sick) get none.
 */
class EmptyDayTest {
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    private fun band(
        min: Int,
        close: Int? = at(21),
        dayStart: Int = 4,
        offset: Int = 0,
        hasState: Boolean = false,
    ) = EmptyDay.of(min, dayStart, close, dayOffset = offset, hasState = hasState)

    @Test
    fun `FR-V41 F83_G1 the three bands at 08-00, 13-00 and 22-00`() {
        assertThat(band(at(8))).isEqualTo(EmptyBand.MORNING)
        assertThat(band(at(13))).isEqualTo(EmptyBand.NOON)
        assertThat(band(at(22))).isEqualTo(EmptyBand.EVENING)
    }

    @Test
    fun `FR-V41 band edges - 10-59 morning, 11-00 noon, the close-day time evening`() {
        assertThat(band(at(4))).isEqualTo(EmptyBand.MORNING)
        assertThat(band(at(10, 59))).isEqualTo(EmptyBand.MORNING)
        assertThat(band(at(11))).isEqualTo(EmptyBand.NOON)
        assertThat(band(at(20, 59))).isEqualTo(EmptyBand.NOON)
        assertThat(band(at(21))).isEqualTo(EmptyBand.EVENING)
    }

    @Test
    fun `F83_E2 a close-day time of 22-30 - the evening starts at 22-30`() {
        assertThat(band(at(22, 29), close = at(22, 30))).isEqualTo(EmptyBand.NOON)
        assertThat(band(at(22, 30), close = at(22, 30))).isEqualTo(EmptyBand.EVENING)
    }

    @Test
    fun `A-16 close-day off - evening from 21-00`() {
        assertThat(band(at(20, 59), close = null)).isEqualTo(EmptyBand.NOON)
        assertThat(band(at(21), close = null)).isEqualTo(EmptyBand.EVENING)
    }

    @Test
    fun `A-16 a close-day time at 10-30 - no noon band`() {
        assertThat(band(at(10), close = at(10, 30))).isEqualTo(EmptyBand.MORNING)
        assertThat(band(at(13), close = at(10, 30))).isEqualTo(EmptyBand.EVENING)
    }

    @Test
    fun `F83_E3 23-59 and one minute after the day start - still evening, then morning`() {
        assertThat(band(at(23, 59))).isEqualTo(EmptyBand.EVENING)
        assertThat(band(at(3, 59))).isEqualTo(EmptyBand.EVENING)
        assertThat(band(at(4, 1))).isEqualTo(EmptyBand.MORNING)
        assertThat(band(at(0, 30), close = at(0, 30))).isEqualTo(EmptyBand.EVENING)
    }

    @Test
    fun `FR-V41 an earlier day is over - the evening page at any hour`() {
        listOf(at(8), at(13), at(22)).forEach { assertThat(band(it, offset = 1)).isEqualTo(EmptyBand.EVENING) }
        assertThat(band(at(8), offset = 30)).isEqualTo(EmptyBand.EVENING)
    }

    @Test
    fun `FR-V41 a day ahead or a day with a state - no empty page`() {
        assertThat(band(at(8), offset = -1)).isNull()
        assertThat(band(at(13), hasState = true)).isNull()
        assertThat(band(at(13), offset = 2, hasState = true)).isNull()
    }

    @Test
    fun `FR-V41 the band's bubble - never a value, the same pictures as the header`() {
        assertThat(EmptyBand.MORNING.mood).isEqualTo(BubbleMood.MORNING)
        assertThat(EmptyBand.NOON.mood).isEqualTo(BubbleMood.COMPANION)
        assertThat(EmptyBand.EVENING.mood).isEqualTo(BubbleMood.SLEEPY)
    }
}
