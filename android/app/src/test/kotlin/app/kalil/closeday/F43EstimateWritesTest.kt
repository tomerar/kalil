package app.kalil.closeday

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.EstimateRequest
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.SnapRequest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** T548 (FR-E32, FR-E33, FR-E34, FR-E09): the estimate writers and FASTED. TestDb: Sat 2026-11-07 13:00 Bangkok. */
@RunWith(AndroidJUnit4::class)
class F43EstimateWritesTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock)

    @After fun close() = t.close()

    @Test
    fun `FR-E32 an estimate - source ESTIMATE, one item, P C F 0, never learned, counted`() = runTest {
        val out = food.logEstimate(
            EstimateRequest(MealSlot.LUNCH, 640.0, "Lunch · regular (estimate)"),
        ) as LogOutcome.Logged
        val e = food.get(out.entryId)!!
        assertThat(e.entry.source).isEqualTo(FoodSource.ESTIMATE)
        assertThat(e.entry.aiStatus).isEqualTo(AiStatus.NONE)
        assertThat(e.items.single().kcal).isEqualTo(640.0)
        assertThat(e.items.single().proteinG + e.items.single().carbsG + e.items.single().fatG).isEqualTo(0.0)
        assertThat(e.items.single().libraryFoodId).isNull()
        assertThat(t.db.libraryFoodDao().all()).isEmpty()
        assertThat(food.observeDayTotals("2026-11-07").first().single().kcal).isEqualTo(640)
    }

    @Test
    fun `F43_R1 Undo a size - no entry, no library row`() = runTest {
        val out = food.logEstimate(EstimateRequest(MealSlot.LUNCH, 640.0, "x")) as LogOutcome.Logged
        food.undo(out.undo)
        assertThat(t.db.foodEntryDao().all().filter { it.deletedAt == null }).isEmpty()
        assertThat(t.db.libraryFoodDao().all()).isEmpty()
    }

    @Test
    fun `A-2 an estimate for an earlier window today sits at the window's middle, an earlier day at noon`() = runTest {
        val at = t.clock.millis() - 3 * 3_600_000L // 10:00
        val out = food.logEstimate(EstimateRequest(MealSlot.BREAKFAST, 400.0, "b", eatenAt = at)) as LogOutcome.Logged
        assertThat(food.get(out.entryId)!!.entry.loggedAt).isEqualTo(at)
        val back = food.logEstimate(
            EstimateRequest(MealSlot.DINNER, 600.0, "d", day = "2026-11-06"),
        ) as LogOutcome.Logged
        val e = food.get(back.entryId)!!.entry
        assertThat(e.logicalDay).isEqualTo("2026-11-06")
        assertThat(e.mealSlot).isEqualTo(MealSlot.DINNER)
    }

    @Test
    fun `F43_M1 a size on a pending photo makes that entry the estimate, Undo makes it PENDING again`() = runTest {
        food.snap(SnapRequest("p1", "photos/p1.jpg", MealSlot.LUNCH))
        val undo = food.estimatePending("p1", 520.0, "Lunch · light (estimate)")!!
        val e = food.get("p1")!!
        assertThat(e.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        assertThat(e.entry.source).isEqualTo(FoodSource.ESTIMATE)
        assertThat(e.entry.photoPath).isEqualTo("photos/p1.jpg")
        assertThat(e.items.single().kcal).isEqualTo(520.0)
        assertThat(t.db.foodEntryDao().all().filter { it.deletedAt == null }).hasSize(1)
        food.undo(undo)
        val back = food.get("p1")!!
        assertThat(back.entry.aiStatus).isEqualTo(AiStatus.PENDING)
        assertThat(back.entry.source).isEqualTo(FoodSource.PHOTO)
        assertThat(back.items).isEmpty()
        // Only a waiting photo takes a size.
        assertThat(food.estimatePending("p1", 1.0, "x")).isNotNull()
        assertThat(food.estimatePending("p1", 1.0, "x")).isNull()
    }

    @Test
    fun `FR-E09 FASTED - every window slot skipped and the state, Undo restores the row as it was`() = runTest {
        val before = days.fasted("2026-11-07", setOf(MealSlot.BREAKFAST, MealSlot.LUNCH))
        assertThat(before).isNull()
        val row = t.db.dayStatusDao().byDay("2026-11-07")!!
        assertThat(row.state).isEqualTo(app.kalil.core.day.DayStateKind.FASTED)
        assertThat(row.skippedSlots).isEqualTo("BREAKFAST,LUNCH")
        assertThat(row.markedComplete).isTrue()
        days.restore("2026-11-07", before)
        val gone = t.db.dayStatusDao().byDay("2026-11-07")!!
        assertThat(gone.state).isNull()
        assertThat(gone.skippedSlots).isEmpty()
        assertThat(gone.markedComplete).isFalse()
    }

    @Test
    fun `F43_B2 an estimate never feeds usual-now`() = runTest {
        repeat(3) { food.logEstimate(EstimateRequest(MealSlot.LUNCH, 640.0, "Lunch · regular (estimate)")) }
        assertThat(food.usualRows(0L)).isEmpty()
    }
}
