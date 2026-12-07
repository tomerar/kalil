package app.kalil.core.target

import kotlin.math.roundToInt

/**
 * 013 FR-C03: the answers to „האם משהו מאלה נכון לגבייך?“. In memory only — never stored, logged or sent (SC-C4).
 * [toString] names no answer (A-12), so a log line or a crash report built from state can't give one away.
 */
enum class SafetyAnswer {
    PREGNANT,
    BREASTFEEDING,
    EATING_DISORDER,
    LOW_SUGAR_MEDICINE,
    KIDNEY,
    ;

    override fun toString(): String = HIDDEN

    private companion object {
        const val HIDDEN = "SafetyAnswer(hidden)"
    }
}

/** The part of the profile the safety offers read and change (plan §4). */
data class ProfileSnapshot(
    val mode: Mode,
    val paceKgPerWeek: Double,
    val floorKcal: Int,
    val proteinG: Int,
    val goalWeightKg: Double,
    /** R-2: his own target (null = Kalil's). A manual target always wins in [DayTarget.kcal]. */
    val manualTargetKcal: Int? = null,
)

/**
 * What the check offers. A [Change] is applied only when he accepts it (D-102: offers, never enforced). R-14 (A-12
 * parity): every offer's [toString] is the same hidden text — an offer names its answer, so a log line or a crash
 * report built from one must not.
 */
sealed interface SafetyOffer {
    sealed interface Change : SafetyOffer

    /** Pregnancy: no deficit — „שמירה“ (R-2: a manual target is turned off too). */
    data object ToMaintenance : Change {
        override fun toString(): String = OFFER_HIDDEN
    }

    /** Breastfeeding: the pace at most [paceKgPerWeek], the floor at least [floorKcal] (question #2). */
    data class CapPace(val paceKgPerWeek: Double, val floorKcal: Int) : Change {
        override fun toString(): String = OFFER_HIDDEN
    }

    /** Kidney disease: protein [grams] a day (0.8 g per kg of the current weight, KDIGO). */
    data class Protein(val grams: Int) : Change {
        override fun toString(): String = OFFER_HIDDEN
    }

    /** A-11: „חזרה לירידה במשקל“ — the way back from the pregnancy offer ("none of these" while in maintenance). */
    data object BackToLoss : Change {
        override fun toString(): String = OFFER_HIDDEN
    }

    /** Insulin or a low-sugar medicine: talk to the doctor first. No number changes. */
    data object TalkToDoctor : SafetyOffer {
        override fun toString(): String = OFFER_HIDDEN
    }

    /** An eating disorder: support from a professional; he may go on. No number changes. */
    data object ProfessionalSupport : SafetyOffer {
        override fun toString(): String = OFFER_HIDDEN
    }
}

private const val OFFER_HIDDEN = "SafetyOffer(hidden)"

/**
 * 013 FR-C03 (D-102, D-91): which offers fit his answers and his profile. A setting that is already as strict or
 * stricter is never offered; every offer keeps the target between the safe floor and maintenance (the [SafeTarget]
 * rule still decides the number). Pure: nothing here is stored.
 */
object SafetyCheck {
    const val BF_MAX_PACE = 0.5
    const val BF_MIN_FLOOR = 1800
    const val KIDNEY_PROTEIN_G_PER_KG = 0.8
    private const val PROTEIN_ROUNDING = 5

    fun kidneyProteinG(currentWeightKg: Double): Int =
        (currentWeightKg * KIDNEY_PROTEIN_G_PER_KG / PROTEIN_ROUNDING).roundToInt() * PROTEIN_ROUNDING

    /**
     * In question order. [currentWeightKg] = the latest weigh-in (null = none yet), for the kidney protein;
     * [trendKg] = the weight trend, for „חזרה לירידה במשקל“ (A-11: only while the goal is below the trend).
     */
    fun offers(
        answers: Set<SafetyAnswer>,
        profile: ProfileSnapshot,
        currentWeightKg: Double?,
        trendKg: Double? = currentWeightKg,
    ): List<SafetyOffer> =
        buildList {
            val loss = profile.mode == Mode.LOSS
            if (SafetyAnswer.PREGNANT in answers && loss) add(SafetyOffer.ToMaintenance)
            // In maintenance there is no deficit, and a higher floor would lift the target above maintenance.
            if (SafetyAnswer.BREASTFEEDING in answers && loss) capPace(profile)?.let(::add)
            if (SafetyAnswer.EATING_DISORDER in answers) add(SafetyOffer.ProfessionalSupport)
            if (SafetyAnswer.LOW_SUGAR_MEDICINE in answers) add(SafetyOffer.TalkToDoctor)
            if (SafetyAnswer.KIDNEY in answers) protein(profile, currentWeightKg)?.let(::add)
            val aboveGoal = trendKg != null && profile.goalWeightKg < trendKg
            if (answers.isEmpty() && !loss && aboveGoal) add(SafetyOffer.BackToLoss)
        }

    /** Breastfeeding: pace ≤ [BF_MAX_PACE] and floor ≥ [BF_MIN_FLOOR]; null when both are already that strict. */
    private fun capPace(profile: ProfileSnapshot): SafetyOffer.CapPace? {
        val cap = SafetyOffer.CapPace(minOf(profile.paceKgPerWeek, BF_MAX_PACE), maxOf(profile.floorKcal, BF_MIN_FLOOR))
        return cap.takeIf { it.paceKgPerWeek != profile.paceKgPerWeek || it.floorKcal != profile.floorKcal }
    }

    /** Kidney disease: 0.8 g per kg of the current weight; null without a weigh-in or when protein is already lower. */
    private fun protein(profile: ProfileSnapshot, currentWeightKg: Double?): SafetyOffer.Protein? =
        currentWeightKg?.let { kidneyProteinG(it) }?.takeIf { it < profile.proteinG }?.let { SafetyOffer.Protein(it) }

    /**
     * The profile after the accepted offers, in one go (F75 M1). Maintenance wins over the pace offer (no deficit at
     * all is stricter); each change only ever tightens its own value, so a stale offer can't loosen anything.
     */
    fun apply(profile: ProfileSnapshot, accepted: Collection<SafetyOffer>): ProfileSnapshot {
        var p = profile
        val toMaintenance = SafetyOffer.ToMaintenance in accepted
        accepted.forEach { offer ->
            p = when (offer) {
                // R-2: a manual target always wins, so maintenance turns it off too — otherwise it stays a deficit.
                SafetyOffer.ToMaintenance -> p.copy(mode = Mode.MAINTENANCE, manualTargetKcal = null)
                is SafetyOffer.CapPace -> if (toMaintenance) {
                    p
                } else {
                    p.copy(
                        paceKgPerWeek = minOf(p.paceKgPerWeek, offer.paceKgPerWeek),
                        floorKcal = maxOf(p.floorKcal, offer.floorKcal),
                    )
                }
                is SafetyOffer.Protein -> p.copy(proteinG = minOf(p.proteinG, offer.grams))
                SafetyOffer.BackToLoss -> if (toMaintenance) p else p.copy(mode = Mode.LOSS)
                SafetyOffer.TalkToDoctor, SafetyOffer.ProfessionalSupport -> p
            }
        }
        return p
    }
}
