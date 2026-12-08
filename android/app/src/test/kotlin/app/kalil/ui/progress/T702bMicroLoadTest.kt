package app.kalil.ui.progress

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartTopic
import app.kalil.core.model.MicroStatus
import app.kalil.data.TestDb
import app.kalil.data.entity.MicroWorkoutLogEntity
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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate

/**
 * 015 T702b (A-11, A-43; F85 E3): the MICRO full-view data — DONE logs per day; a SKIPPED log only marks his first
 * micro day; a deleted log never counts; days before the first log have no input (EMPTY).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class T702bMicroLoadTest {
    private val t = TestDb()
    private val watch = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        watch.cancel()
        app.kalil.ui.today.stopViewModels(made)
        Dispatchers.resetMain()
        t.close()
    }

    private fun log(id: String, day: LocalDate, status: MicroStatus, deleted: Long? = null) = runBlocking {
        t.db.microWorkoutLogDao().upsert(
            MicroWorkoutLogEntity(id, 1L, 1L, deleted, 1L, day.toString(), "squat", 10, status),
        )
    }

    @Test
    fun `F85_E3 MICRO counts DONE logs per day from the first log - EMPTY before it`() {
        val today = LocalDate.parse(runBlocking { t.dayClock.today() })
        log("a", today.minusDays(4), MicroStatus.SKIPPED)
        log("b", today.minusDays(3), MicroStatus.DONE)
        log("c", today.minusDays(3), MicroStatus.DONE)
        log("d", today.minusDays(2), MicroStatus.DONE, deleted = 5L)
        log("e", today.minusDays(1), MicroStatus.DONE)
        val vm = ChartFullViewModel(
            t.dayClock,
            FoodRepository(t.db, t.dayClock),
            WaterRepository(t.db.waterEntryDao(), t.dayClock),
            WeightRepository(t.db.weightEntryDao(), t.dayClock),
            ProfileRepository(t.db.profileDao(), t.dayClock),
            t.db.targetHistoryDao(),
            t.db,
            SelectedDay(t.dayClock),
        ).also { made += it }
        watch.launch { vm.state.collect {} }
        vm.show(ChartTopic.MICRO)
        val end = System.currentTimeMillis() + TIMEOUT
        while (vm.state.value.today == null && System.currentTimeMillis() < end) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(POLL)
        }
        val days = vm.state.value.days
        assertThat(days[today.minusDays(5)]).isNull()
        assertThat((4L downTo 0L).map { days[today.minusDays(it)]?.value })
            .containsExactly(0.0, 2.0, 0.0, 1.0, 0.0).inOrder()
        assertThat(vm.state.value.goal).isNull()
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val POLL = 10L
    }
}
