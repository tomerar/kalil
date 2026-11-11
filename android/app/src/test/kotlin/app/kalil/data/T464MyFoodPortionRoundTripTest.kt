package app.kalil.data

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSerializer
import app.kalil.backup.RestoreMode
import app.kalil.core.food.AmountUnit
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.NamedPortion
import app.kalil.core.food.Nutrients
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvents
import app.kalil.ui.edit.EditEntryViewModel
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * T464 (Goldfish 2026-11-11 #9): a named portion ("2 thin slices") keeps qty + unit + grams through every step —
 * save → edit sheet → backup JSON → restore → re-log. `unit` may hold a portion name of the linked food (backup-format
 * documentation fix, no format change); once the name left the food's portions, the UI says "serving" and the grams
 * stay the kcal source.
 */
@RunWith(AndroidJUnit4::class)
class T464MyFoodPortionRoundTripTest {
    private val phone = TestDb()
    private val other = TestDb()
    private val food = FoodRepository(phone.db, phone.dayClock)
    private val library = LibraryRepository(phone.db.libraryFoodDao(), food, phone.dayClock)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        phone.close()
        other.close()
    }

    private val thin = "פרוסה דקה" // a portion name he typed himself — not one of the unit codes

    private val bread = FoodDefinition(
        "Bread",
        FoodBasis.PER_100G,
        100.0,
        Nutrients(250.0, 9.0, 47.0, 3.0),
        portions = listOf(NamedPortion(thin, 20.0)),
    )

    private suspend fun item(o: LogOutcome?) = food.get(o!!.entryId)!!.items.single()

    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(10_000) { block() } }

    private fun sheet(id: String) =
        EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), food, UndoEvents(), phone.dayClock)
            .also { vm -> runBlocking { real { vm.state.first { it.form != null } } } }

    private fun EditEntryViewModel.typeAmount(text: String) {
        onAmount(0, "")
        text.forEach { c -> onAmount(0, state.value.form!!.items[0].amount + c) } // one character at a time
    }

    private fun EditEntryViewModel.saved() = runBlocking { real { state.first { it.done } } }

    private fun serializer(t: TestDb) = BackupSerializer(t.db, t.clock, appVersion = "1.4.1", deviceId = "d")

    @Test
    fun `T464 round trip - 2 thin slices keep qty, unit and grams from save to edit, backup, restore and re-log`() =
        runTest {
            val b = library.saveFood(MyFoodDraft(bread))!!
            // Save: the amount step logs 2 named portions.
            val logged = library.logMyFood(b.id, FoodAmount.Portion(thin, 2.0))!!
            listOf(item(logged)).single().let {
                assertThat(listOf(it.qty, it.unit, it.grams)).containsExactly(2.0, thin, 40.0).inOrder()
            }

            // Edit sheet: the portion name shows; counted in portions, 3 of them = 60 g (rescaled together).
            val vm = sheet(logged.entryId)
            assertThat(vm.state.value.form!!.items.single().unitLabel).isEqualTo(thin)
            vm.onUnit(0, AmountUnit.PORTION)
            vm.typeAmount("3")
            vm.save()
            vm.saved()
            val edited = food.get(logged.entryId)!!.items.single()
            assertThat(listOf(edited.qty, edited.unit, edited.grams)).containsExactly(3.0, thin, 60.0).inOrder()
            assertThat(edited.kcal).isWithin(1e-9).of(150.0)

            // Backup JSON: the name travels in `unit` as it is (no new field, no format change).
            val json = serializer(phone).export()
            val row = Json.parseToJsonElement(json).jsonObject["data"]!!.jsonObject["foodItems"]!!.jsonArray
                .single().jsonObject
            assertThat(row["qty"]!!.jsonPrimitive.content).isEqualTo("3.0")
            assertThat(row["unit"]!!.jsonPrimitive.content).isEqualTo(thin)
            assertThat(row["grams"]!!.jsonPrimitive.content).isEqualTo("60.0")

            // Restore on another phone: still 3 thin slices, 60 g, and its edit sheet still says so.
            serializer(other).run { restore(parse(json), RestoreMode.REPLACE) }
            val otherFood = FoodRepository(other.db, other.dayClock)
            val restored = otherFood.get(logged.entryId)!!.items.single()
            assertThat(listOf(restored.qty, restored.unit, restored.grams)).containsExactly(3.0, thin, 60.0).inOrder()

            fun otherSheet(id: String) =
                EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), otherFood, UndoEvents(), other.dayClock)
                    .also { vm -> runBlocking { real { vm.state.first { it.form != null } } } }
            assertThat(otherSheet(logged.entryId).state.value.form!!.items.single().unitLabel).isEqualTo(thin)

            // Re-log there: a copy is the same 3 thin slices; "+" logs the food's usual amount in its portion (G23:
            // the amount remembered by the log, 2 slices) — the name and the grams come back together.
            val copy = otherFood.duplicate(logged.entryId)!!
            val copied = otherFood.get(copy.newIds.single())!!.items.single()
            assertThat(listOf(copied.qty, copied.unit, copied.grams)).containsExactly(3.0, thin, 60.0).inOrder()
            val otherLibrary = LibraryRepository(other.db.libraryFoodDao(), otherFood, other.dayClock)
            val again = otherLibrary.quickLog(b.id)!!.let { otherFood.get(it.entryId)!!.items.single() }
            assertThat(listOf(again.qty, again.unit, again.grams)).containsExactly(2.0, thin, 40.0).inOrder()

            // Renamed there: the logged items keep their grams and now read "serving" (the name left the food).
            otherLibrary.saveFood(MyFoodDraft(bread.copy(portions = listOf(NamedPortion("toast", 20.0))), id = b.id))
            val renamed = otherSheet(logged.entryId).state.value.form!!.items.single()
            assertThat(listOf(renamed.unitLabel, renamed.baseQty, renamed.baseGrams))
                .containsExactly("serving", 3.0, 60.0).inOrder()
        }

    @Test
    fun `T464 renamed portion - the old name shows as serving, grams kept, re-log by weight`() = runTest {
        val b = library.saveFood(MyFoodDraft(bread))!!
        val logged = library.logMyFood(b.id, FoodAmount.Portion(thin, 2.0))!!
        // He renames the portion in My foods: the logged item still says the old name.
        library.saveFood(MyFoodDraft(bread.copy(portions = listOf(NamedPortion("slice of toast", 20.0))), id = b.id))!!
        assertThat(item(logged).unit).isEqualTo(thin)

        // Edit sheet: "serving", never the name that left the food; the grams stay what they were.
        val vm = sheet(logged.entryId)
        val shown = vm.state.value.form!!.items.single()
        assertThat(shown.unitLabel).isEqualTo("serving")
        assertThat(shown.baseGrams).isEqualTo(40.0)
        assertThat(shown.baseQty).isEqualTo(2.0)
        // A rescale saves what he sees: 2 servings → 3, 40 g → 60 g.
        vm.onUnit(0, AmountUnit.PORTION)
        vm.typeAmount("3")
        vm.save()
        vm.saved()
        val edited = food.get(logged.entryId)!!.items.single()
        assertThat(listOf(edited.qty, edited.unit, edited.grams)).containsExactly(3.0, "serving", 60.0).inOrder()

        // Re-log: the portion it was logged in is gone, so "+" logs the remembered grams (40 g, by weight — never a
        // count of a portion that no longer exists).
        val again = item(library.quickLog(b.id))
        assertThat(listOf(again.qty, again.unit, again.grams)).containsExactly(null, null, 40.0).inOrder()
        assertThat(again.kcal).isWithin(1e-9).of(100.0)
    }

    @Test
    fun `V1-04 saving the edit sheet without touching the amount keeps the stored unit, not the shown serving`() =
        runTest {
            val b = library.saveFood(MyFoodDraft(bread))!!
            val logged = library.logMyFood(b.id, FoodAmount.Portion(thin, 2.0))!!
            library.saveFood(MyFoodDraft(bread.copy(portions = listOf(NamedPortion("toast", 20.0))), id = b.id))!!
            val vm = sheet(logged.entryId)
            assertThat(vm.state.value.form!!.items.single().unitLabel).isEqualTo("serving") // only what he sees
            vm.onNote("after the run") // another field changes; the amount and unit don't
            vm.save()
            vm.saved()
            val kept = food.get(logged.entryId)!!.items.single()
            assertThat(listOf(kept.qty, kept.unit, kept.grams)).containsExactly(2.0, thin, 40.0).inOrder()
            assertThat(food.get(logged.entryId)!!.entry.note).isEqualTo("after the run")
        }

    @Test
    fun `V2-04 changing only the amount keeps the stored unit - 40 g to 60 g is 3 thin slices, never servings`() =
        runTest {
            val b = library.saveFood(MyFoodDraft(bread))!!
            val logged = library.logMyFood(b.id, FoodAmount.Portion(thin, 2.0))!!
            library.saveFood(MyFoodDraft(bread.copy(portions = listOf(NamedPortion("toast", 20.0))), id = b.id))!!
            val vm = sheet(logged.entryId)
            assertThat(vm.state.value.form!!.items.single().unitLabel).isEqualTo("serving") // only what he sees
            vm.typeAmount("60") // the amount only (the sheet counts in grams here): 40 g → 60 g; the unit stays
            vm.save()
            vm.saved()
            val kept = food.get(logged.entryId)!!.items.single()
            assertThat(listOf(kept.qty, kept.unit, kept.grams)).containsExactly(3.0, thin, 60.0).inOrder()
        }

    @Test
    fun `R3-07 switching the unit away and back keeps the stored unit - never serving`() = runTest {
        val b = library.saveFood(MyFoodDraft(bread))!!
        val logged = library.logMyFood(b.id, FoodAmount.Portion(thin, 2.0))!!
        library.saveFood(MyFoodDraft(bread.copy(portions = listOf(NamedPortion("toast", 20.0))), id = b.id))!!
        val vm = sheet(logged.entryId)
        val loaded = vm.state.value.form!!.items.single().unit
        vm.onUnit(0, if (loaded == AmountUnit.PORTION) AmountUnit.GRAM else AmountUnit.PORTION) // away
        vm.onUnit(0, loaded) // and back: the unit it was loaded in
        vm.save()
        vm.saved()
        val kept = food.get(logged.entryId)!!.items.single()
        assertThat(listOf(kept.qty, kept.unit, kept.grams)).containsExactly(2.0, thin, 40.0).inOrder()
    }

    @Test
    fun `T464 every named-portion path saves qty, unit and grams - My foods, re-log, barcode serving`() = runTest {
        val b = library.saveFood(MyFoodDraft(bread, barcode = "7290000000001"))!!
        val mine = item(library.logMyFood(b.id, FoodAmount.Portion(thin, 1.5))) // the amount step / My foods
        assertThat(listOf(mine.qty, mine.unit, mine.grams)).containsExactly(1.5, thin, 30.0).inOrder()
        val relog = item(library.quickLog(b.id)) // "+" and the meal reminder's quick log
        assertThat(listOf(relog.qty, relog.unit, relog.grams)).containsExactly(1.5, thin, 30.0).inOrder()
        val scanned = item(library.logAmount(b.id, 100.0, counted = 1.0 to "serving")) // barcode serving chip
        assertThat(listOf(scanned.qty, scanned.unit, scanned.grams)).containsExactly(1.0, "serving", 100.0).inOrder()
    }

    @Test
    fun `T464 no linked food - a portion name shows as serving, a unit code stays`() = runTest {
        val b = library.saveFood(MyFoodDraft(bread))!!
        val logged = library.logMyFood(b.id, FoodAmount.Portion(thin, 2.0))!!
        val e = food.get(logged.entryId)!!
        food.save(e.entry, e.items.map { it.copy(libraryFoodId = null) })
        assertThat(sheet(logged.entryId).state.value.form!!.items.single().unitLabel).isEqualTo("serving")

        val cup = food.log(
            app.kalil.core.model.FoodSource.MANUAL,
            listOf(
                app.kalil.data.repo.NewItem(
                    "Milk",
                    240.0,
                    150.0,
                    8.0,
                    12.0,
                    8.0,
                    app.kalil.core.model.ItemOrigin.AI,
                    qty = 1.0,
                    unit = "cup",
                ),
            ),
        )
        assertThat(sheet(cup).state.value.form!!.items.single().unitLabel).isEqualTo("cup")
    }
}
