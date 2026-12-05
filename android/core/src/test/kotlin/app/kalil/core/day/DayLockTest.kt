package app.kalil.core.day

import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.Role
import app.kalil.core.journal.RowChange
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Test

/** D-94 (T612a): a closed day locks food — the one rule the food write path checks. */
class DayLockTest {
    private val closed = setOf("2026-11-07")
    private val entryDays = mapOf("e-closed" to "2026-11-07", "e-open" to "2026-11-06")

    private fun entry(id: String, before: String?, after: String?) = RowChange(
        JournalTables.FOOD_ENTRY,
        id,
        Role.ROW,
        before?.let { JsonObject(mapOf("id" to JsonPrimitive(id), "logicalDay" to JsonPrimitive(it))) },
        after?.let {
            JsonObject(
                mapOf(
                    "id" to JsonPrimitive(id),
                    "logicalDay" to JsonPrimitive(it),
                    "kcal" to JsonPrimitive(1),
                ),
            )
        },
    )

    private fun item(id: String, entryId: String) = RowChange(
        JournalTables.FOOD_ITEM,
        id,
        Role.ROW,
        null,
        JsonObject(mapOf("id" to JsonPrimitive(id), "entryId" to JsonPrimitive(entryId))),
    )

    private fun lockedDay(rows: List<RowChange>, revert: Boolean = false, closedAtEnd: Set<String> = closed) =
        DayLock.lockedDay(
            rows,
            revert,
            entryDay = entryDays::get,
            closedAtStart = { it in closed },
            closedAtEnd = { it in closedAtEnd },
        )

    @Test
    fun `D-94 adding, editing or deleting food on a closed day is refused`() {
        assertThat(lockedDay(listOf(entry("new", null, "2026-11-07")))).isEqualTo("2026-11-07") // add
        assertThat(lockedDay(listOf(entry("e", "2026-11-07", "2026-11-07")))).isEqualTo("2026-11-07") // edit / delete
        assertThat(lockedDay(listOf(item("i", "e-closed")))).isEqualTo("2026-11-07") // an item of its entry
    }

    @Test
    fun `D-94 a move or copy into the closed day, or out of it, is refused`() {
        assertThat(lockedDay(listOf(entry("e", "2026-11-06", "2026-11-07")))).isEqualTo("2026-11-07")
        assertThat(lockedDay(listOf(entry("e", "2026-11-07", "2026-11-06")))).isEqualTo("2026-11-07")
    }

    @Test
    fun `D-94 an open day, plain water and weight are never locked`() {
        assertThat(lockedDay(listOf(entry("e", null, "2026-11-06"), item("i", "e-open")))).isNull()
        val water = RowChange(JournalTables.WATER_ENTRY, "w1", Role.ROW, null, JsonObject(emptyMap()))
        assertThat(lockedDay(listOf(water))).isNull() // plain water: no food entry
        val weight = RowChange(JournalTables.WEIGHT_ENTRY, "w", Role.ROW, null, JsonObject(emptyMap()))
        assertThat(lockedDay(listOf(weight))).isNull()
    }

    @Test
    fun `D-94 owner D11-03 - a revert that leaves the day closed at its end asks`() {
        // An undo, a redo („הוסף שוב“) or a restore of food on a day that is closed before and after the revert.
        assertThat(lockedDay(listOf(entry("e", "2026-11-07", "2026-11-07")), revert = true)).isEqualTo("2026-11-07")
        assertThat(lockedDay(listOf(item("i", "e-closed")), revert = true)).isEqualTo("2026-11-07")
    }

    @Test
    fun `D-94 owner D11-03 - a revert that opens the day (undo of the close) passes`() {
        // The close's group logged estimated food; its revert removes it and the day is open at the end.
        val rows = listOf(entry("est", "2026-11-07", "2026-11-07"))
        assertThat(lockedDay(rows, revert = true, closedAtEnd = emptySet())).isNull()
        // A redo of a close: open when it began, closed at its end — the close itself, never asked.
        assertThat(
            DayLock.lockedDay(
                rows,
                revert = true,
                entryDay = entryDays::get,
                closedAtStart = { false },
                closedAtEnd = { true },
            ),
        ).isNull()
    }

    @Test
    fun `D-94 owner 2026-12-04 - a drink with calories locks like food`() {
        val water = RowChange(
            JournalTables.WATER_ENTRY,
            "w1",
            Role.ROW,
            null,
            JsonObject(mapOf("foodEntryId" to JsonPrimitive("new"))),
        )
        assertThat(lockedDay(listOf(water, entry("new", null, "2026-11-07")))).isEqualTo("2026-11-07")
    }

    @Test
    fun `D-94 closed means any state - complete, partial, fasted - or a 1_6 complete mark`() {
        DayStateKind.entries.forEach { assertThat(DayLock.isClosed(it, markedComplete = false)).isTrue() }
        assertThat(DayLock.isClosed(null, markedComplete = true)).isTrue()
        assertThat(DayLock.isClosed(null, markedComplete = false)).isFalse() // reopened, or never closed
    }
}
