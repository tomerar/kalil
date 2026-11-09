package app.kalil.core.food

import app.kalil.core.model.AiStatus

/**
 * The food entry's [AiStatus] machine (D-54, SM-F-15). Recognition left the app in 1.3 (D-52), so PENDING only
 * arrives from an old (≤ 1.2) install or backup and is swept to FAILED ("enter manually").
 *
 * - NONE: a meal he entered himself — final.
 * - PENDING → PROPOSED (analysis came back), FAILED (sweep), CONFIRMED (he entered it himself).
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

    /** The startup and after-restore sweep (SM-F-15): nothing analyses PENDING any more → FAILED; else unchanged. */
    fun sweep(status: AiStatus): AiStatus = if (status == AiStatus.PENDING) AiStatus.FAILED else status
}
