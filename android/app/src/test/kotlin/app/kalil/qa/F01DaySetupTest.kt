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

    private val reminders by lazy { ReminderRepository(t.db, t.dayClock) }

    private suspend fun vm(handle: SavedStateHandle = SavedStateHandle(), s: app.kalil.data.settings.SettingsStore) =
        DaySetupViewModel(handle, t.db, reminders, t.dayClock, s).also { v ->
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
    fun `F01_B5 a 5-hour day or a backwards meal time is refused, nothing saved`() = runTest {
        BackupSeed.seed(t.db)
        val s = settings(backgroundScope)
        val before = reminders.quietHours()
        val v = vm(s = s)
        v.setSleep(at(12))
        v.save().join()
        assertThat(v.state.value.problems).contains(DaySetup.Problem.SHORT_DAY)
        v.setSleep(at(23))
        v.setWindow(0, start = at(10), end = at(9))
        v.save().join()
        assertThat(v.state.value.problems).contains(DaySetup.Problem.WINDOW_ORDER)
        assertThat(v.state.value.done).isFalse()
        assertThat(reminders.quietHours()).isEqualTo(before)
        assertThat(s.current().coachMark).isNull()
    }

    @Test
    fun `F01_I3 process death keeps the day being edited`() = runTest {
        BackupSeed.seed(t.db)
        val s = settings(backgroundScope)
        val handle = SavedStateHandle()
        val v = vm(handle, s)
        v.setWake(at(6, 15))
        val restored = DaySetupViewModel(handle, t.db, reminders, t.dayClock, s)
        assertThat(restored.state.value.wakeMin).isEqualTo(at(6, 15))
    }

    @Test
    fun `F01_E3 tips - next walks 1 to 3 then stop, skip stops at once, never for restored phones`() = runTest {
        val s = settings(backgroundScope)
        assertThat(s.current().coachMark).isNull() // a restore never starts them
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
