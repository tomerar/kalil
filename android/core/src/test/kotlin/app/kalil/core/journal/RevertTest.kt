package app.kalil.core.journal

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Test

/** T601 (FR-H41, A-2, data-model §5): revert preconditions and plans per role. */
class RevertTest {
    private fun row(vararg pairs: Pair<String, Any?>) = JsonObject(
        pairs.associate { (k, v) ->
            k to when (v) {
                null -> JsonNull
                is Number -> JsonPrimitive(v)
                is Boolean -> JsonPrimitive(v)
                else -> JsonPrimitive(v.toString())
            }
        },
    )

    private val yogurt = row("id" to "e1", "updatedAt" to 10L, "deletedAt" to null, "mealSlot" to "SNACK")
    private val yogurtDeleted = row("id" to "e1", "updatedAt" to 20L, "deletedAt" to 20L, "mealSlot" to "SNACK")

    private fun change(table: String, before: JsonObject?, after: JsonObject?, role: Role? = null) = RowChange(
        table = table,
        rowId = (after ?: before)!!["id"].toString().trim('"'),
        role = role ?: JournalTables.roleOf(table, before, after),
        before = before,
        after = after,
    )

    @Test
    fun `T601 equal rows - the revert writes the before content back`() {
        val c = change("food_entry", yogurt, yogurtDeleted)
        val plan = Revert.plan(listOf(c), mapOf(c.key to yogurtDeleted.withStamp(21L)))
        assertThat(plan).isInstanceOf(RevertPlan.Ready::class.java)
        val write = (plan as RevertPlan.Ready).writes.single()
        assertThat(write.values["deletedAt"]).isEqualTo(JsonNull)
        assertThat(write.tombstone).isFalse()
        assertThat(write.values.containsKey("updatedAt")).isFalse()
    }

    @Test
    fun `T601 a row changed since - Changed, nothing written`() {
        val c = change("food_entry", yogurt, yogurtDeleted)
        val edited = row("id" to "e1", "updatedAt" to 30L, "deletedAt" to 20L, "mealSlot" to "LUNCH")
        val plan = Revert.plan(listOf(c), mapOf(c.key to edited))
        assertThat(plan).isEqualTo(RevertPlan.Changed(listOf(c.key)))
    }

    @Test
    fun `R16 a bookkeeping column touched since (a Claude round's ref) doesn't block the revert, and stays`() {
        val snap = row("id" to "e1", "updatedAt" to 10L, "deletedAt" to null, "claudeRef" to null, "importedAt" to null)
        val c = change("food_entry", null, snap)
        val rounded =
            row("id" to "e1", "updatedAt" to 30L, "deletedAt" to null, "claudeRef" to "r1", "importedAt" to null)
        val plan = Revert.plan(listOf(c), mapOf(c.key to rounded))
        assertThat(plan).isInstanceOf(RevertPlan.Ready::class.java)
        assertThat((plan as RevertPlan.Ready).writes.single().tombstone).isTrue()

        // An edit reverted after a round: the content goes back, the round's ref is kept.
        val before = row("id" to "e2", "updatedAt" to 10L, "mealSlot" to "SNACK", "claudeRef" to null)
        val after = row("id" to "e2", "updatedAt" to 20L, "mealSlot" to "LUNCH", "claudeRef" to null)
        val edit = change("food_entry", before, after)
        val now = row("id" to "e2", "updatedAt" to 30L, "mealSlot" to "LUNCH", "claudeRef" to "r1")
        val write = (Revert.plan(listOf(edit), mapOf(edit.key to now)) as RevertPlan.Ready).writes.single()
        assertThat(write.values["mealSlot"]).isEqualTo(JsonPrimitive("SNACK"))
        assertThat(write.values.containsKey("claudeRef")).isFalse()
    }

    @Test
    fun `T601 a row absent now - Changed (deletes are tombstones, a missing row is never guessed)`() {
        val c = change("food_entry", yogurt, yogurtDeleted)
        assertThat(Revert.plan(listOf(c), emptyMap())).isEqualTo(RevertPlan.Changed(listOf(c.key)))
    }

    @Test
    fun `T601 an added row - the revert tombstones it, never a hard delete`() {
        val c = change("food_entry", null, yogurt)
        val plan = Revert.plan(listOf(c), mapOf(c.key to yogurt)) as RevertPlan.Ready
        assertThat(plan.writes.single().tombstone).isTrue()
    }

    @Test
    fun `T601 TOUCH rows are recorded but never checked or reverted`() {
        val before = row("id" to "e1", "updatedAt" to 1L, "importedAt" to null)
        val after = row("id" to "e1", "updatedAt" to 2L, "importedAt" to 2L)
        assertThat(JournalTables.roleOf("food_entry", before, after)).isEqualTo(Role.TOUCH)
        val c = change("food_entry", before, after)
        val plan = Revert.plan(listOf(c), mapOf(c.key to row("id" to "e1", "updatedAt" to 9L))) as RevertPlan.Ready
        assertThat(plan.writes).isEmpty()
        assertThat(JournalTables.roleOf("fast_log", null, after)).isEqualTo(Role.TOUCH)
    }

    @Test
    fun `T601 DELTA - library use counts are reverted as an inverse, later uses are kept`() {
        val before = row("id" to "f1", "updatedAt" to 1L, "useCount" to 3, "lastUsedAt" to 100L)
        val after = row("id" to "f1", "updatedAt" to 2L, "useCount" to 4, "lastUsedAt" to 200L)
        assertThat(JournalTables.roleOf("library_food", before, after)).isEqualTo(Role.DELTA)
        val c = change("library_food", before, after)
        // used twice more since: useCount 6, lastUsedAt 300
        val now = row("id" to "f1", "updatedAt" to 5L, "useCount" to 6, "lastUsedAt" to 300L)
        val w = (Revert.plan(listOf(c), mapOf(c.key to now)) as RevertPlan.Ready).writes.single()
        assertThat(w.values["useCount"]).isEqualTo(JsonPrimitive(5))
        assertThat(w.applyTo(now, 6L)["lastUsedAt"]).isEqualTo(JsonPrimitive(300L)) // changed since: kept
    }

    @Test
    fun `T601 DELTA - a count never goes below zero, and a learned food unchanged since is tombstoned`() {
        val after = row("id" to "f1", "updatedAt" to 2L, "useCount" to 1, "deletedAt" to null)
        val c = change("library_food", null, after)
        val same = (Revert.plan(listOf(c), mapOf(c.key to after.withStamp(3L))) as RevertPlan.Ready).writes.single()
        assertThat(same.tombstone).isTrue()
        val usedAgain = row("id" to "f1", "updatedAt" to 4L, "useCount" to 2, "deletedAt" to null)
        val w = (Revert.plan(listOf(c), mapOf(c.key to usedAgain)) as RevertPlan.Ready).writes.single()
        assertThat(w.tombstone).isFalse()
        assertThat(w.values["useCount"]).isEqualTo(JsonPrimitive(1))
        val zero = row("id" to "f1", "updatedAt" to 4L, "useCount" to 0, "deletedAt" to null)
        val z = (Revert.plan(listOf(c), mapOf(c.key to zero)) as RevertPlan.Ready).writes.single()
        assertThat(z.values["useCount"]).isEqualTo(JsonPrimitive(0))
    }

    @Test
    fun `T601 day_status is compared and reverted field-wise, skipped slots as a set`() {
        val before = row("id" to "d", "updatedAt" to 1L, "state" to null, "skippedSlots" to "")
        val after = row("id" to "d", "updatedAt" to 2L, "state" to null, "skippedSlots" to "BREAKFAST")
        val c = change("day_status", before, after)
        // later: lunch skipped too and the day closed (another group)
        val now = row("id" to "d", "updatedAt" to 5L, "state" to "PARTIAL", "skippedSlots" to "BREAKFAST,LUNCH")
        val w = (Revert.plan(listOf(c), mapOf(c.key to now)) as RevertPlan.Ready).writes.single()
        assertThat(w.values["skippedSlots"]).isEqualTo(JsonPrimitive("LUNCH"))
        assertThat(w.applyTo(now, 6L)["state"]).isEqualTo(JsonPrimitive("PARTIAL")) // not this group's field: kept
    }

    @Test
    fun `T601 day_status - a field changed since blocks the revert`() {
        val before = row("id" to "d", "updatedAt" to 1L, "state" to null, "markedComplete" to false)
        val after = row("id" to "d", "updatedAt" to 2L, "state" to "COMPLETE", "markedComplete" to true)
        val c = change("day_status", before, after)
        val reopened = row("id" to "d", "updatedAt" to 3L, "state" to null, "markedComplete" to false)
        assertThat(Revert.plan(listOf(c), mapOf(c.key to reopened))).isInstanceOf(RevertPlan.Changed::class.java)
    }

    @Test
    fun `T601 day_status created by the group - the revert writes the no-state defaults, never a tombstone`() {
        val after = row(
            "id" to "d",
            "updatedAt" to 2L,
            "state" to "COMPLETE",
            "markedComplete" to true,
            "skippedSlots" to "",
        )
        val c = change("day_status", null, after)
        val w = (Revert.plan(listOf(c), mapOf(c.key to after)) as RevertPlan.Ready).writes.single()
        assertThat(w.tombstone).isFalse()
        assertThat(w.values["state"]).isEqualTo(JsonNull)
        assertThat(w.values["markedComplete"]).isEqualTo(JsonPrimitive(false))
    }

    @Test
    fun `T601 a mixed group is all or nothing`() {
        val item = row("id" to "i1", "updatedAt" to 10L, "deletedAt" to null, "kcal" to 150.0)
        val itemDel = row("id" to "i1", "updatedAt" to 20L, "deletedAt" to 20L, "kcal" to 150.0)
        val a = change("food_entry", yogurt, yogurtDeleted)
        val b = change("food_item", item, itemDel)
        val changedItem = row("id" to "i1", "updatedAt" to 30L, "deletedAt" to 20L, "kcal" to 200.0)
        val plan = Revert.plan(listOf(a, b), mapOf(a.key to yogurtDeleted, b.key to changedItem))
        assertThat(plan).isEqualTo(RevertPlan.Changed(listOf(b.key)))
    }

    @Test
    fun `T601 revert of a revert is redo`() {
        val add = change("food_entry", null, yogurt)
        val db = mutableMapOf<RowKey, JsonObject?>(add.key to yogurt)
        val undo = (Revert.plan(listOf(add), db) as RevertPlan.Ready).writes.single()
        val undone = undo.applyTo(db[add.key], stamp = 30L)
        val revertChange = change("food_entry", yogurt, undone)
        db[add.key] = undone
        val redo = (Revert.plan(listOf(revertChange), db) as RevertPlan.Ready).writes.single()
        val redone = redo.applyTo(db[add.key], stamp = 40L)
        assertThat(redone.withoutStamp()).isEqualTo(yogurt.withoutStamp())
    }
}
