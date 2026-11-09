package app.kalil.qa

import android.Manifest
import android.app.NotificationManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.backup.BackupSeed
import app.kalil.core.habits.FastState
import app.kalil.core.habits.FastingPlan
import app.kalil.core.habits.ReminderKind
import app.kalil.core.model.FastKind
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.entity.FastLogEntity
import app.kalil.data.repo.FastBreakThreshold
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.habits.FastingAlarms
import app.kalil.habits.HabitsRepository
import app.kalil.notify.ReminderRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.ZoneId

/** 004 T445: the fast log wired through `:core` FastLog (SM-T-01, T-08, T-09, T-13; B5, B9; DR-33). 13:00 Bangkok. */
@RunWith(AndroidJUnit4::class)
class FastLogWiringTest : FlowTest() {
    private val nm get() = ctx.getSystemService(NotificationManager::class.java)

    @Before fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private val minute = 60_000L

    private suspend fun live() = t.db.fastLogDao().all().filter { it.deletedAt == null }

    private suspend fun plan(open: Int, close: Int) {
        BackupSeed.seed(t.db)
        t.db.fastLogDao().clear()
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = open * 60, windowEndMin = close * 60))
    }

    private suspend fun meal(kcal: Double, repo: FoodRepository = food) = repo.log(
        FoodSource.MANUAL,
        listOf(NewItem("Snack", 100.0, kcal, 1.0, 1.0, 1.0, ItemOrigin.MANUAL)),
    )

    // ---- SM-T-01: one writer, ≤ 1 ACTIVE ---------------------------------------------------------------------------

    @Test
    fun `F28_M3 SM-T-01 boot and the refresh alarm syncing at once write one ACTIVE fast`() = runTest {
        plan(open = 14, close = 22) // 13:00 = inside the fast
        val other = HabitsRepository(t.db, t.dayClock) // the receiver's process-wide copy
        coroutineScope {
            List(6) { i -> async { if (i % 2 == 0) habits.syncFastLog() else other.syncFastLog() } }.awaitAll()
        }
        assertThat(live().count { it.status == FastStatus.ACTIVE }).isEqualTo(1)
    }

    @Test
    fun `SM-T-01 two Start fast taps at once - one fast, End fast needs one tap`() = runTest {
        plan(open = 12, close = 20) // 13:00 = eating
        val started = coroutineScope { List(2) { async { habits.startFastNow() } }.awaitAll() }
        assertThat(started.count { it }).isEqualTo(1)
        assertThat(live().single().kind).isEqualTo(FastKind.EARLY)
        assertThat(habits.endFastNow()).isTrue()
        assertThat(habits.hasActiveFast()).isFalse()
    }

    // ---- SM-T-08: instants, never "now − minutes" -----------------------------------------------------------------

    @Test
    fun `F28_E2 SM-T-08 a time-zone jump never brings an ended fast back`() = runTest {
        plan(open = 14, close = 22)
        habits.syncFastLog()
        habits.endFastNow()
        val ended = live().single()
        t.moveTo(ZoneId.of("Asia/Jerusalem")) // 08:00 there: the plan says "fasting" again
        habits.syncFastLog()
        assertThat(live()).containsExactly(ended)
        assertThat(habits.currentState()).isInstanceOf(FastState.Eating::class.java)
    }

    @Test
    fun `SM-T-08 the planned fast starts at the window close as an instant`() = runTest {
        plan(open = 14, close = 22)
        habits.syncFastLog()
        val fast = live().single()
        // 22:00 yesterday Bangkok = 15:00 UTC; the clock started at 06:00 UTC today.
        assertThat(fast.startAt).isEqualTo(t.clock.millis() - 15 * 60 * minute)
        assertThat(fast.plannedEndAt).isEqualTo(t.clock.millis() + 60 * minute)
    }

    // ---- SM-T-09 / D-55: early vs planned --------------------------------------------------------------------------

    @Test
    fun `SM-T-09 an early fast broken by a meal - tonight's planned fast still starts on time`() = runTest {
        plan(open = 12, close = 20)
        assertThat(habits.startFastNow()).isTrue() // 13:00, inside the eating window
        hours(1)
        meal(400.0) // 14:00 — breaks only the early fast
        assertThat(live().single().status).isEqualTo(FastStatus.BROKEN_EARLY)
        hours(6.5) // 20:30
        habits.syncFastLog()
        val planned = live().single { it.status == FastStatus.ACTIVE }
        assertThat(planned.kind).isEqualTo(FastKind.PLANNED)
        assertThat(planned.startAt).isEqualTo(t.clock.millis() - 30 * minute)
    }

    @Test
    fun `D-55 an early fast still running at the planned start continues as one fast`() = runTest {
        plan(open = 12, close = 20)
        habits.startFastNow()
        hours(8) // 21:00
        habits.syncFastLog()
        assertThat(live().map { it.kind }).containsExactly(FastKind.EARLY)
    }

    // ---- SM-T-13: no "closes soon" during a manual fast -----------------------------------------------------------

    private fun closesSoonPosted() = shadowOf(nm).allNotifications.any {
        it.extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString() ==
            ctx.getString(R.string.fasting_closes_title)
    }

    private fun alarms() = FastingAlarms(ctx, habits, ReminderRepository(t.db, t.dayClock), t.dayClock)

    @Test
    fun `SM-T-13 window closes soon is skipped during an early fast`() = runTest {
        plan(open = 12, close = 20)
        habits.startFastNow()
        alarms().fire(ReminderKind.WINDOW_CLOSES_SOON)
        assertThat(closesSoonPosted()).isFalse()
    }

    @Test
    fun `SM-T-13 guard - without a manual fast window closes soon still rings`() = runTest {
        plan(open = 12, close = 20)
        alarms().fire(ReminderKind.WINDOW_CLOSES_SOON)
        assertThat(closesSoonPosted()).isTrue()
    }

    // ---- 1.3 upgrade -----------------------------------------------------------------------------------------------

    @Test
    fun `T445 1-3 hand-ended fasts are re-encoded once and a meal never reopens them`() = runTest {
        plan(open = 14, close = 22)
        t.db.fastLogDao().clear() // only the 1.3 row
        val now = t.clock.millis()
        // 1.3 "End fast" at 12:00: BROKEN_EARLY at that moment, the planned end (14:00) kept, no food at 12:00.
        val legacy = FastLogEntity(
            "legacy",
            now,
            now,
            null,
            now - 14 * 60 * minute,
            now + 60 * minute,
            now - 60 * minute,
            FastStatus.BROKEN_EARLY,
        )
        t.db.fastLogDao().upsert(legacy)
        val settings = settings(backgroundScope)
        assertThat(habits.markLegacyFastsOnce(settings)).isEqualTo(1)
        val marked = t.db.fastLogDao().all().single()
        assertThat(marked.plannedEndAt).isEqualTo(marked.actualEndAt)
        assertThat(marked.updatedAt).isGreaterThan(legacy.updatedAt)
        assertThat(habits.markLegacyFastsOnce(settings)).isEqualTo(0) // the flag: never again
        meal(0.0)
        assertThat(live().single { it.id == "legacy" }.status).isEqualTo(FastStatus.BROKEN_EARLY)
    }

    // ---- NEW-04 (T449): the 1.3 hand-end guard is for 1.3 rows only ---------------------------------------------

    @Test
    fun `NEW-04 a moved breaking meal reopens the fast - it never turns into a hand end`() = runTest {
        plan(open = 14, close = 22) // 13:00 = inside the planned fast, since 22:00 yesterday
        habits.syncFastLog()
        val id = meal(400.0) // breaks it at 13:00
        assertThat(live().single().status).isEqualTo(FastStatus.BROKEN_EARLY)
        val e = food.get(id)!!
        // He moves the meal to 21:00 yesterday, before the fast began (T401 move / an edited time).
        food.save(e.entry.copy(loggedAt = t.clock.millis() - 16 * 60 * minute), e.items)
        assertThat(live().single().status).isEqualTo(FastStatus.ACTIVE)
    }

    @Test
    fun `NEW-04 guard - a 1_3 hand end restored after the re-encoding is still never reopened`() = runTest {
        plan(open = 14, close = 22)
        t.db.fastLogDao().clear()
        val settings = settings(backgroundScope)
        habits.markLegacyFastsOnce(settings) // the one-time re-encoding ran (nothing to mark yet)
        val now = t.clock.millis()
        // A 1.3 backup restored later: "End fast" at 12:00 stored like a meal, stamped by 1.3 long ago.
        val legacy = FastLogEntity(
            "legacy",
            now - 20 * 60 * minute,
            now - 60 * minute,
            null,
            now - 14 * 60 * minute,
            now + 60 * minute,
            now - 60 * minute,
            FastStatus.BROKEN_EARLY,
        )
        t.db.fastLogDao().upsert(legacy)
        meal(0.0, FoodRepository(t.db, t.dayClock, fastBreak = FastBreakThreshold(settings)))
        assertThat(live().single { it.id == "legacy" }.status).isEqualTo(FastStatus.BROKEN_EARLY)
    }

    // ---- B9: the threshold setting -------------------------------------------------------------------------------

    @Test
    fun `B9 the fastBreakKcal setting decides what breaks a fast`() = runTest {
        plan(open = 14, close = 22)
        habits.syncFastLog()
        val settings = settings(backgroundScope)
        assertThat(settings.fastBreakKcal()).isEqualTo(20) // default
        settings.setFastBreakKcal(50)
        val lenient = FoodRepository(t.db, t.dayClock, fastBreak = FastBreakThreshold(settings))
        meal(40.0, lenient)
        assertThat(live().single().status).isEqualTo(FastStatus.ACTIVE)
        settings.setFastBreakKcal(0) // strict
        meal(5.0, lenient)
        assertThat(live().single().status).isEqualTo(FastStatus.BROKEN_EARLY)
    }

    // ---- DR-33: edit start / end ---------------------------------------------------------------------------------

    @Test
    fun `DR-33 the running fast's start and end are edited through FastLog`() = runTest {
        plan(open = 14, close = 22)
        habits.syncFastLog()
        val id = live().single().id
        val earlier = t.clock.millis() - 16 * 60 * minute // 21:00 yesterday
        assertThat(habits.editFastTimes(id, earlier, null)).isTrue()
        assertThat(live().single().startAt).isEqualTo(earlier)
        assertThat(habits.editFastTimes(id, t.clock.millis() + minute, null)).isFalse() // the future: refused
        val end = t.clock.millis() - 30 * minute
        assertThat(habits.editFastTimes(id, null, end)).isTrue()
        val ended = live().single()
        assertThat(ended.status).isEqualTo(FastStatus.BROKEN_EARLY)
        assertThat(ended.actualEndAt).isEqualTo(end)
        assertThat(habits.hasActiveFast()).isFalse()
    }
}
