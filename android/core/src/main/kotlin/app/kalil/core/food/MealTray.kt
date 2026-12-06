package app.kalil.core.food

/**
 * 011 T609 (FR-H31, ux §13.4): the add flow's meal tray — its line („צהריים: נוספו 2 · 450 קק״ל“) and the "+" ×N
 * marks, from the entries the flow added. Pure: the screen keeps [Add]s in its saved state ([encode]/[decode]).
 */
object MealTray {
    /** One add of the flow: the row it came from ([key]: a food id, a bank link, "quick", "repeat") and its entry. */
    data class Add(val key: String, val entryId: String)

    /**
     * A live item of the flow, as the tray lists it. [itemId]: the entry's only item (012 A-32: a tap opens the item
     * editor); null = an entry of several items (a tap opens the meal editor).
     */
    data class Item(val entryId: String, val name: String, val kcal: Double, val itemId: String? = null)

    data class Summary(val count: Int, val kcal: Int)

    /** null = nothing live (the tray's line hides). */
    fun summary(items: List<Item>): Summary? =
        items.takeIf { it.isNotEmpty() }?.let { Summary(it.size, it.sumOf { i -> i.kcal }.roundKcal()) }

    /** How many live adds each row has (✓ at 1, „×2“ from 2); a removed or undone add no longer counts. */
    fun times(adds: List<Add>, live: Set<String>): Map<String, Int> =
        adds.filter { it.entryId in live }.groupingBy { it.key }.eachCount()

    fun encode(adds: List<Add>): ArrayList<String> = ArrayList(adds.map { "${it.key}$SEP${it.entryId}" })

    /** A broken saved value gives an empty flow, never a crash. */
    fun decode(saved: List<String>?): List<Add> = saved.orEmpty().mapNotNull { s ->
        val i = s.lastIndexOf(SEP)
        if (i <= 0 || i == s.length - 1) null else Add(s.substring(0, i), s.substring(i + 1))
    }

    private const val SEP = '\u001F'
}
