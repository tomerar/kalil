package app.kalil.ui.progress

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.day.ConsistencySource
import app.kalil.health.FakeHealthReader
import app.kalil.lifemode.LifeModeRepository
import app.kalil.movement.HealthConnectSteps
import app.kalil.movement.MovementRepository
import app.kalil.ui.movement.MovementViewModel
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * BUG-184 (acceptance #10, BUG-167 class): Progress' „ימים עם רישום“ bars and the Steps area, open across the day
 * start (04:00), move to the new day without a database change. TestDb: Sat 2026-11-07 13:00 Bangkok; the next
 * logical day (Sun 11-08) starts a new Sunday–Saturday week bar.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class BUG184DayStartTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()
    private val ctx = ApplicationProvider.getApplicationContext<Application>()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun settings(scope: CoroutineScope) = SettingsStore(
        PreferenceDataStoreFactory.create(scope = scope) { tmp.newFile("s.preferences_pb").also { it.delete() } },
    )

    /** Room answers on its own threads: wait in real time (the day ticker runs on virtual time meanwhile). */
    private suspend fun eventually(check: () -> Boolean) = withContext(Dispatchers.IO) {
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        while (!check()) {
            check(System.currentTimeMillis() < deadline) { "condition still false" }
            Thread.sleep(POLL_MS)
        }
    }

    private fun toSundayAfterDayStart() = t.advance(15 * HOUR + 30 * 60_000L) // Sun 11-08 04:30

    @Test
    fun `BUG-184 Progress' logged-days bars move to the new week at the day start with no database change`() =
        runTest {
            val vm = ProgressViewModel(
                WeightRepository(t.db.weightEntryDao(), t.dayClock),
                ProfileRepository(t.db.profileDao(), t.dayClock),
                t.db.targetHistoryDao(),
                app.kalil.target.WeeklyTarget(t.db, app.kalil.data.repo.FoodRepository(t.db, t.dayClock), t.dayClock),
                app.kalil.habits.InsightsLoader(t.db, t.dayClock),
                t.db.weeklySummaryDao(),
                t.dayClock,
                app.kalil.habits.HabitsRepository(t.db, t.dayClock),
                ConsistencySource(t.db, t.dayClock, LifeModeRepository(t.db, t.dayClock)),
            )
            backgroundScope.launch { vm.consistency.collect {} }
            eventually { vm.consistency.value.lastOrNull()?.weekStart == LocalDate.parse("2026-11-01") }
            toSundayAfterDayStart()
            eventually { vm.consistency.value.lastOrNull()?.weekStart == LocalDate.parse("2026-11-08") }
        }

    @Test
    fun `BUG-184 the Steps area's today moves at the day start with no database change`() = runTest {
        val movement = MovementRepository(t.db, t.dayClock)
        val s = settings(backgroundScope)
        val vm = MovementViewModel(
            movement,
            HealthConnectSteps(ctx, movement, s, t.dayClock),
            t.db,
            t.dayClock,
            s,
            app.kalil.health.HealthConnectWorkouts(FakeHealthReader(), movement, s, t.dayClock),
            testLocal(),
        )
        backgroundScope.launch { vm.state.collect {} }
        eventually { vm.state.value.today == LocalDate.parse("2026-11-07") }
        toSundayAfterDayStart()
        eventually { vm.state.value.today == LocalDate.parse("2026-11-08") }
    }

    private companion object {
        const val HOUR = 3_600_000L
        const val TIMEOUT_MS = 10_000L
        const val POLL_MS = 20L
    }
}
