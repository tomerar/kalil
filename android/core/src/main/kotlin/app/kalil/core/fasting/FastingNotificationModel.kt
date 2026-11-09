package app.kalil.core.fasting

import app.kalil.core.habits.FastState

/**
 * The ongoing fasting notification (002 US-D6 #1, T222): content from the fast state, and when to re-post —
 * only at the next phase edge (SM-T-13: the system chronometer counts in between; no 15-minute wake-ups).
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

    /** SM-T-13: every phase wakes only at its edge; the chronometer counts down without re-posting. */
    fun nextUpdateAt(content: Content): Long = content.endsAt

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
