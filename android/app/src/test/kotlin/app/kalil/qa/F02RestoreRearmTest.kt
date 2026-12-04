package app.kalil.qa

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupSerializer
import app.kalil.backup.BackupService
import app.kalil.backup.FileBackupFolder
import app.kalil.backup.RestoreMode
import app.kalil.backup.RestoreService
import app.kalil.core.habits.FastingPlan
import app.kalil.core.model.FastingMode
import app.kalil.data.TestDb
import app.kalil.data.testLocal
import app.kalil.habits.FastingAlarms
import app.kalil.habits.HabitsRepository
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.ui.onboarding.RemindersStepViewModel
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.Instant

/** QA C2-1: the first minutes after reinstall + restore — every restored plan is armed at once. */
@RunWith(AndroidJUnit4::class)
class F02RestoreRearmTest : FlowTest() {
    @get:Rule val tmp = TemporaryFolder()
    private val oldPhone = TestDb(Instant.parse("2026-11-06T06:00:00Z"))

    @Before fun main() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        // 010 T583 (FR-L30): reminders are armed only while they can be shown — the restored phone allows them.
        org.robolectric.Shadows.shadowOf(ctx).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    @After fun close() {
        Dispatchers.resetMain()
        oldPhone.close()
    }

    @Test
    fun `F02_R3 a restored 16-8 fasting plan is armed right after the restore (QA C2-1)`() = runTest {
        BackupSeed.seed(oldPhone.db)
        HabitsRepository(oldPhone.db, oldPhone.dayClock)
            .savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 12 * 60, windowEndMin = 20 * 60))
        val json = BackupSerializer(oldPhone.db, oldPhone.clock, "0.7.0", "old").export()

        val s = settings(backgroundScope)
        val folder = tmp.newFolder()
        val backup = BackupService(ctx, t.db, t.clock, t.dayClock, s, testLocal()) { FileBackupFolder(folder) }
        val restore = RestoreService(t.db, backup, s, { FileBackupFolder(folder) }, t.clock)
        // Unconfined: the event resumes on Room's thread, not on the test scheduler (full-suite flake, 1.8.1 gate).
        val restored = backgroundScope.async(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
            RestoreService.restoredEvents.first()
        }
        restore.restore(restore.parseFile(json), RestoreMode.REPLACE)
        // KalilApplication re-arms every alarm on this. Real time (010): the restore's event comes from Room's threads,
        // and a virtual 5 s ran out at once when the full suite kept them busy (load-flaky).
        kotlinx.coroutines.withContext(Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(10_000) { restored.await() }
        }
        assertThat(HabitsRepository(t.db, t.dayClock).plan().mode).isEqualTo(FastingMode.INTERMITTENT)

        // Onboarding › Reminders step after a restore (RestoreRoute.onDone → OnboardingRemindersRoute).
        val reminders = ReminderScheduler(ctx, t.db, ReminderRepository(t.db, t.dayClock), t.dayClock)
        RemindersStepViewModel(s, reminders).finish()
        assertThat(FakeAlarms.keys().keys).containsAtLeast("WATER", "MEAL", "WEIGH_IN")
        // What KalilApplication does on the event: "window opens 12:00" and "closes soon 19:30" armed now.
        val reminderRepo = ReminderRepository(t.db, t.dayClock)
        FastingAlarms(ctx, HabitsRepository(t.db, t.dayClock), reminderRepo, t.dayClock).rescheduleAll()
        // The two reminders; the ongoing notification's own phase-edge wake (002 F19) is armed beside them.
        assertThat(FakeAlarms.keys().keys.filter { it.startsWith("FAST_WINDOW") })
            .containsExactly("FAST_WINDOW_OPENS", "FAST_WINDOW_CLOSES_SOON")
    }
}
