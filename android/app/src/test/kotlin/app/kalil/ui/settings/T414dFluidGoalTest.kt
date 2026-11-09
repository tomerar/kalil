package app.kalil.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.data.TestDb
import app.kalil.data.repo.ProfileRepository
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** T414d (L7, US-L7): the daily drinks goal in "היום שלי" (My day), with a plain explanation of how drinks count. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T414dFluidGoalTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val profiles = ProfileRepository(t.db.profileDao(), t.dayClock)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    @Test
    fun `T414d L7 the goal steps by 250 ml, saved on the profile, kept between 1 and 5 litres`() = runTest {
        BackupSeed.seed(t.db) // goal 2500 ml
        val vm = FluidGoalViewModel(profiles)
        vm.step(FluidGoalViewModel.STEP_ML).join()
        assertThat(profiles.get()!!.waterGoalMl).isEqualTo(2750)
        repeat(20) { vm.step(-FluidGoalViewModel.STEP_ML).join() }
        assertThat(profiles.get()!!.waterGoalMl).isEqualTo(FluidGoalViewModel.MIN_ML)
        repeat(30) { vm.step(FluidGoalViewModel.STEP_ML).join() }
        assertThat(profiles.get()!!.waterGoalMl).isEqualTo(FluidGoalViewModel.MAX_ML)
    }

    @Test
    fun `T414d before onboarding there is no goal to change`() = runTest {
        val vm = FluidGoalViewModel(profiles)
        vm.step(FluidGoalViewModel.STEP_ML).join()
        assertThat(profiles.get()).isNull()
        assertThat(profiles.observe().first()).isNull()
    }

    @Test
    fun `F26_U1 T414d on screen - the goal, the steps for TalkBack and how drinks count`() {
        compose.setContent {
            var goal by remember { mutableIntStateOf(FluidGoalViewModel.MAX_ML - FluidGoalViewModel.STEP_ML) }
            KalilTheme { FluidGoalContent(goal) { goal = FluidGoalViewModel.clamp(goal + it) } }
        }
        compose.onNodeWithText("4,750 ml a day").assertExists()
        compose.onNodeWithText("every drink counts in full", substring = true).assertExists()
        compose.onNodeWithText("also added to your food", substring = true).assertExists()
        compose.onNodeWithContentDescription("Raise the goal by 250 ml").performClick()
        compose.onNodeWithText("5,000 ml a day").assertExists()
        compose.onNodeWithContentDescription("Raise the goal by 250 ml").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Lower the goal by 250 ml").assertIsEnabled()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F26_U1 T414d Hebrew RTL at 200 percent font - the explanation and both steps stay reachable`() {
        compose.setContent {
            KalilTheme { Column(Modifier.verticalScroll(rememberScrollState())) { FluidGoalContent(2500) {} } }
        }
        compose.onNodeWithText("יעד שתייה יומי").assertExists()
        compose.onNodeWithText("כל משקה נספר במלואו", substring = true).performScrollTo()
        compose.onNodeWithContentDescription("העלה את היעד", substring = true).performScrollTo()
            .assertIsEnabled()
        compose.onNodeWithContentDescription("הורד את היעד", substring = true).performScrollTo()
            .assertIsEnabled()
    }
}
