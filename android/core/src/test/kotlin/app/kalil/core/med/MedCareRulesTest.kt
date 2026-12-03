package app.kalil.core.med

import app.kalil.core.day.DayKind
import app.kalil.core.day.DayReading
import app.kalil.core.day.DayStateKind
import app.kalil.core.day.PendingPhoto
import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** 009 T565 (FR-RX20…RX25, RX34; A-9; NC-5 (a)): protein chips, low-intake lines, the care card, the fluids line. */
class MedCareRulesTest {
    private val today = LocalDate.of(2026, 11, 7)

    // --- FR-RX21 protein gap ---------------------------------------------------------------------------------

    private fun food(name: String, p: Double, kcal: Double, uses: Int = 3, no: Boolean = false, est: Boolean = false) =
        ProteinFood(name, name, p, kcal, uses, no, est)

    private fun bank(name: String, protein: Double, kcal: Double) = ProteinFood(
        "bank:$name",
        name,
        protein,
        kcal,
        0,
        false,
        false,
        fromBank = true,
    )

    private val windows = listOf(10 * 60, 14 * 60, 20 * 60) // breakfast, lunch, dinner window ends

    private fun day(now: Int, eaten: Double, kcal: Double = 1200.0, ends: List<Int> = windows, show: Boolean = true) =
        ProteinDay(
            now,
            ends,
            proteinTargetG = 140.0,
            proteinEatenG = eaten,
            kcalEaten = kcal,
            kcalTarget = 1900.0,
            showTargets = show,
        )

    private val own = listOf(
        food("Protein yogurt", 20.0, 150.0),
        food("Tuna", 25.0, 120.0),
        food("Cottage", 20.0, 180.0),
        food("Once only", 40.0, 200.0, uses = 1),
        food("Not for me", 50.0, 200.0, no = true),
        food("Guess", 60.0, 300.0, est = true),
        food("Eggs", 12.0, 140.0),
    )
    private val basics = listOf(bank("Chicken breast", 31.0, 165.0), bank("Egg whites", 11.0, 52.0))

    @Test
    fun `before 15-00 nothing - from 15-00 under the pace up to 3 of his foods, protein then protein per kcal`() {
        assertThat(ProteinGap.suggest(day(14 * 60 + 59, 20.0), own, basics)).isNull()
        val r = ProteinGap.suggest(day(15 * 60, 20.0), own, basics)!!
        assertThat(r.missingG).isEqualTo(120)
        // Tuna 25 > yogurt 20 (0.133/kcal) > cottage 20 (0.111/kcal); never once-used, dismissed or ESTIMATE.
        assertThat(r.chips.map { it.name }).containsExactly("Tuna", "Protein yogurt", "Cottage").inOrder()
    }

    @Test
    fun `the start is the second window's end when that is later than 15-00`() {
        val late = listOf(11 * 60, 16 * 60, 21 * 60)
        assertThat(ProteinGap.suggest(day(15 * 60 + 30, 10.0, ends = late), own, basics)).isNull()
        assertThat(ProteinGap.suggest(day(16 * 60, 10.0, ends = late), own, basics)).isNotNull()
    }

    @Test
    fun `at or above the pace - nothing (two of three windows ended → pace 93 g)`() {
        assertThat(ProteinGap.suggest(day(15 * 60, 94.0), own, basics)).isNull()
        assertThat(ProteinGap.suggest(day(15 * 60, 93.0), own, basics)).isNotNull()
        // After dinner's end the pace is the whole target.
        assertThat(ProteinGap.suggest(day(20 * 60, 130.0), own, basics)!!.missingG).isEqualTo(10)
    }

    @Test
    fun `fewer than 3 of his own - the rest from the bank basics, marked`() {
        val r = ProteinGap.suggest(day(16 * 60, 30.0), own.take(1), basics)!!
        assertThat(r.chips.map { it.name }).containsExactly("Protein yogurt", "Chicken breast", "Egg whites").inOrder()
        assertThat(r.chips.drop(1).all { it.fromBank }).isTrue()
        assertThat(ProteinGap.suggest(day(16 * 60, 30.0), emptyList(), emptyList())!!.chips).isEmpty()
    }

    @Test
    fun `never while the day's kcal already exceed the target, and not on a day without targets (Sick, Break)`() {
        assertThat(ProteinGap.suggest(day(16 * 60, 30.0, kcal = 1901.0), own, basics)).isNull()
        assertThat(ProteinGap.suggest(day(16 * 60, 30.0, kcal = 1900.0), own, basics)).isNotNull()
        assertThat(ProteinGap.suggest(day(16 * 60, 30.0, show = false), own, basics)).isNull()
    }

    // --- FR-RX23/RX24 low intake ---------------------------------------------------------------------------

    private fun reading(
        state: DayStateKind? = null,
        open: List<MealSlot> = emptyList(),
        pending: Int = 0,
    ) = DayReading(
        kind = state?.let { DayKind.valueOf(it.name) } ?: DayKind.OPEN,
        state = state,
        open = open,
        skipped = emptySet(),
        pendingPhotos = List(pending) { PendingPhoto("p$it", MealSlot.LUNCH, 0, false) },
    )

    private fun line(day: LocalDate = today, now: Int = 21 * 60, kcal: Int = 700, r: DayReading = reading()) =
        LowIntake.of(day, today, now, closeDayMin = 21 * 60, countedKcal = kcal, floorKcal = 1500, reading = r)

    @Test
    fun `NC-5 the threshold is 60 percent of the floor - 900 at the default floor`() {
        assertThat(LowIntake.threshold(1500)).isEqualTo(900)
        assertThat(line(kcal = 899)).isTrue()
        assertThat(line(kcal = 900)).isFalse()
    }

    @Test
    fun `today only from the close-day time - yesterday on the next morning - never older days`() {
        assertThat(line(now = 20 * 60 + 59)).isFalse()
        assertThat(line(now = 21 * 60)).isTrue()
        assertThat(line(day = today.minusDays(1), now = 7 * 60)).isTrue()
        assertThat(line(day = today.minusDays(2), now = 7 * 60)).isFalse()
    }

    @Test
    fun `D9-04 yesterday's line only the next morning - until noon, never before the day starts`() {
        val yesterday = today.minusDays(1)
        assertThat(line(day = yesterday, now = 11 * 60 + 59)).isTrue()
        assertThat(line(day = yesterday, now = 12 * 60)).isFalse()
        assertThat(line(day = yesterday, now = 21 * 60)).isFalse()
        assertThat(line(day = yesterday, now = 2 * 60)).isFalse() // 02:00 still belongs to the logical day before
    }

    @Test
    fun `A-9 an open meal or a waiting photo - no line, a skipped dinner or a COMPLETE day - the line`() {
        assertThat(line(r = reading(open = listOf(MealSlot.DINNER)))).isFalse()
        assertThat(line(r = reading(pending = 1))).isFalse()
        assertThat(line(r = reading(state = DayStateKind.COMPLETE, open = listOf(MealSlot.DINNER)))).isTrue()
        // A pending photo is never "low", even on a closed day.
        assertThat(line(r = reading(state = DayStateKind.COMPLETE, pending = 1))).isFalse()
    }

    @Test
    fun `PARTIAL gets nothing - FASTED gets no day line but counts as a low day`() {
        assertThat(line(r = reading(state = DayStateKind.PARTIAL))).isFalse()
        assertThat(line(r = reading(state = DayStateKind.FASTED), kcal = 0)).isFalse()
        assertThat(LowIntake.lowDay(0, 1500, reading(state = DayStateKind.FASTED))).isTrue()
        assertThat(LowIntake.lowDay(0, 1500, reading(state = DayStateKind.PARTIAL))).isFalse()
        assertThat(LowIntake.lowDay(500, 1500, reading(open = listOf(MealSlot.DINNER)))).isFalse()
    }

    @Test
    fun `Sick days - the day line still shows (it is about eating, not the target)`() {
        // LowIntake has no life-mode input: a sick day with little food gets the same kind line.
        assertThat(line(kcal = 400, r = reading(state = DayStateKind.COMPLETE))).isTrue()
    }

    @Test
    fun `3 low days in the last 7 - the repeated line, at most once per 7 days`() {
        val two = setOf(today.minusDays(1), today.minusDays(5))
        assertThat(LowIntake.repeated(two, today, lastShown = null)).isFalse()
        val three = two + today.minusDays(6)
        assertThat(LowIntake.repeated(three, today, lastShown = null)).isTrue()
        assertThat(LowIntake.repeated(two + today.minusDays(7), today, lastShown = null)).isFalse()
        assertThat(LowIntake.repeated(three, today, lastShown = today.minusDays(6))).isFalse()
        assertThat(LowIntake.repeated(three, today, lastShown = today.minusDays(7))).isTrue()
    }

    // --- FR-RX34 the care card, FR-RX25 fluids --------------------------------------------------------------

    private fun log(day: LocalDate, s: Symptom, sev: Severity = Severity.MILD) = SymptomLog(day, s, sev)

    @Test
    fun `severe stomach pain or vomiting opens the card once - mild or moderate does not`() {
        val severe = log(today, Symptom.STOMACH_PAIN, Severity.SEVERE)
        val key = SideEffects.careCardDue(listOf(severe), severe, shown = emptySet())
        assertThat(key).isNotNull()
        assertThat(SideEffects.careCardDue(listOf(severe), severe, shown = setOf(key!!))).isNull()
        val v = log(today, Symptom.VOMITING, Severity.SEVERE)
        assertThat(SideEffects.careCardDue(listOf(v), v, emptySet())).isNotNull()
        val mild = log(today, Symptom.STOMACH_PAIN, Severity.MODERATE)
        assertThat(SideEffects.careCardDue(listOf(mild), mild, emptySet())).isNull()
        val nausea = log(today, Symptom.NAUSEA, Severity.SEVERE)
        assertThat(SideEffects.careCardDue(listOf(nausea), nausea, emptySet())).isNull()
    }

    @Test
    fun `vomiting or diarrhea two days running opens it once - one day or a gap does not`() {
        val d1 = log(today.minusDays(1), Symptom.DIARRHEA)
        val d2 = log(today, Symptom.DIARRHEA)
        assertThat(SideEffects.careCardDue(listOf(d2), d2, emptySet())).isNull()
        val key = SideEffects.careCardDue(listOf(d1, d2), d2, emptySet())
        assertThat(key).isNotNull()
        assertThat(SideEffects.careCardDue(listOf(d1, d2), d2, setOf(key!!))).isNull()
        val gap = log(today.minusDays(2), Symptom.VOMITING)
        val v = log(today, Symptom.VOMITING)
        assertThat(SideEffects.careCardDue(listOf(gap, v), v, emptySet())).isNull()
        // Logged late for yesterday, with today already there: still two days running.
        val late = log(today.minusDays(1), Symptom.VOMITING)
        assertThat(SideEffects.careCardDue(listOf(v, late), late, emptySet())).isNotNull()
        // Vomiting one day and diarrhea the next are two different runs.
        assertThat(SideEffects.careCardDue(listOf(d1, v), v, emptySet())).isNull()
    }

    @Test
    fun `the fluids line on a day with vomiting or diarrhea only`() {
        val logs = listOf(log(today.minusDays(1), Symptom.VOMITING), log(today, Symptom.NAUSEA))
        assertThat(SideEffects.fluidsLine(logs, today)).isFalse()
        assertThat(SideEffects.fluidsLine(logs, today.minusDays(1))).isTrue()
        assertThat(SideEffects.fluidsLine(logs + log(today, Symptom.DIARRHEA), today)).isTrue()
    }
}
