package app.kalil.core.journal

import app.kalil.core.day.SkippedSlots
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * One journal row of a group: a data row as it was before the group ([before], null = it didn't exist) and after it.
 * Snapshots are column → value maps of the Room row (the backup DTO's fields).
 */
data class RowChange(
    val table: String,
    val rowId: String,
    val role: Role,
    val before: JsonObject?,
    val after: JsonObject?,
) {
    val key: RowKey get() = RowKey(table, rowId)
}

/**
 * One write of a revert plan. [values] = the columns to set (never `updatedAt`: the app stamps it, B1). [tombstone] =
 * set `deletedAt` to the stamp (a row the group added; never a hard delete, Constitution I).
 */
data class RowWrite(
    val table: String,
    val rowId: String,
    val values: JsonObject,
    val tombstone: Boolean = false,
) {
    /** The row after this write, stamped [stamp] (used by the property test and the in-memory model). */
    fun applyTo(current: JsonObject?, stamp: Long): JsonObject {
        val out = (current ?: JsonObject(emptyMap())).toMutableMap()
        out.putAll(values)
        if (tombstone) out[JournalTables.DELETED_AT] = JsonPrimitive(stamp)
        out[JournalTables.UPDATED_AT] = JsonPrimitive(stamp)
        return JsonObject(out)
    }
}

/**
 * F1-05: a group journaled after the one being reverted — its id, the group it reverts (a REVERT; null otherwise) and
 * the rows it touched with their roles.
 */
data class LaterGroup(val groupId: String, val revertsGroupId: String?, val rows: List<Pair<RowKey, Role>>)

sealed interface RevertPlan {
    data class Ready(val writes: List<RowWrite>) : RevertPlan

    /** Rows edited after the group: nothing is written (all or nothing, FR-H41); the UI opens the first one. */
    data class Changed(val rows: List<RowKey>) : RevertPlan
}

/** FR-H41, A-2, data-model §5: whether a group can be reversed, and the writes that reverse it. */
object Revert {
    /**
     * [current] = each touched row as it is now (absent key or null = no such row). F1-05: [later] = the groups
     * journaled after this one; a row it would write that a later change (still in effect) TOUCHed is changed since.
     */
    fun plan(
        group: List<RowChange>,
        current: Map<RowKey, JsonObject?>,
        later: List<LaterGroup> = emptyList(),
    ): RevertPlan {
        val touchedSince = touchedSince(group, later)
        // F1-15 (H1-4): library rows only = a My foods edit — his definition is content, checked like a row.
        // Assumption: only the My foods editor journals DELTA rows with no ROW beside them (a log's use-count bump
        // always comes with its entry's ROW). A future writer of DELTA-only groups needs its own role, or its Undo
        // would be refused whenever the counter moved since.
        val ownEdit = group.none { it.role == Role.ROW }
        val changed = mutableListOf<RowKey>()
        val writes = mutableListOf<RowWrite>()
        group.filter { it.role != Role.TOUCH }.forEach { c ->
            val now = current[c.key]
            when {
                c.role == Role.DELTA && ownEdit && !definitionUnchanged(c, now) -> changed.add(c.key)
                c.role == Role.DELTA -> delta(c, now)?.let { writes += it }
                c.key in touchedSince -> changed.add(c.key)
                else -> (if (c.table in JournalTables.FIELD_WISE) fieldWise(c, now) else row(c, now))
                    ?.let { writes += it } ?: changed.add(c.key)
            }
        }
        return if (changed.isEmpty()) RevertPlan.Ready(writes) else RevertPlan.Changed(changed)
    }

    /**
     * F1-05 (H1-2): the rows this group changed (ROW) that a later change TOUCHed — an item added to the meal moves
     * only the meal's stamp, so its content still matches. Counted only for a later group still in effect (not
     * undone, or redone again) that made a real change (a row of its own; a bookkeeping-only group such as a Claude
     * round's ref never blocks, R16). A later ROW change is caught by the content comparison itself.
     */
    private fun touchedSince(group: List<RowChange>, later: List<LaterGroup>): Set<RowKey> {
        val mine = group.filter { it.role == Role.ROW && it.table !in JournalTables.FIELD_WISE }
            .map { it.key }
            .toSet()
        if (mine.isEmpty() || later.isEmpty()) return emptySet()
        val revertsOf = later.filter { it.revertsGroupId != null }.groupBy { it.revertsGroupId }
        val inEffect = mutableMapOf<String, Boolean>()

        fun effective(g: LaterGroup): Boolean = inEffect.getOrPut(g.groupId) {
            revertsOf[g.groupId].orEmpty().none { effective(it) }
        }
        return later.asSequence()
            .filter { it.revertsGroupId == null && effective(it) && it.rows.any { (_, role) -> role != Role.TOUCH } }
            .flatMap { g -> g.rows.filter { (key, role) -> role == Role.TOUCH && key in mine }.map { it.first } }
            .toSet()
    }

    /**
     * ROW: the current content must equal [RowChange.after], bookkeeping aside (011 review R16: a later TOUCH such as a
     * Claude round's `claudeRef` is no change he made, so it neither blocks the revert nor is undone by it); null =
     * changed since.
     */
    private fun row(c: RowChange, now: JsonObject?): RowWrite? {
        val after = c.after ?: return if (now == null) RowWrite(c.table, c.rowId, c.before.orEmpty()) else null
        if (now == null || now.content() != after.content()) return null
        return if (c.before == null) {
            RowWrite(c.table, c.rowId, JsonObject(emptyMap()), tombstone = true)
        } else {
            val touchedSince = JournalTables.BOOKKEEPING.filter { (now[it] ?: JsonNull) != (after[it] ?: JsonNull) }
            RowWrite(c.table, c.rowId, JsonObject(c.before.withoutStamp().filterKeys { it !in touchedSince }))
        }
    }

    private fun JsonObject.content(): JsonObject = JsonObject(filterKeys { it !in JournalTables.BOOKKEEPING })

    /** day_status: only the fields the group changed are compared and put back; skipped slots as a set (A-2). */
    private fun fieldWise(c: RowChange, now: JsonObject?): RowWrite? {
        val after = c.after ?: return null
        val before = c.before ?: JournalTables.fieldWiseDefaults(c.table)
        if (now == null) return null
        val out = mutableMapOf<String, JsonElement>()
        // A row the group created: only the state fields go back to "no state" (never its id or day).
        val fields = changedFields(before, after).filter { c.before != null || it in before.keys }
        for (field in fields) {
            if (field == JournalTables.SKIPPED_SLOTS) {
                val was = SkippedSlots.decode(before.text(field))
                val became = SkippedSlots.decode(after.text(field))
                val cur = SkippedSlots.decode(now.text(field))
                out[field] = JsonPrimitive(SkippedSlots.encode(cur - (became - was) + (was - became)))
            } else {
                if (now[field] ?: JsonNull != after[field] ?: JsonNull) return null
                out[field] = before[field] ?: JsonNull
            }
        }
        return RowWrite(c.table, c.rowId, JsonObject(out))
    }

    /**
     * F1-15: a My foods edit (a group of library rows only) — every definition field it changed (all but the use
     * fields and bookkeeping) still as it left it, and the row still there; else changed since.
     */
    private fun definitionUnchanged(c: RowChange, now: JsonObject?): Boolean {
        val after = c.after ?: return false
        now ?: return false
        return changedFields(c.before ?: JsonObject(emptyMap()), after)
            .filter { it !in JournalTables.USE_FIELDS && it !in JournalTables.BOOKKEEPING }
            .all { (now[it] ?: JsonNull) == (after[it] ?: JsonNull) }
    }

    /** DELTA: counters get the inverse (clamped ≥ 0); other fields go back only while unchanged since. */
    private fun delta(c: RowChange, now: JsonObject?): RowWrite? {
        val after = c.after ?: return null
        now ?: return null
        if (c.before == null && now.withoutStamp() == after.withoutStamp()) {
            return RowWrite(c.table, c.rowId, JsonObject(emptyMap()), tombstone = true)
        }
        val before = c.before ?: JsonObject(emptyMap())
        val out = changedFields(before, after).mapNotNull { field ->
            when {
                field in JournalTables.COUNTERS -> field to inverse(field, before, after, now)
                c.before != null && (now[field] ?: JsonNull) == (after[field] ?: JsonNull) ->
                    field to (before[field] ?: JsonNull)
                else -> null
            }
        }.toMap()
        return RowWrite(c.table, c.rowId, JsonObject(out))
    }

    /** A counter less what the group added (clamped at 0): later uses are kept. */
    private fun inverse(field: String, before: JsonObject, after: JsonObject, now: JsonObject): JsonPrimitive {
        val diff = (after.long(field) ?: 0L) - (before.long(field) ?: 0L)
        return JsonPrimitive(((now.long(field) ?: 0L) - diff).coerceAtLeast(0L).toInt())
    }

    private fun changedFields(before: JsonObject, after: JsonObject): List<String> =
        (before.keys + after.keys).filter {
            it != JournalTables.UPDATED_AT &&
                (before[it] ?: JsonNull) != (after[it] ?: JsonNull)
        }
            .distinct()

    private fun JsonObject.text(field: String): String =
        (this[field] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
            ?: ""

    private fun JsonObject.long(field: String): Long? = (this[field] as? JsonPrimitive)?.let {
        it.longOrNull ?: it.content.toDoubleOrNull()?.toLong()
    }

    private fun JsonObject?.orEmpty() = (this ?: JsonObject(emptyMap())).withoutStamp()
}

/** The row without `updatedAt` (content comparison, A-2). */
fun JsonObject.withoutStamp(): JsonObject = JsonObject(filterKeys { it != JournalTables.UPDATED_AT })

/** The row stamped [stamp]. */
fun JsonObject.withStamp(
    stamp: Long,
): JsonObject = JsonObject(this + (JournalTables.UPDATED_AT to JsonPrimitive(stamp)))
