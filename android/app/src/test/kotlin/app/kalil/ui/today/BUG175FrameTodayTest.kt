package app.kalil.ui.today

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.DefaultSchedule
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Sex
import app.kalil.data.TestDb
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.settings.SettingsStore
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/**
 * BUG-175 (acceptance #1, H-3): the frame's „+“ (Progress, More, Fasting, Add's snap-later) reads an activity-scoped
 * [TodayViewModel] pinned to today — never the day Today/Food is showing ([SelectedDay] is one for the app).
 * Clock: 2026-11-07 13:00 Bangkok.
 */
@RunWith(AndroidJUnit4::class)
class BUG175FrameTodayTest {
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
    @Suppress("MaxLineLength", "ktlint:standard:max-line-length") // the name is cited verbatim in ops/qa/bugs.md
    fun `BUG-175 F77_G3 the frame's view model shows today while Today shows yesterday - kcal, closed-day ask`() = runTest {
        val now = t.clock.millis()
        ProfileRepository(t.db.profileDao(), t.dayClock).save(
            ProfileEntity(
                createdAt = now,
                updatedAt = now,
                sex = Sex.MALE,
                birthYear = 1988,
                heightCm = 178.0,
                activityLevel = ActivityLevel.LIGHT,
                goalWeightKg = 80.0,
                paceKgPerWeek = 0.5,
                proteinTargetG = 140,
            ),
        )
        WeightRepository(t.db.weightEntryDao(), t.dayClock).logToday(92.0)
        t.db.mealWindowDao().upsertAll(
            DefaultSchedule.mealWindows.map {
                MealWindowEntity(it.slot.name, now, now, null, it.slot.name, it.slot, it.startMin, it.endMin)
            },
        )
        val food = FoodRepository(t.db, t.dayClock)
        val s = t.dayClock.stamp()
        val breakfast =
            FoodEntryEntity(
                "e1",
                now,
                now,
                null,
                now,
                s.tzOffsetMin,
                s.logicalDay,
                MealSlot.BREAKFAST,
                FoodSource.MANUAL,
            )
        food.save(
            breakfast,
            listOf(
                FoodItemEntity(
                    "i1",
                    now,
                    now,
                    null,
                    "e1",
                    "Shakshuka",
                    300.0,
                    520.0,
                    24.0,
                    48.0,
                    26.0,
                    ItemOrigin.MANUAL,
                ),
            ),
        )
        val water = WaterRepository(t.db.waterEntryDao(), t.dayClock)
        water.add(500)
        val settings =
            SettingsStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    tmp.newFile("s.preferences_pb").also { it.delete() }
                },
            )

        // DR-28: an unread insight from Claude, delivered an hour ago.
        t.db.claudeMessageDao().upsert(
            app.kalil.data.entity.ClaudeMessageEntity(
                "m1",
                now,
                now,
                null,
                "r1",
                app.kalil.core.model.MessageType.INSIGHT,
                title = "Protein is on track",
                bodyMd = "**Nice** — 24 g by breakfast.\nKeep it up.",
                deliverAt = now - 3_600_000,
                dedupeKey = "insight:1",
            ),
        )
        val undo = app.kalil.food.UndoEvents()

        fun vm(selected: SelectedDay) =
            TodayViewModel(
                t.dayClock,
                ProfileRepository(t.db.profileDao(), t.dayClock),
                food,
                water,
                WeightRepository(t.db.weightEntryDao(), t.dayClock),
                t.db.mealWindowDao(),
                settings,
                undo,
                app.kalil.data.repo.DayStatusRepository(t.db.dayStatusDao(), t.dayClock),
                t.db.targetHistoryDao(),
                app.kalil.habits.HabitsRepository(t.db, t.dayClock),
                app.kalil.food.LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock),
                app.kalil.habits.FastingAlarms(
                    androidx.test.core.app.ApplicationProvider.getApplicationContext(),
                    app.kalil.habits.HabitsRepository(t.db, t.dayClock),
                    app.kalil.notify.ReminderRepository(t.db, t.dayClock),
                    t.dayClock,
                ),
                app.kalil.habits.CravingTimer(
                    androidx.test.core.app.ApplicationProvider.getApplicationContext(),
                    t.dayClock,
                ),
                t.db.claudeMessageDao(),
                selected,
            ).also { made += it }
        val selected = SelectedDay(t.dayClock)
        val today = vm(selected)
        val frame = vm(selected).also { it.pinToToday() }

        suspend fun waitFor(vm: TodayViewModel, ok: (TodayUiState) -> Boolean) =
            withContext(Dispatchers.Default) {
                withTimeout(10_000) { vm.state.first { !it.loading && ok(it) } }
            }

        today.previousDay() // Today/Food show 2026-11-06 — the app-wide SelectedDay
        waitFor(today) { it.day == "2026-11-06" }
        val pinned = waitFor(frame) { it.energy.eatenKcal == 520 }
        assertThat(pinned.day).isEqualTo("2026-11-07")
        assertThat(pinned.dayOffset).isEqualTo(0)
        assertThat(pinned.energy.remainingKcal).isEqualTo(1470) // the craving sheet's „נשארו“: today's, not 6.11's

        // D-94: today closed while Today shows yesterday — the frame sees a closed today (so the „+“ asks first).
        app.kalil.data.repo.DayStatusRepository(t.db.dayStatusDao(), t.dayClock)
            .setState("2026-11-07", app.kalil.core.day.DayStateKind.COMPLETE)
        assertThat(waitFor(frame) { it.dayComplete }.day).isEqualTo("2026-11-07")
        assertThat(today.state.value.day).isEqualTo("2026-11-06")
    }
}
