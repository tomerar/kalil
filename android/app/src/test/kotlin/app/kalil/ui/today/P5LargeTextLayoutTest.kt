package app.kalil.ui.today

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Phase 5 review (P5-01…P5-03): at 200 % text, words keep whole lines instead of breaking mid-word. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
class P5LargeTextLayoutTest {
    @get:Rule val compose = createComposeRule()

    private fun SemanticsNodeInteraction.lines(): Int {
        val out = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(out)
        return out.single().lineCount
    }

    @Test
    fun `BUG-079 P5-01 home's greeting keeps one line at 200 percent`() {
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime, {}) } }
        // Beside ‹ › rings ⚙ avatar it took three lines: „Good / afternoo / n“.
        assertThat(compose.onNodeWithText("Good afternoon").lines()).isEqualTo(1)
    }

    @Test
    fun `BUG-080 P5-02 an area card's text keeps the card's width at 200 percent, the pill goes under it`() {
        compose.setContent {
            KalilTheme { TodayScreen(TodaySamples.lunchtime, {}, movement = app.kalil.screenshot.MovementSamples.week) }
        }
        val root = compose.onRoot().getUnclippedBoundsInRoot()
        val movement = androidx.compose.ui.test.SemanticsMatcher("Movement card text") { n ->
            n.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { emptyList() }
                .any { it.startsWith("Movement, ") }
        }
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(movement)
        val text = compose.onNode(movement, useUnmergedTree = true).getUnclippedBoundsInRoot()
        // Beside a one-line pill the title was squeezed to „Movem/ent“; under 200 % the text takes the card's width.
        assertThat((text.right - text.left).value).isGreaterThan((root.right - root.left).value * 0.75f)
    }

    @Test
    fun `BUG-081 P5-03 Food's rows keep their words at 200 percent - the name and the not-logged line`() {
        // 014 A-34 (T673): the open lunch is the timeline's now card (no not-logged line) — the line lives on a missed
        // meal, so lunch is a missed one here; the check is the same.
        val missedLunch = TodaySamples.lunchtime.copy(
            meals = TodaySamples.lunchtime.meals.map {
                val lunch = it.slot == app.kalil.core.model.MealSlot.LUNCH
                if (lunch) it.copy(state = app.kalil.core.today.SlotState.MISSED) else it
            },
        )
        compose.setContent { KalilTheme { app.kalil.ui.food.FoodDayScreen(missedLunch) } }
        // Beside the icon tile and the kcal column the name took four lines („Shakshuk/a + 2/slices/bread“).
        assertThat(compose.onNodeWithText("Shakshuka + 2 slices bread", useUnmergedTree = true).lines()).isAtMost(2)
        // Beside its button the not-logged line took a word or two per line.
        val missed = compose.onNodeWithText("Not logged", substring = true, useUnmergedTree = true)
        assertThat(missed.lines()).isAtMost(2)
    }

    @Test
    fun `BUG-083 P5-05 the calendar legend wraps whole words at 200 percent`() {
        val today = java.time.LocalDate.of(2026, 11, 7)
        compose.setContent {
            KalilTheme {
                app.kalil.ui.food.MonthCalendar(
                    month = java.time.YearMonth.of(2026, 11),
                    marks = emptyMap(),
                    today = today,
                    oldest = today.minusYears(1),
                    shown = today,
                    onMonth = {},
                    onOpen = {},
                )
            }
        }
        // In one Row with „Complete day“ and „Some logging“, „Planned“ got a letter per line.
        assertThat(compose.onNodeWithText("Planned").lines()).isEqualTo(1)
    }
}
