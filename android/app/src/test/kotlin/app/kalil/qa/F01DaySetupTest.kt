package app.kalil.qa

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.reminders.DaySetup
import app.kalil.core.reminders.QuietHours
import app.kalil.notify.ReminderRepository
import app.kalil.ui.onboarding.DaySetupViewModel
import com.google.common.truth.Truth.assertThat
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

/** T255 (A8): onboarding day setup → quiet hours + meal windows, then three tips on the first Today. */
@RunWith(AndroidJUnit4::class)
class F01DaySetupTest : FlowTest() {
    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun reset() = Dispatchers.resetMain()

    private fun at(h: Int, m: Int = 0) = h * 60 + m

    private fun scheduler() = app.kalil.notify.ReminderScheduler(
        androidx.test.core.app.ApplicationProvider.getApplicationContext(),
        t.db,
        reminders,
        t.dayClock,
    )

    private fun notifier(s: app.kalil.data.settings.SettingsStore) = app.kalil.notify.ClaudeNotifier(
        androidx.test.core.app.ApplicationProvider.getApplicationContext(),
        t.db,
        s,
        t.dayClock,
    )

    private val reminders by lazy { ReminderRepository(t.db, t.dayClock) }

    private suspend fun vm(handle: SavedStateHandle = SavedStateHandle(), s: app.kalil.data.settings.SettingsStore) =
        DaySetupViewModel(handle, t.db, reminders, t.dayClock, s, scheduler(), notifier(s)).also { v ->
            withContext(Dispatchers.Default) { withTimeout(10_000) { v.state.first { it.windows.isNotEmpty() } } }
        }

    @Test
    fun `F01_G3 night owl - quiet hours follow sleep, lunch moved, tips start`() = runTest {
        BackupSeed.seed(t.db)
        val s = settings(backgroundScope)
        val v = vm(s = s)
        v.setWake(at(9))
        v.setSleep(at(1))
        val lunch = v.state.value.windows.indexOfFirst { it.slot == app.kalil.core.model.MealSlot.LUNCH }
        v.setWindow(lunch, start = at(13, 30), end = at(15))
        v.save().join()
        assertThat(v.state.value.done).isTrue()
        assertThat(reminders.quietHours()).isEqualTo(QuietHours(at(0, 30), at(9)))
        val row = t.db.mealWindowDao().all().single { it.mealSlot == app.kalil.core.model.MealSlot.LUNCH }
        assertThat(row.startMin to row.endMin).isEqualTo(at(13, 30) to at(15))
        assertThat(s.current().coachMark).isEqualTo(0)
    }

    @Test
    fun `F01_B5 a 5-hour day or a backwards meal - shown with a fix, and Continue still saves a sane day`() = runTest {
        BackupSeed.seed(t.db)
        val s = settings(backgroundScope)
        val v = vm(s = s)
        v.setSleep(at(12))
        assertThat(v.state.value.problems.map { it.kind }).contains(DaySetup.Kind.SHORT_DAY)
        v.setSleep(at(23))
        v.setWindow(0, start = at(14), end = at(13)) // the seed has one window: lunch
        assertThat(v.state.value.problems.single().kind).isEqualTo(DaySetup.Kind.WINDOW_ORDER)
        v.save().join() // 003 FR-E03: never blocks — the remaining fix is applied and counted
        assertThat(v.state.value.done).isTrue()
        assertThat(v.state.value.fixedOnSave).isEqualTo(1)
        assertThat(reminders.quietHours()).isEqualTo(QuietHours(at(22, 30), at(7)))
        assertThat(
            DaySetup.problems(
                at(7),
                at(23),
                t.db.mealWindowDao().all().map {
                    app.kalil.core.reminders.MealWindow(it.mealSlot, it.startMin, it.endMin)
                },
            ),
        ).isEmpty()
    }

    @Test
    fun `F01_I3 process death keeps the day being edited`() = runTest {
        BackupSeed.seed(t.db)
        val s = settings(backgroundScope)
        val handle = SavedStateHandle()
        val v = vm(handle, s)
        v.setWake(at(6, 15))
        val restored = DaySetupViewModel(handle, t.db, reminders, t.dayClock, s, scheduler(), notifier(s))
        assertThat(restored.state.value.wakeMin).isEqualTo(at(6, 15))
    }

    @Test
    fun `F01_E3 tips - next walks 1 to 3 then stop, skip stops at once, off until a setup or restore`() = runTest {
        val s = settings(backgroundScope)
        assertThat(s.current().coachMark).isNull() // off until Day setup or a finished restore starts them (F02_U2)
        s.setCoachMark(0)
        s.setCoachMark(1)
        s.setCoachMark(2)
        assertThat(s.current().coachMark).isEqualTo(2)
        s.setCoachMark(3) // past the last tip
        assertThat(s.current().coachMark).isNull()
        s.setCoachMark(0)
        s.setCoachMark(null) // Skip tips
        assertThat(s.current().coachMark).isNull()
    }
}
