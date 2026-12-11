package app.kalil.data.journal

import androidx.sqlite.db.SupportSQLiteDatabase
import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.RevertPlan
import app.kalil.core.journal.RowChange
import app.kalil.core.journal.RowKey
import app.kalil.core.journal.RowWrite
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * 016 A-6 (G0-06): the medication rules a journal revert keeps, whichever surface asked for it (the bar, 🕒, a
 * notification's Undo). Always on in [ChangeWriter.revert] — never a hook a repository registers, so no revert can run
 * before it exists.
 *
 * - A `medication` row that comes back active (ended or deleted now, active after) takes the A-20 slot rules of
 *   `MedicationRepository.reactivatedSlots`: a live one holding its notification slot → the lowest free slot; 5 already
 *   active → refused ([RevertRefusal.TOO_MANY_ACTIVE], „כבר יש 5 תרופות פעילות“).
 * - A change of `schedule`, `weekday` or `timeMin` (or the medication's creation) is refused once any dose row of that
 *   medication was written after it — the "changed since" sentence, opening that dose.
 */
internal object MedRevertGuard {
    /** Mirrors `MedicationRepository.MAX_ACTIVE` (the A-20 limit; one test pins both). */
    const val MAX_ACTIVE = 5

    private const val MEDICATION = JournalTables.MEDICATION
    private const val MED_DOSE = JournalTables.MED_DOSE
    private val SCHEDULE_FIELDS = listOf("schedule", "weekday", "timeMin")

    sealed interface Verdict {
        data class Go(val plan: RevertPlan.Ready) : Verdict

        data class Refuse(val rows: List<RowKey>, val reason: RevertRefusal?) : Verdict
    }

    fun check(
        sql: SupportSQLiteDatabase,
        group: List<RowChange>,
        plan: RevertPlan.Ready,
        current: Map<RowKey, JsonObject?>,
    ): Verdict {
        if (group.none { it.table == MEDICATION }) return Verdict.Go(plan)
        laterDose(sql, group)?.let { return Verdict.Refuse(listOf(it), null) }
        val writes = plan.writes.map { write ->
            if (write.table != MEDICATION) return@map write
            val now = current[RowKey(write.table, write.rowId)]
            val after = write.applyTo(now, 0L)
            if (!active(after) || (now != null && active(now))) return@map write
            val others = activeOthers(sql, write.rowId, plan.writes)
            if (others.size >= MAX_ACTIVE) {
                return Verdict.Refuse(listOf(RowKey(MEDICATION, write.rowId)), RevertRefusal.TOO_MANY_ACTIVE)
            }
            val slot = after.long("notifSlot")?.toInt()
            if (slot == null || slot !in others) return@map write
            val free = (0 until MAX_ACTIVE).first { it !in others }
            write.copy(values = JsonObject(write.values + ("notifSlot" to JsonPrimitive(free.toLong()))))
        }
        return Verdict.Go(RevertPlan.Ready(writes))
    }

    /** A dose of a medication whose plan this group changed (or created), written after the group. */
    private fun laterDose(sql: SupportSQLiteDatabase, group: List<RowChange>): RowKey? {
        val own = group.filter { it.table == MED_DOSE }.map { it.rowId }.toSet()
        return group.asSequence().filter { it.table == MEDICATION && planChanged(it) }.mapNotNull { change ->
            val writtenAt = change.after?.long(JournalTables.UPDATED_AT) ?: return@mapNotNull null
            sql.query(
                "SELECT id FROM `$MED_DOSE` WHERE medicationId = ? AND updatedAt > ? ORDER BY updatedAt",
                arrayOf<Any?>(change.rowId, writtenAt),
            ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
                .firstOrNull { it !in own }
                ?.let { RowKey(MED_DOSE, it) }
        }.firstOrNull()
    }

    private fun planChanged(change: RowChange): Boolean {
        val before = change.before ?: return true // a creation: its revert would leave later doses without a plan
        val after = change.after ?: return false
        return SCHEDULE_FIELDS.any { (before[it] ?: JsonNull) != (after[it] ?: JsonNull) }
    }

    /**
     * The notification slots of live, not ended medications other than [id] that this same revert doesn't end or
     * delete — one entry per medication (five live ones may share a slot after a merge: the count is what limits).
     */
    private fun activeOthers(sql: SupportSQLiteDatabase, id: String, writes: List<RowWrite>): List<Int> {
        val leaving = writes.filter { it.table == MEDICATION && it.rowId != id && !active(it.applyTo(null, 0L)) }
            .map { it.rowId }.toSet()
        return sql.query(
            "SELECT id, notifSlot FROM `$MEDICATION` WHERE deletedAt IS NULL AND endedDay IS NULL AND id != ?",
            arrayOf<Any?>(id),
        ).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0) to c.getInt(1)) }
        }.filter { it.first !in leaving }.map { it.second }
    }

    private fun active(row: JsonObject): Boolean =
        (row[JournalTables.DELETED_AT] ?: JsonNull) == JsonNull && (row["endedDay"] ?: JsonNull) == JsonNull

    private fun JsonObject.long(field: String): Long? = (this[field] as? JsonPrimitive)?.longOrNull
}

/** Why a revert was refused beyond "changed since" (016 A-6). */
enum class RevertRefusal {
    /** A medication would come back active while 5 are active: „כבר יש 5 תרופות פעילות“. */
    TOO_MANY_ACTIVE,
}
