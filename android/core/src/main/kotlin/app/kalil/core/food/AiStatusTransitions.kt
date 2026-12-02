package app.kalil.core.food

import app.kalil.core.model.AiStatus

/**
 * The food entry's [AiStatus] machine (D-54, SM-F-15). Recognition left the app in 1.3 (D-52). 008 D-75: PENDING means
 * "a photo waiting for details" — a snap-now photo (or a ≤ 1.2 one); it is never swept any more and stays PENDING
 * until he gives the details (Claude's block, a rough size or manual entry → CONFIRMED). FAILED (≤ 1.2, swept by
 * 1.3–1.6) is the same job. Undo of a size chosen on a pending photo restores the earlier row (a snapshot, not a
 * transition back from CONFIRMED, G8-15).
 *
 * - NONE: a meal he entered himself — final.
 * - PENDING → CONFIRMED (details given), PROPOSED / FAILED (≤ 1.2 only).
 * - PROPOSED → CONFIRMED (review confirmed).
 * - FAILED → CONFIRMED (he entered it manually).
 * - CONFIRMED — final.
 *
 * Writing the same status again is always allowed (an idempotent save).
 */
object AiStatusTransitions {
    private val legal: Map<AiStatus, Set<AiStatus>> =
        mapOf(
            AiStatus.NONE to emptySet(),
            AiStatus.PENDING to setOf(AiStatus.PROPOSED, AiStatus.FAILED, AiStatus.CONFIRMED),
            AiStatus.PROPOSED to setOf(AiStatus.CONFIRMED),
            AiStatus.FAILED to setOf(AiStatus.CONFIRMED),
            AiStatus.CONFIRMED to emptySet(),
        )

    fun canMove(from: AiStatus, to: AiStatus): Boolean = from == to || to in legal.getValue(from)

    /** Nothing moves it any more. */
    fun isFinal(status: AiStatus): Boolean = legal.getValue(status).isEmpty()
}
