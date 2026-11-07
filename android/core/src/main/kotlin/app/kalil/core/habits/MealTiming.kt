package app.kalil.core.habits

import app.kalil.core.model.MealSlot

/** Which meal a log belongs to, from the time of day (auto slot on Add Food; off-schedule, FR-030). */
object MealTiming {
    data class Result(val slot: MealSlot, val offSchedule: Boolean)

    /** Inside a window → that slot. Outside all windows → SNACK and off-schedule (check-in, US4). */
    fun classify(windows: List<WindowSpec>, minuteOfDay: Int): Result {
        if (windows.isEmpty()) return Result(MealSlot.SNACK, offSchedule = false)
        val inside = windows.firstOrNull { minuteOfDay in it.startMin..it.endMin }
        return if (inside !=
            null
        ) {
            Result(inside.slot, offSchedule = false)
        } else {
            Result(MealSlot.SNACK, offSchedule = true)
        }
    }
}
