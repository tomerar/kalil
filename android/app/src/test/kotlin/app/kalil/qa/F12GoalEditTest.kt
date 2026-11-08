package app.kalil.qa

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.model.Language
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.ui.onboarding.SetupEvent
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

/** 003 T323 re-audit A-02: Settings › My goal — fix a typo or set a new goal without reinstalling. */
@RunWith(AndroidJUnit4::class)
class F12GoalEditTest : FlowTest() {
    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun reset() = Dispatchers.resetMain()

    @Test
    fun `F12_U4 My goal opens filled in, saving changes only what he changed - no extra weigh-in`() = runTest {
        BackupSeed.seed(t.db)
        val profiles = ProfileRepository(t.db.profileDao(), t.dayClock)
        val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock)
        val before = profiles.get()!!
        val weighIns = t.db.weightEntryDao().all().size
        val vm = SetupViewModel(SavedStateHandle(), t.db, profiles, weights, settings(backgroundScope), t.dayClock)

        vm.editExisting().join()
        val s = vm.state.value
        assertThat(s.editing).isTrue()
        assertThat(s.goalWeightKg).isNotEmpty()
        assertThat(s.heightCm).isEqualTo(
            before.heightCm.let {
                if (it % 1.0 ==
                    0.0
                ) {
                    it.toLong().toString()
                } else {
                    it.toString()
                }
            },
        )

        vm.onEvent(SetupEvent.Next)
        // A new goal, typed one character at a time like a real keyboard.
        vm.onEvent(SetupEvent.Field("goal", ""))
        "78".forEach { c -> vm.onEvent(SetupEvent.Field("goal", vm.state.value.goalWeightKg + c)) }
        vm.onEvent(SetupEvent.Finish(Language.EN))
        assertThat(vm.state.value.errors).isEmpty()
        assertThat(vm.state.value.weightKg).isNotEmpty()
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.done.first { it } } }

        val after = profiles.get()!!
        assertThat(after.goalWeightKg).isEqualTo(78.0)
        assertThat(after.language).isEqualTo(before.language) // everything else kept
        assertThat(after.waterGoalMl).isEqualTo(before.waterGoalMl)
        assertThat(after.createdAt).isEqualTo(before.createdAt)
        assertThat(t.db.weightEntryDao().all().size).isEqualTo(weighIns) // same weight → no new weigh-in
    }
}
