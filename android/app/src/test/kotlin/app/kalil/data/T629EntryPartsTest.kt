package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.CopyPlan
import app.kalil.core.journal.ChangeSummary
import app.kalil.core.journal.Kind
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.journal.RevertResult
import app.kalil.data.repo.EntryPart
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.qa.journalGroups
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * 012 T629 (FR-W52, A-9): item moves, copies and deletes of [EntryPart]s — keyed by item ids, through the one food
 * writer (one journal group each, its revert re-joins), the T420b drink rule re-run for several items.
 */
@RunWith(AndroidJUnit4::class)
class T629EntryPartsTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val food = FoodRepository(t.db, t.dayClock)
    private val nov7 = LocalDate.of(2026, 11, 7)

    @After fun close() = t.close()

    private suspend fun meal(vararg names: String, source: FoodSource = FoodSource.CLAUDE): String =
        (
            food.log(
                LogRequest(
                    source,
                    names.map { NewItem(it, 100.0, 150.0, 5.0, 10.0, 3.0, ItemOrigin.AI) },
                    MealSlot.LUNCH,
                    claudeRef = "m-1".takeIf { source == FoodSource.CLAUDE },
                ),
            ) as LogOutcome.Logged
        ).entryId

    private suspend fun itemId(entry: String, name: String) = food.get(entry)!!.items.single { it.name == name }.id

    private suspend fun live() = food.observeDay("2026-11-07").first()

    private fun lastSummary(): ChangeSummary {
        val group = t.db.journalGroups().last().groupId
        val row = kotlinx.coroutines.runBlocking { t.db.changeJournalDao().all() }.first { it.groupId == group }
        return ChangeSummary.decode(row.summaryJson)!!
    }

    @Test
    fun `F69_R1 two items of a 4-item meal move as ONE new meal - one MOVE group of 2, revert re-joins`() = runTest {
        val id = meal("Hummus", "Pita", "Salad", "Falafel")
        val chosen = setOf(itemId(id, "Pita"), itemId(id, "Salad"))
        val before = t.db.journalGroups().size
        val undo = food.moveParts(listOf(EntryPart(id, chosen)), CopyPlan.Target(nov7, MealSlot.DINNER))!!
        val split = undo.createdIds.single()
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Hummus", "Falafel")
        assertThat(food.get(split)!!.items.map { it.id }).containsExactlyElementsIn(chosen) // ids kept (A-9)
        assertThat(food.get(split)!!.entry.mealSlot).isEqualTo(MealSlot.DINNER)
        assertThat(food.get(split)!!.entry.claudeRef).isNull()
        assertThat(t.db.journalGroups()).hasSize(before + 1)
        val s = lastSummary()
        assertThat(s.kind).isEqualTo(Kind.MOVE)
        assertThat(s.count).isEqualTo(2)
        assertThat(s.toSlot).isEqualTo(MealSlot.DINNER)
        // The revert re-joins them (FR-W52).
        assertThat(food.revertGroup(undo.groupId!!)).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Hummus", "Pita", "Salad", "Falafel")
        assertThat(food.get(split)!!.entry.deletedAt).isNotNull()
        assertThat(live()).hasSize(1)
    }

    @Test
    fun `BUG-108 PT-4 a waiting photo selected with an item row - both move, the photo whole`() = runTest {
        val photo = (
            food.snap(app.kalil.data.repo.SnapRequest("snap-1", "/photos/snap-1.jpg", MealSlot.LUNCH)) as
                LogOutcome.Logged
        ).entryId
        val id = meal("Hummus", "Pita", "Salad")
        val pita = itemId(id, "Pita")
        // Today's selection of the photo's row and one item row (TodayViewModel.partsOf): the photo names no items.
        val undo = food.moveParts(
            listOf(EntryPart(photo), EntryPart(id, setOf(pita))),
            CopyPlan.Target(nov7, MealSlot.DINNER),
        )!!
        assertThat(food.get(photo)!!.entry.mealSlot).isEqualTo(MealSlot.DINNER)
        assertThat(food.get(photo)!!.items).isEmpty()
        assertThat(food.get(undo.createdIds.single())!!.items.map { it.id }).containsExactly(pita)
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Hummus", "Salad")
        assertThat(lastSummary().kind).isEqualTo(Kind.MOVE)
        // move() is moveParts of whole meals now (one writer path): the photo goes back to lunch on its own.
        assertThat(food.move(listOf(photo), CopyPlan.Target(nov7, MealSlot.LUNCH))!!.createdIds).isEmpty()
        assertThat(food.get(photo)!!.entry.mealSlot).isEqualTo(MealSlot.LUNCH)
    }

    @Test
    fun `A-9 moveItem is moveParts of one - the only item of a meal moves the meal itself`() = runTest {
        val id = meal("Soup", source = FoodSource.MANUAL)
        val undo = food.moveItem(id, itemId(id, "Soup"), CopyPlan.Target(nov7, MealSlot.DINNER))!!
        assertThat(undo.createdIds).isEmpty()
        assertThat(food.get(id)!!.entry.mealSlot).isEqualTo(MealSlot.DINNER)
    }

    @Test
    fun `FR-W52 every item of a meal chosen = the meal moves (no split)`() = runTest {
        val id = meal("Hummus", "Pita")
        val all = food.get(id)!!.items.map { it.id }.toSet()
        val undo = food.moveParts(listOf(EntryPart(id, all)), CopyPlan.Target(nov7, MealSlot.DINNER))!!
        assertThat(undo.createdIds).isEmpty()
        assertThat(food.get(id)!!.entry.mealSlot).isEqualTo(MealSlot.DINNER)
        assertThat(food.get(id)!!.items).hasSize(2)
    }

    @Test
    fun `FR-W52 deleting one item keeps the meal - DELETE group naming the item - revert brings it back`() = runTest {
        val id = meal("Hummus", "Pita", "Salad")
        val undo = food.deleteParts(listOf(EntryPart(id, setOf(itemId(id, "Salad")))))!!
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Hummus", "Pita")
        val s = lastSummary()
        assertThat(s.kind).isEqualTo(Kind.DELETE)
        assertThat(s.names).containsExactly("Salad")
        food.revertGroup(undo.groupId!!)
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Hummus", "Pita", "Salad")
    }

    @Test
    fun `FR-W52 deleting the last items of a meal deletes the meal`() = runTest {
        val id = meal("Hummus", "Pita")
        food.deleteParts(listOf(EntryPart(id, food.get(id)!!.items.map { it.id }.toSet())))
        assertThat(food.get(id)!!.entry.deletedAt).isNotNull()
        assertThat(live()).isEmpty()
        assertThat(lastSummary().count).isEqualTo(2)
    }

    @Test
    fun `F69_B1 the last item of a meal deleted - the meal is gone, its undo brings the meal and the item back`() =
        runTest {
            val id = meal("Hummus", "Pita")
            food.deleteParts(listOf(EntryPart(id, setOf(itemId(id, "Pita")))))
            val hummus = itemId(id, "Hummus")
            val undo = food.deleteParts(listOf(EntryPart(id, setOf(hummus))))!!
            assertThat(food.get(id)!!.entry.deletedAt).isNotNull()
            assertThat(live()).isEmpty()
            assertThat(food.revertGroup(undo.groupId!!)).isInstanceOf(RevertResult.Reverted::class.java)
            assertThat(food.get(id)!!.entry.deletedAt).isNull()
            assertThat(food.get(id)!!.items.map { it.id }).containsExactly(hummus)
            assertThat(live().map { it.entry.id }).containsExactly(id)
        }

    @Test
    fun `F69_M1 two items from two meals moved to dinner - one group, its undo puts each back in its own meal`() =
        runTest {
            val a = meal("Hummus", "Pita", "Salad")
            val b = meal("Toast", "Jam")
            val pita = itemId(a, "Pita")
            val jam = itemId(b, "Jam")
            val before = t.db.journalGroups().size
            val undo = food.moveParts(
                listOf(EntryPart(a, setOf(pita)), EntryPart(b, setOf(jam))),
                CopyPlan.Target(nov7, MealSlot.DINNER),
            )!!
            assertThat(t.db.journalGroups()).hasSize(before + 1)
            assertThat(food.get(a)!!.items.map { it.name }).containsExactly("Hummus", "Salad")
            assertThat(food.get(b)!!.items.map { it.name }).containsExactly("Toast")
            val dinner = live().filter { it.entry.mealSlot == MealSlot.DINNER }
            assertThat(dinner.flatMap { it.items }.map { it.id }).containsExactly(pita, jam)
            assertThat(food.revertGroup(undo.groupId!!)).isInstanceOf(RevertResult.Reverted::class.java)
            assertThat(food.get(a)!!.items.map { it.id }).contains(pita)
            assertThat(food.get(a)!!.items).hasSize(3)
            assertThat(food.get(b)!!.items.map { it.id }).contains(jam)
            assertThat(food.get(b)!!.items).hasSize(2)
            assertThat(live().map { it.entry.id }).containsExactly(a, b)
        }

    @Test
    fun `FR-W52 an item and a whole meal deleted together are one group`() = runTest {
        val a = meal("Hummus", "Pita", "Salad")
        val b = meal("Toast", source = FoodSource.MANUAL)
        val before = t.db.journalGroups().size
        food.deleteParts(listOf(EntryPart(a, setOf(itemId(a, "Pita"))), EntryPart(b)))
        assertThat(t.db.journalGroups()).hasSize(before + 1)
        assertThat(lastSummary().kind).isEqualTo(Kind.DELETE)
        assertThat(lastSummary().count).isEqualTo(2)
        assertThat(live().map { it.entry.id }).containsExactly(a)
    }

    @Test
    fun `FR-W52 copying one item copies only it - copiedFromId set, the source untouched`() = runTest {
        val id = meal("Hummus", "Pita", "Salad")
        val undo = food.copyParts(
            listOf(EntryPart(id, setOf(itemId(id, "Pita")))),
            listOf(CopyPlan.Target(nov7.plusDays(1))),
        )!!
        val copy = food.get(undo.newIds.single())!!
        assertThat(copy.items.map { it.name }).containsExactly("Pita")
        assertThat(copy.entry.copiedFromId).isEqualTo(id)
        assertThat(copy.entry.logicalDay).isEqualTo("2026-11-08")
        assertThat(food.get(id)!!.items).hasSize(3)
        assertThat(lastSummary().kind).isEqualTo(Kind.COPY)
    }

    @Test
    fun `CR-02 a duplicate with an action id copies once`() = runTest {
        val id = meal("Hummus", "Pita")
        val part = listOf(EntryPart(id, setOf(itemId(id, "Pita"))))
        val target = listOf(CopyPlan.Target(nov7))
        assertThat(food.copyParts(part, target, "dup-1")).isNotNull()
        assertThat(food.copyParts(part, target, "dup-1")).isNull()
        assertThat(live()).hasSize(2)
    }

    @Test
    fun `T420b G13 re-run - a moved drink item takes its drink, a partial copy copies only its own`() =
        runTest {
            val m = SkillFixtures.meal(SkillFixtures.shakshuka, "shakshuka-a1b2c3")
            val items = SkillFixtures.items(m) + SkillFixtures.items(SkillFixtures.meal(SkillFixtures.latte, "x-1"))
            val id = (food.log(LogRequest(FoodSource.CLAUDE, items, MealSlot.BREAKFAST)) as LogOutcome.Logged).entryId
            val e = food.get(id)!!
            val latte = e.items.single { it.name == "לאטה" }
            val other = e.items.first { it.id != latte.id }
            val drinks = suspend { t.db.waterEntryDao().all().filter { it.deletedAt == null } }
            val undo = food.moveParts(
                listOf(EntryPart(id, setOf(latte.id, other.id))),
                CopyPlan.Target(nov7, MealSlot.SNACK),
            )!!
            val split = undo.createdIds.single()
            assertThat(drinks().single().foodEntryId).isEqualTo(split)
            assertThat(drinks().single().foodItemId).isEqualTo(latte.id)
            food.revertGroup(undo.groupId!!)
            assertThat(drinks().single().foodEntryId).isEqualTo(id)
            // A copy of an item that owns no drink brings no drink along.
            food.copyParts(listOf(EntryPart(id, setOf(other.id))), listOf(CopyPlan.Target(nov7)))
            assertThat(drinks()).hasSize(1)
            // A copy of the latte item copies its drink.
            food.copyParts(listOf(EntryPart(id, setOf(latte.id))), listOf(CopyPlan.Target(nov7)))
            assertThat(drinks()).hasSize(2)
        }
}
