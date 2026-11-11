package app.kalil.core.food

/**
 * T464 (Goldfish 2026-11-11 #9): `food_item.unit` holds a unit code or a named-portion name of the linked food
 * (`library_food.servingsJson`). A name is shown only while it is still one of that food's portions; otherwise (no
 * linked food, or the portion was renamed or removed) the count reads as "serving" — the grams stay the kcal source.
 */
object PortionLabel {
    const val SERVING = "serving"

    /** The unit codes (data-model.md schema v3, `food_item.unit`). */
    val CODES = setOf("piece", "g", "ml", "cup", "tbsp", "slice", SERVING)

    /** The unit to show for [unit]; [portions] = the linked food's portion names, null = no linked food. */
    fun shown(unit: String?, portions: Set<String>?): String? = when {
        unit == null -> null
        unit in CODES -> unit
        portions != null && unit in portions -> unit
        else -> SERVING
    }
}
