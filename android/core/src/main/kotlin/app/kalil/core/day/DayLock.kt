package app.kalil.core.day

import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.RowChange
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * D-94 (owner 2026-12-04, amends 008): a closed day locks food. A day with a state (complete, partial, fasted — or a
 * ≤ 1.6 complete mark) takes no food write: no add, edit, delete, move or copy into or out of it. A drink with calories
 * (its linked food entry) locks like food (owner 2026-12-04); plain water, weight and movement stay open, and an undo
 * or redo (a revert) puts back what was there. „פתח מחדש“ is its own change, so food written after it lands on an
 * open day.
 */
object DayLock {
    fun isClosed(state: DayStateKind?, markedComplete: Boolean): Boolean = state != null || markedComplete

    /**
     * The first closed day [rows] (one change group) write food on, or null. [entryDay] gives an entry's day when only
     * its items changed; [closedAtStart] says whether a day was closed when the change began.
     */
    fun lockedDay(
        rows: List<RowChange>,
        revert: Boolean,
        entryDay: (String) -> String?,
        closedAtStart: (String) -> Boolean,
    ): String? {
        if (revert) return null
        return rows.asSequence().flatMap { daysOf(it, entryDay) }.distinct().firstOrNull(closedAtStart)
    }

    private fun daysOf(row: RowChange, entryDay: (String) -> String?): Sequence<String> = when (row.table) {
        JournalTables.FOOD_ENTRY -> sequenceOf(row.before, row.after).mapNotNull { it?.str(LOGICAL_DAY) }
        JournalTables.FOOD_ITEM ->
            sequenceOf(row.before, row.after).mapNotNull { it?.str(ENTRY_ID) }.mapNotNull(entryDay)
        else -> emptySequence()
    }

    private fun JsonObject.str(field: String): String? = (this[field] as? JsonPrimitive)?.takeIf {
        it.isString
    }?.content

    private const val LOGICAL_DAY = "logicalDay"
    private const val ENTRY_ID = "entryId"
}
