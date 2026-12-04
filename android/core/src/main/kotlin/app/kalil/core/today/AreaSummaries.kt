package app.kalil.core.today

import app.kalil.core.model.MealSlot
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToInt

/**
 * 011 T611 (FR-H02, ux §2.2): the facts behind home's area cards — a card summarizes, it never lists or edits. The
 * target is never computed here (A-25: the hero takes it from `CurrentTarget`).
 */
object AreaSummaries {
    data class Meal(val slot: MealSlot, val state: SlotState, val kcal: Double)

    /** One part of the Food line: „בוקר 410“, or „צהריים —“ ([kcal] null) for a meal whose time has passed. */
    data class FoodPart(val slot: MealSlot, val kcal: Int?)

    fun food(meals: List<Meal>): List<FoodPart> = meals.mapNotNull { m ->
        when (m.state) {
            SlotState.LOGGED -> FoodPart(m.slot, m.kcal.roundToInt())
            SlotState.MISSED -> FoodPart(m.slot, null)
            SlotState.NOW, SlotState.UPCOMING -> null
        }
    }

    /** "1.3" — litres with at most one decimal (half up), no trailing ".0". */
    fun litres(ml: Int): String =
        BigDecimal(ml).divide(BigDecimal(ML_PER_LITRE)).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros()
            .toPlainString()

    /** The week's change: the last weigh-in minus the first (null with fewer than two). */
    fun weekChange(week: List<Double?>): Double? {
        val known = week.filterNotNull()
        return if (known.size < 2) null else known.last() - known.first()
    }

    private const val ML_PER_LITRE = 1000
}
