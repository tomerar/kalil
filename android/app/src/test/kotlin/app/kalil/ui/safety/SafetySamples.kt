package app.kalil.ui.safety

import app.kalil.core.target.Mode
import app.kalil.core.target.ProfileSnapshot
import app.kalil.core.target.SafetyAnswer
import app.kalil.core.target.SafetyOffer

/** 013 T647: the check's three screens for goldens and UI tests (test data only — never stored anywhere). */
object SafetySamples {
    private val profile = ProfileSnapshot(Mode.LOSS, 0.75, 1500, 140, 80.0)

    val question = SafetyUiState(answers = setOf(SafetyAnswer.BREASTFEEDING, SafetyAnswer.KIDNEY))

    /** Every answer, so the golden shows every explanation; two offers ticked → before → after. */
    val result = SafetyUiState(
        stage = SafetyStage.RESULT,
        answers = SafetyAnswer.entries.toSet(),
        offers = listOf(
            SafetyOffer.ToMaintenance,
            SafetyOffer.CapPace(0.5, 1800),
            SafetyOffer.ProfessionalSupport,
            SafetyOffer.TalkToDoctor,
            SafetyOffer.Protein(75),
        ),
        accepted = setOf(SafetyOffer.CapPace(0.5, 1800), SafetyOffer.Protein(75)),
        before = profile,
    )

    val applied = result.copy(stage = SafetyStage.APPLIED)

    /** A-11: „none of these“ while in maintenance. */
    val backToLoss = SafetyUiState(
        stage = SafetyStage.RESULT,
        offers = listOf(SafetyOffer.BackToLoss),
        before = profile.copy(mode = Mode.MAINTENANCE),
    )
}
