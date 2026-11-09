package app.kalil.core.food

/** Hidden oil/butter/sauce answer on the review screen (FR-004, D-09). */
enum class HiddenFat(val tablespoons: Double) {
    NONE(0.0),
    TEASPOON(1.0 / 3.0),
    TABLESPOON(1.0),
    TWO_TABLESPOONS(2.0),
}

/** The unit an item's amount is typed in (T401, US-L1): grams, portions or pieces. */
enum class AmountUnit { GRAM, PORTION, PIECE }

/**
 * An item's values at one amount (T401). [grams] and [qty] (portions or pieces) may both be known — then the grams of
 * one portion follow from them — or either may be unknown.
 */
data class Portion(
    val grams: Double?,
    val qty: Double?,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
)

/** Deterministic portion math for the review screen and the edit sheet (FR-L01). */
@Suppress("TooManyFunctions") // one home for all amount math (B11: PortionMath is extended, not duplicated)
object PortionMath {
    /** One tablespoon of oil ≈ 13.5 g fat ≈ 120 kcal. */
    const val OIL_TBSP_GRAMS = 13.5
    const val OIL_TBSP_KCAL = 120.0

    /** Scales kcal and macros linearly with grams; items without a weight stay unchanged. */
    fun scale(item: NutritionItem, newGrams: Double): NutritionItem {
        val old = item.grams ?: return item
        if (old <= 0.0 || newGrams <= 0.0) return item
        val f = newGrams / old
        return item.copy(
            grams = newGrams,
            kcal = item.kcal * f,
            proteinG = item.proteinG * f,
            carbsG = item.carbsG * f,
            fatG =
                item.fatG * f,
        )
    }

    /** Meal-level ×½ / ×2 (and any factor): every value and both amounts; a factor ≤ 0 or NaN changes nothing. */
    fun multiply(portion: Portion, factor: Double): Portion {
        if (!(factor > 0.0) || factor.isInfinite()) return portion
        return Portion(
            grams = portion.grams?.times(factor),
            qty = portion.qty?.times(factor),
            kcal = portion.kcal * factor,
            proteinG = portion.proteinG * factor,
            carbsG = portion.carbsG * factor,
            fatG = portion.fatG * factor,
        )
    }

    /** [multiply] for a review item (grams and values). */
    fun multiply(item: NutritionItem, factor: Double): NutritionItem {
        val p = multiply(Portion(item.grams, null, item.kcal, item.proteinG, item.carbsG, item.fatG), factor)
        return item.copy(grams = p.grams, kcal = p.kcal, proteinG = p.proteinG, carbsG = p.carbsG, fatG = p.fatG)
    }

    /** The amount of [portion] in [unit]: its grams, or its count of portions/pieces; null = not known. */
    fun amountOf(portion: Portion, unit: AmountUnit): Double? =
        if (unit == AmountUnit.GRAM) portion.grams else portion.qty

    /**
     * [portion] at a new amount [value] in [unit]: everything scales by value ÷ the current amount (live rescale, L2).
     * An amount not known yet is just set (nothing to scale from); a value ≤ 0 changes nothing.
     */
    fun rescale(portion: Portion, unit: AmountUnit, value: Double): Portion {
        if (!(value > 0.0) || value.isInfinite()) return portion
        val current = amountOf(portion, unit)
        return when {
            current != null && current > 0.0 -> multiply(portion, value / current)
            unit == AmountUnit.GRAM -> portion.copy(grams = value)
            else -> portion.copy(qty = value)
        }
    }

    /**
     * The same food, ready to be counted in [unit] (the values never change): a missing count becomes "this is one
     * portion"; missing grams stay unknown — he types them, nothing is invented.
     */
    fun withUnit(portion: Portion, unit: AmountUnit): Portion =
        if (unit != AmountUnit.GRAM && amountOf(portion, unit) == null) portion.copy(qty = 1.0) else portion

    /** The extra item for the hidden-fat answer (name set by the UI language); null for NONE. */
    fun hiddenFat(amount: HiddenFat, name: String = "Oil (estimate)"): NutritionItem? {
        if (amount == HiddenFat.NONE) return null
        val grams = OIL_TBSP_GRAMS * amount.tablespoons
        return NutritionItem(name, grams, OIL_TBSP_KCAL * amount.tablespoons, 0.0, 0.0, grams, null)
    }
}
