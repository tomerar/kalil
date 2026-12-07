package app.kalil.core.target

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.jupiter.api.Test

/**
 * 013 T647 (FR-C03, D-102, D-91, A-2, A-11, A-12, questions #2 and #6): the safety check's offers. Every answer and
 * every combination; a stricter setting already set → no offer; an offer never pushes a target above maintenance or
 * below the safe floor. Nothing here is stored — the answers are an in-memory set.
 */
class SafetyCheckTest {
    private val loss =
        ProfileSnapshot(Mode.LOSS, paceKgPerWeek = 0.75, floorKcal = 1500, proteinG = 130, goalWeightKg = 80.0)
    private val maintenance = loss.copy(mode = Mode.MAINTENANCE)

    private fun offers(vararg a: SafetyAnswer, p: ProfileSnapshot = loss, kg: Double? = 92.0) =
        SafetyCheck.offers(a.toSet(), p, kg)

    @Test
    fun `F75_G1 pregnant - offer maintenance`() {
        assertThat(offers(SafetyAnswer.PREGNANT)).containsExactly(SafetyOffer.ToMaintenance)
    }

    @Test
    fun `F75_G2 question 2 breastfeeding - pace at most 0_5 and floor at least 1800`() {
        assertThat(offers(SafetyAnswer.BREASTFEEDING)).containsExactly(SafetyOffer.CapPace(0.5, 1800))
        assertThat(SafetyCheck.BF_MAX_PACE).isEqualTo(0.5)
        assertThat(SafetyCheck.BF_MIN_FLOOR).isEqualTo(1800)
    }

    @Test
    fun `F75_G3 eating disorder - professional support, no number changes`() {
        assertThat(offers(SafetyAnswer.EATING_DISORDER)).containsExactly(SafetyOffer.ProfessionalSupport)
    }

    @Test
    fun `F75_G4 insulin or a low-sugar medicine - talk to the doctor, no number changes`() {
        assertThat(offers(SafetyAnswer.LOW_SUGAR_MEDICINE)).containsExactly(SafetyOffer.TalkToDoctor)
    }

    @Test
    fun `F75_G5 kidney - protein 0_8 g per kg of the current weight, rounded to 5 g`() {
        // 0.8 × 92 = 73.6 → 75
        assertThat(offers(SafetyAnswer.KIDNEY)).containsExactly(SafetyOffer.Protein(75))
        assertThat(SafetyCheck.kidneyProteinG(92.0)).isEqualTo(75)
        assertThat(SafetyCheck.kidneyProteinG(100.0)).isEqualTo(80)
        assertThat(SafetyCheck.kidneyProteinG(61.0)).isEqualTo(50) // 48.8 → 50
        assertThat(SafetyCheck.KIDNEY_PROTEIN_G_PER_KG).isEqualTo(0.8)
    }

    @Test
    fun `kidney without a weigh-in - the explanation only, no protein offer`() {
        assertThat(offers(SafetyAnswer.KIDNEY, kg = null)).isEmpty()
    }

    @Test
    fun `none of these in LOSS - nothing to offer`() {
        assertThat(offers()).isEmpty()
    }

    @Test
    fun `F75_M1 every combination - each answer's own offer, in question order, never a duplicate`() {
        val all = SafetyAnswer.entries
        for (mask in 1 until (1 shl all.size)) {
            val chosen = all.filterIndexed { i, _ -> mask and (1 shl i) != 0 }.toSet()
            val got = SafetyCheck.offers(chosen, loss, 92.0)
            val expected = buildList {
                if (SafetyAnswer.PREGNANT in chosen) add(SafetyOffer.ToMaintenance)
                if (SafetyAnswer.BREASTFEEDING in chosen) add(SafetyOffer.CapPace(0.5, 1800))
                if (SafetyAnswer.EATING_DISORDER in chosen) add(SafetyOffer.ProfessionalSupport)
                if (SafetyAnswer.LOW_SUGAR_MEDICINE in chosen) add(SafetyOffer.TalkToDoctor)
                if (SafetyAnswer.KIDNEY in chosen) add(SafetyOffer.Protein(75))
            }
            assertWithMessage("mask $mask").that(got).containsExactlyElementsIn(expected).inOrder()
            assertWithMessage("mask $mask: no way back while an answer is chosen")
                .that(got).doesNotContain(SafetyOffer.BackToLoss)
        }
    }

    @Test
    fun `F75_E1 stricter already - maintenance set, so no maintenance and no pace offer`() {
        assertThat(offers(SafetyAnswer.PREGNANT, p = maintenance)).isEmpty()
        // In maintenance there is no deficit; a higher floor would lift the target above maintenance (D-91).
        assertThat(offers(SafetyAnswer.BREASTFEEDING, p = maintenance)).isEmpty()
    }

    @Test
    fun `F75_E1 stricter already - pace and floor both at or past the breastfeeding values, no offer`() {
        assertThat(offers(SafetyAnswer.BREASTFEEDING, p = loss.copy(paceKgPerWeek = 0.5, floorKcal = 1800))).isEmpty()
        assertThat(offers(SafetyAnswer.BREASTFEEDING, p = loss.copy(paceKgPerWeek = 0.25, floorKcal = 2000))).isEmpty()
    }

    @Test
    fun `F75_E1 half stricter - only the other half changes, the stricter value is kept`() {
        assertThat(offers(SafetyAnswer.BREASTFEEDING, p = loss.copy(paceKgPerWeek = 0.25, floorKcal = 1500)))
            .containsExactly(SafetyOffer.CapPace(0.25, 1800))
        assertThat(offers(SafetyAnswer.BREASTFEEDING, p = loss.copy(paceKgPerWeek = 1.0, floorKcal = 2000)))
            .containsExactly(SafetyOffer.CapPace(0.5, 2000))
    }

    @Test
    fun `F75_E1 stricter already - protein already at or under the kidney value, no offer`() {
        assertThat(offers(SafetyAnswer.KIDNEY, p = loss.copy(proteinG = 75))).isEmpty()
        assertThat(offers(SafetyAnswer.KIDNEY, p = loss.copy(proteinG = 60))).isEmpty()
        assertThat(offers(SafetyAnswer.KIDNEY, p = loss.copy(proteinG = 80))).containsExactly(SafetyOffer.Protein(75))
    }

    @Test
    fun `A-11 question 6 none of these in MAINTENANCE with the goal below the weight - back to losing`() {
        assertThat(offers(p = maintenance, kg = 92.0)).containsExactly(SafetyOffer.BackToLoss)
        assertThat(offers(p = maintenance, kg = 80.0)).isEmpty() // at the goal: nothing to lose
        assertThat(offers(p = maintenance, kg = 79.0)).isEmpty()
        assertThat(offers(p = maintenance, kg = null)).isEmpty()
        // The trend decides, not one weigh-in: a light morning under the goal while the trend is above it.
        assertThat(
            SafetyCheck.offers(emptySet(), maintenance, 79.0, trendKg = 81.0),
        ).containsExactly(SafetyOffer.BackToLoss)
        assertThat(SafetyCheck.offers(emptySet(), maintenance, 81.0, trendKg = 79.5)).isEmpty()
        assertThat(offers(SafetyAnswer.KIDNEY, p = maintenance, kg = 92.0)).containsExactly(SafetyOffer.Protein(75))
    }

    @Test
    fun `apply - each change, nothing else moves`() {
        assertThat(SafetyCheck.apply(loss, listOf(SafetyOffer.ToMaintenance))).isEqualTo(maintenance)
        assertThat(SafetyCheck.apply(loss, listOf(SafetyOffer.CapPace(0.5, 1800))))
            .isEqualTo(loss.copy(paceKgPerWeek = 0.5, floorKcal = 1800))
        assertThat(SafetyCheck.apply(loss, listOf(SafetyOffer.Protein(75)))).isEqualTo(loss.copy(proteinG = 75))
        assertThat(SafetyCheck.apply(maintenance, listOf(SafetyOffer.BackToLoss))).isEqualTo(loss)
        assertThat(SafetyCheck.apply(loss, listOf(SafetyOffer.TalkToDoctor, SafetyOffer.ProfessionalSupport)))
            .isEqualTo(loss)
        assertThat(SafetyCheck.apply(loss, emptyList())).isEqualTo(loss)
    }

    @Test
    fun `F75_M1 apply - a combination in one go, maintenance wins over the pace offer`() {
        val all = listOf(SafetyOffer.ToMaintenance, SafetyOffer.CapPace(0.5, 1800), SafetyOffer.Protein(75))
        assertThat(SafetyCheck.apply(loss, all)).isEqualTo(maintenance.copy(proteinG = 75))
        assertThat(
            SafetyCheck.apply(loss, all.drop(1)),
        ).isEqualTo(loss.copy(paceKgPerWeek = 0.5, floorKcal = 1800, proteinG = 75))
    }

    @Test
    fun `apply never loosens - a pace offer cannot raise the pace or lower the floor, protein never rises`() {
        val strict = loss.copy(paceKgPerWeek = 0.25, floorKcal = 2000, proteinG = 60)
        assertThat(SafetyCheck.apply(strict, listOf(SafetyOffer.CapPace(0.5, 1800), SafetyOffer.Protein(75))))
            .isEqualTo(strict)
    }

    @Test
    fun `D-91 no offer pushes a target above maintenance or below the safe floor`() {
        val people = listOf(
            Triple(Sex.MALE, 92.0, 178.0),
            Triple(Sex.FEMALE, 58.0, 160.0),
            Triple(Sex.FEMALE, 50.0, 150.0), // floor ≥ maintenance (SC-L5)
            Triple(Sex.MALE, 140.0, 190.0),
        )
        val profiles = listOf(
            loss,
            loss.copy(paceKgPerWeek = 1.0, floorKcal = 1200),
            loss.copy(paceKgPerWeek = 0.25, floorKcal = 2000),
            maintenance,
        )
        var checked = 0
        val cases = people.flatMap { person ->
            ActivityLevel.entries.flatMap { a -> profiles.map { Triple(person, a, it) } }
        }
        for ((person, activity, p0) in cases) {
            val (sex, kg, cm) = person
            val p = p0.copy(goalWeightKg = kg - 10)
            for (mask in 0 until (1 shl SafetyAnswer.entries.size)) {
                checkOffers(sex, kg, cm, activity, p, mask)
                checked++
            }
        }
        assertThat(checked).isEqualTo(4 * 4 * 4 * 32)
    }

    /**
     * BUG-113 (fresh review R-2, S2 health safety): a manual target always wins in `DayTarget.kcal`, so „עבור/י לשמירה“
     * with a manual 1,400 left a deficit. The pregnancy offer also turns the manual target off (no deficit at all);
     * „בטל“ restores the whole profile (app test). The other offers never touch it.
     */
    @Test
    fun `BUG-113 R-2 pregnant - maintenance also turns a manual target off, other offers keep it`() {
        val manual = loss.copy(manualTargetKcal = 1400)
        assertThat(offers(SafetyAnswer.PREGNANT, p = manual)).containsExactly(SafetyOffer.ToMaintenance)
        assertThat(SafetyCheck.apply(manual, listOf(SafetyOffer.ToMaintenance))).isEqualTo(maintenance)
        val all = listOf(SafetyOffer.ToMaintenance, SafetyOffer.CapPace(0.5, 1800), SafetyOffer.Protein(75))
        assertThat(SafetyCheck.apply(manual, all)).isEqualTo(maintenance.copy(proteinG = 75))
        assertThat(SafetyCheck.apply(manual, all.drop(1)))
            .isEqualTo(manual.copy(paceKgPerWeek = 0.5, floorKcal = 1800, proteinG = 75))
    }

    /** BUG-114 (fresh review R-14, A-12 parity): an offer printed in a log or a crash report names no answer. */
    @Test
    fun `BUG-114 R-14 an offer's toString names no answer and no value`() {
        val offers = listOf(
            SafetyOffer.ToMaintenance,
            SafetyOffer.CapPace(0.5, 1800),
            SafetyOffer.Protein(75),
            SafetyOffer.BackToLoss,
            SafetyOffer.TalkToDoctor,
            SafetyOffer.ProfessionalSupport,
        )
        offers.forEach { o ->
            val text = o.toString() + listOf(o).toString()
            listOf("Maintenance", "Pace", "Protein", "Loss", "Doctor", "Support", "1800", "75", "0.5").forEach {
                assertWithMessage("$it in $text").that(text).doesNotContain(it)
            }
        }
        assertThat(SafetyOffer.Protein(75)).isEqualTo(SafetyOffer.Protein(75)) // equality is untouched
        assertThat(SafetyOffer.Protein(75)).isNotEqualTo(SafetyOffer.Protein(80))
    }

    @Test
    fun `A-12 toString never names an answer`() {
        SafetyAnswer.entries.forEach { assertThat(it.toString()).doesNotContain(it.name) }
        assertThat(SafetyAnswer.entries.map { it.toString() }.toSet()).hasSize(1)
    }

    private fun checkOffers(sex: Sex, kg: Double, cm: Double, activity: ActivityLevel, p: ProfileSnapshot, mask: Int) {
        val chosen = SafetyAnswer.entries.filterIndexed { i, _ -> mask and (1 shl i) != 0 }.toSet()
        val after = SafetyCheck.apply(p, SafetyCheck.offers(chosen, p, kg))
        val before = target(sex, kg, cm, activity, p)
        val now = target(sex, kg, cm, activity, after)
        val tdee = before.tdeeKcal
        val msg = "$sex $kg $activity ${p.mode} ${p.paceKgPerWeek} ${p.floorKcal} mask $mask"
        assertWithMessage("$msg: above maintenance").that(now.targetKcal).isAtMost(maxOf(tdee, p.floorKcal))
        if (after.mode == Mode.LOSS) assertWithMessage(msg).that(now.targetKcal).isAtMost(tdee)
        assertWithMessage("$msg: below the floor").that(now.targetKcal).isAtLeast(minOf(after.floorKcal, tdee))
        assertWithMessage("$msg: floor lowered").that(after.floorKcal).isAtLeast(p.floorKcal)
        assertWithMessage("$msg: pace raised").that(after.paceKgPerWeek).isAtMost(p.paceKgPerWeek)
        assertWithMessage("$msg: protein raised").that(after.proteinG).isAtMost(p.proteinG)
        // An answer never lowers the day's target (only "none" may go back to losing, A-11).
        if (chosen.isNotEmpty()) {
            assertWithMessage("$msg: target lowered").that(now.targetKcal).isAtLeast(before.targetKcal)
        }
    }

    private fun target(sex: Sex, kg: Double, cm: Double, activity: ActivityLevel, p: ProfileSnapshot) =
        TargetCalculator.compute(
            TargetInput(
                sex,
                age = 40,
                heightCm = cm,
                weightKg = kg,
                activity = activity,
                goalWeightKg = p.goalWeightKg,
                paceKgPerWeek = p.paceKgPerWeek,
                mode = p.mode,
                calorieFloorKcal = p.floorKcal,
            ),
        )
}
