package app.kalil.qa

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.NamedPortion
import app.kalil.core.food.Nutrients
import app.kalil.core.model.FoodOrigin
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestBank
import app.kalil.data.TestDb
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.food.BankFoods
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.OwnerSave
import app.kalil.food.SaveMode
import app.kalil.food.SaveShape
import app.kalil.food.UndoEvents
import app.kalil.ui.add.ItemForm
import app.kalil.ui.add.ManualEntryViewModel
import app.kalil.ui.library.ClashAnswer
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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

/** 007 F38 — save to My foods, ★ pins, and the O-3 fix (T520, T523). */
@RunWith(AndroidJUnit4::class)
class F38SaveToMyFoodsTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val dao = t.db.libraryFoodDao()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun undo() = UndoEvents()

    private fun manual(handle: SavedStateHandle = SavedStateHandle()) =
        ManualEntryViewModel(handle, food, library, UndoEvents())

    private suspend fun ManualEntryViewModel.awaitDone() =
        withContext(Dispatchers.Default) { withTimeout(10_000) { state.first { it.done } } }

    private suspend fun ManualEntryViewModel.awaitClash() =
        withContext(Dispatchers.Default) { withTimeout(10_000) { state.first { it.clash != null } } }.clash!!

    private suspend fun ownerSaveOf(name: String, kcal: Double = 100.0) = library.saveOwner(
        OwnerSave(name, listOf(LibraryComponent(name, 50.0, kcal, 1.0, 2.0, 3.0))),
    )!!.written

    private fun LibraryFoodEntity.bare() = copy(updatedAt = 0)

    @Test
    fun `F38_B1 O-3 regression - a manual save named like a promoted bank food never rewrites that row`() = runTest {
        library.logBank(TestBank.food("apple"), true, FoodAmount.Portion("יחידה בינונית", 1.0))!!
        val before = dao.get(BankFoods.promotedId("apple"))!!
        val vm = manual()
        vm.onItem(0, ItemForm(name = "תפוח", kcal = "300"))
        vm.onSaveToMyFoods(true)
        vm.save()
        val asked = vm.awaitClash()
        assertWithMessage("A-1: update is never offered over a bank row").that(asked.canUpdate).isFalse()
        assertWithMessage("nothing is written while the dialog shows").that(t.db.foodEntryDao().all()).hasSize(1)
        vm.onClash(ClashAnswer.NEW)
        vm.awaitDone()
        val after = dao.get(before.id)!!
        assertWithMessage("O-3: the promoted bank row keeps its values, basis, origin and aliases")
            .that(after.bare()).isEqualTo(before.bare())
        assertThat(dao.all().single { it.origin == FoodOrigin.OWNER }.name).isEqualTo("תפוח (2)")
    }

    @Test
    fun `F38_B2 a LEARNED row and a barcode product row are never updated by a save`() = runTest {
        val learned = food.get(
            food.log(
                LogRequest(
                    FoodSource.MANUAL,
                    listOf(NewItem("Toast", 40.0, 110.0, 4.0, 20.0, 1.0, ItemOrigin.MANUAL)),
                    learn = true,
                ),
            ).entryId,
        )!!.items.single().libraryFoodId!!
        val product = library.saveProduct(
            "729000",
            "Granola",
            LibraryComponent("Granola", 100.0, 450.0, 9.0, 60.0, 18.0),
        )
        for ((id, name) in listOf(learned to "Toast", product.id to "Granola")) {
            val before = dao.get(id)!!
            val clash = library.clash(name, SaveShape.ITEM)!!
            assertThat(clash.row.id).isEqualTo(id)
            assertThat(clash.canUpdate).isFalse()
            val one = listOf(LibraryComponent(name, 10.0, 999.0, 0.0, 0.0, 0.0))
            assertWithMessage("update fails safe").that(library.saveOwner(OwnerSave(name, one, SaveMode.Update(id))))
                .isNull()
            assertThat(dao.get(id)!!).isEqualTo(before)
        }
    }

    @Test
    fun `F38_B2 A-1 an OWNER food with a different shape - per 100 g with portions, a recipe, a barcode - no update`() =
        runTest {
            val per100 = library.saveFood(
                MyFoodDraft(
                    FoodDefinition(
                        "Rice",
                        FoodBasis.PER_100G,
                        100.0,
                        Nutrients(130.0, 2.7, 28.0, 0.3),
                        listOf(NamedPortion("cup", 160.0), NamedPortion("bowl", 250.0)),
                    ),
                ),
            )!!
            val recipe = library.saveRecipe(
                null,
                "Soup",
                listOf(LibraryComponent("Lentils", 200.0, 230.0, 18.0, 40.0, 1.0)),
                800.0,
            )!!
            val coded = library.saveFood(
                MyFoodDraft(
                    FoodDefinition("Bar", FoodBasis.PER_100G, 100.0, Nutrients(400.0, 5.0, 60.0, 15.0)),
                    barcode = "111",
                ),
            )!!
            for (row in listOf(per100, recipe, coded)) {
                assertThat(library.clash(row.name, SaveShape.ITEM)!!.canUpdate).isFalse()
                val before = dao.get(row.id)!!
                val vm = manual()
                vm.onItem(0, ItemForm(name = row.name, kcal = "50"))
                vm.onSaveToMyFoods(true)
                vm.save()
                assertThat(vm.awaitClash().canUpdate).isFalse()
                vm.onClash(ClashAnswer.UPDATE) // not offered: does nothing
                assertThat(vm.state.value.done).isFalse()
                assertThat(dao.get(row.id)!!).isEqualTo(before)
            }
        }

    private suspend fun ManualEntryViewModel.pickMine(row: LibraryFoodEntity, servings: Double) {
        onPick(0, app.kalil.food.Suggestion(row, null, FoodAmount.Servings(servings), row.kcalPerServing * servings))
        withContext(Dispatchers.Default) { withTimeout(10_000) { state.first { it.items[0].pickId == row.id } } }
    }

    @Test
    fun `F38_B3 his food picked and saved again unchanged - no dialog, no second row, his row keeps its values`() =
        runTest {
            val mine = ownerSaveOf("Toast", kcal = 110.0)
            val vm = ManualEntryViewModel(SavedStateHandle(), food, library, UndoEvents(), TestBank.bank())
            vm.pickMine(mine, 2.0)
            vm.onSaveToMyFoods(true)
            vm.save()
            vm.awaitDone()
            assertWithMessage("R1: it is already his - no dialog").that(vm.state.value.clash).isNull()
            val row = dao.all().single()
            assertThat(row.kcalPerServing).isEqualTo(110.0) // never the 2 x values as one serving
            assertThat(row.useCount).isEqualTo(1)
            val item = t.db.foodItemDao().all().single()
            assertThat(item.kcal).isEqualTo(220.0)
            assertThat(item.libraryFoodId).isEqualTo(mine.id)
        }

    @Test
    fun `F38_B3 his food picked, scaled and edited - only save as new, never update over the picked row`() = runTest {
        val mine = ownerSaveOf("Toast", kcal = 110.0)
        val before = dao.get(mine.id)!!
        val vm = ManualEntryViewModel(SavedStateHandle(), food, library, UndoEvents(), TestBank.bank())
        vm.pickMine(mine, 2.0)
        vm.onItem(0, vm.state.value.items[0].copy(kcal = "250"))
        vm.onSaveToMyFoods(true)
        vm.save()
        val asked = vm.awaitClash()
        assertWithMessage("R1: an update would store 2 servings as one").that(asked.canUpdate).isFalse()
        vm.onClash(ClashAnswer.UPDATE) // not offered: nothing happens
        assertThat(vm.state.value.done).isFalse()
        vm.save()
        vm.awaitClash()
        vm.onClash(ClashAnswer.NEW)
        vm.awaitDone()

        fun LibraryFoodEntity.values() = copy(updatedAt = 0, useCount = 0, lastUsedAt = null, lastQty = null)
        assertThat(dao.get(mine.id)!!.values()).isEqualTo(before.values()) // his definition is not rewritten
        assertThat(dao.all().single { it.id != mine.id }.name).isEqualTo("Toast (2)")
    }

    @Test
    fun `F38_B4 the row to update is gone before the answer - nothing logged, a kind error, the form intact`() =
        runTest {
            val made = library.saveOwner(
                OwnerSave("Toast", listOf(LibraryComponent("Toast", 50.0, 110.0, 1.0, 2.0, 3.0))),
            )!!
            val vm = manual()
            vm.onItem(0, ItemForm(name = "Toast", kcal = "150"))
            vm.onSaveToMyFoods(true)
            vm.save()
            assertThat(vm.awaitClash().canUpdate).isTrue()
            undoInBar(made.foodId) // gone (Undo elsewhere) while the dialog was open
            vm.onClash(ClashAnswer.UPDATE)
            val s = withContext(Dispatchers.Default) { withTimeout(10_000) { vm.state.first { it.failed } } }
            assertWithMessage("R7: never 'saved' when nothing was saved").that(s.done).isFalse()
            assertThat(s.saved).isFalse()
            assertThat(s.saving).isFalse()
            assertThat(s.items.single().name).isEqualTo("Toast")
            assertThat(s.items.single().kcal).isEqualTo("150")
            assertThat(t.db.foodEntryDao().all()).isEmpty()
            assertThat(dao.all().single().deletedAt).isNotNull()
        }

    /** The change bar's Undo (011 R3): the save is one journal group, reverted through the journal. */
    private suspend fun undoInBar(foodId: String) {
        val table = app.kalil.core.journal.JournalTables.LIBRARY_FOOD
        val group = t.db.changeJournalDao().all().last { it.tableName == table && it.rowId == foodId }.groupId
        assertThat(app.kalil.data.journal.ChangeJournalRepository(t.db, food.changes).revert(group))
            .isInstanceOf(app.kalil.data.journal.RevertResult.Reverted::class.java)
    }

    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(10_000) { block() } }

    @Test
    fun `F38_E3 A-33 restoring a food whose name is taken asks - restore anyway renames it, Undo archives it back`() =
        runTest {
            val old = ownerSaveOf("Toast", kcal = 90.0)
            library.setArchived(old.id, true)
            val live = ownerSaveOf("Toast", kcal = 120.0)
            val vm = app.kalil.ui.library.MyFoodsViewModel(SavedStateHandle(), library, UndoEvents())
            vm.setArchived(dao.get(old.id)!!, false)
            val asked = real { vm.restoreClash.first { it != null } }!!
            assertThat(asked.restore).isTrue()
            assertThat(asked.canUpdate).isFalse()
            assertWithMessage("nothing restored while it asks").that(dao.get(old.id)!!.archivedAt).isNotNull()
            vm.onRestoreClash(ClashAnswer.CANCEL)
            assertThat(vm.restoreClash.value).isNull()
            assertThat(dao.get(old.id)!!.archivedAt).isNotNull()
            vm.setArchived(dao.get(old.id)!!, false)
            real { vm.restoreClash.first { it != null } }
            vm.onRestoreClash(ClashAnswer.NEW) // „שחזר בכל זאת“
            real { while (dao.get(old.id)!!.archivedAt != null) kotlinx.coroutines.delay(10) }
            val restored = dao.get(old.id)!!
            assertThat(restored.archivedAt).isNull()
            assertThat(restored.name).isEqualTo("Toast (2)") // never two live rows with one name
            assertThat(dao.get(live.id)!!.name).isEqualTo("Toast")
            // 011 A-10 / D11-05: the restore is one journaled change; the change bar's Undo is its revert.
            val group = t.db.changeJournalDao().all().last().groupId
            assertThat(real { food.changes.revert(group) })
                .isInstanceOf(app.kalil.data.journal.RevertResult.Reverted::class.java)
            val undone = dao.get(old.id)!!
            assertThat(undone.archivedAt).isNotNull()
            assertThat(undone.name).isEqualTo("Toast")
        }

    @Test
    fun `F38_E3 restoring with no live food of that name restores at once`() = runTest {
        val old = ownerSaveOf("Toast")
        library.setArchived(old.id, true)
        val vm = app.kalil.ui.library.MyFoodsViewModel(SavedStateHandle(), library, UndoEvents())
        vm.setArchived(dao.get(old.id)!!, false)
        real { while (dao.get(old.id)!!.archivedAt != null) kotlinx.coroutines.delay(10) }
        assertThat(vm.restoreClash.value).isNull()
        assertThat(dao.get(old.id)!!.archivedAt).isNull()
        assertThat(dao.get(old.id)!!.name).isEqualTo("Toast")
    }

    @Test
    fun `F38_M2 My foods New with a taken name asks - save as new numbers it, cancel writes nothing`() = runTest {
        ownerSaveOf("Rice", kcal = 130.0)

        fun form() = app.kalil.ui.library.MyFoodEditViewModel(
            SavedStateHandle(mapOf("kind" to "FOOD")),
            library,
            undo(),
        )
        val vm = form()
        vm.edit { copy(name = "rice", kcal = "350") }
        vm.save()
        val asked = real { vm.state.first { it.clash != null } }.clash!!
        assertThat(asked.name).isEqualTo("Rice")
        assertThat(asked.canUpdate).isFalse()
        vm.onClash(ClashAnswer.CANCEL)
        assertThat(vm.state.value.clash).isNull()
        assertThat(vm.state.value.done).isFalse()
        assertThat(dao.all()).hasSize(1)
        vm.save()
        real { vm.state.first { it.clash != null } }
        vm.onClash(ClashAnswer.NEW)
        real { vm.state.first { it.done } }
        assertThat(dao.all().map { it.name }).containsExactly("Rice", "rice (2)")
    }

    @Test
    fun `F38_G1 manual entry with save-to-My-foods - a new OWNER row, not starred, linked to the entry`() = runTest {
        val vm = manual()
        vm.onItem(0, ItemForm(name = "עוגה של סבתא", grams = "80", kcal = "320"))
        vm.onSaveToMyFoods(true)
        vm.save()
        vm.awaitDone()
        val row = dao.all().single()
        assertThat(row.origin).isEqualTo(FoodOrigin.OWNER)
        assertThat(row.favorite).isFalse()
        assertThat(row.useCount).isEqualTo(1)
        assertThat(row.kcalPerServing).isEqualTo(320.0)
        assertThat(t.db.foodItemDao().all().single().libraryFoodId).isEqualTo(row.id)
    }

    @Test
    fun `F38_M1 clash with his own food - update overwrites its values, save as new numbers 2 then 3`() = runTest {
        val mine = ownerSaveOf("תפוח", kcal = 76.0)
        assertThat(library.clash("תפוח", SaveShape.ITEM)!!.canUpdate).isTrue()
        val updated = library.saveOwner(
            OwnerSave("תפוח", listOf(LibraryComponent("תפוח", 50.0, 90.0, 0.0, 0.0, 0.0)), SaveMode.Update(mine.id)),
        )!!.written
        assertThat(updated.id).isEqualTo(mine.id)
        assertThat(updated.kcalPerServing).isEqualTo(90.0)
        assertThat(ownerSaveOf("תפוח").name).isEqualTo("תפוח (2)")
        assertThat(ownerSaveOf("תפוח").name).isEqualTo("תפוח (3)")
        assertThat(dao.get(mine.id)!!.kcalPerServing).isEqualTo(90.0)
    }

    @Test
    fun `F38_M1 an OWNER meal is updated over a meal - star, uses, aliases and id kept`() = runTest {
        val parts =
            listOf(
                LibraryComponent("Egg", 50.0, 70.0, 6.0, 0.5, 5.0),
                LibraryComponent("Toast", 40.0, 110.0, 4.0, 20.0, 1.0),
            )
        val meal = library.saveOwner(OwnerSave("Breakfast", parts, star = true))!!.written
        library.quickLog(meal.id)
        val used = dao.get(meal.id)!!
        assertThat(library.clash("breakfast", SaveShape.MEAL)!!.canUpdate).isTrue()
        assertThat(library.clash("breakfast", SaveShape.ITEM)!!.canUpdate).isFalse()
        val again = library.saveOwner(OwnerSave("breakfast", parts.take(1) + parts, SaveMode.Update(meal.id)))!!.written
        assertThat(again.id).isEqualTo(meal.id)
        assertThat(again.name).isEqualTo("Breakfast")
        assertThat(again.favorite).isTrue()
        assertThat(again.useCount).isEqualTo(used.useCount)
        assertThat(again.kcalPerServing).isEqualTo(250.0)
    }

    @Test
    fun `F38_E1 an archived row of the same name is not a clash`() = runTest {
        val old = ownerSaveOf("Toast")
        library.setArchived(old.id, true)
        assertThat(library.clash("Toast", SaveShape.ITEM)).isNull()
        assertThat(ownerSaveOf("Toast").name).isEqualTo("Toast")
    }

    @Test
    fun `F38_E2 niqqud, final letters and spacing clash, other spellings do not`() = runTest {
        ownerSaveOf("לחם מלא")
        assertThat(library.clash("לֶחֶם  מלא", SaveShape.ITEM)).isNotNull()
        assertThat(library.clash("לחמ-מלא", SaveShape.ITEM)).isNotNull()
        ownerSaveOf("גבינה")
        assertThat(library.clash("גבנה", SaveShape.ITEM)).isNull()
    }

    @Test
    fun `F38_I1 process death while the clash dialog is open - nothing written, the form and question are back`() =
        runTest {
            ownerSaveOf("Toast")
            val handle = SavedStateHandle()
            val vm = manual(handle)
            vm.onItem(0, ItemForm(name = "Toast", kcal = "120"))
            vm.onSaveToMyFoods(true)
            vm.save()
            vm.awaitClash()
            val back = manual(handle) // the process died; the screen is rebuilt from the saved state
            assertThat(back.state.value.clash!!.name).isEqualTo("Toast")
            assertThat(back.state.value.items.single().name).isEqualTo("Toast")
            assertThat(t.db.foodEntryDao().all()).isEmpty()
            assertThat(dao.all()).hasSize(1)
            back.onClash(ClashAnswer.UPDATE)
            back.awaitDone()
            assertThat(dao.all().single().kcalPerServing).isEqualTo(120.0)
        }

    @Test
    fun `F38_R1 one Undo removes the entry and puts the updated row back exactly`() = runTest {
        val mine = ownerSaveOf("Toast", kcal = 110.0)
        val before = dao.get(mine.id)!!
        val undo = UndoEvents()
        val vm = ManualEntryViewModel(SavedStateHandle(), food, library, undo)
        vm.onItem(0, ItemForm(name = "Toast", kcal = "150"))
        vm.onSaveToMyFoods(true)
        vm.save()
        vm.awaitClash()
        vm.onClash(ClashAnswer.UPDATE)
        vm.awaitDone()
        assertThat(dao.get(mine.id)!!.kcalPerServing).isEqualTo(150.0)
        assertThat(food.undo(undo.flow.first())).isTrue()
        assertThat(t.db.foodEntryDao().all().single().deletedAt).isNotNull()
        assertThat(dao.get(mine.id)!!.bare()).isEqualTo(before.bare())
    }

    @Test
    fun `F38_R1 Undo of a new save tombstones the new row`() = runTest {
        val saved = library.saveOwner(OwnerSave("Cake", listOf(LibraryComponent("Cake", null, 300.0, 0.0, 0.0, 0.0))))!!
        undoInBar(saved.foodId)
        assertThat(dao.get(saved.foodId)!!.deletedAt).isNotNull()
        assertThat(library.clash("Cake", SaveShape.ITEM)).isNull()
    }

    @Test
    fun `F38_G2 the selection save goes through the same writer and stays starred`() = runTest {
        val parts =
            listOf(
                LibraryComponent("Egg", 50.0, 70.0, 6.0, 0.5, 5.0),
                LibraryComponent("Toast", 40.0, 110.0, 4.0, 20.0, 1.0),
            )
        val m = library.saveOwner(OwnerSave("Toast + Egg", parts, star = true))!!.written
        assertThat(m.favorite).isTrue()
        assertThat(m.isMeal).isTrue()
        assertThat(m.origin).isEqualTo(FoodOrigin.OWNER)
    }

    @Test
    fun `T520 a blank name, no parts, a negative value or a barcode without grams saves nothing`() = runTest {
        val one = listOf(LibraryComponent("X", null, 10.0, 0.0, 0.0, 0.0))
        assertThat(library.saveOwner(OwnerSave(" ", one))).isNull()
        assertThat(library.saveOwner(OwnerSave("X", emptyList()))).isNull()
        assertThat(library.saveOwner(OwnerSave("X", listOf(LibraryComponent("X", null, -1.0, 0.0, 0.0, 0.0))))).isNull()
        assertThat(library.saveOwner(OwnerSave("X", one, barcode = "123"))).isNull()
        assertThat(dao.all()).isEmpty()
    }

    @Test
    fun `F38_U1 a star moves a food to the top of Yours, and only starred foods are the notification's fallback`() =
        runTest {
            val a = ownerSaveOf("Oats")
            val b = ownerSaveOf("Yogurt")
            library.setFavorite(b.id, true)
            val favs = library.observeFavorites().first()
            assertThat(favs.map { it.id }).containsExactly(b.id) // saving never stars, ★ pins (FR-M13)
            val fallback = app.kalil.notify.favoriteFor(t.db, t.dayClock, app.kalil.core.model.MealSlot.BREAKFAST)
            assertThat(fallback!!.id).isEqualTo(b.id)
            assertThat(fallback.id).isNotEqualTo(a.id)
        }
}
