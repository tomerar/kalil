package app.kalil.ui.today

import app.kalil.core.habits.FastState
import app.kalil.core.layout.TodayLayout
import app.kalil.core.layout.TodayLayoutPolicy
import app.kalil.core.layout.TodayState
import app.kalil.core.today.NextAction
import app.kalil.core.today.SlotState
import app.kalil.ui.movement.MovementUi

/** What the policy needs from Today's state (002 US-D3, life modes FR-D09). */
fun todayLayoutOf(state: TodayUiState, movement: MovementUi, minuteOfDay: Int, fontScale: Float): TodayLayout {
    val fasting = state.fasting is FastState.Fasting || state.fasting is FastState.KitchenClosed
    // An open, empty meal window — unless NextActionCard already asks for that very meal.
    val asked = (state.nextAction as? NextAction.SnapMeal)?.slot
    val open = state.meals.firstOrNull {
        it.state == SlotState.NOW && it.entries.isEmpty()
    }?.slot?.takeIf { it != asked }
    val sum = movement.summary
    val microDue = movement.microTarget > 0 &&
        (sum?.microDone ?: 0) < movement.microTarget &&
        minuteOfDay in MICRO_FROM until MICRO_UNTIL
    return TodayLayoutPolicy.layout(
        TodayState(
            minuteOfDay = minuteOfDay,
            fastActive = fasting,
            openMealWindow = open,
            workoutPlanned = sum?.plannedToday != null,
            workoutDone = sum?.doneToday == true,
            microDue = microDue,
            // DR-28: an unread Claude note — unless NextActionCard already shows that very NUDGE.
            claudeNote = state.claudeNote != null &&
                (state.nextAction as? NextAction.ClaudeNudge)?.messageId != state.claudeNote.id,
            allDone = state.dayComplete,
            lifeMode = state.lifeMode,
            fontScale = fontScale,
        ),
    )
}

private const val MICRO_FROM = 10 * 60
private const val MICRO_UNTIL = 19 * 60
