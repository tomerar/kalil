package app.kalil.core.today

import app.kalil.core.habits.WindowSpec
import app.kalil.core.model.MealSlot

/** Calories for the day. Over target is reported as a positive overage, never as "negative left". */
data class Energy(val targetKcal: Int, val eatenKcal: Int, val remainingKcal: Int, val overKcal: Int) {
    /** Ring fill; > 1 means over target (drawn in the darker shade of the same color, never red). */
    val progress: Float get() = if (targetKcal > 0) eatenKcal.toFloat() / targetKcal else 0f
}

enum class SlotState { LOGGED, NOW, MISSED, UPCOMING }

/** The single most important suggestion on Today (ux-flows §2.3). Habit sources join in later releases. */
sealed interface NextAction {
    data object SnapFirstMeal : NextAction

    data class SnapMeal(val slot: MealSlot) : NextAction

    data class LogMissed(val slot: MealSlot) : NextAction

    /** 2 quiet days: "Sick, travelling or taking a break?" (002 US-D8 #1). */
    data object SuggestLifeMode : NextAction

    data object None : NextAction
}

/** Deterministic Today rules (Constitution II). */
object TodayRules {
    private const val CRAVING_FROM = 14 * 60
    private const val CRAVING_UNTIL = 4 * 60

    fun energy(targetKcal: Int, eatenKcal: Int) = Energy(
        targetKcal = targetKcal,
        eatenKcal = eatenKcal,
        remainingKcal = (targetKcal - eatenKcal).coerceAtLeast(0),
        overKcal = (eatenKcal - targetKcal).coerceAtLeast(0),
    )

    fun slotState(window: WindowSpec, nowMin: Int, hasEntries: Boolean): SlotState = when {
        hasEntries -> SlotState.LOGGED
        nowMin > window.endMin -> SlotState.MISSED
        nowMin >= window.startMin -> SlotState.NOW
        else -> SlotState.UPCOMING
    }

    /** Priority: first meal of an empty day → open window without food → latest missed window. */
    fun nextAction(
        windows: List<WindowSpec>,
        loggedSlots: Set<MealSlot>,
        nowMin: Int,
        anyEntryToday: Boolean,
        suggestLifeMode: Boolean = false,
        /** false in a life mode (FR-D09): no meal asks, the card stays calm. */
        mealNudges: Boolean = true,
    ): NextAction {
        val states = windows.sortedBy { it.startMin }.map { it to slotState(it, nowMin, it.slot in loggedSlots) }
        val now = states.firstOrNull { it.second == SlotState.NOW }?.first?.slot
        val missed = states.lastOrNull { it.second == SlotState.MISSED }?.first?.slot
        return when {
            !mealNudges -> NextAction.None
            !anyEntryToday && suggestLifeMode -> NextAction.SuggestLifeMode
            !anyEntryToday -> NextAction.SnapFirstMeal
            now != null -> NextAction.SnapMeal(now)
            missed != null -> NextAction.LogMissed(missed)
            else -> NextAction.None
        }
    }

    /**
     * 003 T319 (U-D-09): "Craving something?" on Today from 14:00 until the logical day ends (04:00) — when
     * snacking actually happens; mornings stay quiet.
     */
    fun cravingChip(minuteOfDay: Int): Boolean = minuteOfDay >= CRAVING_FROM || minuteOfDay < CRAVING_UNTIL

    /** 0..1 fraction for bars; the exact number is always shown next to it. */
    fun fraction(value: Double, goal: Int): Float = if (goal <= 0) 0f else (value / goal).toFloat().coerceIn(0f, 1f)
}
