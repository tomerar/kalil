package app.kalil.ui.today

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.day.DayStateKind
import app.kalil.core.model.MealSlot
import app.kalil.core.today.SlotState
import app.kalil.core.today.TodayRules
import app.kalil.ui.components.MIN_WORDS_SHARE
import app.kalil.ui.components.WORDS_TAG
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.roundToInt

/**
 * Acceptance O-1 (owner 2026-12-08, S2; BUG-173): Today on an earlier closed day with four meals — the Food part's
 * per-meal line beside „היום סגור ✓ · פתח מחדש“ and the past-day card beside „הוסף ארוחה ליום הזה“ wrapped one word
 * per line. At 100 % font, 360 dp and 411 dp, he and en: every words slot keeps ≥ 60 % of its card's inner width and
 * no line of those words holds a single word.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class O1WordsBesideButtonTest {
    @get:Rule val compose = createComposeRule()

    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun `O-1 BUG-173 an earlier closed day at 360 dp - en - the words keep 60 percent and two words a line`() =
        check(hebrew = false)

    @Test
    @Config(qualifiers = "iw-w360dp-h800dp-xxhdpi")
    fun `O-1 BUG-173 an earlier closed day at 360 dp - he - the words keep 60 percent and two words a line`() =
        check(hebrew = true)

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `O-1 BUG-173 an earlier closed day at 411 dp - en - the words keep 60 percent and two words a line`() =
        check(hebrew = false)

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `O-1 BUG-173 an earlier closed day at 411 dp - he - the words keep 60 percent and two words a line`() =
        check(hebrew = true)

    private class Probe(val text: String, val style: TextStyle)

    private fun check(hebrew: Boolean) {
        RuntimeEnvironment.setFontScale(1f)
        val state = closedPastDay
        var hero = emptyList<Probe>()
        var spoken = ""
        var past = ""
        var density: Density? = null
        var direction = LayoutDirection.Ltr
        compose.setContent {
            KalilTheme {
                val summary = foodSummary(state)
                spoken = stringResource(R.string.a11y_area_card, stringResource(R.string.area_food), summary)
                past = stringResource(R.string.past_day_text)
                val e = state.energy
                val eaten = stringResource(
                    R.string.hero_eaten,
                    ltr(formatNumber(e.eatenKcal)),
                    ltr(formatNumber(e.targetKcal)),
                )
                hero = listOf(
                    Probe(eaten, MaterialTheme.typography.titleMedium),
                    Probe(summary, MaterialTheme.typography.bodyMedium),
                )
                density = LocalDensity.current
                direction = LocalLayoutDirection.current
                TodayScreen(state, {})
            }
        }
        compose.waitForIdle()
        assertThat(direction).isEqualTo(if (hebrew) LayoutDirection.Rtl else LayoutDirection.Ltr)

        // Every words slot on screen (the Food part, the past-day card, the area cards) keeps ≥ 60 % of its row.
        val slots = compose.onAllNodes(hasTestTag(WORDS_TAG), useUnmergedTree = true).fetchSemanticsNodes()
        assertThat(slots).isNotEmpty()
        for (slot in slots) {
            val row = slot.parent!!.boundsInRoot
            assertThat(slot.boundsInRoot.width).isAtLeast(row.width * MIN_WORDS_SHARE - 1f)
        }

        // The Food part (its words are one cleared node: measure its strings at the width they got).
        val heroWords = compose.onNode(
            hasTestTag(WORDS_TAG) and hasAnyDescendant(hasDescription(spoken)),
            useUnmergedTree = true,
        ).fetchSemanticsNode()
        val heroRow = heroWords.parent!!.boundsInRoot
        assertThat(heroWords.boundsInRoot.width).isAtLeast(heroRow.width * MIN_WORDS_SHARE - 1f)
        val measurer = TextMeasurer(createFontFamilyResolver(ctx), density!!, direction)
        val width = heroWords.boundsInRoot.width.roundToInt()
        for (p in hero) {
            assertNoLoneWord(measurer.measure(p.text, p.style, constraints = Constraints(maxWidth = width)), p.text)
        }

        // The past-day card: its words are real text nodes.
        val pastWords = compose.onNode(
            hasTestTag(WORDS_TAG) and hasAnyDescendant(hasText(past)),
            useUnmergedTree = true,
        ).fetchSemanticsNode()
        val pastRow = pastWords.parent!!.boundsInRoot
        assertThat(pastWords.boundsInRoot.width).isAtLeast(pastRow.width * MIN_WORDS_SHARE - 1f)
        val out = mutableListOf<TextLayoutResult>()
        compose.onNode(hasText(past), useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(out)
        assertNoLoneWord(out.single(), past)
    }

    private fun hasDescription(value: String) = SemanticsMatcher("contentDescription = $value") { n ->
        n.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.contains(value)
    }

    private fun assertNoLoneWord(layout: TextLayoutResult, text: String) {
        val words = Regex("[\\p{L}\\p{N}][\\p{L}\\p{N},.'’״׳-]*")
        for (line in 0 until layout.lineCount) {
            val piece = text.substring(layout.getLineStart(line), layout.getLineEnd(line))
            assertWithLine(words.findAll(piece).count() >= 2 || layout.lineCount == 1, "„$piece“ in „$text“")
        }
    }

    private fun assertWithLine(ok: Boolean, what: String) =
        com.google.common.truth.Truth.assertWithMessage("a line holds a single word: $what").that(ok).isTrue()

    companion object {
        /** An earlier day (‹ once), closed, four meals logged. */
        val closedPastDay = TodaySamples.lunchtime.copy(
            dayOffset = 1,
            dayState = DayStateKind.COMPLETE,
            energy = TodayRules.energy(1950, 1990),
            meals = listOf(
                MealSectionUi(MealSlot.BREAKFAST, 480, 570, SlotState.LOGGED, 550, emptyList()),
                MealSectionUi(MealSlot.LUNCH, 750, 840, SlotState.LOGGED, 620, emptyList()),
                MealSectionUi(MealSlot.SNACK, 990, 1050, SlotState.LOGGED, 180, emptyList()),
                MealSectionUi(MealSlot.DINNER, 1140, 1230, SlotState.LOGGED, 640, emptyList()),
            ),
        )
    }
}
