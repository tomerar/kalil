package app.kalil.core.health

import app.kalil.core.health.SleepNight.Interval
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** T622 (FR-W31): the night of logical day D — union of sessions ending D−1 18:00…D 14:00, awake stages out. */
class SleepNightTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val day = LocalDate.of(2026, 12, 6)
    private val eve = day.minusDays(1)

    private fun at(d: LocalDate, h: Int, m: Int = 0, z: ZoneId = zone) =
        LocalDateTime.of(d, LocalTime.of(h, m)).atZone(z).toInstant().toEpochMilli()

    private fun night(
        sessions: List<Interval>,
        awake: List<Interval> = emptyList(),
        d: LocalDate = day,
        z: ZoneId = zone,
    ) = SleepNight.of(sessions, awake, d, z)

    @Test
    fun `F68_G1 one session 23_30 to 04_40 is 5 h 10 min`() {
        assertThat(night(listOf(Interval(at(eve, 23, 30), at(day, 4, 40))))).isEqualTo(310)
    }

    @Test
    fun `F68_B1 no session - unknown`() {
        assertThat(night(emptyList())).isNull()
    }

    @Test
    fun `F68_B2 a 40-min nap only - unknown, 59 unknown, 60 known`() {
        assertThat(night(listOf(Interval(at(day, 13), at(day, 13, 40))))).isNull()
        assertThat(night(listOf(Interval(at(day, 13), at(day, 13, 59))))).isNull()
        assertThat(night(listOf(Interval(at(day, 12), at(day, 13))))).isEqualTo(60)
    }

    @Test
    fun `seconds are rounded down`() {
        assertThat(night(listOf(Interval(at(eve, 23), at(day, 6) + 59_000)))).isEqualTo(420)
    }

    @Test
    fun `F68_M1 two overlapping sessions from two apps - union, no double count`() {
        val a = Interval(at(eve, 23), at(day, 6))
        val b = Interval(at(eve, 23, 30), at(day, 6, 40))
        assertThat(night(listOf(a, b))).isEqualTo(460)
    }

    @Test
    fun `the same night written twice counts once`() {
        val a = Interval(at(eve, 23), at(day, 6))
        assertThat(night(listOf(a, a))).isEqualTo(420)
    }

    @Test
    fun `one session inside another counts once`() {
        assertThat(night(listOf(Interval(at(eve, 23), at(day, 7)), Interval(at(day, 1), at(day, 3))))).isEqualTo(480)
    }

    @Test
    fun `two pieces of one night add up, the gap is not sleep`() {
        val a = Interval(at(eve, 22), at(day, 1))
        val b = Interval(at(day, 1, 30), at(day, 6))
        assertThat(night(listOf(a, b))).isEqualTo(450)
    }

    @Test
    fun `awake stages are subtracted`() {
        val s = Interval(at(eve, 23), at(day, 7))
        assertThat(night(listOf(s), listOf(Interval(at(day, 3), at(day, 3, 20))))).isEqualTo(460)
    }

    @Test
    fun `M1 the same awake stage from two apps is subtracted once`() {
        val s = listOf(Interval(at(eve, 23), at(day, 7)), Interval(at(eve, 23), at(day, 7)))
        val awake = listOf(Interval(at(day, 3), at(day, 3, 20)), Interval(at(day, 3, 10), at(day, 3, 30)))
        assertThat(night(s, awake)).isEqualTo(450)
    }

    @Test
    fun `awake time outside the night is ignored, a stage over the edge only counts its inside part`() {
        val s = Interval(at(eve, 23), at(day, 7))
        val outside = Interval(at(day, 8), at(day, 9))
        val edge = Interval(at(day, 6, 30), at(day, 7, 30))
        assertThat(night(listOf(s), listOf(outside))).isEqualTo(480)
        assertThat(night(listOf(s), listOf(edge))).isEqualTo(450)
    }

    @Test
    fun `awake time that leaves under 60 min - unknown`() {
        val s = Interval(at(day, 1), at(day, 3))
        assertThat(night(listOf(s), listOf(Interval(at(day, 1, 30), at(day, 2, 31))))).isNull()
    }

    @Test
    fun `F68_E1 a session ending 17_59 the day before is not counted, 18_00 is`() {
        val night = Interval(at(eve, 23), at(day, 6))
        assertThat(night(listOf(night, Interval(at(eve, 16), at(eve, 17, 59))))).isEqualTo(420)
        assertThat(night(listOf(night, Interval(at(eve, 17), at(eve, 18))))).isEqualTo(480)
    }

    @Test
    fun `F68_E1 a session ending 14_01 is not counted, 14_00 is`() {
        assertThat(night(listOf(Interval(at(day, 12), at(day, 14, 1))))).isNull()
        assertThat(night(listOf(Interval(at(day, 12), at(day, 14))))).isEqualTo(120)
    }

    @Test
    fun `a session is counted whole by its end - an evening nap starting before 18_00`() {
        assertThat(night(listOf(Interval(at(eve, 17), at(eve, 19))))).isEqualTo(120)
    }

    @Test
    fun `another day's night is not this day's`() {
        val other = Interval(at(day.minusDays(2), 23), at(eve, 6))
        assertThat(night(listOf(other))).isNull()
    }

    @Test
    fun `a broken session (end before start) is ignored`() {
        assertThat(night(listOf(Interval(at(day, 6), at(eve, 23))))).isNull()
    }

    @Test
    fun `F68_E2 DST spring forward - 23_00 to 07_00 local is 7 h of real sleep`() {
        val ny = ZoneId.of("America/New_York")
        val d = LocalDate.of(2026, 3, 8)
        assertThat(night(listOf(Interval(at(d.minusDays(1), 23, z = ny), at(d, 7, z = ny))), d = d, z = ny))
            .isEqualTo(420)
    }

    @Test
    fun `F68_E2 DST fall back - 23_00 to 07_00 local is 9 h, the window is local time`() {
        val ny = ZoneId.of("America/New_York")
        val d = LocalDate.of(2026, 11, 1)
        val s = Interval(at(d.minusDays(1), 23, z = ny), at(d, 7, z = ny))
        assertThat(night(listOf(s), d = d, z = ny)).isEqualTo(540)
        // 14:00 local is the edge on the DST day too.
        assertThat(night(listOf(Interval(at(d, 12, z = ny), at(d, 14, 1, z = ny))), d = d, z = ny)).isNull()
        assertThat(night(listOf(Interval(at(d, 12, z = ny), at(d, 14, z = ny))), d = d, z = ny)).isEqualTo(120)
    }

    @ParameterizedTest(name = "stage {0} awake = {1}")
    @CsvSource("1, true", "3, true", "7, true", "0, false", "2, false", "4, false", "5, false", "6, false")
    fun `awake, out-of-bed and awake-in-bed are the Health Connect stages left out`(stage: Int, awake: Boolean) {
        assertThat(SleepNight.isAwakeStage(stage)).isEqualTo(awake)
    }
}
