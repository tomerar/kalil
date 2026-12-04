package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.CopyPlan
import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.Kind
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.repo.WriteClock
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.random.Random

/**
 * 011 A-17 / SC-H2 (drift D11-18): an app-level revert property test over a real in-memory Room database with a fixed
 * seed. Each random user write is one group; reverting it leaves every journaled table as it was before the write, and
 * reverting the revert (the redo) leaves it as it was after — in every column except `updatedAt`.
 */
@RunWith(AndroidJUnit4::class)
class A17RevertPropertyRoomTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)
    private val water = WaterRepository(t.db.waterEntryDao(), t.dayClock, stamps, changes)
    private val weight = WeightRepository(t.db.weightEntryDao(), t.dayClock, stamps, changes)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock, stamps, changes)

    @After fun close() = t.close()

    private val tables = listOf(
        JournalTables.FOOD_ENTRY,
        JournalTables.FOOD_ITEM,
        JournalTables.WATER_ENTRY,
        JournalTables.WEIGHT_ENTRY,
        JournalTables.DAY_STATUS,
    )

    /** Every row of the journaled tables by its key, as text, without `updatedAt` (A-2: content, not the stamp). */
    private fun snapshot(): Map<String, Map<String, String>> = tables.associateWith { table ->
        t.db.openHelper.readableDatabase.query("SELECT * FROM $table").use { c ->
            buildMap {
                while (c.moveToNext()) {
                    val cols = (0 until c.columnCount).filter { c.getColumnName(it) != JournalTables.UPDATED_AT }
                    put(
                        c.getString(0),
                        cols.joinToString("|") { "${c.getColumnName(it)}=${if (c.isNull(it)) "∅" else c.getString(it)}" },
                    )
                }
            }
        }
    }

    /**
     * After an undo: every row that existed before is back exactly; a row the change created stays only as a tombstone
     * (nothing is hard-deleted, so "as before" for a new row is "deleted").
     */
    private fun assertAsBefore(n: Int, before: Map<String, Map<String, String>>, now: Map<String, Map<String, String>>) =
        tables.forEach { table ->
            val was = before.getValue(table)
            val rows = now.getValue(table)
            assertWithMessage("step $n: $table rows that existed").that(rows.filterKeys { it in was }).isEqualTo(was)
            rows.filterKeys { it !in was }.forEach { (key, row) ->
                // A-2: day_status reverts field-wise — a day row the change created stays with its fields cleared.
                val empty = table == JournalTables.DAY_STATUS &&
                    row.contains("markedComplete=false") && row.contains("state=∅") && row.endsWith("skippedSlots=")
                if (!empty) {
                    assertWithMessage("step $n: $table new row $key is a tombstone").that(row).doesNotContain("deletedAt=∅")
                }
            }
        }

    private suspend fun newestGroup(): String? = t.db.changeJournalDao().all().lastOrNull()?.groupId

    private suspend fun liveFood() = t.db.foodEntryDao().all().filter { it.deletedAt == null }.map { it.id }

    private suspend fun liveWater() = t.db.waterEntryDao().all().filter { it.deletedAt == null }.map { it.id }

    private val today = LocalDate.parse("2026-11-07")

    /** One random user write through the app's repositories; false when it had nothing to act on. */
    private suspend fun step(r: Random): Boolean {
        val slots = MealSlot.entries
        when (r.nextInt(8)) {
            0, 1 -> food.log(
                LogRequest(
                    FoodSource.MANUAL,
                    List(1 + r.nextInt(3)) { i ->
                        NewItem("Food ${r.nextInt(100)}-$i", 50.0 + r.nextInt(200), 100.0 + r.nextInt(400), 5.0, 20.0, 3.0, ItemOrigin.MANUAL)
                    },
                    slots[r.nextInt(slots.size)],
                ),
            )
            2 -> liveFood().takeIf { it.isNotEmpty() }?.let { ids -> food.softDeleteMany(listOf(ids[r.nextInt(ids.size)])) }
                ?: return false
            3 -> liveFood().takeIf { it.isNotEmpty() }?.let { ids ->
                food.move(listOf(ids[r.nextInt(ids.size)]), CopyPlan.Target(today, slots[r.nextInt(slots.size)]))
            } ?: return false
            4 -> liveFood().takeIf { it.isNotEmpty() }?.let { ids ->
                food.copy(listOf(ids[r.nextInt(ids.size)]), CopyPlan.Target(today.plusDays(1), slots[r.nextInt(slots.size)]))
            } ?: return false
            5 -> water.add(100 + 50 * r.nextInt(6))
            6 -> liveWater().takeIf { it.isNotEmpty() }?.let { ids -> water.softDelete(ids[r.nextInt(ids.size)]) }
                ?: return false
            else -> if (r.nextBoolean()) {
                weight.logToday(70.0 + r.nextInt(300) / 10.0)
            } else {
                days.skip(today.toString(), setOf(slots[r.nextInt(slots.size)]))
            }
        }
        return true
    }

    @Test
    fun `A-17 SC-H2 seeded random writes - undo restores the before, redo the after, every column but updatedAt`() =
        runTest {
            val r = Random(SEED)
            var checked = 0
            repeat(STEPS) { n ->
                val before = snapshot()
                val lastBefore = newestGroup()
                if (!step(r)) return@repeat
                val group = newestGroup()
                if (group == null || group == lastBefore) return@repeat // wrote nothing (same values)
                val after = snapshot()
                val undo = changes.revert(group)
                assertWithMessage("step $n: undo of $group").that(undo).isInstanceOf(RevertResult.Reverted::class.java)
                assertAsBefore(n, before, snapshot())
                val redo = changes.revert((undo as RevertResult.Reverted).groupId)
                assertWithMessage("step $n: redo").that(redo).isInstanceOf(RevertResult.Reverted::class.java)
                assertWithMessage("step $n: after redo").that(snapshot()).isEqualTo(after)
                checked++
            }
            assertWithMessage("groups checked").that(checked).isAtLeast(STEPS / 2)
            val kinds = t.db.changeJournalDao().all().map { it.kind }.toSet()
            assertWithMessage("kinds covered").that(kinds).containsAtLeast(Kind.ADD, Kind.DELETE, Kind.MOVE, Kind.REVERT)
        }
}

private const val SEED = 20261204
private const val STEPS = 60
