package app.kalil.core.chart

/** One counted day's macro grams (confirmed entries only). */
data class DayMacros(val proteinG: Double, val carbsG: Double, val fatG: Double)

/**
 * 014 T670 (FR-G07, A-3): „חלוקה ממוצעת“ — the average grams per counted day and each macro's share of the calories
 * from macros (4/4/9 kcal per gram), whole percents that add up to 100. Grams and shares only: no target (A-3).
 */
data class MacroSplit(
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val proteinPct: Int,
    val carbsPct: Int,
    val fatPct: Int,
    val days: Int,
) {
    companion object {
        private const val KCAL_PROTEIN = 4.0
        private const val KCAL_CARBS = 4.0
        private const val KCAL_FAT = 9.0
        private const val ALL = 100

        /** Days with no macro grams (a fast, kcal-only entries) are not counted; none counted → null. */
        fun of(days: List<DayMacros>): MacroSplit? {
            val counted = days.filter { it.proteinG + it.carbsG + it.fatG > 0 }
            if (counted.isEmpty()) return null
            val p = counted.map { it.proteinG }.average()
            val c = counted.map { it.carbsG }.average()
            val f = counted.map { it.fatG }.average()
            val kcal = listOf(p * KCAL_PROTEIN, c * KCAL_CARBS, f * KCAL_FAT)
            val pct = wholePercents(kcal)
            return MacroSplit(p, c, f, pct[0], pct[1], pct[2], counted.size)
        }

        /** Largest remainder: the floors, then +1 to the biggest remainders until the sum is 100. */
        private fun wholePercents(parts: List<Double>): List<Int> {
            val total = parts.sum()
            val exact = parts.map { it * ALL / total }
            val floors = exact.map { it.toInt() }.toMutableList()
            val order = exact.indices.sortedByDescending { exact[it] - floors[it] }
            repeat(ALL - floors.sum()) { floors[order[it]]++ }
            return floors
        }
    }
}
