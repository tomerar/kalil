package app.kalil.core.med

/**
 * 009 FR-RX10 (NC-4 (a)): a short list of common names of prescribed weight-loss medications, generic and brand,
 * Latin and Hebrew spellings — names only, never a dose or a schedule. Free text is always allowed.
 */
object MedNameSuggestions {
    const val MAX = 4

    val NAMES = listOf(
        "Tirzepatide",
        "Mounjaro",
        "Zepbound",
        "Semaglutide",
        "Wegovy",
        "Ozempic",
        "Rybelsus",
        "Liraglutide",
        "Saxenda",
        "Orlistat",
        "טירזפטייד",
        "מונג׳רו",
        "סמגלוטייד",
        "וגובי",
        "אוזמפיק",
        "ליראגלוטייד",
        "סקסנדה",
        "אורליסטט",
    )

    /** Names starting with what he typed (any case), not the same name again; at most [MAX]. */
    fun suggest(typed: String): List<String> {
        val t = typed.trim()
        if (t.isEmpty()) return emptyList()
        return NAMES.filter { it.startsWith(t, ignoreCase = true) && !it.equals(t, ignoreCase = true) }.take(MAX)
    }
}
