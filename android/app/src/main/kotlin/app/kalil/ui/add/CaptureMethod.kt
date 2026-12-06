package app.kalil.ui.add

/**
 * Ways to log, from the CaptureFab (ux-flows §3) and Add Food hub (T037). D-52: photos and descriptions are
 * recognised in the Claude app ([CLAUDE]) and come back by Share or [PASTE].
 */
enum class CaptureMethod { CLAUDE, PASTE, FAVORITE, BARCODE, MANUAL, WATER, WEIGHT, WORKOUT, SNACK }

/**
 * A capture (its method and meal) as one string, "METHOD|SLOT" (no meal = "METHOD|"): the saved break-fast question
 * (F1-36a) and the closed-day ask's key (F1-19) use the same form. Null when [decode] meets an unknown method.
 */
internal object CaptureKey {
    fun encode(
        method: CaptureMethod,
        slot: app.kalil.core.model.MealSlot?,
    ): String = "${method.name}|${slot?.name.orEmpty()}"

    fun decode(text: String): Pair<CaptureMethod, app.kalil.core.model.MealSlot?>? {
        val method = CaptureMethod.entries.firstOrNull { it.name == text.substringBefore('|') } ?: return null
        return method to app.kalil.core.model.MealSlot.entries.firstOrNull { it.name == text.substringAfter('|', "") }
    }
}
