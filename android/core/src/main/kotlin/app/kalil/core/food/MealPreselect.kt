package app.kalil.core.food

import app.kalil.core.model.MealSlot

/**
 * 007 T521 (FR-M22, A-11, A-26): the one meal picker's rules. It opens on the meal of the "+" he tapped, else the meal
 * window of now (on today); outside the windows, or on an earlier day with no meal given, on „אחר“ (the 1.5.0 "by the
 * time" result, now visible). The resolved meal is always explicit — there is no "by the time" chip.
 */
object MealPreselect {
    /** A-26: the 1.5.0 time order (U-D-14). */
    val CHIPS: List<MealSlot> = listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER)

    fun of(given: MealSlot?, today: Boolean, clock: MealSlot): MealSlot = given ?: if (today) clock else MealSlot.OTHER

    /** The fifth chip „אחר“ shows only when it is the meal (preselected, or the logged meal's own). */
    fun showsOther(selected: MealSlot?): Boolean = selected == MealSlot.OTHER
}
