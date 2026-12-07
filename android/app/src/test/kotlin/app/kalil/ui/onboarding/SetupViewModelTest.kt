package app.kalil.ui.onboarding

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.Language
import app.kalil.core.model.MealSlot
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Limit
import app.kalil.core.target.Sex
import app.kalil.core.target.TargetCalculator
import app.kalil.data.TestDb
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.repo.ProfileRepository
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

@RunWith(AndroidJUnit4::class)
class SetupViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    @Test
    fun `validation, live target preview and saving the profile`() = runTest {
        val settings =
            SettingsStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    tmp.newFile("s.preferences_pb").also { it.delete() }
                },
            )
        val vm =
            SetupViewModel(
                androidx.lifecycle.SavedStateHandle(),
                t.db,
                ProfileRepository(t.db.profileDao(), t.dayClock),
                WeightRepository(t.db.weightEntryDao(), t.dayClock),
                settings,
                t.dayClock,
            )

        vm.onEvent(SetupEvent.Next)
        assertThat(vm.state.value.step).isEqualTo(0)
        assertThat(
            vm.state.value.errors.keys,
        ).containsExactly(SetupViewModel.BIRTH_YEAR, SetupViewModel.HEIGHT, SetupViewModel.WEIGHT)

        vm.onEvent(SetupEvent.Field(SetupViewModel.BIRTH_YEAR, "1988"))
        vm.onEvent(SetupEvent.Field(SetupViewModel.HEIGHT, "178"))
        vm.onEvent(SetupEvent.Field(SetupViewModel.WEIGHT, "92,0")) // comma decimal accepted
        // 013 FR-C02: the default is SEDENTARY now; this test's numbers are for a LIGHT choice (TargetCalculatorTest).
        vm.onEvent(SetupEvent.ActivityChanged(ActivityLevel.LIGHT))
        vm.onEvent(SetupEvent.Next)
        assertThat(vm.state.value.step).isEqualTo(1)

        vm.onEvent(SetupEvent.Field(SetupViewModel.GOAL, "80"))
        val s = vm.state.value
        assertThat(s.maxPace).isWithin(1e-9).of(0.92)
        assertThat(s.preview!!.targetKcal).isEqualTo(1990) // matches TargetCalculatorTest
        assertThat(s.preview!!.limitedBy).isEqualTo(Limit.PACE)
        assertThat(s.weeksToGoal).isEqualTo(24)
        assertThat(s.goalDate).isEqualTo(java.time.LocalDate.of(2027, 4, 24))

        vm.onEvent(SetupEvent.PaceChanged(5.0)) // slider can't exceed 1%/week
        assertThat(vm.state.value.paceKgPerWeek).isWithin(1e-9).of(0.92)

        vm.onEvent(SetupEvent.Finish(Language.HE))
        // Room writes on its own threads → wait in real time.
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.done.first() } }
        val profile = t.db.profileDao().get()!!
        assertThat(profile.goalWeightKg).isEqualTo(80.0)
        assertThat(profile.language).isEqualTo(Language.HE)
        assertThat(profile.proteinTargetG).isEqualTo(130)
        assertThat(t.db.weightEntryDao().forDay("2026-11-07")!!.kg).isEqualTo(92.0)
        assertThat(t.db.mealWindowDao().all().map { it.mealSlot })
            .containsExactly(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER)
        // SM-F-01: saving the profile is not the end of onboarding — "done" comes after the last step.
        assertThat(settings.current().onboardingDone).isFalse()
    }

    /** Hotfix 1.0.1 regression: the owner's crash — typing the weight one character at a time. */
    @Test
    fun `typing weight and goal character by character never crashes`() = runTest {
        val settings =
            SettingsStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    tmp.newFile("s2.preferences_pb").also { it.delete() }
                },
            )
        val vm =
            SetupViewModel(
                androidx.lifecycle.SavedStateHandle(),
                t.db,
                ProfileRepository(t.db.profileDao(), t.dayClock),
                WeightRepository(t.db.weightEntryDao(), t.dayClock),
                settings,
                t.dayClock,
            )
        vm.onEvent(SetupEvent.Field(SetupViewModel.BIRTH_YEAR, "1988"))
        vm.onEvent(SetupEvent.Field(SetupViewModel.HEIGHT, "178"))
        // Every prefix the keyboard produces, including deleting back to empty.
        for (typed in listOf("", "0", "9", "9.", "92", "92,", "92,5", "92", "9", "", "1", "10", "105", "1", "")) {
            vm.onEvent(SetupEvent.Field(SetupViewModel.WEIGHT, typed))
        }
        vm.onEvent(SetupEvent.Field(SetupViewModel.WEIGHT, "92"))
        assertThat(vm.state.value.maxPace).isWithin(1e-9).of(0.92)
        vm.onEvent(SetupEvent.Next)
        for (typed in listOf("8", "80", "8", "", "0", "1", "100")) {
            vm.onEvent(SetupEvent.Field(SetupViewModel.GOAL, typed))
        }
        vm.onEvent(SetupEvent.Field(SetupViewModel.GOAL, "80"))
        assertThat(vm.state.value.weeksToGoal).isEqualTo(24)
    }

    private fun vm(settingsFile: String, scope: kotlinx.coroutines.CoroutineScope) = SetupViewModel(
        androidx.lifecycle.SavedStateHandle(),
        t.db,
        ProfileRepository(t.db.profileDao(), t.dayClock),
        WeightRepository(t.db.weightEntryDao(), t.dayClock),
        SettingsStore(
            PreferenceDataStoreFactory.create(scope = scope) { tmp.newFile(settingsFile).also { it.delete() } },
        ),
        t.dayClock,
    )

    /** 013 T646 FR-C02: a new profile starts at SEDENTARY and is saved with it when untouched. */
    @Test
    fun `F74_U1 FR-C02 a new profile preselects SEDENTARY and saves it`() = runTest {
        val vm = vm("s3.preferences_pb", backgroundScope)
        assertThat(vm.state.value.activity).isEqualTo(TargetCalculator.DEFAULT_ACTIVITY)
        assertThat(vm.state.value.activity).isEqualTo(ActivityLevel.SEDENTARY)
        vm.onEvent(SetupEvent.Field(SetupViewModel.BIRTH_YEAR, "1988"))
        vm.onEvent(SetupEvent.Field(SetupViewModel.HEIGHT, "178"))
        vm.onEvent(SetupEvent.Field(SetupViewModel.WEIGHT, "92"))
        vm.onEvent(SetupEvent.Next)
        vm.onEvent(SetupEvent.Field(SetupViewModel.GOAL, "80"))
        vm.onEvent(SetupEvent.Finish(Language.EN))
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.done.first() } }
        assertThat(t.db.profileDao().get()!!.activityLevel).isEqualTo(ActivityLevel.SEDENTARY)
    }

    /** 013 A-33 (G13-33): the new default never touches an existing profile — editing a LIGHT profile keeps LIGHT. */
    @Test
    fun `A-33 editing a LIGHT profile keeps LIGHT, also after saving`() = runTest {
        val now = t.clock.millis()
        t.db.profileDao().upsert(
            ProfileEntity(
                createdAt = now,
                updatedAt = now,
                sex = Sex.MALE,
                birthYear = 1988,
                heightCm = 178.0,
                activityLevel = ActivityLevel.LIGHT,
                goalWeightKg = 80.0,
                paceKgPerWeek = 0.5,
                proteinTargetG = 130,
            ),
        )
        WeightRepository(t.db.weightEntryDao(), t.dayClock).logToday(92.0)
        val vm = vm("s4.preferences_pb", backgroundScope)
        vm.editExisting()
        withContext(Dispatchers.Default) {
            withTimeout(10_000) { while (!vm.state.value.editing) kotlinx.coroutines.delay(10) }
        }
        assertThat(vm.state.value.activity).isEqualTo(ActivityLevel.LIGHT)
        vm.onEvent(SetupEvent.Next)
        vm.onEvent(SetupEvent.Finish(Language.EN))
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.done.first() } }
        assertThat(t.db.profileDao().get()!!.activityLevel).isEqualTo(ActivityLevel.LIGHT)
    }
}
