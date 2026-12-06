package app.kalil.core.journal

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Test

/**
 * F1-15 (H1-4, FR-H41): a My foods edit is a group of library rows only (DELTA). Its definition (name, values,
 * portions…) is his content: undone only while unchanged since, else refused like any row — never a revert that
 * writes nothing and is journaled as done. Use counts and the remembered amount stay an inverse (later uses kept).
 */
class F115DeltaPreconditionTest {
    private fun row(vararg pairs: Pair<String, Any?>) = JsonObject(
        pairs.associate { (k, v) ->
            k to when (v) {
                null -> JsonNull
                is Number -> JsonPrimitive(v)
                else -> JsonPrimitive(v.toString())
            }
        },
    )

    private fun lib(before: JsonObject?, after: JsonObject) =
        RowChange("library_food", "f1", JournalTables.roleOf("library_food", before, after), before, after)

    private val v1 = row("id" to "f1", "updatedAt" to 1L, "name" to "Rice", "kcalPerServing" to 130.0, "useCount" to 2)
    private val v2 = row("id" to "f1", "updatedAt" to 2L, "name" to "Rice", "kcalPerServing" to 150.0, "useCount" to 2)

    @Test
    fun `F1-15 a My foods edit edited again since is refused, nothing written`() {
        val edit = lib(v1, v2)
        val again = row("id" to "f1", "updatedAt" to 3L, "name" to "Rice", "kcalPerServing" to 170.0, "useCount" to 2)
        assertThat(Revert.plan(listOf(edit), mapOf(edit.key to again))).isEqualTo(RevertPlan.Changed(listOf(edit.key)))
    }

    @Test
    fun `F1-15 a My foods edit unchanged since goes back, a use since is kept`() {
        val edit = lib(v1, v2)
        val usedSince =
            row("id" to "f1", "updatedAt" to 3L, "name" to "Rice", "kcalPerServing" to 150.0, "useCount" to 3)
        val w = (Revert.plan(listOf(edit), mapOf(edit.key to usedSince)) as RevertPlan.Ready).writes.single()
        assertThat(w.values["kcalPerServing"]).isEqualTo(JsonPrimitive(130.0))
        assertThat(w.applyTo(usedSince, 4L)["useCount"]).isEqualTo(JsonPrimitive(3))
    }

    @Test
    fun `F1-15 a new My food renamed since is refused (not a write of nothing)`() {
        val created = lib(null, row("id" to "f1", "updatedAt" to 1L, "name" to "Rice", "deletedAt" to null))
        val renamed = row("id" to "f1", "updatedAt" to 2L, "name" to "Brown rice", "deletedAt" to null)
        assertThat(Revert.plan(listOf(created), mapOf(created.key to renamed)))
            .isEqualTo(RevertPlan.Changed(listOf(created.key)))
    }

    @Test
    fun `F1-15 a My food gone since is refused`() {
        val edit = lib(v1, v2)
        assertThat(Revert.plan(listOf(edit), emptyMap())).isEqualTo(RevertPlan.Changed(listOf(edit.key)))
    }

    @Test
    fun `F1-15 a log's library side effect stays an inverse though a later log relearned the values`() {
        val entry = RowChange("food_entry", "e1", Role.ROW, null, row("id" to "e1", "updatedAt" to 2L))
        val learned = lib(v1, v2.let { JsonObject(it + ("useCount" to JsonPrimitive(3))) })
        val relearned =
            row("id" to "f1", "updatedAt" to 5L, "name" to "Rice", "kcalPerServing" to 170.0, "useCount" to 4)
        val plan = Revert.plan(
            listOf(entry, learned),
            mapOf(entry.key to row("id" to "e1", "updatedAt" to 2L), learned.key to relearned),
        ) as RevertPlan.Ready
        val w = plan.writes.single { it.table == "library_food" }
        assertThat(w.values["useCount"]).isEqualTo(JsonPrimitive(3))
        assertThat(w.values.containsKey("kcalPerServing")).isFalse()
    }
}
