package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.ln

/**
 * 016 T725 (FR-MA70…MA73, D-120, A-13, A-30, A-37; plan §3.2): the estimated level — one compartment with first-order
 * absorption over his marked doses only. The golden values were computed outside Kalil (Python, the formula of
 * `docs/medication-method.md` §2), not by this code.
 */
class DoseLevelTest {
    private val hour = 3_600_000L
    private val tirz = DoseLevel.PARAMS.getValue(Ingredient.TIRZEPATIDE)
    private val sema = DoseLevel.PARAMS.getValue(Ingredient.SEMAGLUTIDE)
    private val t0 = 1_800_000_000_000L

    private fun h(x: Double) = t0 + (x * hour).toLong()

    @Test
    fun `one dose - 0 at the mark, the peak at ln(ka over ke) over (ka - ke) within 1 h, half-life within 1 percent`() {
        val doses = listOf(t0 to 2.5)
        assertThat(DoseLevel.at(t0, doses, tirz)).isEqualTo(0.0)
        assertThat(DoseLevel.at(t0 - hour, doses, tirz)).isEqualTo(0.0)
        listOf(tirz, sema).forEach { p ->
            val expected = ln(p.kaPerH / p.ke) / (p.kaPerH - p.ke)
            val peak = (0..2000).maxByOrNull { DoseLevel.at(h(it / 10.0), doses, p) }!! / 10.0
            assertThat(abs(peak - expected)).isAtMost(1.0)
            assertThat(abs(p.peakH - expected)).isLessThan(1e-9)
            val late = DoseLevel.at(h(400.0), doses, p)
            val later = DoseLevel.at(h(400.0 + p.halfLifeH), doses, p)
            assertThat(abs(later / late - 0.5)).isAtMost(0.005)
        }
        assertThat(tirz.peakH).isWithin(1.0).of(30.0)
        assertThat(sema.peakH).isWithin(1.0).of(54.0)
    }

    @Test
    fun `superposition - two doses are the sum of each`() {
        val a = listOf(t0 to 2.5)
        val b = listOf(h(168.0) to 5.0)
        listOf(100.0, 200.0, 300.0).forEach { x ->
            assertThat(DoseLevel.at(h(x), a + b, tirz))
                .isWithin(1e-12).of(DoseLevel.at(h(x), a, tirz) + DoseLevel.at(h(x), b, tirz))
        }
    }

    @Test
    fun `F94_G1 golden - 4 weekly 2_5 mg tirzepatide within 0_01 mg`() {
        val doses = (0..3).map { h(it * 168.0) to 2.5 }
        val golden = mapOf(
            0.0 to 0.0,
            30.0 to 1.6792,
            96.0 to 1.2190,
            167.0 to 0.8090,
            198.0 to 2.3556,
            366.0 to 2.6118,
            534.0 to 2.7090,
            672.0 to 1.2683,
        )
        golden.forEach { (x, v) -> assertThat(DoseLevel.at(h(x), doses, tirz)).isWithin(0.01).of(v) }
    }

    @Test
    fun `A-13 eight weekly doses settle about 1_6 times a single dose's peak (tirzepatide)`() {
        val one = (0..2000).maxOf { DoseLevel.at(h(it / 10.0), listOf(t0 to 2.5), tirz) }
        val eight = (0..7).map { h(it * 168.0) to 2.5 }
        val steady = (0..1680).maxOf { DoseLevel.at(h(7 * 168.0 + it / 10.0), eight, tirz) }
        assertThat(steady / one).isWithin(0.08).of(1.6)
    }

    @Test
    fun `FR-MA72 the series is every 3 h up to now, today at the right edge, never the future`() {
        val now = h(500.0) + 17 * 60_000L
        val doses = listOf(t0 to 2.5, h(504.0) to 2.5) // the second is after now
        val s = DoseLevel.series(now - 28 * 24 * hour, now, doses, tirz)
        assertThat(s.last().first).isEqualTo(now)
        assertThat(s.all { it.first <= now }).isTrue()
        assertThat(s.zipWithNext().all { (a, b) -> b.first - a.first == 3 * hour }).isTrue()
        assertThat(s.size).isEqualTo(28 * 8 + 1)
        assertThat(s.last().second).isWithin(1e-12).of(DoseLevel.at(now, listOf(t0 to 2.5), tirz))
    }

    @Test
    fun `FR-MA70 eligible - a weekly injection with tirzepatide or semaglutide and one TAKEN mark with mg`() {
        val mg = listOf(DoseMark("dose-m-2026-12-10", "m", DoseStatus.TAKEN, takenAt = t0, doseMg = 2.5))
        val noMg = listOf(DoseMark("dose-m-2026-12-10", "m", DoseStatus.TAKEN, takenAt = t0))

        fun ok(
            form: MedForm = MedForm.INJECTION,
            schedule: MedSchedule = MedSchedule.WEEKLY,
            ing: Ingredient? = Ingredient.TIRZEPATIDE,
            marks: List<DoseMark> = mg,
        ) = DoseLevel.eligible(form, schedule, ing, marks)
        assertThat(ok()).isTrue()
        assertThat(ok(ing = Ingredient.SEMAGLUTIDE)).isTrue()
        assertThat(ok(form = MedForm.PILL)).isFalse()
        assertThat(ok(schedule = MedSchedule.DAILY)).isFalse()
        assertThat(ok(ing = null)).isFalse()
        assertThat(ok(marks = noMg)).isFalse()
        assertThat(ok(marks = mg.map { it.copy(status = DoseStatus.SKIPPED) })).isFalse()
    }

    @Test
    fun `FR-MA71 A-30 only TAKEN marks with mg of the current ingredient count - and since when`() {
        val zone = ZoneId.of("Asia/Jerusalem")
        val changes = listOf(
            DoseChange(LocalDate.of(2026, 10, 1), "0.5 mg", 0.5, Ingredient.SEMAGLUTIDE),
            DoseChange(LocalDate.of(2026, 11, 5), "2.5 mg", 2.5, Ingredient.TIRZEPATIDE),
        )
        val marks = listOf(
            DoseMark("dose-m-2026-10-29", "m", DoseStatus.TAKEN, takenAt = t0, doseMg = 0.5),
            DoseMark("dose-m-2026-11-05", "m", DoseStatus.TAKEN, takenAt = t0 + 168 * hour, doseMg = 2.5),
            DoseMark("dose-m-2026-11-12", "m", DoseStatus.SKIPPED),
            DoseMark("dose-m-2026-11-19", "m", DoseStatus.TAKEN, takenAt = t0 + 3 * 168 * hour),
            DoseMark("extra-1", "m", DoseStatus.TAKEN, takenAt = t0 + 4 * 168 * hour, doseMg = 2.5),
            DoseMark("dose-x-2026-11-05", "x", DoseStatus.TAKEN, takenAt = t0, doseMg = 9.0),
        )
        val (doses, since) = DoseLevel.dosesOf("m", marks, changes, Ingredient.TIRZEPATIDE, zone, 4)
        assertThat(doses).containsExactly(t0 + 168 * hour to 2.5, t0 + 4 * 168 * hour to 2.5).inOrder()
        assertThat(since).isEqualTo(LocalDate.of(2026, 11, 5)) // the semaglutide mark was left out
        val (_, none) = DoseLevel.dosesOf("m", marks.drop(1), changes, Ingredient.TIRZEPATIDE, zone, 4)
        assertThat(none).isNull()
    }

    @Test
    fun `A-37 the constants - semaglutide 168 h, tirzepatide 120 h`() {
        assertThat(tirz.halfLifeH).isEqualTo(120.0)
        assertThat(sema.halfLifeH).isEqualTo(168.0)
        assertThat(DoseLevel.STEP_HOURS).isEqualTo(3)
        assertThat(DoseLevel.WINDOW_DAYS).isEqualTo(28)
    }
}
