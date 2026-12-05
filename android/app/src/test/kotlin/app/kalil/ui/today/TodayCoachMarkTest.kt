package app.kalil.ui.today

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** T443 (SM-F-18): the first-Today tips step forward atomically. */
@RunWith(AndroidJUnit4::class)
class TodayCoachMarkTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    private val made = mutableListOf<TodayViewModel>()

    @After fun close() {
        stopViewModels(made)
        Dispatchers.resetMain()
        t.close()
    }

    @Test
    fun `SM-F-18 two quick Next taps move two tips - no step is lost`() = runTest {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s.preferences_pb").also { it.delete() }
            },
        )
        settings.setCoachMark(0)
        val vm = todayViewModel(t, settings).also { made += it }
        withContext(Dispatchers.Default) { withTimeout(10_000) { listOf(vm.coachNext(), vm.coachNext()).joinAll() } }
        assertThat(settings.current().coachMark).isEqualTo(2)
        vm.coachNext().join() // past the last tip → done
        assertThat(settings.current().coachMark).isNull()
    }
}

/** A TodayViewModel on the test database (T443/T444 tests). */
fun todayViewModel(
    t: TestDb,
    settings: SettingsStore,
    selected: SelectedDay = SelectedDay(t.dayClock),
): TodayViewModel {
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    val food = FoodRepository(t.db, t.dayClock)
    val habits = app.kalil.habits.HabitsRepository(t.db, t.dayClock)
    return TodayViewModel(
        t.dayClock,
        app.kalil.data.repo.ProfileRepository(t.db.profileDao(), t.dayClock),
        food,
        app.kalil.data.repo.WaterRepository(t.db.waterEntryDao(), t.dayClock),
        app.kalil.data.repo.WeightRepository(t.db.weightEntryDao(), t.dayClock),
        t.db.mealWindowDao(),
        settings,
        app.kalil.food.UndoEvents(),
        app.kalil.data.repo.DayStatusRepository(t.db.dayStatusDao(), t.dayClock),
        t.db.targetHistoryDao(),
        habits,
        app.kalil.food.LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock),
        app.kalil.habits.FastingAlarms(ctx, habits, app.kalil.notify.ReminderRepository(t.db, t.dayClock), t.dayClock),
        app.kalil.habits.CravingTimer(ctx, t.dayClock),
        t.db.claudeMessageDao(),
        selected,
    )
}
