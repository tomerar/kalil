package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)

    @After fun close() = t.close()

    private suspend fun newEntry(): Pair<FoodEntryEntity, List<FoodItemEntity>> {
        val s = t.dayClock.stamp()
        val e =
            FoodEntryEntity(
                DayClock.newId(),
                s.epochMillis,
                s.epochMillis,
                null,
                s.epochMillis,
                s.tzOffsetMin,
                s.logicalDay,
                MealSlot.LUNCH,
                FoodSource.MANUAL,
            )
        val items = listOf(
            FoodItemEntity(DayClock.newId(), 0, 0, null, e.id, "Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL),
            FoodItemEntity(
                DayClock.newId(),
                0,
                0,
                null,
                e.id,
                "Chicken",
                150.0,
                250.0,
                45.0,
                0.0,
                7.0,
                ItemOrigin.MANUAL,
            ),
        )
        return e to items
    }

    @Test
    fun `logical day uses Bangkok time and 04-00 start`() = runTest {
        // 2026-11-07T06:00Z = 13:00 in Bangkok
        assertThat(t.dayClock.today()).isEqualTo("2026-11-07")
        assertThat(t.dayClock.stamp().tzOffsetMin).isEqualTo(420)
    }

    @Test
    fun `save then observe day sums items`() = runTest {
        val (e, items) = newEntry()
        food.save(e, items)
        val day = food.observeDay("2026-11-07").first()
        assertThat(day).hasSize(1)
        assertThat(day.single().kcal).isEqualTo(510.0)
    }

    @Test
    fun `edit removing an item tombstones it and stamps updatedAt`() = runTest {
        val (e, items) = newEntry()
        food.save(e, items)
        t.advance(60_000)
        food.save(e, items.take(1))
        val all = t.db.foodItemDao().all()
        assertThat(all.single { it.name == "Chicken" }.deletedAt).isNotNull()
        assertThat(food.observeDay("2026-11-07").first().single().kcal).isEqualTo(260.0)
        assertThat(t.db.foodEntryDao().get(e.id)!!.updatedAt).isEqualTo(t.clock.millis())
    }

    @Test
    fun `F07_M5 saveIfUnchanged writes only when the meal is still the version the form loaded`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)))
        val loaded = food.get(id)!!
        val version = loaded.version()
        // Someone else (a Claude correction) changes the meal first.
        food.save(loaded.entry, loaded.items.map { it.copy(kcal = 300.0) })

        val stale = food.saveIfUnchanged(id, version) { e -> e.entry to e.items.map { it.copy(kcal = 100.0) } }
        assertThat(stale).isFalse()
        assertThat(food.get(id)!!.items.single().kcal).isEqualTo(300.0)

        val fresh = food.saveIfUnchanged(id, food.get(id)!!.version()) { e ->
            e.entry to e.items.map { it.copy(kcal = 100.0) }
        }
        assertThat(fresh).isTrue()
        assertThat(food.get(id)!!.items.single().kcal).isEqualTo(100.0)
    }

    @Test
    fun `F04_M2 soft delete hides entry, undo restores it with only its own items`() = runTest {
        val (e, items) = newEntry()
        food.save(e, items)
        food.save(e, items.take(1)) // Chicken removed by an edit earlier
        t.advance(1000)
        food.softDelete(e.id)
        assertThat(food.observeDay("2026-11-07").first()).isEmpty()
        assertThat(t.db.foodEntryDao().all()).hasSize(1) // still stored (recoverable)
        t.advance(1000)
        food.restore(e.id)
        val restored = food.observeDay("2026-11-07").first().single()
        assertThat(restored.items.map { it.name }).containsExactly("Rice")
    }

    @Test
    fun `weight is one live row per day`() = runTest {
        val repo = WeightRepository(t.db.weightEntryDao(), t.dayClock)
        repo.logToday(92.4)
        repo.logToday(92.1)
        val all = t.db.weightEntryDao().all()
        assertThat(all).hasSize(1)
        assertThat(all.single().kg).isEqualTo(92.1)
    }

    @Test
    fun `water totals per day and soft delete`() = runTest {
        val repo = WaterRepository(t.db.waterEntryDao(), t.dayClock)
        repo.add(250)
        val id = repo.add(500)
        assertThat(repo.observeTotal("2026-11-07").first()).isEqualTo(750)
        repo.softDelete(id)
        assertThat(repo.observeTotal("2026-11-07").first()).isEqualTo(250)
    }

    @Test
    fun `deleting twice then undo still restores the items`() = runTest {
        val (e, items) = newEntry()
        food.save(e, items)
        food.softDelete(e.id)
        t.advance(5_000)
        food.softDelete(e.id)
        food.restore(e.id)
        assertThat(food.observeDay("2026-11-07").first().single().items).hasSize(2)
    }

    @Test
    fun `water undo restores the entry`() = runTest {
        val repo = WaterRepository(t.db.waterEntryDao(), t.dayClock)
        val id = repo.add(250)
        repo.softDelete(id)
        repo.restore(id)
        assertThat(repo.observeTotal("2026-11-07").first()).isEqualTo(250)
    }

    @Test
    fun `zone change applies to the next write`() = runTest {
        var zone = java.time.ZoneId.of("Asia/Bangkok")
        val clock = DayClock(t.clock, t.db.profileDao()) { zone }
        assertThat(clock.stamp().tzOffsetMin).isEqualTo(420)
        zone = java.time.ZoneId.of("Asia/Jerusalem")
        assertThat(clock.stamp().tzOffsetMin).isEqualTo(120)
    }
}
