package app.kalil.core.messages

import app.kalil.core.model.MessageState

/**
 * The life of one Claude message (D-54, SM-D-19, G24, B12). Stored values stay [MessageState] by name.
 *
 * NEW → NOTIFIED → READ → ACCEPTED / DISMISSED; NEW → READ when seen in the feed first; any open state → EXPIRED.
 * - An edited accept is ACCEPTED plus `acceptedEdited: true` in proposedChangeJson — no new state.
 * - STALE is derived ([isStale]), never stored.
 * - The sweep writes EXPIRED for an open message past its own expiresAt, or stale 24 h after deliverAt
 *   ([shouldExpire]).
 * - A missing row is [Gone]: nothing is written for it.
 */
sealed interface MessageLifecycle {
    /** No row (hard-deleted or never imported): nothing to show, nothing to write. */
    data object Gone : MessageLifecycle

    /** NEW, NOTIFIED or READ; [stale] = a proposal whose meal changed after Claude looked. */
    data class Open(val state: MessageState, val stale: Boolean) : MessageLifecycle

    data class Accepted(val edited: Boolean) : MessageLifecycle

    data object Dismissed : MessageLifecycle

    data object Expired : MessageLifecycle

    /** What the lifecycle needs from a stored row. */
    data class Row(
        val state: MessageState,
        val deliverAt: Long,
        val expiresAt: Long? = null,
        val acceptedEdited: Boolean = false,
        /** The message proposes a change to a food entry. */
        val proposesForEntry: Boolean = false,
        /** That entry changed after Claude looked (`CorrectionStaleness.isStale`). */
        val mealChanged: Boolean = false,
    )

    companion object {
        /** A stale proposal is closed this long after deliverAt (G24). */
        const val STALE_TTL_MS = 24 * 60 * 60_000L

        /** JSON key inside proposedChangeJson marking an accept the owner edited first (G24). */
        const val ACCEPTED_EDITED = "acceptedEdited"

        private val OPEN = setOf(MessageState.NEW, MessageState.NOTIFIED, MessageState.READ)
        private val CLOSE = setOf(MessageState.ACCEPTED, MessageState.DISMISSED, MessageState.EXPIRED)

        private val legal: Map<MessageState, Set<MessageState>> =
            mapOf(
                MessageState.NEW to CLOSE + MessageState.NOTIFIED + MessageState.READ,
                MessageState.NOTIFIED to CLOSE + MessageState.READ,
                MessageState.READ to CLOSE,
                MessageState.ACCEPTED to emptySet(),
                MessageState.DISMISSED to emptySet(),
                MessageState.EXPIRED to emptySet(),
            )

        fun isOpen(state: MessageState): Boolean = state in OPEN

        /** Writing the same state again is a no-op and allowed; closed states are final. */
        fun canMove(from: MessageState, to: MessageState): Boolean = from == to || to in legal.getValue(from)

        /** B12: STALE = open, a proposal for an entry, and that entry changed after Claude looked. */
        fun isStale(row: Row): Boolean = isOpen(row.state) && row.proposesForEntry && row.mealChanged

        /** The sweep (daily checks, app open): past its own expiresAt, or stale 24 h after deliverAt (G24). */
        fun shouldExpire(row: Row, now: Long): Boolean {
            if (!isOpen(row.state)) return false
            val ownExpiry = row.expiresAt != null && row.expiresAt <= now
            return ownExpiry || (isStale(row) && now >= row.deliverAt + STALE_TTL_MS)
        }

        /** The lifecycle of a row, or [Gone] when there is none. */
        fun of(row: Row?): MessageLifecycle = when (row?.state) {
            null -> Gone
            MessageState.ACCEPTED -> Accepted(row.acceptedEdited)
            MessageState.DISMISSED -> Dismissed
            MessageState.EXPIRED -> Expired
            MessageState.NEW, MessageState.NOTIFIED, MessageState.READ -> Open(row.state, isStale(row))
        }
    }
}
