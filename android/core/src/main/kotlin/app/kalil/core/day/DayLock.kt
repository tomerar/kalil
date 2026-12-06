package app.kalil.core.day

import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.Role
import app.kalil.core.journal.RowChange
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * D-94 (owner 2026-12-04, amends 008): a closed day locks food. A day with a state (complete, partial, fasted — or a
 * ≤ 1.6 complete mark) takes no food write: no add, edit, delete, move or copy into or out of it. A drink with calories
 * (its linked food entry) locks like food (owner 2026-12-04); plain water, weight and movement stay open. „פתח מחדש“ is
 * its own change, so food written after it lands on an open day.
 *
 * Owner 2026-12-04 (D11-03): an undo, a redo („הוסף שוב“) or a restore from „נמחקו לאחרונה“ (a revert) asks like any
 * food entering a closed day, but only when the day **remains** closed at the end of the revert's group. A revert that
 * opens the day (the undo of a close, even one that logged estimated food in the same group) always passes, and so
 * does a revert that closes it (the redo of a close).
 */
object DayLock {
    fun isClosed(state: DayStateKind?, markedComplete: Boolean): Boolean = state != null || markedComplete

    /**
     * The first closed day [rows] (one change group) write food on, or null. [entryDay] gives an entry's day when only
     * its items changed; [closedAtStart] / [closedAtEnd] say whether a day was closed when the change began / is
     * closed when its group ends. A plain change locks on [closedAtStart]; a [revert] only on both.
     */
    fun lockedDay(
        rows: List<RowChange>,
        revert: Boolean,
        entryDay: (String) -> String?,
        closedAtStart: (String) -> Boolean,
        closedAtEnd: (String) -> Boolean,
    ): String? = rows.asSequence()
        // F1-18 (H2-3): bookkeeping only (a Claude round's `claudeRef`, a stamp) is no food write (011 review R16).
        .filter { it.role != Role.TOUCH }
        .flatMap { daysOf(it, entryDay) }
        .distinct()
        .firstOrNull { closedAtStart(it) && (!revert || closedAtEnd(it)) }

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
