package app.kalil.data.journal

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import app.kalil.core.day.DayLock
import app.kalil.core.day.DayStateKind
import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.RowChange
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * D-94: thrown inside a change that wrote food on a day that was closed when the change began. The transaction rolls
 * back (nothing is written) and, being a cancellation, it never crashes a caller that doesn't ask; a caller that asks
 * („היום סגור. לפתוח ולהוסיף?“) catches it and keeps what it was about to write.
 */
class DayClosedException(val day: String) : CancellationException("day $day is closed") {
    /** The writer's own ask for this write (a screen that catches it asks [DayLockAsks.instead]). */
    @Volatile var ask: DayLockAsks.Ask? = null
}

/** D-94's one enforcement point, run by [ChangeWriter.change] before it journals (011 T612a). */
internal object DayLockGuard {
    fun check(sql: SupportSQLiteDatabase, hint: ChangeHint, rows: List<RowChange>) {
        val touchedEntries = rows.filter { it.table == JournalTables.FOOD_ENTRY }
            .associate { it.rowId to (it.after ?: it.before) }
        val statusBefore = rows.filter { it.table == JournalTables.DAY_STATUS }
            .mapNotNull { r -> (r.after ?: r.before)?.str(LOGICAL_DAY)?.let { it to r.before } }.toMap()
        val day = DayLock.lockedDay(
            rows,
            revert = hint.revertsGroupId != null,
            entryDay = { id -> touchedEntries[id]?.str(LOGICAL_DAY) ?: entryDayOf(sql, id) },
            closedAtStart = { d -> closed(if (d in statusBefore) statusBefore[d] else statusOf(sql, d)) },
            // The guard runs after the group's writes, inside its transaction: the table holds the end state.
            closedAtEnd = { d -> closed(statusOf(sql, d)) },
        )
        if (day != null) throw DayClosedException(day)
    }

    /** Whether a day closed by [row] (a `day_status` row; null = none) is closed. */
    fun closed(row: JsonObject?): Boolean {
        if (row == null || row.long(JournalTables.DELETED_AT) != null) return false
        val state = row.str(STATE)?.let { s -> DayStateKind.entries.firstOrNull { it.name == s } }
        return DayLock.isClosed(state, (row.long(MARKED_COMPLETE) ?: 0L) != 0L)
    }

    fun statusOf(sql: SupportSQLiteDatabase, day: String): JsonObject? =
        sql.query(SimpleSQLiteQuery("SELECT id FROM day_status WHERE logicalDay = ?", arrayOf(day))).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }?.let { JournalRecorder.read(sql, JournalTables.DAY_STATUS, listOf(it)).values.firstOrNull() }

    private fun entryDayOf(sql: SupportSQLiteDatabase, id: String): String? =
        sql.query(SimpleSQLiteQuery("SELECT logicalDay FROM food_entry WHERE id = ?", arrayOf(id))).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    private fun JsonObject.str(field: String): String? = (this[field] as? JsonPrimitive)?.takeIf {
        it.isString
    }?.content

    private fun JsonObject.long(field: String): Long? = (this[field] as? JsonPrimitive)?.longOrNull

    private const val LOGICAL_DAY = "logicalDay"
    private const val STATE = "state"
    private const val MARKED_COMPLETE = "markedComplete"
}
