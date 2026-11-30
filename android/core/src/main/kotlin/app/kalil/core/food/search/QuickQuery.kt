package app.kalil.core.food.search

import app.kalil.core.food.NutritionValidator

/**
 * 007 T524 (FR-M07, A-4, A-14): a search query that is calories — 1 to 4 ASCII digits, optionally followed by a
 * calories unit (קק״ל, קק"ל, קקל, קלוריות, kcal, cal; any case). Bounds 1…[NutritionValidator.MAX_KCAL_PER_ITEM]; no
 * decimals, no signs, no gematria. A weight ("350g", "350 גרם") is not calories.
 */
object QuickQuery {
    private const val UNIT = """(קק["״]?ל|קלוריות|kcal|cal)?"""
    private val PATTERN = Regex("""^\s*([0-9]{1,4})\s*$UNIT\s*$""", RegexOption.IGNORE_CASE)
    private val NUMBER = Regex("""^\s*[0-9]+\s*$UNIT\s*$""", RegexOption.IGNORE_CASE)

    fun kcal(query: String): Int? {
        val n = PATTERN.matchEntire(query)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        return n.takeIf { it >= 1 && it <= NutritionValidator.MAX_KCAL_PER_ITEM }
    }

    /**
     * D7-04: the query is calories-shaped at any size ("3000", "99999 kcal") — the not-found row then opens manual
     * entry without the number as a name (kcal only when [kcal] accepts it).
     */
    fun isNumber(query: String): Boolean = NUMBER.matches(query)
}
