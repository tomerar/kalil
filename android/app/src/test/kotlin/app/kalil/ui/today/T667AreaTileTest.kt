package app.kalil.ui.today

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.FastState
import app.kalil.ui.SpatialFrames
import app.kalil.ui.components.AreaHero
import app.kalil.ui.components.LocalBubbleFrameObserver
import app.kalil.ui.components.LocalBubbleMotion
import app.kalil.ui.components.WaterWave
import app.kalil.ui.movement.MovementUi
import app.kalil.ui.navigation.SharedKeys
import app.kalil.ui.theme.KalilAreaColorsLight
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * 014 T667 (FR-V20, V23; A-10, A-17, A-20, A-21): home's area tiles and the area hero — container colours, one quick
 * action per tile (water = the last drink again with the J16 label, „Weigh in“, „+ Workout“, the new fasting tile's
 * Start / End), the wide weight tile while fasting is off, the tile grid by `TodayLayout.columns`, actions on today
 * only, and the water wave that draws no frame off-screen, in the background or under reduce motion.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T667AreaTileTest {
    @get:Rule val compose = createComposeRule()

    private val lunch = TodaySamples.lunchtime.copy(
        lastDrink = app.kalil.core.food.DrinkLogRef("water", 330, 1),
    )
    private val eating = lunch.copy(fasting = FastState.Eating(closesInMin = 450))
    private val fasting = lunch.copy(fasting = FastState.Fasting(opensInMin = 120, fastedMin = 840))
    private val starts = mutableListOf<String>()

    private var shown by mutableStateOf(lunch)
    private var columns by mutableStateOf(2)

    private fun tiles(state: TodayUiState, cols: Int = 2, reduce: Boolean = false) {
        shown = state
        columns = cols
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides reduce) {
                KalilTheme {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        HomeAreaCards(
                            shown,
                            MovementUi(),
                            HomeAreaActions(
                                onAddDrink = { _: String, ml: Int, _: String ->
                                    starts += "drink $ml"
                                    shown = shown.copy(waterMl = shown.waterMl + ml)
                                }.takeIf { shown.dayOffset == 0 },
                                onWeigh = { starts += "weigh" }.takeIf { shown.dayOffset == 0 },
                                onWorkout = { starts += "workout" }.takeIf { shown.dayOffset == 0 },
                                onOpenFasting = { starts += "open fasting" },
                                fast = FastActions(onStart = { starts += "start" }, onEnd = { starts += "end" })
                                    .takeIf { shown.dayOffset == 0 },
                            ),
                            columns = columns,
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun bounds(cdStart: String): Rect = compose.onNode(
        SemanticsMatcher("tile $cdStart") { n ->
            n.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { emptyList() }
                .any { it.startsWith(cdStart) }
        },
    ).fetchSemanticsNode().boundsInRoot

    private fun count(m: SemanticsMatcher) = compose.onAllNodes(m).fetchSemanticsNodes().size

    @Test fun `F78_G3 F84_G3 A-10 J16 the water tile repeats the last drink - +330 with the 1_9_3 label, one tap`() {
        tiles(lunch)
        compose.onNodeWithContentDescription("Water, 1.3 of 2.5 L. Opens Water").assertExists()
        val pill = compose.onNode(hasContentDescription("Log again: Water · 330 ml") and hasClickAction())
        pill.assertExists()
        assertThat(count(hasText("+330", substring = true))).isEqualTo(1)
        pill.performClick()
        assertThat(starts).containsExactly("drink 330")
        // the tile's words are read once, in its sentence — never as loose texts beside it
        compose.onAllNodesWithText("Water").assertCountEquals(0)
    }

    @Test fun `F78_G3 F84_G3 weigh-in and workout keep their words - Weigh in, + Workout`() {
        tiles(lunch)
        compose.onNode(hasText("Weigh in") and hasClickAction()).performClick()
        compose.onNode(hasText("+ Workout") and hasClickAction()).performClick()
        assertThat(starts).containsExactly("weigh", "workout").inOrder()
        compose.onNodeWithContentDescription("Weight, ", substring = true).assertExists()
        compose.onNodeWithContentDescription("Movement, ", substring = true).assertExists()
    }

    @Test fun `F78_E3 fasting off - no fasting tile and the weight tile spans both columns`() {
        tiles(lunch)
        assertThat(count(hasContentDescription("Fasting, ", substring = true))).isEqualTo(0)
        val water = bounds("Water, ")
        val movement = bounds("Movement, ")
        val weight = bounds("Weight, ")
        assertThat(water.top).isEqualTo(movement.top) // one row
        assertThat(weight.top).isGreaterThan(water.bottom)
        val row = maxOf(water.right, movement.right) - minOf(water.left, movement.left)
        assertThat(abs(weight.width - row)).isAtMost(1f)
        assertThat(water.height).isAtLeast(119f * DENSITY) // 120 dp at the least
    }

    @Test fun `FR-V20 fasting on - four tiles 2x2, weight beside fasting`() {
        tiles(eating)
        val weight = bounds("Weight, ")
        val fast = bounds("Fasting, ")
        assertThat(weight.top).isEqualTo(fast.top)
        assertThat(abs(weight.width - fast.width)).isAtMost(1f)
        assertThat(weight.width).isAtMost(bounds("Water, ").width + 1f)
    }

    @Test fun `A-17 eating - the fasting tile says until when and starts the fast in one tap`() {
        tiles(eating)
        // 12:30 (the tests' clock) + 450 min = 20:00
        compose.onNodeWithContentDescription(
            "Fasting, Until 20:00 · Eating window open. Opens Fasting",
            substring = true,
        )
            .assertExists()
        // BUG-137: the pill sits whole inside its tile (a wrapped pill once fell below the row's height)
        val tile = bounds("Fasting, ")
        val start = compose.onNode(hasText("Start") and hasClickAction()).fetchSemanticsNode().boundsInRoot
        assertThat(start.bottom).isAtMost(tile.bottom - 15f * DENSITY)
        assertThat(start.height).isAtLeast(47f * DENSITY)
        compose.onNode(hasText("Start") and hasClickAction()).performClick()
        assertThat(starts).containsExactly("start")
        assertThat(count(hasText("End"))).isEqualTo(0)
    }

    @Test fun `BUG-166 A-17 the tile's until time is the fast's own end - the two minute tickers never disagree`() {
        // Review L2: Today's state was computed at 12:29 (451 min to 20:00); the header clock already reads 12:30.
        tiles(lunch.copy(fasting = FastState.Eating(closesInMin = 451), fastAtMinute = 12 * 60 + 29))
        compose.onNodeWithContentDescription("Fasting, Until 20:00 · ", substring = true).assertExists()
    }

    @Test fun `A-17 fasting - End asks first, as the 1_9_3 card, then ends the fast`() {
        tiles(fasting)
        compose.onNodeWithContentDescription("Fasting, Until 14:30", substring = true).assertExists()
        compose.onNode(hasText("End") and hasClickAction()).performClick()
        assertThat(starts).isEmpty()
        compose.onNodeWithText(BREAK_YES).performClick()
        assertThat(starts).containsExactly("end")
    }

    @Test fun `A-17 a cut-off kitchen has no fast to start or end - its tile has no action`() {
        tiles(lunch.copy(fasting = FastState.KitchenClosed(opensInMin = 300)))
        compose.onNodeWithContentDescription("Fasting, Until 17:30 · Kitchen closed", substring = true).assertExists()
        assertThat(count(hasText("Start"))).isEqualTo(0)
        assertThat(count(hasText("End"))).isEqualTo(0)
        compose.onNodeWithContentDescription("Fasting, ", substring = true).performClick()
        assertThat(starts).containsExactly("open fasting")
    }

    @Test fun `A-21 another day - tiles show that day and no action`() {
        tiles(eating.copy(dayOffset = 1, day = "2026-11-06"))
        listOf("Weigh in", "+ Workout", "Start", "End").forEach {
            assertWithMessage(it).that(count(hasText(it))).isEqualTo(0)
        }
        assertThat(count(hasContentDescription("Log again", substring = true))).isEqualTo(0)
        compose.onNodeWithContentDescription("Fasting, —. Opens Fasting").assertExists()
    }

    @Test fun `A-20 one column - every tile takes the full width, in the 2x2 reading order`() {
        tiles(eating, cols = 1)
        val names = listOf("Water, ", "Movement, ", "Weight, ", "Fasting, ")
        val b = names.map { bounds(it) }
        b.zipWithNext().forEach { (a, c) -> assertThat(c.top).isGreaterThan(a.bottom - 1f) }
        b.forEach { assertThat(abs(it.width - b.first().width)).isAtMost(1f) }
    }

    @Test fun `FR-V01 each tile is drawn in its area's container colour`() {
        tiles(eating)
        val area = KalilAreaColorsLight
        mapOf(
            "Water, " to area.water.container,
            "Movement, " to area.movement.container,
            "Weight, " to area.weight.container,
            "Fasting, " to area.fasting.container,
        ).forEach { (name, colour) ->
            val image = compose.onNode(
                SemanticsMatcher(name) { n ->
                    n.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) {
                        emptyList()
                    }.any { it.startsWith(name) }
                },
            ).captureToImage().toPixelMap()
            // the middle of the top edge, inside the 16 dp padding: the bare container
            val pixel = image[image.width / 2, (4 * DENSITY).toInt()]
            assertWithMessage(name).that(pixel.near(colour)).isTrue()
        }
    }

    @Test fun `SC-V3 reduce motion - the water +N moves nothing and the wave draws no frame`() {
        val frames = SpatialFrames(compose)
        var state by mutableStateOf(lunch)
        frames.show {
            HomeAreaCards(
                state,
                MovementUi(),
                HomeAreaActions(onAddDrink = { _, ml, _ -> state = state.copy(waterMl = state.waterMl + ml) }),
            )
        }
        frames.assertNoSpatialFrames {
            compose.onNode(hasContentDescription("Log again", substring = true) and hasClickAction()).performClick()
        }
        compose.onNodeWithContentDescription("Water, 1.6 of 2.5 L. Opens Water").assertExists()
    }

    @Test fun `BUG-137 a tile's caption never breaks inside a word beside its pill - 100 and 200 percent`() {
        val lines = mutableListOf<String>()
        var scale by mutableStateOf(1f)
        compose.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides
                    androidx.compose.ui.unit.Density(density.density, scale),
                app.kalil.ui.components.LocalTileCaptionLayout provides { text, layout ->
                    (0 until layout.lineCount).forEach { i ->
                        val end = layout.getLineEnd(i)
                        val whole = end >= text.length || text[end - 1] == ' ' || text[end] == ' '
                        if (!whole) lines += "$scale: „$text“ broke at $end"
                    }
                },
            ) {
                KalilTheme {
                    val area = KalilTheme.area
                    // home's width: 16 dp on each side (HomeAreaCards), as the golden that showed it
                    app.kalil.ui.components.AreaTileGrid(
                        2,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        tiles = listOf(
                            { m ->
                                app.kalil.ui.components.AreaTile(
                                    area.movement,
                                    "Movement",
                                    "6,240",
                                    {},
                                    app.kalil.ui.components.AreaPill("+ Workout", {}),
                                    m,
                                    value = "6,240",
                                    caption = "of 8,000",
                                )
                            },
                            { m ->
                                app.kalil.ui.components.AreaTile(
                                    area.weight,
                                    "Weight",
                                    "Trend 92.6",
                                    {},
                                    app.kalil.ui.components.AreaPill("Weigh in", {}),
                                    m,
                                    value = "92.6",
                                    caption = "Trend 92.6",
                                )
                            },
                        ),
                    )
                }
            }
        }
        compose.waitForIdle()
        scale = 2f
        compose.waitForIdle()
        assertThat(lines).isEmpty()
    }

    @Test fun `FR-V50 AreaHero holds its content in the area colours with the tile's key`() {
        compose.setContent {
            KalilTheme {
                AreaHero(KalilTheme.area.water, sharedKey = SharedKeys.AREA_WATER) { Text("1.3") }
            }
        }
        compose.onNodeWithText("1.3").assertExists()
        val keys =
            listOf(SharedKeys.AREA_WATER, SharedKeys.AREA_WEIGHT, SharedKeys.AREA_MOVEMENT, SharedKeys.AREA_FASTING)
        assertThat(keys.toSet()).hasSize(4)
        assertThat(keys).containsNoneOf(SharedKeys.WEIGHT, SharedKeys.RING, SharedKeys.CAPTURE)
    }

    private fun Color.near(other: Color): Boolean {
        val a = toArgb()
        val b = other.toArgb()
        return listOf(16, 8, 0).all { abs((a shr it and 0xFF) - (b shr it and 0xFF)) <= 3 }
    }

    private companion object {
        const val DENSITY = 3f // xxhdpi
        const val BREAK_YES = "Yes, log it" // the 1.9.3 end-fast confirmation (BreakFastDialog)
    }
}

/**
 * 014 T667 (plan §6, SC-V3, F84 E2): the water wave's drift is an idle loop — frames while it is seen, none under
 * reduce motion, off-screen, in the background or in the screenshot harness. Frame-clock test, as F72 for the bubble.
 */
@RunWith(AndroidJUnit4::class)
class T667WaterWaveFramesTest {
    @get:Rule val compose = createComposeRule()

    private val owner = TestOwner()
    private var frames = 0

    @Test fun `the wave drifts while it is seen`() {
        show { Wave() }
        assertThat(advance(1_000)).isGreaterThan(10)
    }

    @Test fun `SC-V3 reduce motion - no frames`() {
        show(reduce = true) { Wave() }
        assertThat(advance(1_000)).isEqualTo(0)
    }

    @Test fun `off-screen - no frames`() {
        show {
            Column(Modifier.height(100.dp).verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(1_000.dp))
                Wave()
            }
        }
        assertThat(advance(1_000)).isEqualTo(0)
    }

    @Test fun `in the background - no frames, and it resumes when the app is back`() {
        show { Wave() }
        assertThat(advance(500)).isGreaterThan(5)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        advance(100)
        assertThat(advance(2_000)).isEqualTo(0)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        advance(100)
        assertThat(advance(500)).isGreaterThan(5)
    }

    @Test fun `the screenshot harness holds the rest pose - no frames`() {
        show(motion = false) { Wave() }
        assertThat(advance(1_000)).isEqualTo(0)
    }

    @Composable
    private fun Wave() = Box(Modifier.size(120.dp)) { WaterWave(0.5f, Color.Blue) }

    private fun show(reduce: Boolean = false, motion: Boolean = true, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(
                LocalLifecycleOwner provides owner,
                LocalReduceMotion provides reduce,
                LocalBubbleMotion provides motion,
                LocalBubbleFrameObserver provides { frames++ },
            ) { KalilTheme { content() } }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun advance(ms: Long): Int {
        val before = frames
        compose.mainClock.advanceTimeBy(ms)
        return frames - before
    }

    private class TestOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
    }
}
