package app.kalil.ui.navigation

import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.FastState
import app.kalil.ui.SpatialFrames
import app.kalil.ui.add.AddFoodScreen
import app.kalil.ui.add.AddFoodUiState
import app.kalil.ui.add.TrayActions
import app.kalil.ui.add.TrayUi
import app.kalil.ui.components.EntranceLedger
import app.kalil.ui.components.LocalEntrance
import app.kalil.ui.components.rememberEntrance
import app.kalil.ui.components.staggerIn
import app.kalil.ui.fasting.FAST_CLOCK_TAG
import app.kalil.ui.fasting.FastingAreaActions
import app.kalil.ui.fasting.FastingAreaScreen
import app.kalil.ui.fasting.FastingSamples
import app.kalil.ui.food.FoodDayScreen
import app.kalil.ui.food.TIMELINE_TAG
import app.kalil.ui.more.MoreItem
import app.kalil.ui.more.MoreScreen
import app.kalil.ui.more.MoreUi
import app.kalil.ui.more.moreSharedKey
import app.kalil.ui.movement.MovementUi
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.HomeAreaActions
import app.kalil.ui.today.HomeAreaCards
import app.kalil.ui.today.TodaySamples
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import app.kalil.core.food.MealTray as CoreTray

/**
 * 014 T683 (FR-V50, ux §14, A-15; SC-V3): the transitions, on the app's own NavHost transitions and scopes
 * ([KalilNavTransitions], [AreaNavScope], [kalilShared]) with the real tiles and area screens — the tile → area shared
 * element (incl. the fasting area, T691's open item) and its predictive back, the full view from the end side, the
 * Food day slide and opening stagger with its cap, and, with reduce motion on, nothing spatial moving anywhere.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T683TransitionsTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var nav: NavHostController
    private lateinit var back: OnBackPressedDispatcher
    private val eating = TodaySamples.lunchtime.copy(fasting = FastState.Eating(closesInMin = 450))

    private val tile get() = compose.onNodeWithTag("area_card_Fasting", useUnmergedTree = true)
    private val clock get() = compose.onNodeWithTag(FAST_CLOCK_TAG, useUnmergedTree = true)

    /** Today's tiles, More, the fasting area and a full chart view, in the app's NavHost transitions. */
    @OptIn(ExperimentalSharedTransitionApi::class)
    @Composable
    private fun App(rtl: Boolean = false) {
        nav = rememberNavController()
        back = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
        val reduced = app.kalil.ui.theme.rememberReduceMotion()
        CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                    NavHost(
                        nav,
                        TodayRoute,
                        Modifier.fillMaxSize(),
                        enterTransition = { with(KalilNavTransitions) { navEnter(reduced) } },
                        exitTransition = { KalilNavTransitions.exit(reduced) },
                        popEnterTransition = { with(KalilNavTransitions) { navPopEnter(reduced) } },
                        popExitTransition = { KalilNavTransitions.exit(reduced) },
                        predictivePopEnterTransition = { with(KalilNavTransitions) { navPopEnter(reduced) } },
                        predictivePopExitTransition = { with(KalilNavTransitions) { navPredictivePopExit(reduced) } },
                    ) {
                        composable<TodayRoute> {
                            ProvideNavScope {
                                LazyColumn {
                                    item { Box(Modifier.height(240.dp)) }
                                    item {
                                        HomeAreaCards(
                                            eating,
                                            MovementUi(),
                                            HomeAreaActions(onOpenFasting = { nav.navigate(FastingDest) }),
                                            columns = 2,
                                        )
                                    }
                                }
                            }
                        }
                        composable<MoreRoute> {
                            ProvideNavScope {
                                CompositionLocalProvider(LocalAreaFromMore provides true) {
                                    MoreScreen(MoreUi(fasting = true)) {
                                        if (it == MoreItem.FASTING) nav.navigate(FastingDest)
                                    }
                                }
                            }
                        }
                        composable<FastingDest> { entry ->
                            AreaNavScope(nav, entry) {
                                FastingAreaScreen(FastingSamples.eating, FastingAreaActions())
                            }
                        }
                        composable<ChartFullDest>(
                            enterTransition = { with(KalilNavTransitions) { fullViewEnter(reduced) } },
                            popExitTransition = { with(KalilNavTransitions) { fullViewPopExit(reduced) } },
                        ) {
                            Box(Modifier.fillMaxSize().testTag(FULL))
                        }
                    }
                }
            }
        }
    }

    private fun bounds(tag: String): Rect =
        compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    /** Steps [n] frames, letting the main looper run between them (the back gesture's progress is collected there). */
    private fun frames(n: Int) = repeat(n) {
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
    }

    private fun settle() {
        compose.mainClock.advanceTimeBy(SETTLE_MS)
        compose.waitForIdle()
    }

    @Test
    fun `FR-V50 T691 the fasting tile grows into the fasting area - the clock starts inside the tile`() {
        val frames = SpatialFrames(compose)
        frames.show(reduce = false) { App() }
        val from = bounds("area_card_Fasting")
        settle()
        tile.performClick()
        frames(3)
        // Mid-way the area's hero is the growing container: its clock is still drawn around the tile's place.
        val mid = bounds(FAST_CLOCK_TAG)
        settle()
        val rest = bounds(FAST_CLOCK_TAG)
        assertWithMessage("mid-transition the clock is near the tile, not at rest").that(mid).isNotEqualTo(rest)
        assertThat(kotlin.math.abs(mid.center.y - from.center.y))
            .isLessThan(kotlin.math.abs(rest.center.y - from.center.y))
        tile.assertDoesNotExist()
    }

    @Test
    fun `F81_I2 FR-V50 predictive back - halfway both show, the hero shrinks to the tile, cancel stays, release ok`() {
        val frames = SpatialFrames(compose)
        frames.show(reduce = false) { App() }
        settle()
        tile.performClick()
        settle()
        val rest = bounds(FAST_CLOCK_TAG)
        compose.runOnUiThread {
            back.dispatchOnBackStarted(BackEventCompat(0f, 400f, 0f, BackEventCompat.EDGE_LEFT))
            back.dispatchOnBackProgressed(BackEventCompat(200f, 400f, 0.5f, BackEventCompat.EDGE_LEFT))
        }
        frames(4)
        tile.assertExists()
        clock.assertExists()
        assertWithMessage("the hero is seeked toward the tile").that(bounds(FAST_CLOCK_TAG)).isNotEqualTo(rest)
        compose.runOnUiThread { back.dispatchOnBackCancelled() }
        settle()
        clock.assertExists()
        tile.assertDoesNotExist()
        compose.runOnUiThread {
            back.dispatchOnBackStarted(BackEventCompat(0f, 400f, 0f, BackEventCompat.EDGE_LEFT))
            back.onBackPressed()
        }
        settle()
        tile.assertExists()
        clock.assertDoesNotExist()
    }

    @Test
    fun `F84_B1 SC-V3 reduce motion - tile to area, back and predictive back move nothing`() {
        val frames = SpatialFrames(compose)
        frames.show(reduce = true) { App() }
        frames.assertNoSpatialFrames { tile.performClick() }
        clock.assertExists()
        frames.assertNoSpatialFrames {
            back.dispatchOnBackStarted(BackEventCompat(0f, 400f, 0f, BackEventCompat.EDGE_LEFT))
            back.dispatchOnBackProgressed(BackEventCompat(200f, 400f, 0.5f, BackEventCompat.EDGE_LEFT))
        }
        frames.assertNoSpatialFrames { back.onBackPressed() }
        tile.assertExists()
    }

    @Test
    fun `FR-V50 More's fasting tile grows into the same area - its own key, so a tab switch never pairs tiles`() {
        val frames = SpatialFrames(compose)
        frames.show(reduce = false) { App() }
        settle()
        compose.runOnUiThread { nav.navigate(MoreRoute) }
        settle()
        val from = bounds("more_fasting")
        compose.onNodeWithTag("more_fasting").performClick()
        frames(3)
        val mid = bounds(FAST_CLOCK_TAG)
        settle()
        val rest = bounds(FAST_CLOCK_TAG)
        assertThat(mid).isNotEqualTo(rest)
        assertThat(kotlin.math.abs(mid.center.y - from.center.y))
            .isLessThan(kotlin.math.abs(rest.center.y - from.center.y))
        // Keys: Today's tiles use the base key, More's add its suffix; the area follows the entry under it.
        assertThat(SharedKeys.area(SharedKeys.AREA_FASTING, fromMore = false)).isEqualTo(SharedKeys.AREA_FASTING)
        assertThat(SharedKeys.area(SharedKeys.AREA_FASTING, fromMore = true)).isEqualTo("area-fasting@more")
    }

    @Test
    fun `FR-V50 every More area tile has its area's key - fasting off and non-areas have none`() {
        assertThat(moreSharedKey(MoreItem.WATER, false)).isEqualTo(SharedKeys.AREA_WATER)
        assertThat(moreSharedKey(MoreItem.WEIGHT, false)).isEqualTo(SharedKeys.AREA_WEIGHT)
        assertThat(moreSharedKey(MoreItem.MOVEMENT, false)).isEqualTo(SharedKeys.AREA_MOVEMENT)
        assertThat(moreSharedKey(MoreItem.FASTING, false)).isEqualTo(SharedKeys.AREA_FASTING)
        assertThat(moreSharedKey(MoreItem.MED, false)).isEqualTo(SharedKeys.AREA_MED)
        // A-8: fasting off → Settings › My day, not an area.
        assertThat(moreSharedKey(MoreItem.FASTING, true)).isNull()
        listOf(MoreItem.CLAUDE, MoreItem.MY_FOODS, MoreItem.SETTINGS, MoreItem.CHANGES).forEach {
            assertThat(moreSharedKey(it, false)).isNull()
        }
    }

    private fun fullViewEntersFrom(rtl: Boolean): Pair<Rect, Rect> {
        val frames = SpatialFrames(compose)
        frames.show(reduce = false) { App(rtl) }
        settle()
        compose.runOnUiThread { nav.navigate(ChartFullDest("CALORIES", "WEEK")) }
        frames(3)
        val mid = bounds(FULL)
        settle()
        return mid to bounds(FULL)
    }

    @Test
    fun `FR-V50 LTR the full view enters from the right (the end side)`() {
        val (mid, rest) = fullViewEntersFrom(rtl = false)
        assertThat(mid.left).isGreaterThan(rest.left)
    }

    @Test
    fun `FR-V50 RTL the full view enters from the left (the end side)`() {
        val (mid, rest) = fullViewEntersFrom(rtl = true)
        assertThat(mid.left).isLessThan(rest.left)
    }

    @Test
    fun `BUG-144 predictive back on the full view slides it toward the end side - never a 70 percent shrink`() {
        val frames = SpatialFrames(compose)
        frames.show(reduce = false) { App() }
        settle()
        compose.runOnUiThread { nav.navigate(ChartFullDest("CALORIES", "WEEK")) }
        settle()
        val rest = bounds(FULL)
        compose.runOnUiThread {
            back.dispatchOnBackStarted(BackEventCompat(0f, 400f, 0f, BackEventCompat.EDGE_LEFT))
            back.dispatchOnBackProgressed(BackEventCompat(200f, 400f, 0.5f, BackEventCompat.EDGE_LEFT))
        }
        frames(6)
        // Halfway through the gesture it is partly out toward the end side, still on screen.
        val mid = bounds(FULL)
        assertThat(mid.left).isGreaterThan(rest.left)
        assertThat(mid.left).isLessThan(rest.right)
        assertWithMessage("the same size: it slides, it does not shrink").that(mid.width).isWithin(1f).of(rest.width)
    }

    @Test
    fun `F84_B1 SC-V3 reduce motion - the full view fades in and out, nothing slides`() {
        val frames = SpatialFrames(compose)
        frames.show(reduce = true) { App() }
        frames.assertNoSpatialFrames { nav.navigate(ChartFullDest("CALORIES", "WEEK")) }
        frames.assertNoSpatialFrames { back.onBackPressed() }
        frames.assertNoSpatialFrames { nav.navigate(ChartFullDest("CALORIES", "WEEK")) }
        frames.assertNoSpatialFrames {
            back.dispatchOnBackStarted(BackEventCompat(0f, 400f, 0f, BackEventCompat.EDGE_LEFT))
            back.dispatchOnBackProgressed(BackEventCompat(200f, 400f, 0.5f, BackEventCompat.EDGE_LEFT))
        }
        frames.assertNoSpatialFrames { back.onBackPressed() }
    }

    // Food: the day slide and the opening stagger (ux §2, question #29).

    private var food by mutableStateOf(TodaySamples.lunchtime)

    @Composable
    private fun Food() = FoodDayScreen(
        food,
        onPreviousDay = { food = food.copy(dayOffset = food.dayOffset + 1) },
        onNextDay = { food = food.copy(dayOffset = food.dayOffset - 1) },
    )

    private fun timelineMoved(r: SpatialFrames.Recording) = r.moved.any { it == TIMELINE_TAG }

    @Test
    fun `ux 2 changing the day slides the meals in from the start side - LTR from the left`() {
        val frames = SpatialFrames(compose)
        frames.show(reduce = false) { Food() }
        val rest = compose.onAllNodesTimeline().first()
        compose.runOnUiThread { food = food.copy(dayOffset = 1) }
        frames(2)
        val mid = compose.onAllNodesTimeline().first()
        assertThat(mid.left).isLessThan(rest.left)
        settle()
        assertThat(compose.onAllNodesTimeline().first().left).isWithin(0.5f).of(rest.left)
    }

    @Test
    fun `F84_G1 SC-V3 reduce motion - Food's day change, by arrow, moves nothing`() {
        val frames = SpatialFrames(compose)
        frames.show(reduce = true) { Food() }
        frames.assertNoSpatialFrames { food = food.copy(dayOffset = 1) }
        frames.assertNoSpatialFrames { food = food.copy(dayOffset = 0) }
    }

    @Test
    fun `ux 2 Food's meals stagger in on the first open of the session only`() {
        val ledger = EntranceLedger()
        val frames = SpatialFrames(compose)
        var open by mutableStateOf(true)
        frames.show(reduce = false) {
            CompositionLocalProvider(LocalEntrance provides ledger) { if (open) Food() }
        }
        // show() drew the first frame; the meals now rise in.
        assertWithMessage("the meals rise in on the first open").that(timelineMoved(frames.record { })).isTrue()
        frames.record { open = false }
        // Back on Food in the same session: the meals are simply there.
        assertThat(timelineMoved(frames.record { open = true })).isFalse()
    }

    @Test
    fun `SC-V3 reduce motion - no entrance, nothing rises`() {
        val frames = SpatialFrames(compose)
        frames.show(reduce = true) {
            CompositionLocalProvider(LocalEntrance provides EntranceLedger()) { Food() }
        }
        frames.assertNoSpatialFrames { }
    }

    @Test
    fun `stagger caps - 40 ms apart, and the delay stops growing after six cards`() {
        val starts = IntArray(STAGGER_ITEMS) { -1 }
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalEntrance provides EntranceLedger()) {
                KalilTheme {
                    val entrance = rememberEntrance("cap")
                    Column {
                        repeat(STAGGER_ITEMS) { i ->
                            Box(Modifier.staggerIn(entrance, i).fillMaxWidth().height(20.dp).testTag("c$i"))
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        var previous = (0 until STAGGER_ITEMS).map { bounds("c$it").top }
        var t = 0
        while (t < CAP_WINDOW_MS) {
            compose.mainClock.advanceTimeByFrame()
            t += FRAME_MS
            val now = (0 until STAGGER_ITEMS).map { bounds("c$it").top }
            now.forEachIndexed { i, top ->
                if (starts[i] < 0 && top != previous[i]) starts[i] = t
            }
            previous = now
        }
        assertThat(starts.all { it >= 0 }).isTrue()
        // Each of the first six starts later than the one before; 6, 7 and 8 start with the sixth.
        (1 until KalilMotion.STAGGER_MAX).forEach { assertThat(starts[it]).isGreaterThan(starts[it - 1]) }
        (KalilMotion.STAGGER_MAX until STAGGER_ITEMS).forEach {
            assertThat(starts[it]).isEqualTo(starts[KalilMotion.STAGGER_MAX - 1])
        }
    }

    @Test
    fun `F84_G1 SC-V3 reduce motion - Add moves nothing when an item lands in the tray`() {
        var tray by mutableStateOf(TrayUi())
        val frames = SpatialFrames(compose)
        frames.show(reduce = true) {
            AddFoodScreen(
                AddFoodUiState(slot = app.kalil.core.model.MealSlot.LUNCH),
                {},
                {},
                {},
                {},
                tray = tray,
                trayActions = TrayActions(),
            ) { _, _ -> }
        }
        frames.assertNoSpatialFrames {
            tray = TrayUi(
                items = listOf(CoreTray.Item("e1", "Yogurt", 150.0)),
                summary = CoreTray.Summary(1, 150),
                slot = app.kalil.core.model.MealSlot.LUNCH,
            )
        }
    }

    @Test
    fun `BUG-171 F84_G1 SC-V3 reduce motion - the tray does not grow by animation when its second line comes`() {
        // Review L7: `animateContentSize` on the tray ran under reduce motion (SC-V3 names Add).
        val one = TrayUi(
            items = listOf(CoreTray.Item("e1", "Yogurt", 150.0)),
            summary = CoreTray.Summary(1, 150),
            slot = app.kalil.core.model.MealSlot.LUNCH,
        )
        var tray by mutableStateOf(one)
        val frames = SpatialFrames(compose)
        frames.show(reduce = true) {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                app.kalil.ui.add.MealTray(
                    tray,
                    TrayActions(),
                    androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
                )
            }
        }
        frames.assertNoSpatialFrames {
            tray = one.copy(last = app.kalil.ui.add.TrayChange.Removed("g1", "Hummus"))
        }
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesTimeline(): List<Rect> =
        onAllNodes(androidx.compose.ui.test.hasTestTag(TIMELINE_TAG), useUnmergedTree = true)
            .fetchSemanticsNodes().map { it.boundsInRoot }

    private companion object {
        const val FULL = "full_view"
        const val SETTLE_MS = 2_000L
        const val STAGGER_ITEMS = 9
        const val FRAME_MS = 16
        const val CAP_WINDOW_MS = 600
    }
}
