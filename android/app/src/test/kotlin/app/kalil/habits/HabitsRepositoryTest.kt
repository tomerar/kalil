package app.kalil.habits

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.habits.FastingPlan
import app.kalil.core.model.CheckInReason
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** T077/T079/T080: check-ins, cut-off, break-the-fast (never under the floor), fast log, insights. 13:00 Bangkok. */
@RunWith(AndroidJUnit4::class)
class HabitsRepositoryTest {
    private val t = TestDb()
    private val habits = HabitsRepository(t.db, t.dayClock)
    private val food = FoodRepository(t.db, t.dayClock)

    @After fun close() = t.close()

    private suspend fun log() = food.log(
        FoodSource.MANUAL,
        listOf(NewItem("Snack", 50.0, 200.0, 5.0, 20.0, 10.0, ItemOrigin.MANUAL)),
    )

    @Test
    fun `F09_G1 off-schedule log asks once, on-time log never`() = runTest {
        BackupSeed.seed(t.db) // lunch window 12:30–14:00 → 13:00 is on time
        val onTime = log()
        assertThat(habits.needsCheckIn(onTime)).isFalse()
        t.advance(4 * 60 * 60_000L) // 17:00, outside every window
        val off = log()
        assertThat(habits.needsCheckIn(off)).isTrue()
        habits.checkIn(off, CheckInReason.BORED)
        assertThat(habits.needsCheckIn(off)).isFalse()
    }

    @Test
    fun `after the kitchen cut-off food is off-schedule`() = runTest {
        BackupSeed.seed(t.db)
        habits.savePlan(FastingPlan(FastingMode.CUTOFF, cutoffMin = 12 * 60))
        assertThat(habits.needsCheckIn(log())).isTrue()
    }

    @Test
    fun `F09_M1 F09_B2 F09_R2 break the fast - asked in a fast, never under the floor, recorded neutrally`() = runTest {
        BackupSeed.seed(t.db)
        t.db.fastLogDao().clear() // the seed's fast is a year old
        // 13:00 = fasting (window 14:00–22:00)
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
        habits.syncFastLog()
        assertThat(t.db.fastLogDao().all().single { it.deletedAt == null }.status).isEqualTo(FastStatus.ACTIVE)
        assertThat(habits.shouldAskToBreakFast(eatenKcal = 1600, floorKcal = 1500)).isTrue()
        // Morning part of the fast: today's eating time hasn't come yet → still asked (review H2).
        assertThat(habits.shouldAskToBreakFast(eatenKcal = 600, floorKcal = 1500)).isTrue()
        habits.breakFastNow()
        assertThat(t.db.fastLogDao().all().single().status).isEqualTo(FastStatus.BROKEN_EARLY)

        t.advance(30 * 60_000L) // 13:30, still in the fast: the broken fast isn't recreated (review H1)
        habits.syncFastLog()
        t.advance(90 * 60_000L) // 15:00, window open → nothing active, no new fast
        habits.syncFastLog()
        assertThat(
            t.db.fastLogDao().all().filter {
                it.deletedAt == null
            }.map { it.status },
        ).containsExactly(FastStatus.BROKEN_EARLY)
    }

    @Test
    fun `after the window closed under the floor, the fast lifts - no question (FR-035)`() = runTest {
        BackupSeed.seed(t.db)
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 9 * 60, windowEndMin = 12 * 60))
        // 13:00: today's window (09–12) is over
        assertThat(habits.shouldAskToBreakFast(eatenKcal = 600, floorKcal = 1500)).isFalse()
        assertThat(habits.shouldAskToBreakFast(eatenKcal = 1600, floorKcal = 1500)).isTrue()
    }

    @Test
    fun `F09_M2 food saved inside the fast from any screen breaks it`() = runTest {
        BackupSeed.seed(t.db)
        t.db.fastLogDao().clear()
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
        habits.syncFastLog()
        log() // e.g. from a widget — no dialog
        assertThat(t.db.fastLogDao().all().single().status).isEqualTo(FastStatus.BROKEN_EARLY)
        t.advance(90 * 60_000L)
        habits.syncFastLog()
        assertThat(t.db.fastLogDao().all().single().status).isEqualTo(FastStatus.BROKEN_EARLY)
    }

    @Test
    fun `food logged before the fast row existed still marks it broken when the window opens`() = runTest {
        BackupSeed.seed(t.db)
        t.db.fastLogDao().clear()
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
        log() // the app hadn't synced yet
        habits.syncFastLog()
        t.advance(90 * 60_000L)
        habits.syncFastLog()
        assertThat(t.db.fastLogDao().all().single().status).isEqualTo(FastStatus.BROKEN_EARLY)
    }

    @Test
    fun `F09_E1 a midnight cut-off leaves daytime food on schedule (review H3)`() = runTest {
        BackupSeed.seed(t.db) // 13:00 is inside the lunch window
        habits.savePlan(FastingPlan(FastingMode.CUTOFF, cutoffMin = 0))
        assertThat(habits.needsCheckIn(log())).isFalse()
    }

    @Test
    fun `switching to a cut-off mid-fast clears the unfinished fast (review M4)`() = runTest {
        BackupSeed.seed(t.db)
        t.db.fastLogDao().clear()
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
        habits.syncFastLog()
        habits.savePlan(FastingPlan(FastingMode.CUTOFF, cutoffMin = 21 * 60))
        habits.syncFastLog()
        assertThat(t.db.fastLogDao().all().none { it.deletedAt == null && it.status == FastStatus.ACTIVE }).isTrue()
    }

    @Test
    fun `F09_G2 a fast completes when the window opens`() = runTest {
        BackupSeed.seed(t.db)
        t.db.fastLogDao().clear()
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
        habits.syncFastLog() // 13:00 fasting since 22:00 → active
        t.advance(90 * 60_000L) // 14:30, eating
        habits.syncFastLog()
        val fast = t.db.fastLogDao().all().single()
        assertThat(fast.status).isEqualTo(FastStatus.COMPLETED)
        assertThat((fast.actualEndAt!! - fast.startAt) / 60_000L).isEqualTo(16 * 60L)
    }

    @Test
    fun `insights wait for 7 days of logging`() = runTest {
        BackupSeed.seed(t.db)
        val p = InsightsLoader(t.db, t.dayClock).load()
        assertThat(p.insights).isNull()
        assertThat(p.daysWithData).isLessThan(7)
    }

    @Test
    fun `F09_I1 after a reboot the fast continues from its stored start (no duplicate)`() = runTest {
        BackupSeed.seed(t.db)
        t.db.fastLogDao().clear()
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
        habits.syncFastLog()
        val start = t.db.fastLogDao().all().single().startAt
        t.advance(10 * 60_000L)
        habits.syncFastLog() // app start after reboot
        assertThat(t.db.fastLogDao().all().single().startAt).isEqualTo(start)
    }

    @Test
    fun `F09_R1 turning the plan off mid-fast clears the unfinished fast`() = runTest {
        BackupSeed.seed(t.db)
        t.db.fastLogDao().clear()
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
        habits.syncFastLog()
        habits.savePlan(FastingPlan(FastingMode.OFF))
        habits.syncFastLog()
        assertThat(t.db.fastLogDao().all().none { it.deletedAt == null && it.status == FastStatus.ACTIVE }).isTrue()
    }
}
