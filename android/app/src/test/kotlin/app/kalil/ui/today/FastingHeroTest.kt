package app.kalil.ui.today

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.FastHistoryItem
import app.kalil.core.habits.FastResult
import app.kalil.core.habits.FastState
import app.kalil.core.model.FastKind
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 004 T445: DR-33 (split fasting hero, editable start/end) and DR-05 (fasting streak, fast history). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class FastingHeroTest {
    @get:Rule val compose = createComposeRule()

    private val history = listOf(
        FastHistoryRow(
            LocalDate.parse("2026-11-08"),
            FastHistoryItem("a", FastKind.PLANNED, 0L, 16 * 60, 16 * 60, FastResult.COMPLETED, false),
        ),
        FastHistoryRow(
            LocalDate.parse("2026-11-07"),
            FastHistoryItem("b", FastKind.EARLY, 0L, 18 * 60, 4 * 60, FastResult.ENDED, false),
        ),
    )

    private fun show(fast: FastActions, streak: Int = 3) = compose.setContent {
        KalilTheme {
            FastingSplitHero(
                FastState.Fasting(opensInMin = 190, fastedMin = 770),
                FastTimesUi("f", 20 * 60, 12 * 60),
                streak,
                history,
                fast,
            ) { Text("820 kcal left") }
        }
    }

    @Test
    fun `DR-33 the hero splits into the fasting timer and the kcal ring, start and end are editable`() {
        var started: Int? = null
        var ended: Int? = null
        show(FastActions(onEditStart = { started = it }, onEditEnd = { ended = it }))
        compose.onNodeWithText("820 kcal left").assertIsDisplayed()
        compose.onNodeWithText("12:50 of 16:00").assertIsDisplayed()
        compose.onNodeWithText("Started 20:00").performClick()
        compose.onNodeWithText("Save").performClick()
        assertThat(started).isEqualTo(20 * 60)
        compose.onNodeWithText("Ends 12:00").performClick()
        compose.onNodeWithText("Save").performClick()
        assertThat(ended).isEqualTo(12 * 60)
    }

    @Test
    fun `DR-33 an impossible edit is explained, kindly`() {
        show(FastActions(editRefused = true))
        compose.onNodeWithText("Pick a time between the start and now.").assertIsDisplayed()
    }

    @Test
    fun `DR-05 the fasting streak shows on the hero and the history lists planned vs actual`() {
        show(FastActions())
        compose.onNodeWithContentDescription("3 completed fasts in a row").assertIsDisplayed()
        compose.onNodeWithText("Your fasts").performClick()
        compose.onNodeWithText("16:00 of 16:00 planned").assertIsDisplayed()
        compose.onNodeWithText("4:00 of 18:00 planned").assertIsDisplayed()
        compose.onNodeWithText("Ended early", substring = true).assertIsDisplayed()
    }

    @Test
    fun `DR-05 no streak yet - no chip`() {
        show(FastActions(), streak = 0)
        val chips = compose.onAllNodes(hasContentDescription("completed fast", substring = true))
        assertThat(chips.fetchSemanticsNodes()).isEmpty()
    }
}
