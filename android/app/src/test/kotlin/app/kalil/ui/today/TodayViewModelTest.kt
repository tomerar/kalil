package app.kalil.ui.today

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.DefaultSchedule
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Sex
import app.kalil.core.today.NextAction
import app.kalil.core.today.SlotState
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

/** Clock: 2026-11-07 13:00 Bangkok (lunch window open). */
@RunWith(AndroidJUnit4::class)
class TodayViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    /** View models made here; stopped before the database closes so none reads a closed pool in a later test. */
    private val made = mutableListOf<TodayViewModel>()

    @After fun close() {
        stopViewModels(made)
        Dispatchers.resetMain()
        t.close()
    }

    @Test
    fun `today combines target, meals, protein, water and the next action`() = runTest {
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
        val vm =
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
                SelectedDay(t.dayClock),
            ).also { made += it }
        val state = withContext(Dispatchers.Default) {
            withTimeout(10_000) { vm.state.first { !it.loading && it.energy.eatenKcal == 520 && it.waterMl == 500 } }
        }

        assertThat(state.day).isEqualTo("2026-11-07")
        assertThat(state.energy.targetKcal).isEqualTo(1990) // TargetCalculator: 92 kg, 0.5 kg/week
        assertThat(state.energy.remainingKcal).isEqualTo(1470)
        assertThat(state.proteinG).isEqualTo(24)
        assertThat(state.meals.first { it.slot == MealSlot.BREAKFAST }.state).isEqualTo(SlotState.LOGGED)
        assertThat(state.meals.first { it.slot == MealSlot.LUNCH }.state).isEqualTo(SlotState.NOW)
        assertThat(state.nextAction).isEqualTo(NextAction.SnapMeal(MealSlot.LUNCH))
        assertThat(state.backupBroken).isTrue() // no folder chosen in this test
        assertThat(state.waterEntries.single().ml).isEqualTo(500)
        // DR-32: 13:00 → afternoon (008: the streak is retired — F44 covers consistency). DR-28: the unread note.
        assertThat(state.greeting).isEqualTo(app.kalil.core.today.DayPart.AFTERNOON)
        assertThat(state.claudeNote)
            .isEqualTo(ClaudeNoteUi("m1", "Protein is on track", "Nice — 24 g by breakfast."))

        // T062: +250 from the sheet, undo it; remove an entry, undo that too.
        suspend fun waitWater(ml: Int) = withContext(Dispatchers.Default) {
            withTimeout(10_000) { vm.state.first { it.waterMl == ml } }
        }
        vm.addWater(250) // FT-06 (P9): the same drink a moment after the 500 ml is logged at once, with Undo
        assertThat(waitWater(750).waterEntries.map { it.ml }).containsExactly(500, 250).inOrder()
        val added = withContext(Dispatchers.Default) { withTimeout(10_000) { undo.flow.first() } }
        assertThat(added).isInstanceOf(app.kalil.food.UndoEvent.WaterLogged::class.java)
        vm.undo(added)
        waitWater(500)
        vm.removeWater(state.waterEntries.single().id)
        waitWater(0)
        val removed = withContext(Dispatchers.Default) {
            withTimeout(10_000) { undo.flow.first { it is app.kalil.food.UndoEvent.WaterDeleted } }
        }
        vm.undo(removed)
        waitWater(500)
        vm.addWater(0) // out of range → ignored, never a crash

        // T074 → 008 FR-E09: a closed day (stored for the weekly update) shows on Today; „פתח מחדש“ reopens it.
        assertThat(state.dayComplete).isFalse()
        app.kalil.data.repo.DayStatusRepository(t.db.dayStatusDao(), t.dayClock)
            .setState("2026-11-07", app.kalil.core.day.DayStateKind.COMPLETE)
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.state.first { it.dayComplete } } }
        assertThat(t.db.dayStatusDao().all().single { it.logicalDay == "2026-11-07" }.markedComplete).isTrue()
        vm.reopenDay()
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.state.first { !it.dayComplete } } }

        // 003 T318 F04_G4: swipe-delete a meal on Today → Undo brings it back.
        vm.deleteEntry("e1")
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.state.first { it.energy.eatenKcal == 0 } } }
        val deleted = withContext(Dispatchers.Default) {
            withTimeout(10_000) { undo.flow.first { it is app.kalil.food.UndoEvent.Deleted } }
        }
        vm.undo(deleted)
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.state.first { it.energy.eatenKcal == 520 } } }

        // 003 T318 F04_U1: ‹ shows yesterday (no "next step" nagging), › comes back; never beyond today.
        vm.previousDay()
        val past = withContext(Dispatchers.Default) {
            withTimeout(10_000) { vm.state.first { it.day == "2026-11-06" } }
        }
        assertThat(past.dayOffset).isEqualTo(1) // days back
        assertThat(past.energy.eatenKcal).isEqualTo(0)
        assertThat(past.nextAction).isEqualTo(NextAction.None)
        vm.nextDay()
        vm.nextDay() // CR-07: past today → tomorrow, a day ahead (planned meals)
        val ahead = withContext(Dispatchers.Default) {
            withTimeout(10_000) { vm.state.first { it.day == "2026-11-08" } }
        }
        assertThat(ahead.dayOffset).isEqualTo(-1)
        assertThat(ahead.nextAction).isEqualTo(NextAction.None)
        vm.toToday()
        val back = withContext(Dispatchers.Default) {
            withTimeout(10_000) { vm.state.first { it.day == "2026-11-07" } }
        }
        assertThat(back.dayOffset).isEqualTo(0)

        // 003 T318 F04_M3: a forgotten meal added to yesterday lands on yesterday, not today.
        food.log(
            FoodSource.MANUAL,
            listOf(app.kalil.data.repo.NewItem("Toast", 60.0, 160.0, 5.0, 25.0, 3.0, ItemOrigin.MANUAL)),
            day = "2026-11-06",
        )
        val all = t.db.foodEntryDao().all()
        assertThat(all.filter { it.logicalDay == "2026-11-06" }.map { it.mealSlot }).containsExactly(MealSlot.OTHER)
    }
}
