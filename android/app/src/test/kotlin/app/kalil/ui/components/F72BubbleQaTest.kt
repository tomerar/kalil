package app.kalil.ui.components

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.ui.areas.AreaScaffold
import app.kalil.ui.areas.MovementAreaScreen
import app.kalil.ui.food.DayHeader
import app.kalil.ui.food.FoodDayScreen
import app.kalil.ui.movement.MovementUi
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.DrinksActions
import app.kalil.ui.today.DrinksCard
import app.kalil.ui.today.TodaySamples
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 013 T650 F72 (FR-B05, SC-B2, SC-B3, A-3, A-35): the placement cases the T645 walk and the frame-clock test don't
 * cover — no kind, a header and an empty screen together, dark, a rotation while the bubble floats, and what an empty
 * Food day tells a stranger.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F72BubbleQaTest {
    @get:Rule val compose = createComposeRule()

    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    private val bubble = SemanticsMatcher.keyIsDefined(BubbleKindKey)

    private fun kinds() = compose.onAllNodes(bubble, true).fetchSemanticsNodes().map { it.config[BubbleKindKey] }

    @Test
    fun `F72_B1 no kind draws nothing, and every kind's picture loads at every density`() {
        compose.setContent {
            KalilTheme {
                Column {
                    BubbleTitle("Water", null)
                    EmptyState("Nothing yet", "Weigh-ins show here.", bubble = null)
                }
            }
        }
        compose.waitForIdle()
        assertThat(kinds()).isEmpty()
        // A kind is a closed enum with a compile-time drawable: the picture is in the APK for each density bucket.
        listOf("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi").forEach { d ->
            RuntimeEnvironment.setQualifiers("+$d")
            BubbleKind.entries.forEach { kind ->
                val drawable = ContextCompat.getDrawable(ctx, kind.drawable)
                assertWithMessage("$kind at $d").that(drawable).isNotNull()
                assertWithMessage("$kind at $d has a size").that(drawable!!.intrinsicWidth).isGreaterThan(0)
            }
        }
    }

    @Test
    fun `F72_M1 a header bubble on an area with nothing logged - still only one bubble`() {
        var movement by mutableStateOf(false)
        compose.setContent {
            KalilTheme {
                if (!movement) {
                    AreaScaffold(R.string.area_water, {}, {}, bubble = BubbleKind.WATER) {
                        item { DayHeader(TodaySamples.emptyDay, {}, {}, withKcal = false) }
                        item { DrinksCard(TodaySamples.emptyDay, DrinksActions()) }
                    }
                } else {
                    MovementAreaScreen(MovementUi(), {}, {}, {}) { _, _, _, _ -> }
                }
            }
        }
        compose.waitForIdle()
        assertThat(kinds()).containsExactly(BubbleKind.WATER)
        movement = true
        compose.waitForIdle()
        assertThat(kinds()).containsExactly(BubbleKind.MOVEMENT)
    }

    @Test
    fun `F72_E3 dark theme - the same placement, one bubble, 48 dp clear of every number`() {
        compose.setContent { KalilTheme(darkTheme = true) { FoodDayScreen(TodaySamples.emptyDay) } }
        compose.waitForIdle()
        assertThat(kinds()).containsExactly(BubbleKind.FOOD)
        val b = compose.onAllNodes(bubble, true).fetchSemanticsNodes().single().boundsInRoot
        val min = with(compose.density) { 48.dp.toPx() }
        compose.onAllNodes(SemanticsMatcher("any") { true }, true).fetchSemanticsNodes().forEach { n ->
            val texts = n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
            texts.filter { T645BubblePlacementTest.banned(it) }.forEach {
                assertWithMessage("„$it“ near the bubble").that(T645BubblePlacementTest.gap(b, n.boundsInRoot))
                    .isAtLeast(min)
            }
        }
    }

    @Test
    fun `F72_I1 a rotation while the bubble floats - one bubble after the restore, and it floats again`() {
        var frames = 0
        val tester = StateRestorationTester(compose)
        compose.mainClock.autoAdvance = false
        tester.setContent {
            CompositionLocalProvider(LocalBubbleFrameObserver provides { frames++ }) {
                KalilTheme { FoodDayScreen(TodaySamples.emptyDay) }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(500)
        assertThat(frames).isGreaterThan(5) // it floats
        tester.emulateSavedInstanceStateRestore()
        compose.mainClock.advanceTimeByFrame()
        assertThat(kinds()).containsExactly(BubbleKind.FOOD)
        val before = frames
        compose.mainClock.advanceTimeBy(500)
        assertThat(frames - before).isGreaterThan(5) // and floats again after the restore
    }

    @Test
    fun `F72_U1 an empty Food day - the bubble is silent, every meal says how to add to it, also at 200 percent`() {
        var scale by mutableStateOf(1f)
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
                KalilTheme { FoodDayScreen(TodaySamples.emptyDay) }
            }
        }
        listOf(1f, 2f).forEach { s ->
            scale = s
            compose.waitForIdle()
            val node = compose.onAllNodes(bubble, true).fetchSemanticsNodes().single()
            assertWithMessage("TalkBack skips the bubble")
                .that(node.config.contains(SemanticsProperties.ContentDescription)).isFalse()
            val adds = compose.onAllNodes(hasContentDescription("Add to ", substring = true) and hasClickAction())
                .fetchSemanticsNodes()
            assertWithMessage("one add per meal at $s").that(adds.size).isAtLeast(TodaySamples.emptyDay.meals.size)
            val min = with(compose.density) { 48.dp.toPx() }
            adds.forEach { assertThat(it.touchBoundsInRoot.height).isAtLeast(min - 0.5f) } // the touch target
        }
    }
}
