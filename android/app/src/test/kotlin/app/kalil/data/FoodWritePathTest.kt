package app.kalil.data

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FastKind
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.FastingConfigEntity
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WriteClock
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.ui.add.ItemForm
import app.kalil.ui.add.ManualEntryViewModel
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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

/** T439: idempotent, atomic logging through the one write path, stamped by the WriteClock (B1, B4, B5). */
@RunWith(AndroidJUnit4::class)
class FoodWritePathTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(10_000) { block() } }

    private fun manual(handle: SavedStateHandle = SavedStateHandle()) =
        ManualEntryViewModel(handle, food, library, undo)

    @Test
    fun `F28_B7 SM-F-05 double tap on Save logs one entry`() = runTest {
        val vm = manual()
        vm.onItem(0, ItemForm(name = "Rice", kcal = "260"))
        vm.save()
        vm.save() // the second tap while the first is still writing
        real { vm.state.first { it.done } }
        real { kotlinx.coroutines.delay(300) }
        assertThat(t.db.foodEntryDao().all()).hasSize(1)
        assertThat(undo.flow.replayCache.single()).isInstanceOf(UndoEvent.Logged::class.java)
    }

    @Test
    fun `SM-F-05 the same entry id is written once - a repeat offers no second Undo`() = runTest {
        val request = LogRequest(FoodSource.MANUAL, listOf(rice), entryId = DayClock.newId())
        assertThat(food.log(request)).isInstanceOf(LogOutcome.Logged::class.java)
        assertThat(food.log(request)).isEqualTo(LogOutcome.AlreadySaved(request.entryId))
        assertThat(t.db.foodEntryDao().all()).hasSize(1)
        assertThat(t.db.foodItemDao().all()).hasSize(1)
    }

    @Test
    fun `F28_B7 SM-F-05 Add food - a double tap on a favorite logs it once`() = runTest {
        val fav = library.starredFrom(food.get(food.log(FoodSource.MANUAL, listOf(rice)))!!, "Rice")
        val vm = app.kalil.data.testAddFood(SavedStateHandle(), library, undo, food, t, bank = emptyList())
        vm.log(fav.id)
        vm.log(fav.id)
        real { vm.logged.first { it > 0 } }
        real { kotlinx.coroutines.delay(300) }
        assertThat(t.db.foodEntryDao().all().count { it.source == FoodSource.LIBRARY }).isEqualTo(1)
        assertThat(t.db.libraryFoodDao().get(fav.id)!!.useCount).isEqualTo(2) // saved once + logged once
    }

    @Test
    fun `SM-F-10 manual slot and save-to-My-foods survive process death`() = runTest {
        val handle = SavedStateHandle()
        manual(handle).apply {
            onItem(0, ItemForm(name = "Rice", kcal = "260"))
            onSlot(MealSlot.DINNER)
            onSaveToMyFoods(true)
        }
        val restored = manual(handle).state.value
        assertThat(restored.slot).isEqualTo(MealSlot.DINNER)
        assertThat(restored.saveToMyFoods).isTrue()
        assertThat(restored.items.single().name).isEqualTo("Rice")
        // A meal chosen on purpose is kept over the route's start value (007: there is no "by the time" any more).
        val routed = SavedStateHandle(mapOf("slot" to "LUNCH"))
        manual(routed).onSlot(MealSlot.SNACK)
        assertThat(manual(routed).state.value.slot).isEqualTo(MealSlot.SNACK)
    }

    @Test
    fun `SM-F-16 logAmount never logs a deleted library food`() = runTest {
        val product = library.saveProduct("729", "Yogurt", LibraryComponent("Yogurt", 100.0, 60.0, 4.0, 5.0, 3.0))
        t.db.libraryFoodDao().upsert(product.copy(deletedAt = t.clock.millis()))
        assertThat(library.logAmount(product.id, 150.0)).isNull()
        assertThat(library.log(product.id)).isNull()
        assertThat(t.db.foodEntryDao().all()).isEmpty()
    }

    @Test
    fun `SM-F-16 two logs at once count twice, and one name is learned into one row`() = runTest {
        val fav = library.starredFrom(food.get(food.log(FoodSource.MANUAL, listOf(rice)))!!, "Rice bowl")
        real {
            (1..4).map { async(Dispatchers.Default) { library.log(fav.id) } }.awaitAll()
            (1..4).map {
                async(Dispatchers.Default) { food.log(LogRequest(FoodSource.TEXT, listOf(rice), learn = true)) }
            }.awaitAll()
        }
        assertThat(t.db.libraryFoodDao().get(fav.id)!!.useCount).isEqualTo(5)
        val learned = t.db.libraryFoodDao().all().filter { it.name == "Rice" && it.deletedAt == null }
        assertThat(learned).hasSize(1) // find-or-create is atomic: four learns, one row
        assertThat(learned.single().useCount).isEqualTo(4)
    }

    private suspend fun intermittent() = t.db.fastingConfigDao().upsert(
        FastingConfigEntity(
            createdAt = 0,
            updatedAt = 0,
            mode = FastingMode.INTERMITTENT,
            windowStartMin = 8 * 60,
            windowEndMin = 20 * 60,
        ),
    )

    @Test
    fun `B4 a meal inside the fast breaks it from any screen - the recompute runs in the food write`() = runTest {
        intermittent()
        t.advance(9 * 3_600_000L) // 22:00, two hours into tonight's fast; no fasting alarm has run
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val fast = t.db.fastLogDao().all().single()
        assertThat(fast.kind).isEqualTo(FastKind.PLANNED)
        assertThat(fast.status).isEqualTo(FastStatus.BROKEN_EARLY)
        assertThat(fast.actualEndAt).isEqualTo(food.get(id)!!.entry.loggedAt)
    }

    @Test
    fun `B9 food under the threshold does not break the fast`() = runTest {
        intermittent()
        t.advance(9 * 3_600_000L)
        food.log(FoodSource.MANUAL, listOf(rice.copy(name = "Black coffee", kcal = 5.0)))
        assertThat(t.db.fastLogDao().all().single().status).isEqualTo(FastStatus.ACTIVE)
    }

    @Test
    fun `B4 a 1-3 End fast is never reopened by a food write`() = runTest {
        intermittent()
        t.advance(9 * 3_600_000L)
        food.log(FoodSource.MANUAL, listOf(rice.copy(name = "Tea", kcal = 0.0))) // opens tonight's fast
        t.advance(60_000)
        // "End fast", stored the 1.3 way: BROKEN_EARLY at that moment, planned end kept, no food there.
        val active = t.db.fastLogDao().all().single()
        t.db.fastLogDao().upsert(active.copy(actualEndAt = t.clock.millis(), status = FastStatus.BROKEN_EARLY))
        val ended = t.db.fastLogDao().all().single()
        t.advance(60_000)
        // NEW-04: the guard is for 1.3 rows — before the one-time re-encoding has run, every row counts as one.
        val beforeReEncoding = app.kalil.data.repo.FastBreakThreshold({ 20 }, { Long.MAX_VALUE })
        FoodRepository(t.db, t.dayClock, fastBreak = beforeReEncoding)
            .log(FoodSource.MANUAL, listOf(rice.copy(name = "Water", kcal = 0.0)))
        assertThat(t.db.fastLogDao().all().single()).isEqualTo(ended)
    }

    @Test
    fun `B1 a write after the clock went back 2 h is still newer than the row it changes`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val before = food.get(id)!!.entry.updatedAt
        t.advance(-2 * 3_600_000L)
        assertThat(food.softDelete(id)).isTrue()
        assertThat(food.get(id)!!.entry.updatedAt).isGreaterThan(before)
    }

    @Test
    fun `B1 the high-water mark is read from the database at the first stamp`() = runTest {
        val future = t.clock.millis() + 10 * 3_600_000L
        val s = t.dayClock.stamp()
        t.db.foodEntryDao().upsert(
            FoodEntryEntity(
                "x",
                future,
                future,
                null,
                s.epochMillis,
                s.tzOffsetMin,
                s.logicalDay,
                MealSlot.SNACK,
                FoodSource.MANUAL,
            ),
        )
        val clock = WriteClock(t.dayClock, WriteClock.databaseHighWater(t.db))
        val first = clock.stamp()
        assertThat(first).isEqualTo(future + 1)
        assertThat(clock.stamp(first + 100)).isEqualTo(first + 101) // max(now, hwm + 1, row + 1)
        assertThat(clock.stamp()).isEqualTo(first + 102)
    }
}
