package app.kalil.core.med

/**
 * 016 T734c: the medication form's rules. The ingredient is a suggestion from the name only (FR-MA102), which he can
 * change; the mg number is his own typed number, never read from the dose text (FR-MA104, D-80); a counter shows from
 * 80 % of a field's limit (FR-MA103).
 */
object MedFormRules {
    /** FR-MA104: the field holds at most this many characters ("999.99"). */
    const val MG_CHARS = 6

    private val TIRZEPATIDE = setOf("mounjaro", "zepbound", "tirzepatide", "מונגרו", "טירזפטייד")
    private val SEMAGLUTIDE =
        setOf("wegovy", "ozempic", "rybelsus", "semaglutide", "וגובי", "אוזמפיק", "סמגלוטייד")

    private val MG_SHAPE = Regex("^\\d*([.,]\\d*)?$")

    /** FR-MA102: the ingredient of a listed name (any case; ׳ and ' alike), else null — never a guess from a part. */
    fun ingredientOf(name: String): Ingredient? {
        val key = name.trim().lowercase().replace("׳", "").replace("'", "")
        return when (key) {
            in TIRZEPATIDE -> Ingredient.TIRZEPATIDE
            in SEMAGLUTIDE -> Ingredient.SEMAGLUTIDE
            else -> null
        }
    }

    /** FR-MA104: a number > 0 and < 1,000 with a dot or a comma as the separator; anything else is null. */
    fun parseMg(text: String): Double? {
        val t = text.trim()
        if (t.isEmpty() || !MG_SHAPE.matches(t) || t.none(Char::isDigit)) return null
        val value = t.replace(',', '.').toDoubleOrNull() ?: return null
        return value.takeIf { it > 0 && it < DoseChanges.MG_LIMIT }
    }

    /** What the mg field accepts while he types: digits and at most one separator, up to [MG_CHARS]. */
    fun mgTyping(text: String): Boolean = text.length <= MG_CHARS && MG_SHAPE.matches(text)

    /** FR-MA103: the counter shows from 80 % of [max]. */
    fun counterShown(length: Int, max: Int): Boolean = length > 0 && length * PERCENT >= max * SHOWN_FROM

    private const val PERCENT = 100
    private const val SHOWN_FROM = 80
}
