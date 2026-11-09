package app.kalil.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.AmountUnit
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** T403 edit sheet (US-L1, G11, G21): live rescale, meal-level scale, meal/day/time/note, one write, Undo. */
@RunWith(AndroidJUnit4::class)
class EditEntryViewModelTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val food = FoodRepository(t.db, t.dayClock)
    private val undo = UndoEvents()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)
    private val chicken = NewItem("Chicken", 150.0, 250.0, 45.0, 0.0, 6.0, ItemOrigin.MANUAL)

    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(10_000) { block() } }

    private suspend fun sheet(id: String, handle: SavedStateHandle = SavedStateHandle(mapOf("entryId" to id))) =
        EditEntryViewModel(handle, food, undo, t.dayClock).also { vm -> real { vm.state.first { it.form != null } } }

    private suspend fun EditEntryViewModel.awaitDone() = real { state.first { it.done } }

    private fun EditEntryViewModel.item(i: Int = 0) = state.value.form!!.items[i]

    /** Types [text] into the amount one character at a time, as a finger does (1.0.1 lesson). */
    private fun EditEntryViewModel.type(i: Int, text: String) {
        onAmount(i, "")
        text.forEach { c -> onAmount(i, item(i).amount + c) }
    }

    @Test
    fun `F23_G1 T403 L2 the amount rescales kcal and macros live as he types, one character at a time`() = runTest {
        val vm = sheet(food.log(FoodSource.MANUAL, listOf(rice)))
        assertThat(vm.item().amount).isEqualTo("200")
        assertThat(vm.item().unit).isEqualTo(AmountUnit.GRAM)
        vm.type(0, "1")
        assertThat(vm.item().values.kcal).isEqualTo("1.3")
        vm.type(0, "150")
        assertThat(vm.item().values.kcal).isEqualTo("195")
        assertThat(vm.item().values.carbs).isEqualTo("42")
        vm.save()
        vm.awaitDone()
        val saved = food.get(vm.state.value.form!!.entryId)!!.items.single()
        assertThat(saved.grams).isEqualTo(150.0)
        assertThat(saved.kcal).isEqualTo(195.0)
        assertThat(undo.flow.first()).isInstanceOf(UndoEvent.Edited::class.java)
    }

    @Test
    fun `F23_G2 T403 L2 meal-level half and double scale every item, amounts included`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice, chicken))
        val vm = sheet(id)
        vm.scale(0.5)
        assertThat(vm.state.value.form!!.items.map { it.amount }).containsExactly("100", "75").inOrder()
        assertThat(vm.state.value.kcal).isEqualTo(255)
        vm.scale(2.0)
        vm.scale(2.0)
        assertThat(vm.state.value.kcal).isEqualTo(1020)
        vm.save()
        vm.awaitDone()
        assertThat(food.get(id)!!.kcal).isEqualTo(1020.0)
    }

    @Test
    fun `T403 L2 switching to portions keeps the values, then portions rescale the grams`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val vm = sheet(id)
        vm.onUnit(0, AmountUnit.PORTION)
        assertThat(vm.item().amount).isEqualTo("1")
        assertThat(vm.item().values.kcal).isEqualTo("260")
        vm.type(0, "2")
        assertThat(vm.item().values.kcal).isEqualTo("520")
        vm.save()
        vm.awaitDone()
        val item = food.get(id)!!.items.single()
        assertThat(item.grams).isEqualTo(400.0)
        assertThat(item.qty).isEqualTo(2.0)
        assertThat(item.unit).isEqualTo("serving")
    }

    @Test
    fun `F23_G3 T403 L3 L14 Other, a new day, time and note are saved, Undo brings the old meal back`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH)
        val before = food.get(id)!!
        val vm = sheet(id)
        vm.onSlot(MealSlot.OTHER)
        vm.stepDay(-1)
        vm.onTime(21, 15)
        vm.onNote("at Dana's")
        vm.save()
        vm.awaitDone()
        val after = food.get(id)!!.entry
        assertThat(after.mealSlot).isEqualTo(MealSlot.OTHER)
        assertThat(after.logicalDay).isEqualTo("2026-11-06")
        assertThat(after.loggedAt).isEqualTo(java.time.Instant.parse("2026-11-06T14:15:00Z").toEpochMilli())
        assertThat(after.note).isEqualTo("at Dana's")
        assertThat(food.undo(undo.flow.first())).isTrue()
        assertThat(food.get(id)!!.entry.copy(updatedAt = 0)).isEqualTo(before.entry.copy(updatedAt = 0))
    }

    @Test
    fun `T403 next day is allowed up to a week ahead (planned)`() = runTest {
        val vm = sheet(food.log(FoodSource.MANUAL, listOf(rice)))
        repeat(10) { vm.stepDay(1) }
        assertThat(vm.state.value.form!!.day).isEqualTo("2026-11-14")
        assertThat(vm.state.value.canGoLater).isFalse()
    }

    @Test
    fun `F23_E2 T403 SM-F-05 a double tap on Save writes once and offers one Undo`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val vm = sheet(id)
        vm.type(0, "100")
        vm.save()
        vm.save()
        vm.awaitDone()
        val stamp = food.get(id)!!.entry.updatedAt
        vm.save() // after done: nothing
        assertThat(food.get(id)!!.entry.updatedAt).isEqualTo(stamp)
        assertThat(t.db.foodItemDao().all().filter { it.deletedAt == null }).hasSize(1)
        assertThat(undo.flow.replayCache).hasSize(1)
    }

    @Test
    fun `T403 nothing changed - Save closes without a write or an Undo`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val stamp = food.get(id)!!.entry.updatedAt
        val vm = sheet(id)
        vm.save()
        vm.awaitDone()
        assertThat(food.get(id)!!.entry.updatedAt).isEqualTo(stamp)
        assertThat(undo.flow.replayCache).isEmpty()
    }

    @Test
    fun `F23_I1 T403 SM-F-10 the whole draft survives process death`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val handle = SavedStateHandle(mapOf("entryId" to id))
        sheet(id, handle).apply {
            type(0, "50")
            onSlot(MealSlot.DINNER)
            onNote("x")
        }
        val again = EditEntryViewModel(
            SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) }),
            food,
            undo,
            t.dayClock,
        )
        val form = again.state.value.form!!
        assertThat(form.items.single().amount).isEqualTo("50")
        assertThat(form.slot).isEqualTo(MealSlot.DINNER)
        assertThat(form.note).isEqualTo("x")
    }

    @Test
    fun `F23_B3 T403 P3 an impossible amount is marked and nothing is written`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val vm = sheet(id)
        vm.type(0, "0")
        vm.save()
        real { vm.state.first { it.rejects == 1 } }
        assertThat(vm.state.value.invalid).containsExactly(0)
        assertThat(vm.state.value.done).isFalse()
        assertThat(food.get(id)!!.items.single().grams).isEqualTo(200.0)
    }

    @Test
    fun `T403 Duplicate saves the pending edit first, then copies, with one Undo for the copy`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val vm = sheet(id)
        vm.type(0, "100")
        vm.duplicate()
        vm.awaitDone()
        val day = food.observeDay("2026-11-07").first()
        assertThat(day).hasSize(2)
        assertThat(day.map { it.kcal }).containsExactly(130.0, 130.0)
        val copied = undo.flow.first() as UndoEvent.Copied
        food.undo(copied)
        assertThat(food.observeDay("2026-11-07").first().map { it.entry.id }).containsExactly(id)
    }

    // Guard for the T403 flake's root cause (done flickered true between the pending-edit save and the copy).
    // StateFlow conflation hides the flicker from a collector, so this guards the end state; the fix is by inspection.
    @Test
    fun `T419 flake root cause - Duplicate never signals done before the copy exists`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val vm = sheet(id)
        vm.type(0, "100")
        val early = java.util.concurrent.atomic.AtomicBoolean(false)
        val watcher = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.state.collect { st ->
                // "done" while the newest Undo is still the edit's = the sheet would close before Duplicate ran.
                if (st.done && undo.flow.replayCache.lastOrNull() !is UndoEvent.Copied) early.set(true)
            }
        }
        vm.duplicate()
        vm.awaitDone()
        watcher.cancel()
        assertThat(early.get()).isFalse()
        assertThat(undo.flow.replayCache.last()).isInstanceOf(UndoEvent.Copied::class.java)
    }

    @Test
    fun `T403 Delete offers its Undo`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val vm = sheet(id)
        vm.delete()
        vm.awaitDone()
        assertThat(undo.flow.first()).isEqualTo(UndoEvent.Deleted(id))
        assertThat(food.get(id)!!.entry.deletedAt).isNotNull()
    }

    @Test
    fun `T403 G11 move this item makes it its own meal, Undo puts it back`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice, chicken), slot = MealSlot.LUNCH)
        val vm = sheet(id)
        val chickenIndex = vm.state.value.form!!.items.indexOfFirst { it.values.name == "Chicken" }
        vm.moveItem(chickenIndex, MealSlot.DINNER)
        vm.awaitDone()
        val moved = undo.flow.first() as UndoEvent.Moved
        val dinner = food.get(moved.createdIds.single())!!
        assertThat(dinner.entry.mealSlot).isEqualTo(MealSlot.DINNER)
        assertThat(dinner.items.single().name).isEqualTo("Chicken")
        food.undo(moved)
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Rice", "Chicken")
    }

    @Test
    fun `T403 an AI meal edited in the sheet is confirmed (Constitution II)`() = runTest {
        val id = food.log(FoodSource.PHOTO, listOf(rice), aiStatus = AiStatus.FAILED)
        val vm = sheet(id)
        vm.onValues(0, vm.item().values.copy(name = "Brown rice"))
        vm.save()
        vm.awaitDone()
        assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        assertThat(food.get(id)!!.items.single().name).isEqualTo("Brown rice")
    }

    /** Types into the new-item form one character at a time, field by field. */
    private fun EditEntryViewModel.typeNew(name: String, kcal: String, grams: String = "") {
        name.forEach { c -> onNewItem(state.value.newItem!!.let { it.copy(name = it.name + c) }) }
        kcal.forEach { c -> onNewItem(state.value.newItem!!.let { it.copy(kcal = it.kcal + c) }) }
        grams.forEach { c -> onNewItem(state.value.newItem!!.let { it.copy(grams = it.grams + c) }) }
    }

    @Test
    fun `F05_R1 BUG-024 an old pending photo with no items opens on Add item, saves and is confirmed`() = runTest {
        val id = food.log(FoodSource.PHOTO, emptyList(), aiStatus = AiStatus.PENDING)
        val vm = sheet(id)
        assertThat(vm.state.value.form!!.items).isEmpty()
        assertThat(vm.state.value.newItem).isNotNull() // the form is open: no dead end
        vm.typeNew("Omelette", "310", "150")
        vm.save()
        vm.awaitDone()
        val saved = food.get(id)!!
        assertThat(saved.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        assertThat(saved.counts).isTrue()
        assertThat(saved.items.single().name).isEqualTo("Omelette")
        assertThat(saved.items.single().grams).isEqualTo(150.0)
        assertThat(saved.kcal).isEqualTo(310.0)
        // Its Undo puts the photo back to waiting, with nothing in it.
        food.undo(undo.flow.first())
        assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.PENDING)
        assertThat(food.get(id)!!.items).isEmpty()
    }

    @Test
    fun `F23_B3 BUG-024 a new item is checked like manual entry - nothing written until it is right`() = runTest {
        val id = food.log(FoodSource.PHOTO, emptyList(), aiStatus = AiStatus.PENDING)
        val vm = sheet(id)
        vm.save() // nothing typed: a meal can't be saved empty
        assertThat(vm.state.value.newItemInvalid).isTrue()
        assertThat(vm.state.value.rejects).isEqualTo(1)
        vm.typeNew("", "3000") // no name, kcal above 2,500
        vm.save()
        assertThat(vm.state.value.newItemInvalid).isTrue()
        assertThat(vm.state.value.done).isFalse()
        assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.PENDING)
        assertThat(food.get(id)!!.items).isEmpty()
        vm.onNewItem(vm.state.value.newItem!!.copy(name = "Toast", kcal = "120", protein = "-1"))
        vm.save() // a negative macro
        assertThat(vm.state.value.done).isFalse()
        vm.onNewItem(vm.state.value.newItem!!.copy(protein = ""))
        vm.save() // macros are optional
        vm.awaitDone()
        assertThat(food.get(id)!!.items.single().kcal).isEqualTo(120.0)
    }

    @Test
    fun `F23_G4 BUG-024 Add item on a logged meal - two new items join it, one Undo takes both away`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH)
        val vm = sheet(id)
        assertThat(vm.state.value.newItem).isNull() // a meal with items opens without the form
        vm.startNewItem()
        vm.typeNew("Salad", "80")
        vm.startNewItem() // "+ Add another item" adds the typed one and opens the next
        assertThat(vm.state.value.form!!.items.map { it.values.name }).containsExactly("Rice", "Salad").inOrder()
        vm.typeNew("Tahini", "90", "15")
        vm.save()
        vm.awaitDone()
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Rice", "Salad", "Tahini")
        assertThat(food.get(id)!!.kcal).isEqualTo(430.0)
        food.undo(undo.flow.first())
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Rice")
    }

    @Test
    fun `F23_I1 BUG-024 a half-typed new item survives process death`() = runTest {
        val id = food.log(FoodSource.PHOTO, emptyList(), aiStatus = AiStatus.PENDING)
        val handle = SavedStateHandle(mapOf("entryId" to id))
        val vm = sheet(id, handle)
        vm.typeNew("Omel", "")
        val again = sheet(id, handle)
        assertThat(again.state.value.newItem!!.name).isEqualTo("Omel")
    }
}
