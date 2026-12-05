package app.kalil.core.journal

import app.kalil.core.model.MealSlot
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * FR-H02, ux §2.2: the one-line summaries of the home area cards, from plain inputs (the app formats and isolates the
 * numbers, P7). The target and trend come from their own `:core` owners (A-25); nothing here recomputes them.
 */
object AreaSummaries {
    /** One meal on the Food card: [kcal] null = „—“ (its time has passed with nothing logged). */
    data class MealPart(val slot: MealSlot, val kcal: Int?)

    /**
     * The Food line: logged meals in [order] with their kcal, plus „—“ for a meal in [passed] with nothing logged;
     * meals still ahead with nothing logged are left out. Empty = „עוד לא נרשם“.
     */
    fun food(logged: Map<MealSlot, Int>, order: List<MealSlot>, passed: Set<MealSlot>): List<MealPart> = order
        .mapNotNull { slot ->
            when {
                logged.containsKey(slot) -> MealPart(slot, logged.getValue(slot))
                slot in passed -> MealPart(slot, null)
                else -> null
            }
        }

    /** Water „1.2 מתוך 2.5 ל׳“: liters with one decimal, rounded half up. */
    fun liters(ml: Int): String = BigDecimal(ml.coerceAtLeast(0)).divide(BigDecimal(LITER), 1, RoundingMode.HALF_UP)
        .toPlainString()

    /** Weight „‎−0.4 השבוע“: the trend change over the week, one decimal; null when either end is unknown. */
    fun weekChange(trendNow: Double?, trendWeekAgo: Double?): Double? {
        if (trendNow == null || trendWeekAgo == null) return null
        return BigDecimal(trendNow - trendWeekAgo).setScale(1, RoundingMode.HALF_UP).toDouble()
    }

    private const val LITER = 1000
}
