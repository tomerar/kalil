package app.kalil.core.claude

import app.kalil.core.food.DrinkCatalog
import app.kalil.core.food.DrinkLogRef

/**
 * T420b (G9, G10, G13, D-59, B19): the pure rules of a Claude re-share — does a correction with the same `ref` replace
 * the meal, is a hand-logged drink the same one, and how a linked drink's volume follows its item. Nothing here
 * writes or guesses a value.
 */
object ClaudeUpdate {
    /** G10: the item-name sets must overlap at least this much (Jaccard) for Replace to be the default. */
    const val MIN_OVERLAP = 0.5

    /** G13: a drink of the same type logged by hand this close to the meal is probably the same drink. */
    const val DRINK_LINK_WINDOW_MS = 30 * 60_000L

    /** What the review offers first (the other choice is always one tap away, P8). */
    enum class Action {
        /** Update the imported meal in place (one `Replaced` Undo). */
        REPLACE,

        /** He changed the meal after importing it: keep his version unless he says otherwise. */
        KEEP_MINE,

        /** Too different to be the same meal: add it as a new one ("לעדכן את הארוחה מ-13:10?" second). */
        ADD_NEW,
    }

    private val niqqud = Regex("[\\u0591-\\u05C7]")
    private val punctuation = Regex("[\\p{P}\\p{S}]")
    private val spaces = Regex("\\s+")

    /** B19: trim, lowercase, collapse whitespace, strip niqqud and punctuation. */
    fun normalise(name: String): String = name
        .replace(niqqud, "")
        .replace(punctuation, "")
        .lowercase()
        .replace(spaces, " ")
        .trim()

    /** |A ∩ B| / |A ∪ B| over the normalised names; two empty sets share nothing (0). */
    fun jaccard(a: Collection<String>, b: Collection<String>): Double {
        val x = a.map(::normalise).filter { it.isNotEmpty() }.toSet()
        val y = b.map(::normalise).filter { it.isNotEmpty() }.toSet()
        val union = (x + y).size
        return if (union == 0) 0.0 else (x intersect y).size.toDouble() / union
    }

    /** G10: an entry edited after its import has a newer `updatedAt` than `importedAt` (or was never imported). */
    fun editedAfterImport(updatedAt: Long, importedAt: Long?): Boolean = importedAt == null || updatedAt > importedAt

    /** G10 / D-59: the default for a live entry with the same ref (from the last 24 h). */
    fun default(namesBefore: List<String>, namesAfter: List<String>, editedAfterImport: Boolean): Action = when {
        editedAfterImport -> Action.KEEP_MINE
        jaccard(namesBefore, namesAfter) >= MIN_OVERLAP -> Action.REPLACE
        else -> Action.ADD_NEW
    }

    /**
     * G13 "כבר רשום בשתייה — לקשר?": among his hand-logged drinks ([recent]: id → drink), the one of the same type
     * closest to [at] within ±[DRINK_LINK_WINDOW_MS]; null = none.
     */
    fun linkableDrink(recent: List<Pair<String, DrinkLogRef>>, drink: String, at: Long): String? {
        val code = DrinkCatalog.code(drink)
        return recent
            .filter { (_, d) ->
                DrinkCatalog.code(d.drink) == code && kotlin.math.abs(d.at - at) <= DRINK_LINK_WINDOW_MS
            }
            .minByOrNull { (_, d) -> kotlin.math.abs(d.at - at) }
            ?.first
    }

    /**
     * G13: a linked drink's volume after its item's amount changed — the count when the unit is ml, else the same
     * ratio as the count or the weight (the first that both versions have). Typed calories alone never change the
     * volume. Null = not a drink.
     */
    @Suppress("LongParameterList") // the item's amount before and after, as plain numbers
    fun scaledMl(
        ml: Double?,
        qtyBefore: Double?,
        gramsBefore: Double?,
        unitAfter: String?,
        qtyAfter: Double?,
        gramsAfter: Double?,
    ): Double? {
        if (ml == null) return null
        if (unitAfter == ML && qtyAfter != null && qtyAfter > 0) return qtyAfter
        val ratio = ratio(qtyBefore, qtyAfter) ?: ratio(gramsBefore, gramsAfter)
        return ratio?.let { ml * it } ?: ml
    }

    private fun ratio(before: Double?, after: Double?): Double? {
        val b = before?.takeIf { it > 0 } ?: return null
        return after?.takeIf { it > 0 }?.div(b)
    }

    private const val ML = "ml"
}
