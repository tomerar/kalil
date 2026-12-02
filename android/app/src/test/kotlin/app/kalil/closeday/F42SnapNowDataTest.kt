package app.kalil.closeday

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.entity.FastingConfigEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.SnapRequest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** T547 (FR-E21, FR-E24, A-1): the one snap writer. TestDb: Sat 2026-11-07 13:00 Bangkok (lunch). */
@RunWith(AndroidJUnit4::class)
class F42SnapNowDataTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)

    @After fun close() = t.close()

    private fun request(id: String = "snap-1", slot: MealSlot = MealSlot.LUNCH) =
        SnapRequest(entryId = id, photoPath = "photos/2026/11/$id.jpg", slot = slot)

    @Test
    fun `F42_G1 a snap writes one PENDING PHOTO entry with no items - totals unchanged`() = runTest {
        val out = food.snap(request())
        assertThat(out).isInstanceOf(LogOutcome.Logged::class.java)
        val e = food.get("snap-1")!!
        assertThat(e.entry.source).isEqualTo(FoodSource.PHOTO)
        assertThat(e.entry.aiStatus).isEqualTo(AiStatus.PENDING)
        assertThat(e.entry.mealSlot).isEqualTo(MealSlot.LUNCH)
        assertThat(e.entry.photoPath).isEqualTo("photos/2026/11/snap-1.jpg")
        assertThat(e.items).isEmpty()
        assertThat(e.counts).isFalse()
        val totals = food.observeDayTotals("2026-11-07").first().single()
        assertThat(totals.kcal).isEqualTo(0)
        assertThat(totals.pendingPhotos).isEqualTo(1)
    }

    @Test
    fun `F42_I1 the same entry id again (process death, a double tap) logs once`() = runTest {
        food.snap(request())
        assertThat(food.snap(request())).isEqualTo(LogOutcome.AlreadySaved("snap-1"))
        assertThat(t.db.foodEntryDao().all().filter { it.deletedAt == null }).hasSize(1)
    }

    @Test
    fun `F42_R3 Undo after a snap - the entry is a tombstone, the photo path kept (D-40)`() = runTest {
        val logged = food.snap(request()) as LogOutcome.Logged
        assertThat(food.undo(logged.undo)).isTrue()
        val row = t.db.foodEntryDao().get("snap-1")!!
        assertThat(row.deletedAt).isNotNull()
        assertThat(row.photoPath).isEqualTo("photos/2026/11/snap-1.jpg")
    }

    @Test
    fun `F42_E4 A-1 a snap inside tonight's fast breaks it, Undo reopens it`() = runTest {
        t.db.fastingConfigDao().upsert(
            FastingConfigEntity(
                createdAt = 0,
                updatedAt = 0,
                mode = FastingMode.INTERMITTENT,
                windowStartMin = 8 * 60,
                windowEndMin = 20 * 60,
            ),
        )
        t.advance(8 * 3_600_000L + 30 * 60_000L) // 21:30, the fast started at 20:00
        val logged = food.snap(request(slot = MealSlot.OTHER)) as LogOutcome.Logged
        val fast = t.db.fastLogDao().all().single()
        assertThat(fast.status).isEqualTo(FastStatus.BROKEN_EARLY)
        assertThat(fast.actualEndAt).isEqualTo(food.get("snap-1")!!.entry.loggedAt)
        food.undo(logged.undo)
        assertThat(t.db.fastLogDao().all().single { it.deletedAt == null }.status).isEqualTo(FastStatus.ACTIVE)
    }
}
