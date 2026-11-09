package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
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

/**
 * T419 round 3, data: the Undo of a Claude log takes the meal's plain water with the meal's own stamp, so restoring
 * the meal later brings its water back (CR3-07). Clock: Sat 2026-11-07 13:00 Bangkok.
 */
@RunWith(AndroidJUnit4::class)
class T419Round3DataFixesTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)

    @After fun close() = t.close()

    private val sandwich = NewItem("Sandwich", 100.0, 350.0, 1.0, 1.0, 1.0, ItemOrigin.AI)
    private val glass = NewItem("Glass of water", null, 0.0, 0.0, 0.0, 0.0, ItemOrigin.AI, drink = "water", ml = 300.0)

    private suspend fun import(): LogOutcome.Logged = food.log(
        LogRequest(
            FoodSource.CLAUDE,
            listOf(sandwich, glass),
            aiStatus = AiStatus.CONFIRMED,
            fingerprint = "fp-1",
            claudeRef = "meal-abc123",
            learn = true,
        ),
    ) as LogOutcome.Logged

    private suspend fun dayMl() = t.db.waterEntryDao().observeTotal("2026-11-07").first()

    @Test
    fun `CR3-07 Undo of a Claude log takes its water with one stamp - restoring the meal brings the water back`() =
        runTest {
            val logged = import()
            assertThat(dayMl()).isEqualTo(300)
            food.undo(logged.undo) // "Saved · Undo" right after the share
            assertThat(dayMl()).isEqualTo(0)
            val meal = t.db.foodEntryDao().all().single()
            val water = t.db.waterEntryDao().all().single()
            assertThat(water.deletedAt).isEqualTo(meal.deletedAt) // one stamp: the water went with its meal

            food.restore(logged.entryId) // Recently deleted › Restore
            assertThat(dayMl()).isEqualTo(300)
            assertThat(food.get(logged.entryId)!!.items.map { it.name }).containsExactly("Sandwich")
        }

    @Test
    fun `CR3-07 a second Undo changes nothing, and the meal's water never comes back alone`() = runTest {
        val logged = import()
        food.undo(logged.undo)
        food.undo(logged.undo)
        assertThat(dayMl()).isEqualTo(0)
        assertThat(t.db.foodEntryDao().all().single().deletedAt).isNotNull()
    }
}
