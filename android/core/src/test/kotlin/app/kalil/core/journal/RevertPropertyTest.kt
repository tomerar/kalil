package app.kalil.core.journal

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * T601 (plan §3, data-model §8): 1,000 random sequences of the change kinds on an in-memory model (fixed seed), with
 * reverts and redos in random order where allowed. Invariants: a revert restores the touched rows' content as it was
 * before the group (updatedAt aside, A-9); a Changed plan writes nothing; no row ever disappears (no hard delete); the
 * library use counts never go below zero.
 */
class RevertPropertyTest {
    private class Db {
        val rows = mutableMapOf<RowKey, JsonObject>()
        var stamp = 0L
        val groups = mutableListOf<List<RowChange>>()

        fun group(block: Db.(MutableList<RowChange>) -> Unit): List<RowChange> {
            val out = mutableListOf<RowChange>()
            block(out)
            groups += out
            return out
        }

        fun put(out: MutableList<RowChange>, table: String, id: String, values: Map<String, Any?>) {
            val key = RowKey(table, id)
            val before = rows[key]
            val merged = (before ?: JsonObject(mapOf("id" to JsonPrimitive(id), "deletedAt" to JsonNull)))
                .toMutableMap()
            values.forEach { (k, v) -> merged[k] = v.json() }
            merged["updatedAt"] = JsonPrimitive(++stamp)
            val after = JsonObject(merged)
            rows[key] = after
            out += RowChange(table, id, JournalTables.roleOf(table, before, after), before, after)
        }

        fun apply(writes: List<RowWrite>): List<RowChange> = group { out ->
            writes.forEach { w ->
                val key = RowKey(w.table, w.rowId)
                val before = rows[key]
                val after = w.applyTo(before, ++stamp)
                rows[key] = after
                out += RowChange(w.table, w.rowId, JournalTables.roleOf(w.table, before, after), before, after)
            }
        }
    }

    @Test
    fun `T601 random apply and revert sequences keep the invariants`() {
        val random = Random(20261204)
        repeat(1_000) { run(random) }
    }

    private fun run(random: Random) {
        val db = Db()
        val entryIds = mutableListOf<String>()
        var next = 0
        repeat(random.nextInt(4, 14)) {
            when (random.nextInt(7)) {
                0 -> db.group { out ->
                    // ADD: entry + item + library use
                    val e = "e${next++}"
                    entryIds += e
                    put(out, "food_entry", e, mapOf("mealSlot" to "LUNCH", "logicalDay" to "d"))
                    put(out, "food_item", "i$e", mapOf("entryId" to e, "kcal" to random.nextInt(50, 600)))
                    val lib = rows[RowKey("library_food", "f")]?.get("useCount")?.jsonPrimitive?.int ?: 0
                    put(out, "library_food", "f", mapOf("useCount" to lib + 1))
                    put(out, "day_status", "d", mapOf("state" to null))
                }
                1 -> entryIds.randomOrNull(random)?.let { e ->
                    // EDIT
                    db.group { out -> put(out, "food_item", "i$e", mapOf("kcal" to random.nextInt(50, 600))) }
                }
                2 -> entryIds.randomOrNull(random)?.let { e ->
                    // MOVE
                    db.group { out ->
                        put(
                            out,
                            "food_entry",
                            e,
                            mapOf(
                                "mealSlot" to listOf("LUNCH", "DINNER").random(random),
                            ),
                        )
                    }
                }
                3 -> entryIds.randomOrNull(random)?.let { e ->
                    // DELETE (tombstone)
                    db.group { out ->
                        put(out, "food_entry", e, mapOf("deletedAt" to db.stamp + 1))
                        put(out, "food_item", "i$e", mapOf("deletedAt" to db.stamp + 1))
                    }
                }
                4 -> db.group { out ->
                    // DAY
                    val skipped = listOf("", "LUNCH", "BREAKFAST,LUNCH").random(random)
                    put(
                        out,
                        "day_status",
                        "d",
                        mapOf(
                            "skippedSlots" to skipped,
                            "state" to listOf(null, "PARTIAL").random(random),
                        ),
                    )
                }
                5 -> entryIds.randomOrNull(random)?.let { e ->
                    // TOUCH (bookkeeping)
                    db.group { out -> put(out, "food_entry", e, mapOf("importedAt" to db.stamp)) }
                }
                else -> db.groups.randomOrNull(random)?.let { g -> revertAndCheck(db, g) }
            }
        }
        // Finally revert every group newest-first where allowed: each Ready plan restores its rows.
        db.groups.toList().asReversed().forEach { revertAndCheck(db, it) }
    }

    /**
     * 011 review R16: the content goes back to [RowChange.before]; a bookkeeping column touched since (a Claude round)
     * keeps its newer value ([was] = the row just before the revert), one untouched since goes back too.
     */
    private fun assertRevertedRow(c: RowChange, now: JsonObject, was: JsonObject) {
        val before = c.before!!
        assertThat(now.filterKeys { it !in JournalTables.BOOKKEEPING })
            .isEqualTo(before.filterKeys { it !in JournalTables.BOOKKEEPING })
        (JournalTables.BOOKKEEPING - JournalTables.UPDATED_AT).forEach { k ->
            val prior = was[k] ?: JsonNull
            val expected = if (prior == (c.after?.get(k) ?: JsonNull)) before[k] ?: JsonNull else prior
            assertThat(now[k] ?: JsonNull).isEqualTo(expected)
        }
    }

    private fun revertAndCheck(db: Db, group: List<RowChange>) {
        val keysBefore = db.rows.keys.toSet()
        val snapshot = db.rows.toMap()
        when (val plan = Revert.plan(group, db.rows)) {
            is RevertPlan.Changed -> assertThat(db.rows).isEqualTo(snapshot)
            is RevertPlan.Ready -> {
                db.apply(plan.writes)
                group.filter { it.role == Role.ROW && it.table != "day_status" }.forEach { c ->
                    val now = db.rows.getValue(c.key)
                    if (c.before != null) {
                        assertRevertedRow(c, now, snapshot.getValue(c.key))
                    } else {
                        assertThat(now["deletedAt"]).isNotEqualTo(JsonNull)
                    }
                }
            }
        }
        assertThat(db.rows.keys).containsAtLeastElementsIn(keysBefore)
        db.rows.filterKeys { it.table == "library_food" }.values.forEach {
            assertThat(it["useCount"]!!.jsonPrimitive.int).isAtLeast(0)
        }
    }
}

private fun Any?.json() = when (this) {
    null -> JsonNull
    is Number -> JsonPrimitive(this)
    is Boolean -> JsonPrimitive(this)
    else -> JsonPrimitive(toString())
}
