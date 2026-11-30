package app.kalil.core.food.search

import app.kalil.core.food.NutritionValidator

/**
 * 007 T524 (FR-M07, A-4, A-14): a search query that is calories — 1 to 4 ASCII digits, optionally followed by a
 * calories unit (קק״ל, קק"ל, קקל, קלוריות, kcal, cal; any case). Bounds 1…[NutritionValidator.MAX_KCAL_PER_ITEM]; no
 * decimals, no signs, no gematria. A weight ("350g", "350 גרם") is not calories.
 */
object QuickQuery {
    private val PATTERN = Regex("""^\s*([0-9]{1,4})\s*(קק["״]?ל|קלוריות|kcal|cal)?\s*$""", RegexOption.IGNORE_CASE)

    fun kcal(query: String): Int? {
        val n = PATTERN.matchEntire(query)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        return n.takeIf { it >= 1 && it <= NutritionValidator.MAX_KCAL_PER_ITEM }
    }
}
