package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * 016 T726 (FR-MA63…MA65, MA77…MA79, MA83, MA92; A-15, A-21, A-36; plan §3.3–3.6): what is left in the pen, the hunger
 * line, the dose periods with their trend change, and the one card at the right moment.
 */
class T726MedCountsTest {
    private val zone = ZoneId.of("Asia/Jerusalem")

    private fun day(m: Int, d: Int, y: Int = 2026) = LocalDate.of(y, m, d)

    private fun at(m: Int, d: Int, h: Int = 10) = day(m, d).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    // ---- Supply (FR-MA63…MA65, A-36) ----

    @Test
    fun `Supply - left counts TAKEN times since the count was set, extras too, never below 0 shown`() {
        val setAt = at(12, 1)
        assertThat(Supply.left(4, setAt, listOf(at(11, 26), at(12, 3), at(12, 10)))).isEqualTo(2) // before setAt: no
        assertThat(Supply.left(1, setAt, listOf(at(12, 3), at(12, 5)))).isEqualTo(0)
        assertThat(Supply.left(3, null, listOf(at(12, 3)))).isEqualTo(2)
        // An undone mark is simply not in the list any more: the count comes back by itself.
        assertThat(Supply.left(4, setAt, listOf(at(12, 3)))).isEqualTo(3)
        assertThat(Supply.afterPurchase(-1, 4)).isEqualTo(4)
        assertThat(Supply.afterPurchase(1, 4)).isEqualTo(5)
    }

    @Test
    fun `Supply - the quiet line at 14 days or less - weekly 2, daily 14, as-needed 2`() {
        assertThat(Supply.showLine(3, MedSchedule.WEEKLY)).isFalse()
        assertThat(Supply.showLine(2, MedSchedule.WEEKLY)).isTrue()
        assertThat(Supply.showLine(0, MedSchedule.WEEKLY)).isTrue()
        assertThat(Supply.showLine(15, MedSchedule.DAILY)).isFalse()
        assertThat(Supply.showLine(14, MedSchedule.DAILY)).isTrue()
        assertThat(Supply.showLine(3, MedSchedule.NONE)).isFalse()
        assertThat(Supply.showLine(2, MedSchedule.NONE)).isTrue()
        // FR-MA65: the evening notice adds a line only at 1 or 0 left (weekly).
        assertThat(Supply.eveLine(2)).isNull()
        assertThat(Supply.eveLine(1)).isEqualTo(1)
        assertThat(Supply.eveLine(0)).isEqualTo(0)
    }

    // ---- MedHunger (FR-MA83, A-21) ----

    private fun answers(vararg pairs: Pair<LocalDate, Int>) = pairs.toMap()

    @Test
    fun `F95_M1 MedHunger - the base is the first Sun-Sat week with 3 answers - shown from the second such week`() {
        // Week of Sun 29.11: three answers (7, 8, 6 → 7). Week of Sun 6.12: four answers (4, 4, 5, 3 → 4).
        val a = answers(
            day(11, 24) to 9, // Tuesday of an earlier week with only one answer: not the base
            day(11, 29) to 7,
            day(11, 30) to 8,
            day(12, 1) to 6,
            day(12, 6) to 4,
            day(12, 7) to 4,
            day(12, 8) to 5,
            day(12, 9) to 3,
        )
        assertThat(MedHunger.weekLine(a, day(12, 10))).isEqualTo(4 to 7)
        // The base week itself shows nothing.
        assertThat(MedHunger.weekLine(a, day(12, 1))).isNull()
        // This week with only 2 answers: nothing.
        assertThat(MedHunger.weekLine(a + (day(12, 13) to 2) + (day(12, 14) to 2), day(12, 15))).isNull()
        assertThat(MedHunger.weekLine(emptyMap(), day(12, 10))).isNull()
    }

    @Test
    fun `MedHunger - rounding half up and the week boundary is Sunday`() {
        assertThat(MedHunger.round(4.5)).isEqualTo(5)
        assertThat(MedHunger.round(4.49)).isEqualTo(4)
        assertThat(MedHunger.weekStart(day(12, 12))).isEqualTo(day(12, 6)) // Saturday → Sunday before
        assertThat(MedHunger.weekStart(day(12, 13))).isEqualTo(day(12, 13)) // Sunday
        val a = answers(day(11, 29) to 1, day(11, 30) to 2, day(12, 5) to 2, day(12, 6) to 5, day(12, 7) to 5)
        val weeks = MedHunger.weeks(a)
        assertThat(weeks.map { it.start }).containsExactly(day(12, 6), day(11, 29)).inOrder()
        assertThat(weeks.map { it.count }).containsExactly(2, 3).inOrder()
        assertThat(weeks.last().mean).isEqualTo(2) // 5/3 = 1.67 → 2
    }

    // ---- DosePeriods (FR-MA77…MA79) ----

    private fun mark(m: Int, d: Int, mg: Double?, text: String, status: DoseStatus = DoseStatus.TAKEN) =
        DoseMark("dose-w-${day(m, d)}", "w", status, takenAt = at(m, d), doseMg = mg, doseText = text)

    @Test
    fun `DosePeriods - a dose change mid-way makes two periods, a SKIPPED week inside does not split`() {
        val marks = listOf(
            mark(11, 5, 2.5, "2.5 mg"),
            mark(11, 12, 2.5, "2.5 mg"),
            mark(11, 19, null, "2.5 mg", DoseStatus.SKIPPED),
            mark(11, 26, 2.5, "2.5 mg"),
            mark(12, 3, 5.0, "5 mg"),
            mark(12, 10, 5.0, "5 mg"),
        )
        val p = DosePeriods.periods(marks, zone, 4, day(12, 12))
        assertThat(p.map { Triple(it.start, it.end, it.mg) }).containsExactly(
            Triple(day(11, 5), day(12, 3), 2.5),
            Triple(day(12, 3), day(12, 12), 5.0),
        ).inOrder()
        assertThat(p.map { it.marks }).containsExactly(3, 2).inOrder()
        assertThat(DosePeriods.lastChange(p)).isEqualTo(day(12, 3))
        assertThat(DosePeriods.lastChange(p.take(1))).isNull()
    }

    @Test
    fun `DosePeriods - text-only history groups by the dose text`() {
        val marks = listOf(mark(11, 5, null, "A"), mark(11, 12, null, "A"), mark(11, 19, null, "B"))
        val p = DosePeriods.periods(marks, zone, 4, day(11, 20))
        assertThat(p.map { it.text }).containsExactly("A", "B").inOrder()
        assertThat(p.map { it.mg }).containsExactly(null, null)
        assertThat(DosePeriods.periods(emptyList(), zone, 4, day(11, 20))).isEmpty()
    }

    @Test
    fun `DosePeriods - the trend change of a period, under 14 days or 2 points none - since start`() {
        val trend = mapOf(
            day(11, 5) to 100.0,
            day(11, 12) to 99.4,
            day(11, 20) to 98.9,
            day(12, 3) to 98.2,
            day(12, 10) to 97.6,
        )
        val long = DosePeriod(day(11, 5), day(12, 3), 2.5, "2.5 mg", 3)
        assertThat(DosePeriods.change(trend, long)!!).isWithin(1e-9).of(98.2 - 100.0)
        val short = DosePeriod(day(12, 3), day(12, 12), 5.0, "5 mg", 2)
        assertThat(DosePeriods.change(trend, short)).isNull() // 9 days
        val thin = DosePeriod(day(11, 21), day(12, 2), 2.5, "x", 1)
        assertThat(DosePeriods.change(trend, thin)).isNull()
        assertThat(DosePeriods.sinceStart(trend, day(11, 1))!!).isWithin(1e-9).of(97.6 - 100.0)
        assertThat(DosePeriods.sinceStart(mapOf(day(12, 1) to 90.0), day(11, 1))).isNull()
    }

    // ---- LearnPick (FR-MA92, A-15) ----

    @Test
    fun `F95_E1 LearnPick - DUE or EVE the site card, a 28-day change the nausea card, protein gap, else the week`() {
        val today = day(12, 10)

        fun pick(
            kind: HeroKind? = HeroKind.BETWEEN,
            change: LocalDate? = null,
            gap: Boolean = false,
            injection: Boolean = true,
            glp1: Boolean = true,
        ) = LearnPick.pick(kind, change, gap, today, injection, glp1)
        assertThat(pick(kind = HeroKind.DUE)).isEqualTo(LearnPick.SITE)
        assertThat(pick(kind = HeroKind.EVE)).isEqualTo(LearnPick.SITE)
        assertThat(pick(kind = HeroKind.DUE, injection = false)).isNotEqualTo(LearnPick.SITE)
        assertThat(pick(change = today.minusDays(27))).isEqualTo(LearnPick.NAUSEA)
        assertThat(pick(change = today.minusDays(29))).isNotEqualTo(LearnPick.NAUSEA)
        assertThat(pick(change = today.minusDays(3), glp1 = false)).isNotEqualTo(LearnPick.NAUSEA)
        assertThat(pick(gap = true)).isEqualTo(LearnPick.PROTEIN)
        // The week card: ISO week 50 mod 7 = 1 → the second card.
        assertThat(pick()).isEqualTo(LearnPick.cards(injection = true, glp1 = true)[50 % 7])
        assertThat(LearnPick.cards(injection = true, glp1 = true)).hasSize(7)
        assertThat(LearnPick.cards(injection = true, glp1 = false))
            .containsNoneOf(LearnPick.NAUSEA, LearnPick.NO_NAUSEA)
        assertThat(LearnPick.cards(injection = false, glp1 = true)).doesNotContain(LearnPick.SITE)
        (1..60).forEach { d ->
            assertThat(LearnPick.pick(null, null, false, today.plusDays(d.toLong()), false, false))
                .isIn(LearnPick.cards(injection = false, glp1 = false))
        }
    }
}
