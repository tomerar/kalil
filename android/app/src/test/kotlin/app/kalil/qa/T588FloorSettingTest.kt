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

/**
 * 010 T588 (FR-L20, A-7, A-8, SC-L5): Settings › My goal shows the stored floor; saving without touching it keeps it
 * (a 1.8.0 profile with 1,500 stays 1,500); −/+ moves it by 50; going under 1,200 asks a second time.
 */
@RunWith(AndroidJUnit4::class)
class T588FloorSettingTest : FlowTest() {
    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun reset() = Dispatchers.resetMain()

    private suspend fun vm(scope: kotlinx.coroutines.CoroutineScope): Pair<SetupViewModel, ProfileRepository> {
        BackupSeed.seed(t.db)
        val profiles = ProfileRepository(t.db.profileDao(), t.dayClock)
        val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock)
        return SetupViewModel(SavedStateHandle(), t.db, profiles, weights, settings(scope), t.dayClock) to profiles
    }

    private suspend fun save(vm: SetupViewModel) {
        vm.onEvent(SetupEvent.Next)
        vm.onEvent(SetupEvent.Finish(Language.EN))
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.done.first() } }
    }

    @Test
    fun `A-8 a 1_8_0 profile with 1500 - My goal shows 1500 and a save keeps 1500`() = runTest {
        val (vm, profiles) = vm(backgroundScope)
        assertThat(profiles.get()!!.calorieFloorKcal).isEqualTo(1500)
        vm.editExisting().join()
        assertThat(vm.state.value.floorKcal).isEqualTo(1500)
        save(vm)
        assertThat(profiles.get()!!.calorieFloorKcal).isEqualTo(1500)
    }

    @Test
    fun `FR-L20 the floor moves by 50 and is saved, under 1200 only after the second warning`() = runTest {
        val (vm, profiles) = vm(backgroundScope)
        vm.editExisting().join()
        vm.onEvent(SetupEvent.FloorChanged(1500 + 50))
        assertThat(vm.state.value.floorKcal).isEqualTo(1550)
        repeat(7) { vm.onEvent(SetupEvent.FloorChanged(vm.state.value.floorKcal!! - 50)) } // down to 1200
        assertThat(vm.state.value.floorKcal).isEqualTo(1200)
        vm.onEvent(SetupEvent.FloorChanged(1150))
        assertThat(vm.state.value.pendingFloor).isEqualTo(1150) // the second warning is open
        assertThat(vm.state.value.floorKcal).isEqualTo(1200)
        vm.onEvent(SetupEvent.FloorConfirmed(false))
        assertThat(vm.state.value.floorKcal).isEqualTo(1200)
        vm.onEvent(SetupEvent.FloorChanged(1150))
        vm.onEvent(SetupEvent.FloorConfirmed(true))
        assertThat(vm.state.value.floorKcal).isEqualTo(1150)
        vm.onEvent(SetupEvent.FloorChanged(900))
        vm.onEvent(SetupEvent.FloorChanged(1000)) // already under 1200: no second dialog each step
        assertThat(vm.state.value.floorKcal).isEqualTo(1000) // never under 1,000
        save(vm)
        assertThat(profiles.get()!!.calorieFloorKcal).isEqualTo(1000)
    }
}
