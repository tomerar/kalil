package app.kalil.qa

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.model.Language
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.ui.onboarding.SetupEvent
import app.kalil.ui.onboarding.SetupUiState
import app.kalil.ui.onboarding.SetupViewModel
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

/** 010 T589 (FR-L21, K-8, NC-3): a goal under BMI 18.5 asks once more; never silent, never blocked; the age note. */
@RunWith(AndroidJUnit4::class)
class T589GoalWarningTest : FlowTest() {
    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun reset() = Dispatchers.resetMain()

    private fun typeGoal(vm: SetupViewModel, goal: String) {
        vm.onEvent(SetupEvent.Field("goal", ""))
        goal.forEach { c -> vm.onEvent(SetupEvent.Field("goal", vm.state.value.goalWeightKg + c)) }
    }

    @Test
    fun `F57_B1 a goal under BMI 18_5 - the dialog, change it writes nothing, keep it saves`() = runTest {
        BackupSeed.seed(t.db)
        val profiles = ProfileRepository(t.db.profileDao(), t.dayClock)
        val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock)
        val vm = SetupViewModel(SavedStateHandle(), t.db, profiles, weights, settings(backgroundScope), t.dayClock)
        vm.editExisting().join()
        val height = vm.state.value.heightCm.toDouble()
        val low = ((18.0 * (height / 100) * (height / 100)).toInt()).toString() // BMI ≈ 18
        vm.onEvent(SetupEvent.Next)
        typeGoal(vm, low)
        vm.onEvent(SetupEvent.Finish(Language.EN))
        assertThat(vm.state.value.lowGoalAsk).isTrue()
        vm.onEvent(SetupEvent.LowGoalConfirmed(false, Language.EN))
        assertThat(vm.state.value.lowGoalAsk).isFalse()
        assertThat(profiles.get()!!.goalWeightKg).isNotEqualTo(low.toDouble())
        vm.onEvent(SetupEvent.Finish(Language.EN))
        assertThat(vm.state.value.lowGoalAsk).isTrue() // asked again — never silent
        vm.onEvent(SetupEvent.LowGoalConfirmed(true, Language.EN))
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.done.first() } }
        assertThat(profiles.get()!!.goalWeightKg).isEqualTo(low.toDouble())
    }

    @Test
    fun `F57_B1 NC-3 under 18 - the kind note`() {
        assertThat(SetupUiState(birthYear = "2010").minor(2026)).isTrue()
        assertThat(SetupUiState(birthYear = "2008").minor(2026)).isFalse()
        assertThat(SetupUiState(birthYear = "").minor(2026)).isFalse()
    }
}
