package app.kalil.core.fasting

import app.kalil.core.habits.FastState
import app.kalil.core.habits.FastingPlan
import app.kalil.core.habits.FastingStateMachine
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode

/**
 * The fasting summary Claude reads in a day file (DR-01, contracts/data-repo-layout.md › Day file).
 * `window` is the eating window "HH:mm-HH:mm" (a cut-off: from the logical-day start to the cut-off).
 * `status` is today's live phase (EATING, FASTING, OPEN, KITCHEN_CLOSED); on a past day, how the fast
 * that started that day went (ACTIVE, COMPLETED, BROKEN_EARLY) or NONE.
 */
object FastingDay {
    data class Summary(val mode: String, val window: String, val status: String)

    const val NONE = "NONE"
    private const val HOUR = 60

    /** null = no fasting plan (mode OFF or an incomplete plan). */
    fun of(plan: FastingPlan, isToday: Boolean, minuteOfDay: Int, pastFast: FastStatus?): Summary? {
        val window = window(plan) ?: return null
        val status = if (isToday) live(FastingStateMachine.state(plan, minuteOfDay)) else pastFast?.name ?: NONE
        return status?.let { Summary(plan.mode.name, window, it) }
    }

    /** The eating window "HH:mm-HH:mm", or null without a complete plan. */
    fun window(plan: FastingPlan): String? = when (plan.mode) {
        FastingMode.OFF -> null
        FastingMode.INTERMITTENT -> {
            val start = plan.windowStartMin
            val end = plan.windowEndMin
            if (start == null || end == null) null else "${hhmm(start)}-${hhmm(end)}"
        }
        FastingMode.CUTOFF -> plan.cutoffMin?.let { "${hhmm(plan.dayStartMin)}-${hhmm(it)}" }
    }

    private fun live(state: FastState): String? = when (state) {
        is FastState.Eating -> "EATING"
        is FastState.Fasting -> "FASTING"
        is FastState.Open -> "OPEN"
        is FastState.KitchenClosed -> "KITCHEN_CLOSED"
        FastState.Off -> null
    }

    private fun hhmm(min: Int) = "%02d:%02d".format(java.util.Locale.ROOT, min / HOUR, min % HOUR)
}
