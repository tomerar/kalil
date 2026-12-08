package app.kalil.ui.progress

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartTopic
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.ui.today.SelectedDay
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLooper

/**
 * BUG-169 (review L5): a full-view row opens Food on its day. The view model moved the app's [SelectedDay] after a
 * suspended read of „today“, while the screen navigated at once — Food opened on today and then slid to the tapped day.
 * The day is set before the call returns (the data already holds the logical day), so Food opens on it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ChartFullOpenDayTest {
    private val t = TestDb()
    private val selected = SelectedDay(t.dayClock)
    private val watch = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        watch.cancel()
        app.kalil.ui.today.stopViewModels(made)
        Dispatchers.resetMain()
        t.close()
    }

    @Test
    fun `BUG-169 a row's day is the shown day before Food opens`() {
        val vm = ChartFullViewModel(
            t.dayClock,
            FoodRepository(t.db, t.dayClock),
            WaterRepository(t.db.waterEntryDao(), t.dayClock),
            WeightRepository(t.db.weightEntryDao(), t.dayClock),
            ProfileRepository(t.db.profileDao(), t.dayClock),
            t.db.targetHistoryDao(),
            t.db,
            selected,
        ).also { made += it }
        watch.launch { vm.state.collect {} }
        vm.show(ChartTopic.CALORIES)
        val end = System.currentTimeMillis() + TIMEOUT
        while (vm.state.value.today == null && System.currentTimeMillis() < end) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(POLL)
        }
        val today = vm.state.value.today!!
        val day = today.minusDays(3)
        vm.openDay(day) // the screen navigates right after this call
        assertThat(selected.shown(today)).isEqualTo(day)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val POLL = 10L
    }
}
