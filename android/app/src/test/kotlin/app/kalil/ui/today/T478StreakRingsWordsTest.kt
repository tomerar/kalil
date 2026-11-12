package app.kalil.ui.today

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.FastState
import app.kalil.core.today.Streak
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 005 T478 (US-P5, FR-P06, A-6, A-7, G-06): the streak chip says its unit and explains the freeze on tap; the rings get
 * a one-time hint after the first-Today tour.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T478StreakRingsWordsTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private var rigMade = false

    @After fun close() {
        if (rigMade) rig.close()
    }

    private fun today(streak: Streak) = compose.setContent {
        KalilTheme { TodayScreen(TodaySamples.lunchtime.copy(streak = streak), {}) }
    }

    private val hint = "Tap the rings for an explanation"

    private fun shows(m: SemanticsMatcher) = compose.eventually {
        compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `F31_G2 F31_E1 the chip shows its unit - 12 days, 1 day`() {
        var streak by mutableStateOf(Streak(12, freezeAvailable = true))
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime.copy(streak = streak), {}) } }
        compose.onNodeWithText("12 days", useUnmergedTree = true).assertExists() // drawn; TalkBack reads the sentence
        streak = Streak(1, freezeAvailable = false)
        compose.onNodeWithText("1 day", useUnmergedTree = true).assertExists() // drawn; TalkBack reads the sentence
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F31_E1 Hebrew plurals - one day, two days, 12 days`() {
        var streak by mutableStateOf(Streak(1, freezeAvailable = false))
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime.copy(streak = streak), {}) } }
        compose.onNodeWithText("יום אחד", useUnmergedTree = true).assertExists() // drawn; TalkBack reads the sentence
        streak = Streak(2, freezeAvailable = false)
        compose.onNodeWithText("יומיים", useUnmergedTree = true).assertExists() // drawn; TalkBack reads the sentence
        streak = Streak(12, freezeAvailable = true)
        compose.onNodeWithText("12 ימים", useUnmergedTree = true).assertExists() // drawn; TalkBack reads the sentence
    }

    @Test
    fun `F31_U1 tapping the Today chip explains the freeze rule - a button for TalkBack`() {
        today(Streak(12, freezeAvailable = true))
        compose.onNodeWithContentDescription("12-day streak", substring = true)
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        compose.onNodeWithText("One day a week without logging", substring = true).assertExists()
        compose.onNodeWithText("snowflake", substring = true).assertExists() // the freeze is still unused
    }

    @Test
    fun `F31_I1 the freeze explanation stays open across recreation`() {
        val restore = StateRestorationTester(compose)
        restore.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime, {}) } }
        compose.onNodeWithContentDescription("12-day streak", substring = true).performClick()
        compose.onNodeWithText("One day a week without logging", substring = true).assertExists()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("One day a week without logging", substring = true).assertExists()
    }

    @Test
    fun `F31_M1 the fasting chip keeps a fasts unit and is not a button`() {
        compose.setContent {
            KalilTheme {
                FastingSplitHero(
                    FastState.Fasting(opensInMin = 190, fastedMin = 770),
                    FastTimesUi("f", 20 * 60, 12 * 60),
                    3,
                    emptyList(),
                    FastActions(),
                ) { Text("820 kcal left") }
            }
        }
        compose.onNodeWithText("3 fasts", useUnmergedTree = true).assertExists() // drawn; TalkBack reads the sentence
        compose.onNodeWithContentDescription("3 completed fasts in a row").assertHasNoClickAction()
    }

    @Test
    fun `F31_U1 F31_R1 fresh install - the tour first, then the rings hint once, never again after a restart`() {
        rigMade = true
        runBlocking { rig.settings.setCoachMark(0) }
        compose.setContent { rig.Today() }
        shows(hasText("The ring shows how much", substring = true))
        compose.onNodeWithText(hint).assertDoesNotExist()
        runBlocking { repeat(3) { rig.settings.advanceCoachMark() } } // Next, Next, Got it
        shows(hasText(hint))
        assertThat(compose.onAllNodesWithText(hint).fetchSemanticsNodes()).hasSize(1)
        compose.onNodeWithText(hint).performClick() // the hint opens the legend and is seen
        compose.onNodeWithText("Today's three rings").assertExists()
        compose.onNodeWithText("Got it").performClick()
        compose.eventually { compose.onAllNodesWithText(hint).fetchSemanticsNodes().isEmpty() }
        rig.restart()
        compose.eventually { rig.restarted?.state?.value?.loading == false }
        compose.onNodeWithText(hint).assertDoesNotExist()
    }

    @Test
    fun `F31_R1 existing install - the hint once, a tap on the rings sets it, never again after a restart`() {
        rigMade = true
        compose.setContent { rig.Today() }
        shows(hasText(hint))
        compose.onNodeWithContentDescription("Daily rings", substring = true).performClick()
        compose.onNodeWithText("Got it").performClick()
        compose.eventually { compose.onAllNodesWithText(hint).fetchSemanticsNodes().isEmpty() }
        rig.restart()
        compose.eventually { rig.restarted?.state?.value?.loading == false }
        compose.onNodeWithText(hint).assertDoesNotExist()
    }

    @Test
    fun `F31_M1 no chip at streak 0, in Sick or Break, or on a day ahead - the rules are unchanged`() {
        var state by mutableStateOf(TodaySamples.lunchtime.copy(streak = Streak(0, freezeAvailable = true)))
        compose.setContent { KalilTheme { TodayScreen(state, {}) } }
        fun noChip() = compose.onNodeWithContentDescription("streak", substring = true).assertDoesNotExist()
        noChip()
        state = TodaySamples.lunchtime.copy(streak = Streak(12, freezeAvailable = true))
        compose.onNodeWithContentDescription("12-day streak", substring = true).assertExists() // the control case
        state = state.copy(lifeMode = app.kalil.core.layout.LifeMode.SICK)
        noChip()
        state = state.copy(lifeMode = app.kalil.core.layout.LifeMode.BREAK)
        noChip()
        state = state.copy(lifeMode = app.kalil.core.layout.LifeMode.NORMAL, dayOffset = -1)
        noChip()
    }

    @Test
    fun `F31_R1 process death with the freeze explanation open and the hint seen - the explanation and the chip come back, no hint`() {
        rigMade = true
        rig.log("Toast", 200.0, app.kalil.core.model.MealSlot.BREAKFAST) // one logged day = a 1-day streak
        val restore = StateRestorationTester(compose)
        restore.setContent { rig.Today() }
        shows(hasText(hint))
        compose.onNodeWithContentDescription("Daily rings", substring = true).performClick()
        compose.onNodeWithText("Got it").performClick() // the hint is seen
        compose.eventually { compose.onAllNodesWithText(hint).fetchSemanticsNodes().isEmpty() }
        shows(androidx.compose.ui.test.hasContentDescription("1-day streak", substring = true))
        compose.onNodeWithContentDescription("1-day streak", substring = true).performClick()
        compose.onNodeWithText("One day a week without logging", substring = true).assertExists()
        rig.restart() // a new view model on the same data and settings
        restore.emulateSavedInstanceStateRestore() // and the saved UI state
        compose.eventually { rig.restarted?.state?.value?.loading == false }
        // BUG-032: the explanation comes back too (it closed when the chip was composed only after the data loaded).
        shows(androidx.compose.ui.test.hasContentDescription("1-day streak", substring = true))
        compose.onNodeWithText("One day a week without logging", substring = true).assertExists()
        compose.onNodeWithText(hint).assertDoesNotExist()
    }
}
