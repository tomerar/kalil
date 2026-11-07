package app.kalil.core.food

/** Hidden oil/butter/sauce answer on the review screen (FR-004, D-09). */
enum class HiddenFat(val tablespoons: Double) {
    NONE(0.0),
    TEASPOON(1.0 / 3.0),
    TABLESPOON(1.0),
    TWO_TABLESPOONS(2.0),
}

/** Deterministic portion math for the review screen. */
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

    /** The extra item for the hidden-fat answer (name set by the UI language); null for NONE. */
    fun hiddenFat(amount: HiddenFat, name: String = "Oil (estimate)"): NutritionItem? {
        if (amount == HiddenFat.NONE) return null
        val grams = OIL_TBSP_GRAMS * amount.tablespoons
        return NutritionItem(name, grams, OIL_TBSP_KCAL * amount.tablespoons, 0.0, 0.0, grams, null)
    }
}
