package app.kalil.core.day

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** T546 (FR-E61, FR-E62, NC-1 (a), G8-20, G8-21): logged days this week, Sunday weeks. */
class ConsistencyTest {
    private val sun = LocalDate.of(2026, 11, 29)

    private fun d(offset: Long) = sun.plusDays(offset)

    private val longAgo = LocalDate.of(2026, 1, 1)

    @Test
    fun `F44_G1 Sun-Tue logged, Wednesday before logging - 3 of 3, after the first log 4 of 4`() {
        val logged = setOf(d(0), d(1), d(2))
        assertThat(Consistency.week(logged, emptySet(), d(3), longAgo)).isEqualTo(WeekCount(3, 3, lastWeek = false))
        assertThat(Consistency.week(logged + d(3), emptySet(), d(3), longAgo)).isEqualTo(WeekCount(4, 4, false))
        // A missed Monday: 2 of 3.
        assertThat(Consistency.week(setOf(d(0), d(2)), emptySet(), d(3), longAgo)).isEqualTo(WeekCount(2, 3, false))
    }

    @Test
    fun `F44_E1 Sunday before anything is logged - last week's 6 of 7, Sick days left out`() {
        val lastWeek = (1L..6L).map { sun.minusDays(it) }.toSet() // Mon–Sat logged, the Sunday before missed
        assertThat(Consistency.week(lastWeek, emptySet(), sun, longAgo)).isEqualTo(WeekCount(6, 7, lastWeek = true))
        val sick = setOf(sun.minusDays(7))
        assertThat(Consistency.week(lastWeek, sick, sun, longAgo)).isEqualTo(WeekCount(6, 6, lastWeek = true))
        // Paused days this week leave the denominator.
        assertThat(Consistency.week(setOf(d(0)), setOf(d(1)), d(3), longAgo)).isEqualTo(WeekCount(1, 2, false))
    }

    @Test
    fun `G8-20 the denominator starts at the first day with data, a fresh install has no chip`() {
        assertThat(
            Consistency.week(setOf(d(2)), emptySet(), d(3), firstDataDay = d(2)),
        ).isEqualTo(WeekCount(1, 1, false))
        assertThat(Consistency.week(emptySet(), emptySet(), d(3), firstDataDay = null)).isNull()
        // The first data day today and nothing logged yet before it: no chip (0 of 0, no last week).
        assertThat(Consistency.week(emptySet(), emptySet(), d(3), firstDataDay = d(3))).isNull()
    }

    @Test
    fun `F44_M2 a back-filled Monday flips the chip at once`() {
        val before = Consistency.week(setOf(d(0), d(2)), emptySet(), d(3), longAgo)
        val after = Consistency.week(setOf(d(0), d(1), d(2)), emptySet(), d(3), longAgo)
        assertThat(before!!.logged).isEqualTo(2)
        assertThat(after!!.logged).isEqualTo(3)
    }

    @Test
    fun `F44_E2 a week across the DST change has 7 days`() {
        // Israel leaves DST on Sunday 2026-10-25; the week Sun 25 Oct – Sat 31 Oct.
        val dstSun = LocalDate.of(2026, 10, 25)
        val all = (0L..6L).map { dstSun.plusDays(it) }.toSet()
        assertThat(Consistency.week(all, emptySet(), dstSun.plusDays(7), longAgo)).isEqualTo(WeekCount(7, 7, true))
        val bars = Consistency.bars(all, emptySet(), dstSun.plusDays(7), longAgo, 8)
        assertThat(bars[bars.size - 2].logged).isEqualTo(7)
    }

    @Test
    fun `F44_G2 eight bars - this week in progress last, paused days counted apart`() {
        val today = d(3)
        val logged = setOf(d(0), d(1), sun.minusDays(3), sun.minusDays(20))
        val bars = Consistency.bars(logged, setOf(d(2), sun.minusDays(4)), today, longAgo, 8)
        assertThat(bars).hasSize(8)
        assertThat(bars.map { it.weekStart }).isInOrder()
        assertThat(bars.last()).isEqualTo(WeekBar(sun, logged = 2, paused = 1, days = 4, inProgress = true))
        assertThat(bars[6]).isEqualTo(WeekBar(sun.minusDays(7), logged = 1, paused = 1, days = 7, inProgress = false))
        assertThat(bars[4].logged).isEqualTo(1)
        assertThat(bars[5].logged).isEqualTo(0)
        assertThat(bars.first().weekStart).isEqualTo(sun.minusWeeks(7))
    }

    @Test
    fun `BUG-186 the bars start at the week of the first data day - no 0 bars before Kalil had data`() {
        val today = d(3)
        val bars = Consistency.bars(setOf(sun.minusDays(10), d(1)), emptySet(), today, sun.minusDays(10), 8)
        assertThat(bars.map { it.weekStart }).containsExactly(sun.minusWeeks(2), sun.minusWeeks(1), sun).inOrder()
        assertThat(bars.first().logged).isEqualTo(1)
        assertThat(bars.last().inProgress).isTrue()
        // A week after the first data day with nothing logged stays (a real gap, not pre-history).
        assertThat(bars[1].logged).isEqualTo(0)
        // First data day today: this week only.
        assertThat(Consistency.bars(emptySet(), emptySet(), today, today, 8)).hasSize(1)
    }
}
