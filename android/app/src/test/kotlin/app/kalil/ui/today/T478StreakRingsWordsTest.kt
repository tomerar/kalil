package app.kalil.ui.today

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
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
import app.kalil.core.day.WeekCount
import app.kalil.core.habits.FastState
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
 * 005 T478 (US-P5, FR-P06, A-6, A-7, G-06): the header chip says its words and explains itself on tap; the rings get
 * a one-time hint after the first-Today tour. 008 T552 (FR-E61, FR-E63): the chip is consistency, not a streak.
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

    private fun week(logged: Int, of: Int, last: Boolean = false) =
        TodaySamples.lunchtime.consistency.copy(week = WeekCount(logged, of, last))

    private val hint = "Tap the rings for an explanation"

    private fun shows(m: SemanticsMatcher) = compose.eventually {
        compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `F31_G2 F31_E1 F44_G1 008 the consistency chip in words - this week 3 of 3, last week 6-7`() {
        var c by mutableStateOf(week(3, 3))
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime.copy(consistency = c), {}) } }
        compose.onNodeWithText("This week: 3 of 3", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("This week: logged on 3 of 3 days").assertExists()
        c = week(6, 7, last = true) // the week's first day, nothing logged yet (NC-1 (a))
        compose.onNodeWithText("Last week: 6/7", useUnmergedTree = true).assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F31_E1 F44_G1 Hebrew - השבוע 3 מתוך 3, שבוע שעבר 6-7`() {
        var c by mutableStateOf(week(3, 3))
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime.copy(consistency = c), {}) } }
        compose.onNodeWithText("השבוע: 3 מתוך 3", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("השבוע: רשמת ב-3 מתוך 3 ימים").assertExists()
        c = week(6, 7, last = true)
        compose.onNodeWithText("שבוע שעבר: 6/7", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `F31_U1 F44_U1 tapping the chip says what counts - a button for TalkBack, no loss words`() {
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime, {}) } }
        compose.onNodeWithContentDescription("This week", substring = true)
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        compose.onNodeWithText("A day counts when you logged anything", substring = true).assertExists()
        compose.onNodeWithText("rough sizes count too", substring = true).assertExists()
        compose.onNodeWithContentDescription("Week of", substring = true).assertExists() // the 8 bars, one list
        compose.onAllNodesWithText("streak", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test
    fun `F31_I1 the consistency sheet stays open across recreation`() {
        val restore = StateRestorationTester(compose)
        restore.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime, {}) } }
        compose.onNodeWithContentDescription("This week", substring = true).performClick()
        compose.onNodeWithText("A day counts when you logged anything", substring = true).assertExists()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("A day counts when you logged anything", substring = true).assertExists()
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
        compose.onNodeWithText("Today’s rings").assertExists()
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
        compose.onNodeWithText("What the rings say").performClick() // 014 A-4: the hero's control
        compose.onNodeWithText("Got it").performClick()
        compose.eventually { compose.onAllNodesWithText(hint).fetchSemanticsNodes().isEmpty() }
        rig.restart()
        compose.eventually { rig.restarted?.state?.value?.loading == false }
        compose.onNodeWithText(hint).assertDoesNotExist()
    }

    @Test
    fun `F31_M1 F44_E1 no chip with nothing to count, in Sick or Break, or on a day ahead`() {
        var state by mutableStateOf(TodaySamples.lunchtime.copy(consistency = app.kalil.day.ConsistencyUi()))
        compose.setContent { KalilTheme { TodayScreen(state, {}) } }

        fun noChip() = compose.onNodeWithContentDescription("This week", substring = true).assertDoesNotExist()
        noChip()
        state = TodaySamples.lunchtime
        compose.onNodeWithContentDescription("This week", substring = true).assertExists() // the control case
        state = state.copy(lifeMode = app.kalil.core.layout.LifeMode.SICK)
        noChip()
        state = state.copy(lifeMode = app.kalil.core.layout.LifeMode.BREAK)
        noChip()
        state = state.copy(lifeMode = app.kalil.core.layout.LifeMode.NORMAL, dayOffset = -1)
        noChip()
    }

    @Test
    fun `F31_R1 F44_M1 process death with the sheet open and the hint seen - it comes back, no hint`() {
        rigMade = true
        rig.withConsistency = true
        rig.log("Toast", 200.0, app.kalil.core.model.MealSlot.BREAKFAST, "2026-11-06") // yesterday logged
        rig.log("Toast", 200.0, app.kalil.core.model.MealSlot.BREAKFAST) // and today: Sat → 2 of 2? see below
        val restore = StateRestorationTester(compose)
        restore.setContent { rig.Today() }
        shows(hasText(hint))
        compose.onNodeWithText("What the rings say").performClick() // 014 A-4: the hero's control
        compose.onNodeWithText("Got it").performClick() // the hint is seen
        compose.eventually { compose.onAllNodesWithText(hint).fetchSemanticsNodes().isEmpty() }
        // The profile-less rig: the first data day is the first logged day (Fri) → Fri and Sat (today) of 2.
        shows(androidx.compose.ui.test.hasContentDescription("This week: logged on 2 of 2 days"))
        compose.onNodeWithContentDescription("This week", substring = true).performClick()
        compose.onNodeWithText("A day counts when you logged anything", substring = true).assertExists()
        rig.restart() // a new view model on the same data and settings
        restore.emulateSavedInstanceStateRestore() // and the saved UI state
        compose.eventually { rig.restarted?.state?.value?.loading == false }
        shows(androidx.compose.ui.test.hasContentDescription("This week", substring = true))
        compose.onNodeWithText("A day counts when you logged anything", substring = true).assertExists()
        compose.onNodeWithText(hint).assertDoesNotExist()
    }
}
