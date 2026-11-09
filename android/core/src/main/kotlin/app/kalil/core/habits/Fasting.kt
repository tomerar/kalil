package app.kalil.core.habits

import app.kalil.core.model.FastingMode

/**
 * The owner's fasting / cut-off plan (US4, FR-033…FR-035). Minutes of day; an eating window may
 * cross midnight. [dayStartMin] is the logical-day start (04:00): a cut-off kitchen reopens then.
 */
data class FastingPlan(
    val mode: FastingMode,
    val windowStartMin: Int? = null,
    val windowEndMin: Int? = null,
    val cutoffMin: Int? = null,
    val dayStartMin: Int = DEFAULT_DAY_START,
) {
    companion object {
        const val DEFAULT_DAY_START = 4 * 60
        private const val DAY = 24 * 60
        private const val HOUR = 60
        private val PRESETS = mapOf("14:10" to 10, "16:8" to 8, "18:6" to 6)

        /** "16:8" etc.: an eating window of N hours starting at [startMin]; null for an unknown preset. */
        fun preset(name: String, startMin: Int): FastingPlan? = PRESETS[name]?.let { hours ->
            FastingPlan(
                FastingMode.INTERMITTENT,
                windowStartMin = startMin,
                windowEndMin =
                    (startMin + hours * HOUR) % DAY,
            )
        }
    }
}

sealed interface FastState {
    data object Off : FastState

    /** Intermittent: inside the eating window. */
    data class Eating(val closesInMin: Int) : FastState

    /** Intermittent: fasting since the window closed. */
    data class Fasting(val opensInMin: Int, val fastedMin: Int) : FastState

    /** Cut-off: eating allowed until the cut-off. */
    data class Open(val closesInMin: Int) : FastState

    /** Cut-off: after the cut-off until the next logical day. */
    data class KitchenClosed(val opensInMin: Int) : FastState
}

enum class ReminderKind { WINDOW_OPENS, WINDOW_CLOSES_SOON, CUTOFF_SOON }

data class Reminder(val minuteOfDay: Int, val kind: ReminderKind)

data class PlannedFast(val startMin: Int, val endMin: Int) {
    val plannedHours: Double get() = Math.floorMod(endMin - startMin, DAY) / HOUR.toDouble()

    private companion object {
        const val DAY = 24 * 60
        const val HOUR = 60
    }
}

enum class FastOutcome { COMPLETED, BROKEN_EARLY }

/** Deterministic fasting/cut-off state (US4 #4–#6). Breaking a fast early is just recorded, never judged. */
object FastingStateMachine {
    private const val DAY = 24 * 60
    private const val HEADS_UP_MIN = 30
    private const val COMPLETE_GRACE_MIN = 10

    fun state(plan: FastingPlan, minuteOfDay: Int): FastState = when (plan.mode) {
        FastingMode.OFF -> FastState.Off
        FastingMode.INTERMITTENT -> {
            val start = plan.windowStartMin ?: return FastState.Off
            val end = plan.windowEndMin ?: return FastState.Off
            if (inWindow(start, end, minuteOfDay)) {
                FastState.Eating(closesInMin = Math.floorMod(end - minuteOfDay, DAY))
            } else {
                FastState.Fasting(
                    opensInMin = Math.floorMod(start - minuteOfDay, DAY),
                    fastedMin = Math.floorMod(
                        minuteOfDay - end,
                        DAY,
                    ),
                )
            }
        }
        FastingMode.CUTOFF -> {
            val cutoff = plan.cutoffMin ?: return FastState.Off
            // A cut-off at the day start would close the kitchen all day → treated as no cut-off.
            if (cutoff == plan.dayStartMin) return FastState.Off
            if (inWindow(plan.dayStartMin, cutoff, minuteOfDay)) {
                FastState.Open(closesInMin = Math.floorMod(cutoff - minuteOfDay, DAY))
            } else {
                FastState.KitchenClosed(opensInMin = Math.floorMod(plan.dayStartMin - minuteOfDay, DAY))
            }
        }
    }

    /** Logging food now would break the fast / pass the cut-off → ask first ("Break the fast now?"). */
    fun insideFast(plan: FastingPlan, minuteOfDay: Int): Boolean =
        state(plan, minuteOfDay).let { it is FastState.Fasting || it is FastState.KitchenClosed }

    /**
     * CR2-08: a heads-up that comes late (his "Later") must still be true — "closes soon" / "cut-off soon" only
     * before the window closed (CR3-05: and within the [HEADS_UP_MIN] lead time of [kind]'s close), "opens" only
     * while it is still open. False = skip it.
     */
    fun snoozedHeadsUpStillTrue(plan: FastingPlan, minuteOfDay: Int, kind: ReminderKind? = null): Boolean {
        if (plan.mode == FastingMode.OFF || insideFast(plan, minuteOfDay)) return false
        if (kind == null || kind == ReminderKind.WINDOW_OPENS) return true
        // CR3-05: "closes soon" only within its lead time — a Later pushed past quiet hours to the next morning
        // would otherwise say "closes soon" hours early.
        val closesIn = when (val s = state(plan, minuteOfDay)) {
            is FastState.Eating -> s.closesInMin
            is FastState.Open -> s.closesInMin
            else -> return false
        }
        return closesIn in 1..HEADS_UP_MIN
    }

    fun reminders(plan: FastingPlan): List<Reminder> = when (plan.mode) {
        FastingMode.OFF -> emptyList()
        FastingMode.CUTOFF -> listOfNotNull(
            plan.cutoffMin?.let {
                Reminder(Math.floorMod(it - HEADS_UP_MIN, DAY), ReminderKind.CUTOFF_SOON)
            },
        )
        FastingMode.INTERMITTENT -> {
            val start = plan.windowStartMin
            val end = plan.windowEndMin
            if (start == null || end == null) {
                emptyList()
            } else {
                listOf(
                    Reminder(start, ReminderKind.WINDOW_OPENS),
                    Reminder(Math.floorMod(end - HEADS_UP_MIN, DAY), ReminderKind.WINDOW_CLOSES_SOON),
                )
            }
        }
    }

    /** The fast runs from the end of the eating window to the start of the next one. */
    fun plannedFast(plan: FastingPlan): PlannedFast = PlannedFast(plan.windowEndMin ?: 0, plan.windowStartMin ?: 0)

    fun outcome(plannedMin: Int, actualMin: Int): FastOutcome =
        if (actualMin >= plannedMin - COMPLETE_GRACE_MIN) FastOutcome.COMPLETED else FastOutcome.BROKEN_EARLY

    private fun inWindow(start: Int, end: Int, m: Int): Boolean = if (start <=
        end
    ) {
        m in start until end
    } else {
        m >= start || m < end
    }
}

/** FR-035: fasting and cut-off never push the day under the calorie floor — warn, don't enforce. */
object FloorSafety {
    private const val MIN_WINDOW_MIN = 4 * 60
    private const val MINUTES_PER_DAY = 24 * 60

    /**
     * Today's eating time is over: after the cut-off, or after the eating window closed earlier in
     * this logical day. Before the window opens in the morning it is not over yet.
     */
    fun eatingTimeOver(plan: FastingPlan, minuteOfDay: Int): Boolean =
        when (val state = FastingStateMachine.state(plan, minuteOfDay)) {
            is FastState.KitchenClosed -> true
            is FastState.Fasting -> state.fastedMin <= Math.floorMod(minuteOfDay - plan.dayStartMin, MINUTES_PER_DAY)
            else -> false
        }

    /** Eating time is over but the floor isn't reached → the restriction lifts for today. */
    fun liftToday(eatenKcal: Int, floorKcal: Int, eatingTimeOver: Boolean): Boolean =
        eatingTimeOver && eatenKcal < floorKcal

    /** A window this short makes the floor hard to reach in a healthy way → warn when chosen. */
    fun windowTooShort(plan: FastingPlan): Boolean {
        val start = plan.windowStartMin ?: return false
        val end = plan.windowEndMin ?: return false
        return plan.mode == FastingMode.INTERMITTENT && Math.floorMod(end - start, MINUTES_PER_DAY) < MIN_WINDOW_MIN
    }
}
