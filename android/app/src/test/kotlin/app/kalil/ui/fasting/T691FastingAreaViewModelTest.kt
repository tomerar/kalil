package app.kalil.ui.fasting

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.FastPill
import app.kalil.core.habits.FastState
import app.kalil.core.habits.FastingPlan
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.data.TestDb
import app.kalil.habits.HabitsRepository
import app.kalil.ui.more.MoreViewModel
import app.kalil.ui.today.stopViewModels
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/**
 * 014 T691 (D-110, A-5, A-8): the fasting area's data is the live fast NOW (never Today's chosen day); start and end
 * write the fast log exactly as Today's controls do and add no change-journal row (D-88); More › צום knows whether a
 * plan is on. Clock: 2026-11-07 13:00 Bangkok.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class T691FastingAreaViewModelTest {
    private val t = TestDb()
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()
    private val habits by lazy { HabitsRepository(t.db, t.dayClock) }

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        stopViewModels(made)
        Dispatchers.resetMain()
        t.close()
    }

    private fun vm() = FastingAreaViewModel(
        t.dayClock,
        habits,
        app.kalil.habits.FastingAlarms(
            ApplicationProvider.getApplicationContext(),
            habits,
            app.kalil.notify.ReminderRepository(t.db, t.dayClock),
            t.dayClock,
        ),
    ).also { made += it }

    private suspend fun FastingAreaViewModel.until(check: (FastingAreaUi) -> Boolean) =
        withContext(Dispatchers.Default) { withTimeout(10_000) { state.first { it.loaded && check(it) } } }

    @Test
    fun `F82_G2 eating at 13_00 in a 12-20 window - the dial, the week and no fast yet`() = runTest {
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 12 * 60, windowEndMin = 20 * 60))
        val ui = vm().until { it.plan.mode == FastingMode.INTERMITTENT }
        assertThat(ui.state).isEqualTo(FastState.Eating(closesInMin = 7 * 60))
        assertThat(ui.dial!!.remainingMin).isEqualTo(7 * 60)
        assertThat(ui.dial!!.progress).isEqualTo(1f / 8f)
        assertThat(ui.times).isNull()
        assertThat(ui.week.pills).containsExactlyElementsIn(List(7) { FastPill.NONE })
    }

    @Test
    fun `F80_G2 A-5 start and end from the area - the fast log changes, the change journal does not`() = runTest {
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 12 * 60, windowEndMin = 20 * 60))
        val journal = t.db.changeJournalDao().groupsNow().size
        val vm = vm()
        vm.until { it.state is FastState.Eating }
        vm.startFast()
        val running = vm.until { it.state is FastState.Fasting }
        assertThat(running.times).isNotNull()
        assertThat(running.week.pills.last()).isEqualTo(FastPill.ACTIVE)
        assertThat(t.db.fastLogDao().all().single().status).isEqualTo(FastStatus.ACTIVE)
        vm.endFast()
        vm.until { it.state is FastState.Eating }
        assertThat(t.db.fastLogDao().all().single().status).isNotEqualTo(FastStatus.ACTIVE)
        assertThat(t.db.changeJournalDao().groupsNow().size).isEqualTo(journal)
    }

    @Test
    fun `D-110 Today on another day does not matter - the area shows the fast now`() = runTest {
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 12 * 60, windowEndMin = 20 * 60))
        app.kalil.ui.today.SelectedDay(t.dayClock).previous(java.time.LocalDate.parse("2026-11-07"))
        assertThat(vm().until { true }.state).isInstanceOf(FastState.Eating::class.java)
    }

    @Test
    fun `F82_G3 A-8 More knows whether a plan is on - off, on, off again`() = runTest {
        val more = MoreViewModel(t.db.claudeMessageDao(), t.db, t.dayClock).also { made += it }
        assertThat(more.observe().first().fasting).isFalse()
        habits.savePlan(FastingPlan(FastingMode.CUTOFF, cutoffMin = 20 * 60))
        assertThat(more.observe().first().fasting).isTrue()
        habits.savePlan(FastingPlan(FastingMode.OFF))
        assertThat(more.observe().first().fasting).isFalse()
    }
}
