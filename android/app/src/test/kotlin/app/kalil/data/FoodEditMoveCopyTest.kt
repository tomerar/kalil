package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.CopyPlan
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.FastingConfigEntity
import app.kalil.data.repo.EditOutcome
import app.kalil.data.repo.EntryEdit
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

/** T402 (FR-L02, G19, G20): edit, move, copy, duplicate and batch delete — one write path, one Undo per action. */
@RunWith(AndroidJUnit4::class)
class FoodEditMoveCopyTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val food = FoodRepository(t.db, t.dayClock)

    @After fun close() = t.close()

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)
    private val chicken = NewItem("Chicken", 150.0, 250.0, 45.0, 0.0, 6.0, ItemOrigin.MANUAL)
    private val nov7 = LocalDate.of(2026, 11, 7)

    private suspend fun meal(vararg items: NewItem, slot: MealSlot = MealSlot.LUNCH) =
        food.log(FoodSource.MANUAL, items.toList(), slot = slot)

    private fun edit(e: app.kalil.data.repo.EntryWithItems, change: EntryEdit.() -> EntryEdit = { this }) =
        EntryEdit(e.entry.mealSlot, e.items, note = e.entry.note).change()

    private fun fastingTonight() = t.db.fastingConfigDao().let {
        kotlinx.coroutines.runBlocking {
            it.upsert(
                FastingConfigEntity(
                    createdAt = 0,
                    updatedAt = 0,
                    mode = FastingMode.INTERMITTENT,
                    windowStartMin = 8 * 60,
                    windowEndMin = 20 * 60,
                ),
            )
        }
    }

    private suspend fun tonightsFast() = t.db.fastLogDao().all().maxBy { it.startAt }.status

    @Test
    fun `F23_G3 T402 L2 L3 an edit re-stamps a new day and time, and one Undo brings every old value back`() = runTest {
        val id = meal(rice, chicken)
        val before = food.get(id)!!
        val out = food.saveIfUnchanged(
            id,
            before.entry.updatedAt,
            edit(before) {
                copy(
                    slot = MealSlot.DINNER,
                    day = nov7.minusDays(1),
                    time = LocalTime.of(1, 30), // after midnight → the calendar morning of the 7th
                    note = "late",
                    items = items.take(1).map { it.copy(grams = 100.0, kcal = 130.0) },
                )
            },
        ) as EditOutcome.Saved
        val after = food.get(id)!!
        assertThat(after.entry.logicalDay).isEqualTo("2026-11-06")
        assertThat(after.entry.loggedAt).isEqualTo(java.time.Instant.parse("2026-11-06T18:30:00Z").toEpochMilli())
        assertThat(after.entry.mealSlot).isEqualTo(MealSlot.DINNER)
        assertThat(after.entry.note).isEqualTo("late")
        assertThat(after.items.map { it.kcal }).containsExactly(130.0)

        assertThat(food.undo(out.undo)).isTrue()
        val back = food.get(id)!!
        assertThat(back.entry.copy(updatedAt = 0)).isEqualTo(before.entry.copy(updatedAt = 0))
        assertThat(back.items.map { it.id }).containsExactlyElementsIn(before.items.map { it.id })
        assertThat(back.kcal).isEqualTo(510.0)
        assertThat(back.entry.updatedAt).isGreaterThan(after.entry.updatedAt) // G20: stamped now, never the old one
        assertThat(food.undo(out.undo)).isFalse() // a second Undo writes nothing
    }

    @Test
    fun `F23_B1 T402 FR-L02 G21 a meal changed or deleted meanwhile is not written`() = runTest {
        val id = meal(rice)
        val loaded = food.get(id)!!
        food.save(loaded.entry, loaded.items.map { it.copy(kcal = 300.0) }) // a correction accepted meanwhile
        val changed = food.saveIfUnchanged(id, loaded.entry.updatedAt, edit(loaded))
        assertThat((changed as EditOutcome.Changed).latest.kcal).isEqualTo(300.0)
        assertThat(food.get(id)!!.kcal).isEqualTo(300.0)
        food.softDelete(id)
        val latest = food.get(id)!!
        assertThat(food.saveIfUnchanged(id, latest.entry.updatedAt, edit(loaded))).isEqualTo(EditOutcome.Gone)
        assertThat(food.get(id)!!.entry.deletedAt).isNotNull()
    }

    @Test
    fun `T402 SM-F-05 the same save twice writes once - the second finds a newer version`() = runTest {
        val id = meal(rice)
        val loaded = food.get(id)!!
        val draft = edit(loaded) { copy(items = items.map { it.copy(kcal = 200.0) }) }
        assertThat(food.saveIfUnchanged(id, loaded.entry.updatedAt, draft)).isInstanceOf(EditOutcome.Saved::class.java)
        val stamp = food.get(id)!!.entry.updatedAt
        assertThat(food.saveIfUnchanged(id, loaded.entry.updatedAt, draft))
            .isInstanceOf(EditOutcome.Changed::class.java)
        assertThat(food.get(id)!!.entry.updatedAt).isEqualTo(stamp)
    }

    @Test
    fun `F23_G3 T402 SM-F-13 an AI meal he edits counts as confirmed, a new time recomputes off-schedule`() = runTest {
        val id = food.log(FoodSource.PHOTO, listOf(rice), slot = MealSlot.LUNCH, aiStatus = AiStatus.FAILED)
        val e = food.get(id)!!
        food.saveIfUnchanged(id, e.entry.updatedAt, edit(e) { copy(time = LocalTime.of(13, 0)) })
        assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
    }

    @Test
    fun `F24_R1 T402 L4 move keeps the fast consistent and one Undo brings it back`() = runTest {
        fastingTonight()
        t.advance(9 * 3_600_000L) // 22:00, inside tonight's fast
        val id = meal(rice, slot = MealSlot.SNACK)
        assertThat(tonightsFast()).isEqualTo(FastStatus.BROKEN_EARLY)
        val before = food.get(id)!!

        val moved = food.move(listOf(id), CopyPlan.Target(nov7.minusDays(1), MealSlot.DINNER))!!
        val after = food.get(id)!!
        assertThat(after.entry.logicalDay).isEqualTo("2026-11-06")
        assertThat(after.entry.mealSlot).isEqualTo(MealSlot.DINNER)
        assertThat(LocalTime.ofSecondOfDay(((after.entry.loggedAt / 1000 + 7 * 3600) % 86_400))).isEqualTo(
            LocalTime.of(22, 0),
        ) // its own clock time, on the other day (G19)
        assertThat(tonightsFast()).isEqualTo(FastStatus.ACTIVE) // the meal left the fast → it reopens

        assertThat(food.undo(moved)).isTrue()
        assertThat(food.get(id)!!.entry.copy(updatedAt = 0)).isEqualTo(before.entry.copy(updatedAt = 0))
        assertThat(tonightsFast()).isEqualTo(FastStatus.BROKEN_EARLY)
    }

    @Test
    fun `T402 L4 move to another meal on the same day keeps the moment, beyond a week is refused`() = runTest {
        val a = meal(rice)
        val b = meal(chicken)
        val at = food.get(a)!!.entry.loggedAt
        val undo = food.move(listOf(a, b), CopyPlan.Target(nov7, MealSlot.DINNER))!!
        assertThat(undo.before.map { it.entry.id }).containsExactly(a, b)
        assertThat(food.get(a)!!.entry.loggedAt).isEqualTo(at)
        assertThat(listOf(a, b).map { food.get(it)!!.entry.mealSlot }).containsExactly(MealSlot.DINNER, MealSlot.DINNER)
        food.undo(undo) // one Undo, the whole batch
        assertThat(listOf(a, b).map { food.get(it)!!.entry.mealSlot }).containsExactly(MealSlot.LUNCH, MealSlot.LUNCH)
        assertThat(food.move(listOf(a), CopyPlan.Target(nov7.plusDays(8)))).isNull()
        assertThat(food.get(a)!!.entry.logicalDay).isEqualTo("2026-11-07")
    }

    @Test
    fun `T402 G11 moving one item splits it into a new meal, and Undo puts it back`() = runTest {
        val id = meal(rice, chicken)
        val chickenId = food.get(id)!!.items.single { it.name == "Chicken" }.id
        val undo = food.moveItem(id, chickenId, CopyPlan.Target(nov7, MealSlot.DINNER))!!
        val split = food.get(undo.createdIds.single())!!
        assertThat(split.entry.mealSlot).isEqualTo(MealSlot.DINNER)
        assertThat(split.items.map { it.name }).containsExactly("Chicken")
        assertThat(split.entry.copiedFromId).isNull() // moved, not copied: it still teaches meal times
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Rice")
        val day = food.observeDay("2026-11-07").first()
        assertThat(day.sumOf { it.kcal }).isEqualTo(510.0) // nothing counted twice

        assertThat(food.undo(undo)).isTrue()
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Rice", "Chicken")
        assertThat(food.get(split.entry.id)!!.entry.deletedAt).isNotNull()
        // The only item of a meal moves the whole meal.
        val single = meal(rice)
        val only = food.moveItem(single, food.get(single)!!.items.single().id, CopyPlan.Target(nov7, MealSlot.SNACK))!!
        assertThat(only.createdIds).isEmpty()
        assertThat(food.get(single)!!.entry.mealSlot).isEqualTo(MealSlot.SNACK)
    }

    @Test
    fun `F24_G2 F24_R1 T402 L4 copy - new ids, re-stamped, copiedFromId, no ref or fingerprint, one Undo`() =
        runTest {
            val request = LogRequest(FoodSource.TEXT, listOf(rice), slot = MealSlot.BREAKFAST, fingerprint = "fp")
            val claude = (food.log(request) as LogOutcome.Logged).entryId
            t.db.foodEntryDao().upsert(food.get(claude)!!.entry.copy(claudeRef = "ref-1"))
            val lunch = meal(chicken)
            val tomorrow = nov7.plusDays(1)
            val undo = food.copy(listOf(claude, lunch), CopyPlan.Target(tomorrow))!!
            assertThat(undo.newIds).hasSize(2)
            val copies = undo.newIds.map { food.get(it)!! }
            copies.forEach { c ->
                assertThat(c.entry.id).isNoneOf(claude, lunch)
                assertThat(c.entry.logicalDay).isEqualTo("2026-11-08")
                assertThat(c.entry.loggedAt).isGreaterThan(t.clock.millis()) // planned (G19)
                assertThat(c.entry.claudeRef).isNull()
                assertThat(c.entry.claudeFingerprint).isNull()
                assertThat(c.items.map { it.entryId }.toSet()).containsExactly(c.entry.id)
            }
            assertThat(copies.map { it.entry.copiedFromId }).containsExactly(claude, lunch)
            assertThat(copies.first { it.entry.copiedFromId == claude }.entry.source).isEqualTo(FoodSource.TEXT)
            assertThat(food.importedEntry("fp")).isEqualTo(claude) // a re-import still finds the original only
            val sourceItems = food.get(lunch)!!.items.map { it.id }
            assertThat(copies.flatMap { it.items }.map { it.id }).containsNoneIn(sourceItems)

            assertThat(food.undo(undo)).isTrue()
            assertThat(undo.newIds.map { food.get(it)!!.entry.deletedAt }).doesNotContain(null)
            assertThat(food.get(claude)!!.entry.deletedAt).isNull()
            assertThat(food.undo(undo)).isFalse()
        }

    @Test
    fun `T402 duplicate - same day, meal and moment, a separate meal`() = runTest {
        val id = meal(rice)
        val e = food.get(id)!!.entry
        val dup = food.get(food.duplicate(id)!!.newIds.single())!!
        assertThat(dup.entry.loggedAt).isEqualTo(e.loggedAt)
        assertThat(dup.entry.mealSlot).isEqualTo(e.mealSlot)
        assertThat(dup.entry.copiedFromId).isEqualTo(id)
        assertThat(dup.kcal).isEqualTo(260.0)
        assertThat(food.observeDay("2026-11-07").first()).hasSize(2)
    }

    @Test
    fun `F24_R1 T402 L10 softDeleteMany, one Undo restores the batch, never a meal deleted before`() = runTest {
        val a = meal(rice)
        val b = meal(chicken)
        val old = meal(rice)
        food.softDelete(old) // deleted earlier, on its own
        val undo = food.softDeleteMany(listOf(a, b, old, "missing"))!!
        assertThat(undo.entryIds).containsExactly(a, b)
        assertThat(food.observeDay("2026-11-07").first()).isEmpty()
        assertThat(food.undo(undo)).isTrue()
        val live = food.observeDay("2026-11-07").first().map { it.entry.id }
        assertThat(live).containsExactly(a, b)
        assertThat(food.get(a)!!.items).hasSize(1) // its items came back with it
        assertThat(food.softDeleteMany(listOf(old))).isNull()
    }
}
