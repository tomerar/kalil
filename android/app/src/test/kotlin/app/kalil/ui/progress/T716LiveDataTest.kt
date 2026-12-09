package app.kalil.ui.progress

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartSeries
import app.kalil.core.chart.ChartTopic
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.GoalDate
import app.kalil.core.target.Mode
import app.kalil.core.target.Sex
import app.kalil.data.TestDb
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.repo.WriteClock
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
 * 015 qa F87 I1, F88 I1: the real view models over Room — a weigh-in added while Progress (or the Weight area) is shown
 * moves the pace and the date, and its undo (the change journal's revert) brings them back; a learned week written by
 * the Sunday worker while the Calories full view is open moves the burn line and the balance tile.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class T716LiveDataTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock, stamps, changes)
    private val watch = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()
    private val today = LocalDate.of(2026, 11, 7)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        watch.cancel()
        app.kalil.ui.today.stopViewModels(made)
        Dispatchers.resetMain()
        t.close()
    }

    private fun profile(goal: Double = 85.0) = runBlocking {
        t.db.profileDao().upsert(
            ProfileEntity(
                createdAt = 1,
                updatedAt = 1,
                sex = Sex.MALE,
                birthYear = 1988,
                heightCm = 178.0,
                activityLevel = ActivityLevel.LIGHT,
                goalWeightKg = goal,
                paceKgPerWeek = 0.5,
                proteinTargetG = 140,
                mode = Mode.LOSS,
            ),
        )
    }

    /** Room answers on its own threads: poll in real time, letting the main looper run. */
    private fun eventually(what: String, check: () -> Boolean) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (!check()) {
            check(System.currentTimeMillis() < end) { "still not: $what" }
            ShadowLooper.idleMainLooper()
            Thread.sleep(POLL)
        }
    }

    @Test
    fun `F87 I1 a weigh-in added while shown moves the pace and the date, its undo brings them back`() {
        profile()
        runBlocking {
            // 60 daily weigh-ins before today, 0.5 kg a week down from 92 kg.
            (1..60).forEach { back ->
                val day = today.minusDays(back.toLong())
                val kg = 92.0 - 0.5 / 7 * (60 - back)
                t.db.weightEntryDao().upsert(WeightEntryEntity("w$back", 1, 1, null, day.toString(), kg))
            }
        }
        val vm = ProgressViewModel(
            weights,
            ProfileRepository(t.db.profileDao(), t.dayClock),
            t.db.targetHistoryDao(),
            app.kalil.target.WeeklyTarget(t.db, FoodRepository(t.db, t.dayClock), t.dayClock),
            app.kalil.habits.InsightsLoader(t.db, t.dayClock),
            t.db.weeklySummaryDao(),
            t.dayClock,
            app.kalil.habits.HabitsRepository(t.db, t.dayClock),
        ).also { made += it }
        watch.launch { vm.state.collect {} }
        eventually("a date") { vm.state.value.goalDate is GoalDate.OnDate }
        val before = vm.state.value
        val line = before.goalDate as GoalDate.OnDate

        // A low weigh-in today: the trend drops, the pace steepens, the date comes closer.
        runBlocking { weights.logToday(86.0) }
        eventually("the new weigh-in") { vm.state.value.latestTrendKg != before.latestTrendKg }
        val after = vm.state.value
        assertThat((after.pace as app.kalil.core.trend.Pace.Known).kgPerWeek)
            .isLessThan((before.pace as app.kalil.core.trend.Pace.Known).kgPerWeek)
        assertThat((after.goalDate as GoalDate.OnDate).day).isLessThan(line.day)

        // Undo (the change bar's revert of that one change): the same pace and date as before.
        runBlocking {
            val group = t.db.changeJournalDao().all().last().groupId
            assertThat(changes.revert(group)).isInstanceOf(app.kalil.data.journal.RevertResult.Reverted::class.java)
        }
        eventually("back as before") { vm.state.value.latestTrendKg == before.latestTrendKg }
        assertThat(vm.state.value.pace).isEqualTo(before.pace)
        assertThat(vm.state.value.goalDate).isEqualTo(before.goalDate)
    }

    @Test
    fun `F88 I1 a learned week arriving while the Calories full view is open moves the line and the tile`() {
        profile()
        runBlocking {
            (1..20).forEach { back ->
                val day = today.minusDays(back.toLong()).toString()
                t.db.foodEntryDao().upsert(
                    FoodEntryEntity("e$back", 1, 1, null, 1, 420, day, MealSlot.LUNCH, FoodSource.MANUAL),
                )
                t.db.foodItemDao().upsert(
                    FoodItemEntity(
                        "i$back",
                        1,
                        1,
                        null,
                        "e$back",
                        "Meal",
                        null,
                        1800.0,
                        90.0,
                        200.0,
                        60.0,
                        ItemOrigin.MANUAL,
                    ),
                )
            }
            t.db.targetHistoryDao().upsert(learned("a", today.minusDays(27), 2600))
        }
        val vm = ChartFullViewModel(
            t.dayClock,
            FoodRepository(t.db, t.dayClock),
            WaterRepository(t.db.waterEntryDao(), t.dayClock),
            weights,
            ProfileRepository(t.db.profileDao(), t.dayClock),
            t.db.targetHistoryDao(),
            t.db,
            SelectedDay(t.dayClock),
        ).also { made += it }
        watch.launch { vm.state.collect {} }
        vm.show(ChartTopic.CALORIES)
        eventually("the learned week") { vm.state.value.learned.isNotEmpty() }

        // What the open full view draws from the state: the burn line (MONTH) and the „מאזן משוער“ tile.
        fun line() = vm.state.value.let {
            ChartSeries.energy(ChartSeries.series(it.days, today, ChartRange.MONTH), it.learned)
        }

        fun tile() = vm.state.value.let {
            ChartSeries.balance(ChartSeries.series(it.days, today, ChartRange.MONTH), it.learned)
        }
        assertThat(line().last()).isEqualTo(2600.0)
        assertThat(tile()!!.delta).isEqualTo(-800) // ate 1,800, burn 2,600

        // The Sunday worker writes this week's learned row.
        val weekStart = today.minusDays(6)
        runBlocking { t.db.targetHistoryDao().upsert(learned("b", weekStart, 2300)) }
        eventually("the new week") { vm.state.value.learned.size == 2 }
        val points = ChartSeries.series(vm.state.value.days, today, ChartRange.MONTH)
        line().zip(points).forEach { (burn, p) ->
            if (p.start >= weekStart) assertThat(burn).isEqualTo(2300.0)
        }
        assertThat(tile()!!.delta).isGreaterThan(-800) // the newer, lower burn narrows the gap
    }

    private fun learned(id: String, week: LocalDate, tdee: Int) = TargetHistoryEntity(
        id,
        1,
        1,
        null,
        week.toString(),
        tdee,
        1900,
        7,
        "UPDATED;observed=$tdee;trend=-0.40",
        1,
    )

    private companion object {
        const val TIMEOUT = 10_000L
        const val POLL = 10L
    }
}
