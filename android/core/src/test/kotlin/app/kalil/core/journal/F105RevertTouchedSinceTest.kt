package app.kalil.core.journal

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Test

/**
 * F1-05 (H1-2): an undo is refused when a row it would write was changed after the group — also when the later
 * change only TOUCHed it, as adding an item to a meal does (the meal's stamp moves, its content doesn't). Undoing the
 * meal add then would leave the new item live under a deleted meal. A later group that was itself undone, a later
 * bookkeeping-only group (a Claude round's ref, R16) and the newest group (the bar's Undo) never block.
 */
class F105RevertTouchedSinceTest {
    private fun row(vararg pairs: Pair<String, Any?>) = JsonObject(
        pairs.associate { (k, v) ->
            k to when (v) {
                null -> JsonNull
                is Number -> JsonPrimitive(v)
                else -> JsonPrimitive(v.toString())
            }
        },
    )

    private val meal = row("id" to "e1", "updatedAt" to 10L, "deletedAt" to null, "mealSlot" to "LUNCH")
    private val mealLater = row("id" to "e1", "updatedAt" to 20L, "deletedAt" to null, "mealSlot" to "LUNCH")
    private val rice = row("id" to "i1", "updatedAt" to 10L, "deletedAt" to null, "entryId" to "e1", "kcal" to 260)
    private val salad = row("id" to "i2", "updatedAt" to 20L, "deletedAt" to null, "entryId" to "e1", "kcal" to 80)

    /** G1: the meal add — the meal and its first item. */
    private val g1 = listOf(
        RowChange(JournalTables.FOOD_ENTRY, "e1", Role.ROW, null, meal),
        RowChange(JournalTables.FOOD_ITEM, "i1", Role.ROW, null, rice),
    )

    /** G2: an item added to that meal later — the item is the change, the meal only TOUCHed. */
    private val g2 = LaterGroup(
        "g2",
        revertsGroupId = null,
        rows = listOf(
            RowKey(JournalTables.FOOD_ITEM, "i2") to Role.ROW,
            RowKey(JournalTables.FOOD_ENTRY, "e1") to Role.TOUCH,
        ),
    )

    private val now = mapOf(
        RowKey(JournalTables.FOOD_ENTRY, "e1") to mealLater,
        RowKey(JournalTables.FOOD_ITEM, "i1") to rice,
    )

    @Test
    fun `F1-05 undo of a meal add after an item was added to it is refused - the meal is the row changed since`() {
        val plan = Revert.plan(g1, now, later = listOf(g2))
        assertThat(plan).isEqualTo(RevertPlan.Changed(listOf(RowKey(JournalTables.FOOD_ENTRY, "e1"))))
    }

    @Test
    fun `F1-05 once that later item add was itself undone, the meal add can be undone`() {
        val undo2 = LaterGroup(
            "r2",
            revertsGroupId = "g2",
            rows = listOf(
                RowKey(JournalTables.FOOD_ITEM, "i2") to Role.ROW,
                RowKey(JournalTables.FOOD_ENTRY, "e1") to Role.TOUCH,
            ),
        )
        assertThat(Revert.plan(g1, now, later = listOf(g2, undo2))).isInstanceOf(RevertPlan.Ready::class.java)
        // …and redone again (a revert of that revert): refused again.
        val redo2 = LaterGroup("r3", revertsGroupId = "r2", rows = g2.rows)
        assertThat(Revert.plan(g1, now, later = listOf(g2, undo2, redo2)))
            .isEqualTo(RevertPlan.Changed(listOf(RowKey(JournalTables.FOOD_ENTRY, "e1"))))
    }

    @Test
    fun `F1-05 R16 a later bookkeeping-only group (a Claude round) never blocks`() {
        val round = LaterGroup("g3", null, listOf(RowKey(JournalTables.FOOD_ENTRY, "e1") to Role.TOUCH))
        assertThat(Revert.plan(g1, now, later = listOf(round))).isInstanceOf(RevertPlan.Ready::class.java)
    }

    @Test
    fun `F1-05 the newest group - the later item add itself - still undoes`() {
        val g2Rows = listOf(
            RowChange(JournalTables.FOOD_ITEM, "i2", Role.ROW, null, salad),
            RowChange(JournalTables.FOOD_ENTRY, "e1", Role.TOUCH, meal, mealLater),
        )
        val current = mapOf(
            RowKey(JournalTables.FOOD_ITEM, "i2") to salad,
            RowKey(JournalTables.FOOD_ENTRY, "e1") to mealLater,
        )
        assertThat(Revert.plan(g2Rows, current, later = emptyList())).isInstanceOf(RevertPlan.Ready::class.java)
    }
}
