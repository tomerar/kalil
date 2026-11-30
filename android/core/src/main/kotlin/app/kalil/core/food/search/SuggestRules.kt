package app.kalil.core.food.search

/**
 * 007 T527 (FR-M19, A-12): the places that offer a food without a choice use the one "usual now" source (his rows only,
 * never a bank basic) — the craving sheet and the meal notification's "log X".
 */
object SuggestRules {
    /** His food and the kcal of its usual amount (a recipe's share, never its pot). */
    data class Candidate(val id: String, val kcal: Double)

    /** The craving sheet lists at most this many (as 1.5.0's planned snacks). */
    const val CRAVING_SHOWN = 3

    /**
     * The craving sheet: his usual-now snacks whose usual amount fits [left], in usual-now order; none fit → his ★
     * foods that fit, smallest first.
     */
    fun craving(usual: List<Candidate>, favorites: List<Candidate>, left: Int): List<String> {
        val fits = usual.filter { it.kcal <= left }
        val list = fits.ifEmpty { favorites.filter { it.kcal <= left }.sortedBy { it.kcal } }
        return list.map { it.id }.distinct().take(CRAVING_SHOWN)
    }

    /** The meal notification's "log X": the slot's top usual-now food of his, else the 1.5.0 favorite. */
    fun notification(usualTop: String?, favorite: String?): String? = usualTop ?: favorite
}
