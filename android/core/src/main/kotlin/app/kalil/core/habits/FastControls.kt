package app.kalil.core.habits

import app.kalil.core.model.FastingMode

/**
 * 003 T319 (U-D-18): the owner can start tonight's fast early or end a fast early from the Today card. The plan
 * still decides the usual times; a manual action only changes the current fast. Intermittent plans only (a cut-off
 * kitchen has no fast to start or end).
 */
object FastControls {
    private const val DAY = 24 * 60

    sealed interface Manual {
        /** A fast he started from Today [minutesAgo] minutes ago, before the eating window closed. */
        data class StartedEarly(val minutesAgo: Int) : Manual

        /** The current fast was ended early (End fast, or a meal inside it). */
        data object EndedEarly : Manual
    }

    enum class Button { START, END }

    fun state(plan: FastingPlan, minuteOfDay: Int, manual: Manual?): FastState {
        val planned = FastingStateMachine.state(plan, minuteOfDay)
        if (manual == null || plan.mode != FastingMode.INTERMITTENT) return planned
        val end = plan.windowEndMin ?: return planned
        return when {
            manual is Manual.StartedEarly ->
                FastState.Fasting(opensInMin = minutesUntilOpen(plan, minuteOfDay), fastedMin = manual.minutesAgo)
            planned is FastState.Fasting -> FastState.Eating(closesInMin = Math.floorMod(end - minuteOfDay, DAY))
            else -> planned
        }
    }

    /** Minutes from [minuteOfDay] to the next eating-window opening (always ahead, never 0). */
    fun minutesUntilOpen(plan: FastingPlan, minuteOfDay: Int): Int {
        val start = plan.windowStartMin ?: return 0
        return Math.floorMod(start - minuteOfDay - 1, DAY) + 1
    }

    fun button(state: FastState): Button? = when (state) {
        is FastState.Eating -> Button.START
        is FastState.Fasting -> Button.END
        else -> null
    }
}
