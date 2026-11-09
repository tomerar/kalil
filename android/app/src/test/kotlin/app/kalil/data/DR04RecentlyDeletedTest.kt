package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.WorkoutType
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.repo.recentlyDeletedSince
import app.kalil.movement.MovementRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** DR-04 / FR-008: Recently deleted lists the last 30 days of tombstones; Restore stamps a newer updatedAt (G20). */
@RunWith(AndroidJUnit4::class)
class DR04RecentlyDeletedTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val water = WaterRepository(t.db.waterEntryDao(), t.dayClock)
    private val weight = WeightRepository(t.db.weightEntryDao(), t.dayClock)
    private val movement = MovementRepository(t.db, t.dayClock)

    @After fun close() = t.close()

    private fun since() = recentlyDeletedSince(t.clock.millis())

    private suspend fun logRice(): String =
        food.log(FoodSource.MANUAL, listOf(NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)))

    @Test
    fun `DR04 restore brings entry back with newer updatedAt`() = runTest {
        val id = logRice()
        val day = t.dayClock.today()
        t.advance(1_000)
        food.softDelete(id)
        val listed = food.deletedSince(since())
        assertThat(listed.map { it.entry.id }).containsExactly(id)
        assertThat(listed.single().kcal).isEqualTo(260.0)
        val tombstone = food.get(id)!!

        t.advance(1_000)
        assertThat(food.restore(id)).isTrue()

        val back = food.get(id)!!
        assertThat(back.entry.deletedAt).isNull()
        assertThat(back.entry.updatedAt).isGreaterThan(tombstone.entry.updatedAt)
        assertThat(back.items.single().updatedAt).isGreaterThan(tombstone.entry.updatedAt)
        assertThat(food.observeDay(day).first().map { it.entry.id }).containsExactly(id)
        assertThat(food.deletedSince(since())).isEmpty()
    }

    @Test
    fun `DR04 restore is newer than the tombstone even when the clock is behind`() = runTest {
        val id = logRice()
        food.softDelete(id)
        val tombstone = food.get(id)!!.entry
        // A tombstone from another device, stamped in "our" future.
        t.db.foodEntryDao().upsert(tombstone.copy(updatedAt = tombstone.updatedAt + 60_000))
        food.restore(id)
        assertThat(food.get(id)!!.entry.updatedAt).isEqualTo(tombstone.updatedAt + 60_001)
    }

    @Test
    fun `DR04 rows older than 30 days are not listed`() = runTest {
        val old = logRice()
        val oldWater = water.add(250)
        val oldWorkout = movement.logWorkout(WorkoutType.RUN, 30, null, null)
        food.softDelete(old)
        water.softDelete(oldWater)
        movement.deleteWorkout(oldWorkout)
        t.advance(31L * 24 * 60 * 60 * 1000)
        val recent = logRice()
        food.softDelete(recent)

        assertThat(food.deletedSince(since()).map { it.entry.id }).containsExactly(recent)
        assertThat(water.deletedSince(since())).isEmpty()
        assertThat(movement.deletedWorkoutsSince(since())).isEmpty()
        // Never purged (D-40): the old tombstone is still in the database, only not listed.
        assertThat(food.get(old)!!.entry.deletedAt).isNotNull()
    }

    @Test
    fun `DR04 water and workout restore with newer updatedAt`() = runTest {
        val w = water.add(300)
        val run = movement.logWorkout(WorkoutType.RUN, 25, null, null)
        water.softDelete(w)
        movement.deleteWorkout(run)
        assertThat(water.deletedSince(since()).map { it.id }).containsExactly(w)
        assertThat(movement.deletedWorkoutsSince(since()).map { it.id }).containsExactly(run)
        val waterTomb = t.db.waterEntryDao().get(w)!!
        val runTomb = t.db.workoutLogDao().get(run)!!

        water.restore(w)
        assertThat(movement.restoreWorkout(run)).isTrue()

        val waterBack = t.db.waterEntryDao().get(w)!!
        val runBack = t.db.workoutLogDao().get(run)!!
        assertThat(waterBack.deletedAt).isNull()
        assertThat(waterBack.updatedAt).isGreaterThan(waterTomb.updatedAt)
        assertThat(runBack.deletedAt).isNull()
        assertThat(runBack.updatedAt).isGreaterThan(runTomb.updatedAt)
        assertThat(water.observeTotal(waterBack.logicalDay).first()).isEqualTo(300)
    }

    @Test
    fun `DR04 restoring a weight sets that day-s other weight aside recoverably`() = runTest {
        val first = weight.logToday(92.0)
        val now = t.clock.millis()
        t.db.weightEntryDao().upsert(first.copy(deletedAt = now, updatedAt = now))
        t.advance(1_000)
        val second = weight.logToday(91.5)
        assertThat(weight.deletedSince(since()).map { it.id }).containsExactly(first.id)

        assertThat(weight.restore(first.id)).isTrue()

        // One live weight per day (P0-08): the restored one; the other is now in Recently deleted.
        val live = t.db.weightEntryDao().all().filter { it.deletedAt == null }
        assertThat(live.map { it.id }).containsExactly(first.id)
        assertThat(live.single().updatedAt).isGreaterThan(now)
        assertThat(weight.deletedSince(since()).map { it.id }).containsExactly(second.id)
    }
}
