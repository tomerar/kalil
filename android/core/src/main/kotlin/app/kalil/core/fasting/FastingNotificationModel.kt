package app.kalil.core.fasting

import app.kalil.core.habits.FastState

/**
 * The ongoing fasting notification (002 US-D6 #1, T222): content from the fast state, and when to re-post —
 * at the next phase edge, otherwise at most every 15 minutes (the chronometer counts in between; no drain).
 */
object FastingNotificationModel {
    enum class Phase { FASTING, KITCHEN_CLOSED, EATING }

    data class Content(
        val phase: Phase,
        /** When the current phase ends (the countdown target, epoch ms). */
        val endsAt: Long,
        /** 0…1 of the current phase (fasts: time fasted / planned). */
        val progress: Float,
        val canEndFast: Boolean,
    )

    private const val MINUTE = 60_000L
    private const val MAX_INTERVAL = 15 * MINUTE

    /** null = no ongoing notification (no plan, or a cut-off day with the kitchen still open). */
    fun content(state: FastState, nowMillis: Long): Content? {
        val now = nowMillis - Math.floorMod(nowMillis, MINUTE) // whole minutes: the countdown ends on the minute
        return contentAt(state, now)
    }

    private fun contentAt(state: FastState, now: Long): Content? = when (state) {
        is FastState.Fasting -> {
            val planned = state.fastedMin + state.opensInMin
            Content(
                Phase.FASTING,
                now + state.opensInMin * MINUTE,
                if (planned <= 0) 1f else (state.fastedMin.toFloat() / planned).coerceIn(0f, 1f),
                canEndFast = true,
            )
        }
        is FastState.KitchenClosed -> Content(Phase.KITCHEN_CLOSED, now + state.opensInMin * MINUTE, 0f, false)
        is FastState.Eating -> Content(Phase.EATING, now + state.closesInMin * MINUTE, 0f, false)
        is FastState.Open, FastState.Off -> null
    }

    /** Only a fast has a progress bar to move: other phases wake only at their edge (no needless wake-ups). */
    fun nextUpdateAt(content: Content, now: Long): Long =
        if (content.phase == Phase.FASTING) minOf(content.endsAt, now + MAX_INTERVAL) else content.endsAt

    /** When the state changes next even without a notification (a cut-off kitchen closes), or null. */
    fun nextEdgeAt(state: FastState, nowMillis: Long): Long? {
        val now = nowMillis - Math.floorMod(nowMillis, MINUTE)
        return when (state) {
            is FastState.Fasting -> now + state.opensInMin * MINUTE
            is FastState.KitchenClosed -> now + state.opensInMin * MINUTE
            is FastState.Eating -> now + state.closesInMin * MINUTE
            is FastState.Open -> now + state.closesInMin * MINUTE
            FastState.Off -> null
        }
    }
}
