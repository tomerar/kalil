package app.kalil.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.FastState
import app.kalil.core.layout.LifeMode
import app.kalil.ui.SpatialFrames
import app.kalil.ui.components.RingCountKey
import app.kalil.ui.components.RingFillKey
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.abs

/**
 * 014 T666 (FR-V20, A-2, A-3, A-4): the ring cluster — calories + protein only, the over-lap in the same accent, the
 * count and fill that never overshoot, the Food part and the hero's top row (week chip, „What the rings say“) in every
 * hero variant, the medication line and chips inside the card, the TalkBack sentences and 200 %.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T666RingClusterTest {
    @get:Rule val compose = createComposeRule()

    @After fun font() = RuntimeEnvironment.setFontScale(1f)

    private val lunch = TodaySamples.lunchtime
    private val fasting = lunch.copy(fasting = FastState.Fasting(opensInMin = 120, fastedMin = 840))
    private val kitchenClosed = lunch.copy(fasting = FastState.KitchenClosed(opensInMin = 300))
    private val sick = lunch.copy(lifeMode = LifeMode.SICK)

    private var shown by mutableStateOf(TodaySamples.lunchtime)
    private var started = false

    /** One composition per test (the rule allows one `setContent`); later calls swap the state. */
    private fun show(state: TodayUiState, reduce: Boolean = false, med: MedHero? = null) {
        shown = state
        if (!started) {
            started = true
            compose.setContent {
                CompositionLocalProvider(LocalReduceMotion provides reduce, LocalMedHero provides med) {
                    KalilTheme { TodayScreen(shown, {}) }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun count(m: SemanticsMatcher) = compose.onAllNodes(m).fetchSemanticsNodes().size

    @Test fun `A-3 F78_G1 calories and protein only - no carbs or fat ring, the protein ring needs a target`() {
        show(lunch)
        compose.onNodeWithContentDescription("820 kilocalories left of 1,950").assertExists()
        compose.onNodeWithContentDescription("Protein 85 of 140 grams").assertExists()
        listOf("Carbs", "Fat", "carbs", "fat").forEach {
            assertWithMessage(it).that(count(hasText(it, substring = true))).isEqualTo(0)
            assertWithMessage(it).that(count(hasContentDescription(it, substring = true))).isEqualTo(0)
        }
        show(lunch.copy(proteinTargetG = 0))
        assertThat(count(hasContentDescription("Protein", substring = true))).isEqualTo(0)
        compose.onNodeWithContentDescription("820 kilocalories left of 1,950").assertExists()
    }

    @Test fun `F78_E1 FR-V20 over target - the over sentence, no minus, a full ring and a second lap`() {
        show(lunch.copy(energy = app.kalil.core.today.TodayRules.energy(1950, 2070)))
        compose.onNodeWithContentDescription("120 kilocalories over the target of 1,950").assertExists()
        val ring = compose.onNode(SemanticsMatcher.keyIsDefined(RingFillKey)).fetchSemanticsNode().config
        assertThat(ring[RingCountKey]).isEqualTo(120f) // the over amount, never −120
        assertThat(ring[RingFillKey]).isGreaterThan(1f) // the over-lap is drawn (KalilRing: same accent at 40 %)
        assertThat(count(hasText("−", substring = true))).isEqualTo(0)
    }

    @Test fun `F84_G2 FR-V03 the fill and the count rise from 0 on open and never pass the value`() {
        compose.mainClock.autoAdvance = false
        show(lunch)
        val fills = mutableListOf<Float>()
        val counts = mutableListOf<Float>()
        repeat(FRAMES) {
            compose.mainClock.advanceTimeByFrame()
            val c = compose.onNode(SemanticsMatcher.keyIsDefined(RingFillKey)).fetchSemanticsNode().config
            fills += c[RingFillKey]
            counts += c[RingCountKey]
        }
        val target = 1130f / 1950f
        assertThat(fills.first()).isLessThan(target)
        assertThat(counts.first()).isLessThan(820f)
        assertThat(fills.zipWithNext().all { (a, b) -> b >= a - EPS }).isTrue()
        assertThat(counts.zipWithNext().all { (a, b) -> b >= a - EPS }).isTrue()
        assertThat(fills.max()).isAtMost(target + EPS)
        assertThat(counts.max()).isAtMost(820f)
        assertThat(fills.last()).isWithin(EPS).of(target)
        assertThat(counts.last()).isEqualTo(820f)
    }

    @Test fun `F84_G1 SC-V3 reduce motion - the ring and its number snap, nothing spatial moves`() {
        val frames = SpatialFrames(compose)
        var state by mutableStateOf(lunch)
        frames.show { TodayScreen(state, {}) }
        val c = compose.onNode(SemanticsMatcher.keyIsDefined(RingFillKey)).fetchSemanticsNode().config
        assertThat(c[RingFillKey]).isWithin(EPS).of(1130f / 1950f)
        assertThat(c[RingCountKey]).isEqualTo(820f)
        // BUG-194: a log changes the value — the ring and its number land on it in the next frame, nothing moves.
        frames.assertNoSpatialFrames { state = lunch.copy(energy = app.kalil.core.today.TodayRules.energy(1950, 1500)) }
        // Another log: frame by frame the ring shows only the old value or the new one — never a value in between.
        compose.runOnUiThread { state = lunch.copy(energy = app.kalil.core.today.TodayRules.energy(1950, 1700)) }
        val seen = List(FRAMES) {
            compose.mainClock.advanceTimeByFrame()
            val r = compose.onNode(SemanticsMatcher.keyIsDefined(RingFillKey)).fetchSemanticsNode().config
            r[RingFillKey] to r[RingCountKey]
        }
        val (oldFill, newFill) = 1500f / 1950f to 1700f / 1950f
        seen.forEach { (fill, count) ->
            assertWithMessage("fill $fill").that(abs(fill - oldFill) < EPS || abs(fill - newFill) < EPS).isTrue()
            assertWithMessage("count $count").that(count).isAnyOf(450f, 250f)
        }
        assertThat(seen.last().first).isWithin(EPS).of(newFill)
        assertThat(seen.last().second).isEqualTo(250f)
    }

    @Test fun `A-2 F78_E2 F84_G3 the Food part in every hero variant - Opens Food and Add food at one tap`() {
        var food = 0
        var add = 0
        compose.setContent {
            KalilTheme { TodayScreen(shown, {}, onOpenFood = { food++ }, onCapture = { _, _ -> add++ }) }
        }
        listOf(lunch, fasting, kitchenClosed, sick).forEach { s ->
            shown = s
            compose.waitForIdle()
            compose.onNodeWithContentDescription("Food, Breakfast 520. Opens Food").performClick()
            compose.onNodeWithContentDescription("Add food").performClick()
            assertWithMessage("${s.fasting} ${s.lifeMode}").that(food to add).isEqualTo(1 to 1)
            food = 0
            add = 0
        }
        // Sick: the life mode's number rule — what he ate, no target.
        compose.onNodeWithText("1,130 eaten", useUnmergedTree = true).assertExists()
    }

    @Test fun `A-2 F84_G3 a closed day - Day closed and Reopen in the Food part of every variant`() {
        val closed = app.kalil.core.day.DayStateKind.COMPLETE
        var reopened = 0
        compose.setContent { KalilTheme { TodayScreen(shown, {}, onReopenDay = { reopened++ }) } }
        listOf(lunch, fasting, kitchenClosed, sick).forEach { s ->
            shown = s.copy(dayState = closed)
            compose.waitForIdle()
            compose.onNodeWithText("Day closed ✓ · Reopen").performClick()
            assertWithMessage("${s.fasting} ${s.lifeMode}").that(reopened).isEqualTo(1)
            reopened = 0
        }
    }

    @Test fun `A-4 F78_G5 F84_G3 the week chip in the ring and fasting heroes, the legend one tap in every variant`() {
        listOf(lunch, fasting, kitchenClosed, sick).forEach { s ->
            show(s)
            val chip = count(hasContentDescription("This week: logged on 3 of 3 days"))
            // 1.9.3 conditions: today only, not while targets rest (Sick/Break).
            assertWithMessage("week chip ${s.lifeMode}").that(chip).isEqualTo(if (s == sick) 0 else 1)
            compose.onNode(hasClickAction() and hasText("What the rings say")).performClick()
            compose.onNodeWithText("Today’s rings").assertExists()
            compose.onNodeWithText("Got it").performClick()
        }
    }

    @Test fun `A-4 the legend explains the cluster - calories, the over-lap and protein against its target`() {
        show(lunch)
        compose.onNodeWithText("What the rings say").performClick()
        compose.onNodeWithText("The big ring: food eaten of today’s target, 57%").assertExists()
        compose.onNodeWithText("Past the target it goes on in a second, lighter lap of the same colour.").assertExists()
        compose.onNodeWithText("The small ring: protein of your target, 60%").assertExists()
    }

    @Test fun `FR-V20 the medication protein line and chips sit inside the hero card, above the Food part`() {
        val gap = app.kalil.core.med.ProteinGapResult(
            45,
            listOf(app.kalil.core.med.ProteinFood("y", "Yogurt", 20.0, 150.0, 4, false, false)),
        )
        show(lunch, med = MedHero(firstMeal = true, gap = gap, onChip = {}))
        val line = bounds(hasText("— start with protein", substring = true))
        val chips = compose.onNode(androidx.compose.ui.test.hasTestTag("protein_gap")).fetchSemanticsNode().boundsInRoot
        val food = bounds(hasContentDescription("Opens Food", substring = true))
        val ring = bounds(hasContentDescription("820 kilocalories left of 1,950"))
        assertThat(line.top).isAtLeast(ring.bottom)
        assertThat(chips.bottom).isAtMost(food.top)
    }

    @Test fun `FR-V20 TalkBack - one hero node reads the calorie sentence, then the protein sentence`() {
        show(lunch)
        val node = compose.onNode(hasContentDescription("820 kilocalories left of 1,950")).fetchSemanticsNode()
        assertThat(node.config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription])
            .containsAtLeast("820 kilocalories left of 1,950", "Protein 85 of 140 grams").inOrder()
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) // real text sizes
    @Test
    fun `FR-V20 200 percent - the protein ring is never cut or overlapped, the Food words keep the width`() {
        RuntimeEnvironment.setFontScale(2f)
        show(lunch)
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val ring = bounds(hasContentDescription("820 kilocalories left of 1,950"))
        val protein = bounds(hasContentDescription("Protein 85 of 140 grams"))
        // Beside the calorie ring while its words fit, else under it (FR-V20) — never on top of it, never off screen.
        assertThat(protein.overlaps(ring)).isFalse()
        assertThat(protein.left).isAtLeast(root.left)
        assertThat(protein.right).isAtMost(root.right)
        assertThat(protein.width).isGreaterThan(0f)
        // The caption is whole inside the ring — „kcal left“, never a clipped „kcal“.
        val caption = bounds(hasText("kcal left"))
        assertThat(caption.bottom).isAtMost(ring.bottom)
        assertThat(caption.top).isAtLeast(ring.top)
        val layout = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNode(hasText("kcal left"), useUnmergedTree = true).fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(layout)
        assertThat(layout.single().hasVisualOverflow).isFalse()
        val food = bounds(hasContentDescription("Opens Food", substring = true))
        assertThat(food.width).isGreaterThan(root.width * 0.6f)
    }

    @Test fun `FR-V02 a ring's caption never goes below 12 sp, not even to fit`() {
        val ring = File("src/main/kotlin/app/kalil/ui/components/KalilRing.kt").readText()
        val autoSizes = Regex("""minFontSize = ([^\n]+(?:\n[^\n]+){0,2})""").findAll(ring).map { it.groupValues[1] }
            .filter { "caption" in it || "MIN_CAPTION" in it }.toList()
        assertThat(autoSizes).isNotEmpty()
        autoSizes.forEach { assertThat(it).contains("floorSp") }
        // 12 sp as seen at his font size: the floor follows the ring's 1.3× text cap (never 12 × font scale).
        assertThat(ring).contains("val floorSp = MIN_TEXT_SP * cap")
        assertThat(app.kalil.ui.components.MIN_TEXT_SP).isAtLeast(12f)
    }

    @Test fun `A-4 the old header rings are gone - one legend control, on the hero`() {
        show(lunch)
        compose.onAllNodesWithText("What the rings say").assertCountEquals(1)
        assertThat(count(hasContentDescription("Daily rings", substring = true))).isEqualTo(0)
        val control = bounds(hasText("What the rings say"))
        val ring = bounds(hasContentDescription("820 kilocalories left of 1,950"))
        assertThat(control.bottom).isAtMost(ring.top) // the hero's top row
    }

    private fun bounds(m: SemanticsMatcher): Rect = compose.onNode(
        m,
        useUnmergedTree = true,
    ).fetchSemanticsNode().boundsInRoot

    private companion object {
        const val FRAMES = 80
        const val EPS = 1e-3f
    }
}
