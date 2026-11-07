package app.kalil.core.habits

import app.kalil.core.model.MealSlot

/** A meal window in minutes since local midnight. */
data class WindowSpec(val slot: MealSlot, val startMin: Int, val endMin: Int)

/** Default meal windows (spec US4 scenario 1); the owner edits them in Settings. */
object DefaultSchedule {
    private const val H = 60

    val mealWindows: List<WindowSpec> = listOf(
        WindowSpec(MealSlot.BREAKFAST, 8 * H, 9 * H + 30),
        WindowSpec(MealSlot.LUNCH, 12 * H + 30, 14 * H),
        WindowSpec(MealSlot.SNACK, 16 * H + 30, 17 * H + 30),
        WindowSpec(MealSlot.DINNER, 19 * H, 20 * H + 30),
    )
}
