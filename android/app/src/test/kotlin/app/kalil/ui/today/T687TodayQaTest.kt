package app.kalil.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.today.TodayRules
import app.kalil.ui.components.BubbleKindKey
import app.kalil.ui.components.RingCountKey
import app.kalil.ui.components.RingFillKey
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 014 T687 (QA F78 M2, E6, I1 and F84 I1): Today's hero with real text sizes — over target with low protein draws no
 * red and keeps the same bubble; 0 and 9,999 kcal fit at 200 % in light and dark; a save while the ring still fills and
 * a configuration change mid-animation both end on the final value, never past it.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T687TodayQaTest {
    @get:Rule val compose = createComposeRule()

    @After fun font() = RuntimeEnvironment.setFontScale(1f)

    private val lunch = TodaySamples.lunchtime
    private var shown by mutableStateOf(lunch)
    private var dark by mutableStateOf(false)

    private fun start() = compose.setContent { KalilTheme(darkTheme = dark) { TodayScreen(shown, {}) } }

    private fun bubbleKinds() = compose.onAllNodes(SemanticsMatcher.keyIsDefined(BubbleKindKey), true)
        .fetchSemanticsNodes().map { it.config[BubbleKindKey] }

    private fun ring() = compose.onNode(SemanticsMatcher.keyIsDefined(RingFillKey)).fetchSemanticsNode().config

    /** Pure reds (the error role, a warning red): high red, low green and blue. The calories amber is not one. */
    private fun redPixels(): Int {
        val img = compose.onRoot().captureToImage().toPixelMap()
        var n = 0
        for (x in 0 until img.width step 2) {
            for (y in 0 until img.height step 2) {
                val c = img[x, y]
                if (c.red > 0.7f && c.green < 0.3f && c.blue < 0.3f) n++
            }
        }
        return n
    }

    @Test
    fun `F78_M2 over target and low protein together - no red, no minus, the same bubble as on target`() {
        start()
        compose.waitForIdle()
        val onTarget = bubbleKinds()
        val redOnTarget = redPixels()
        shown = lunch.copy(energy = TodayRules.energy(1950, 2400), proteinG = 20)
        compose.waitForIdle()
        compose.onNode(hasContentDescription("450 kilocalories over the target of 1,950", substring = true))
            .assertExists()
        assertThat(compose.onAllNodes(hasText("−", substring = true)).fetchSemanticsNodes()).isEmpty()
        assertThat(bubbleKinds()).isEqualTo(onTarget)
        assertWithMessage("red pixels over target vs on target").that(redPixels()).isAtMost(redOnTarget)
    }

    private fun assertHeroFits(label: String) {
        val ringBounds = compose.onNode(SemanticsMatcher.keyIsDefined(RingFillKey)).fetchSemanticsNode().boundsInRoot
        val texts = compose.onAllNodes(SemanticsMatcher("text") { true }, true).fetchSemanticsNodes().filter { n ->
            n.config.getOrNull(SemanticsProperties.Text) != null && n.boundsInRoot.overlaps(ringBounds)
        }
        assertWithMessage("$label: the ring's words").that(texts).isNotEmpty()
        texts.forEach { n ->
            val layout = mutableListOf<TextLayoutResult>()
            n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layout)
            val text = n.config[SemanticsProperties.Text].joinToString()
            // „Cut“ is what he would see: a line wider or taller than the drawn box, or an ellipsis. (hasVisualOverflow
            // compares against a layout from FlowRow's first, wider measuring pass, so it is not used here.)
            layout.firstOrNull()?.let { l ->
                val box = n.boundsInRoot
                (0 until l.lineCount).forEach { line ->
                    assertWithMessage(
                        "$label „$text“ line $line is ellipsized",
                    ).that(l.isLineEllipsized(line)).isFalse()
                    assertWithMessage("$label „$text“ line $line is wider than its box")
                        .that(l.getLineRight(line) - l.getLineLeft(line)).isAtMost(box.width + 1f)
                }
                assertWithMessage("$label „$text“ is taller than its box").that(l.multiParagraph.height)
                    .isAtMost(box.height + 1f)
            }
            assertWithMessage("$label „$text“ inside the screen").that(n.boundsInRoot.right)
                .isAtMost(compose.onRoot().fetchSemanticsNode().boundsInRoot.right + 1f)
        }
    }

    private fun zeroAndMax(lang: String) {
        RuntimeEnvironment.setFontScale(2f)
        start()
        listOf(false, true).forEach { d ->
            dark = d
            shown = lunch.copy(energy = TodayRules.energy(1950, 0))
            compose.waitForIdle()
            assertHeroFits("$lang dark=$d 0 kcal")
            shown = lunch.copy(energy = TodayRules.energy(1950, 9999))
            compose.waitForIdle()
            assertHeroFits("$lang dark=$d 9,999 kcal")
        }
    }

    @Test
    fun `F78_E6 BUG-153 0 and 9,999 kcal at 200 percent - English, light and dark, nothing cut`() = zeroAndMax("en")

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F78_E6 BUG-153 0 and 9,999 kcal at 200 percent - Hebrew, light and dark, nothing cut`() = zeroAndMax("he")

    @Test
    fun `F78_I1 a save while the ring is still filling - it ends on the new value and never passes it`() {
        compose.mainClock.autoAdvance = false
        start()
        repeat(SOME_FRAMES) { compose.mainClock.advanceTimeByFrame() }
        val midway = ring()[RingFillKey]
        val midwayCount = ring()[RingCountKey]
        assertThat(midway).isLessThan(1130f / 1950f) // still filling
        compose.runOnIdle { shown = lunch.copy(energy = TodayRules.energy(1950, 1430)) } // a 300 kcal save
        val fills = mutableListOf<Float>()
        val counts = mutableListOf<Float>()
        repeat(FRAMES) {
            compose.mainClock.advanceTimeByFrame()
            fills += ring()[RingFillKey]
            counts += ring()[RingCountKey]
        }
        val target = 1430f / 1950f
        assertThat(fills.max()).isAtMost(target + EPS)
        assertThat(fills.last()).isWithin(EPS).of(target)
        assertThat(counts.last()).isEqualTo(520f)
        // The count heads straight for 520 left from where it was, and never passes it.
        if (midwayCount <= 520f) assertThat(counts.max()).isAtMost(520f) else assertThat(counts.min()).isAtLeast(520f)
    }

    @Test
    fun `F84_I1 a configuration change mid-animation - the ring ends on its final value`() {
        val restore = StateRestorationTester(compose)
        compose.mainClock.autoAdvance = false
        restore.setContent { CompositionLocalProvider { KalilTheme { TodayScreen(lunch, {}) } } }
        repeat(SOME_FRAMES) { compose.mainClock.advanceTimeByFrame() }
        assertThat(ring()[RingFillKey]).isLessThan(1130f / 1950f)
        restore.emulateSavedInstanceStateRestore()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertThat(ring()[RingFillKey]).isWithin(EPS).of(1130f / 1950f)
        assertThat(ring()[RingCountKey]).isEqualTo(820f)
    }

    private companion object {
        const val SOME_FRAMES = 4
        const val FRAMES = 90
        const val EPS = 1e-3f
    }
}
