package app.kalil.ui.movement

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.Adherence
import app.kalil.core.habits.DayMovement
import app.kalil.movement.MovementSummary
import app.kalil.ui.theme.KalilTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

private val today = LocalDate.of(2026, 11, 7)
private val summary = MovementSummary(Adherence(1, 3), 0, null, false, 0, null)

private fun days(steps: (Int) -> Int?, micro: (Int) -> Int) =
    (29 downTo 0).map { DayMovement(today.minusDays(it.toLong()), steps(it), micro(it)) }

private fun SemanticsNodeInteraction.assertDescribedAs(text: String) = assert(
    SemanticsMatcher("description contains $text") { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { text in it } == true
    },
)

/** DR-B03: Progress › Workouts shows steps and quick exercises per day, or says in words why not. */
@RunWith(AndroidJUnit4::class)
class MovementHistoryCardTest {
    @get:Rule val compose = createComposeRule()

    private fun ui(stepsOn: Boolean, history: List<DayMovement>) =
        MovementUi(summary = summary, stepsOn = stepsOn, stepGoal = 8000, history = history)

    @Test
    fun `DR-B03 empty - steps off and no quick exercises are explained in words`() {
        compose.setContent { KalilTheme { WorkoutsCard(ui(stepsOn = false, history = days({ null }, { 0 }))) } }
        compose.onNodeWithText("Steps per day").assertExists()
        compose.onNodeWithText("Steps show here", substring = true).assertExists()
        compose.onNodeWithText("No quick exercises done in these days yet", substring = true).assertExists()
        compose.onNodeWithTag(TAG_STEPS).assertDoesNotExist()
        compose.onNodeWithTag(TAG_MICRO).assertDoesNotExist()
    }

    @Test
    fun `DR-B03 steps on but none counted yet says so`() {
        compose.setContent { KalilTheme { WorkoutsCard(ui(stepsOn = true, history = days({ null }, { 0 }))) } }
        compose.onNodeWithText("No steps counted in these days yet", substring = true).assertExists()
    }

    @Test
    fun `DR-B03 charts for 7 days, 30 days on tap, each described for TalkBack`() {
        val history = days({ 5000 + it * 100 }, { if (it < 2) 2 else 0 })
        compose.setContent { KalilTheme { WorkoutsCard(ui(stepsOn = true, history = history)) } }
        // Last 7 days: 5,600…5,000 → 5,300 a day on average; 4 quick exercises.
        compose.onNodeWithTag(TAG_STEPS).assertDescribedAs("last 7 days: 5,300 a day")
        compose.onNodeWithTag(TAG_MICRO).assertDescribedAs("last 7 days: 4 done")
        compose.onNodeWithText("30 days").performClick()
        compose.onNodeWithTag(TAG_STEPS).assertDescribedAs("last 30 days: 6,450 a day")
        compose.onNodeWithTag(TAG_MICRO).assertDescribedAs("last 30 days: 4 done")
    }
}

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "iw")
class MovementHistoryCardHebrewTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `DR-B03 Hebrew - titles and empty states in Hebrew`() {
        compose.setContent {
            KalilTheme { WorkoutsCard(MovementUi(summary = summary, history = days({ null }, { 0 }))) }
        }
        compose.onNodeWithText("צעדים ביום").assertExists()
        compose.onNodeWithText("עוד לא עשית תרגילים קצרים", substring = true).assertExists()
    }
}
