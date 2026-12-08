package app.kalil.ui.more

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Kind
import app.kalil.qa.journalGroups
import app.kalil.ui.KalilApp
import app.kalil.ui.clickOnScreen
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.eventually
import app.kalil.ui.navigation.ClaudeRoute
import app.kalil.ui.navigation.MoreRoute
import app.kalil.ui.navigation.ProgressRoute
import app.kalil.ui.navigation.SettingsRoute
import app.kalil.ui.navigation.TodayRoute
import app.kalil.ui.navigation.WaterDest
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 011 T612 (FR-H10…H12, ux §1, §8, §10): the bar is Today · Food · Progress · More; areas return to where they were
 * opened from; Back on a tab root goes to Today; Back on Today leaves; a Claude notification opens More › Claude.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class T612NavigationTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    private lateinit var nav: NavHostController

    @javax.inject.Inject lateinit var db: app.kalil.data.KalilDatabase

    @javax.inject.Inject lateinit var food: app.kalil.data.repo.FoodRepository

    @Before fun inject() = hilt.inject()

    private fun app(openFeed: Int = 0) = compose.setContent {
        nav = rememberNavController()
        KalilTheme { KalilApp(startInOnboarding = false, navController = nav, openFeedRequest = openFeed) }
    }

    /**
     * On [route] and in front: F1-26 drops a tap while the screen's enter transition still runs (not RESUMED), so the
     * next tap waits for it — under a full run's load the tab switch ends later (failed 2026-12-07 on F65_I1).
     */
    private fun on(route: kotlin.reflect.KClass<*>) = runCatching {
        compose.waitUntil(10_000) {
            val entry = nav.currentBackStackEntry
            entry?.destination?.hasRoute(route) == true &&
                entry.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
        }
    }.getOrElse {
        error(
            "not on $route: " + nav.currentBackStack.value.map { e -> e.destination.route } +
                " callbacks=" + compose.activity.onBackPressedDispatcher.hasEnabledCallbacks() +
                " finishing=" + compose.activity.isFinishing,
        )
    }

    private fun tab(label: String) {
        val node = hasText(label) and isSelectable()
        compose.waitUntilAtLeastOneExists(node, 10_000)
        compose.onNode(node).performClick()
    }

    /** System Back; the pop lands when its (predictive) transition ends, so let the frames run. */
    private fun back() {
        compose.mainClock.advanceTimeBy(BACK_MS) // the screen's enter transition ends first (Back waits for it)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.mainClock.advanceTimeBy(BACK_MS)
    }

    @Test
    fun `F65_G2 FR-H10 the bar is Today, Food, Progress, More - no Claude or Diary tab`() {
        app()
        listOf("Today", "Food", "Progress", "More").forEach {
            compose.waitUntilAtLeastOneExists(hasText(it) and isSelectable(), 10_000)
        }
        compose.onNode(hasText("Claude") and isSelectable()).assertDoesNotExist()
        compose.onNode(hasText("Diary") and isSelectable()).assertDoesNotExist()
    }

    @Test
    fun `F65_I1 ux 1 an area opened from More returns to More, one opened from Today returns to Today`() {
        app()
        tab("More")
        on(MoreRoute::class)
        compose.onNodeWithTag(moreTag(MoreItem.WATER)).performScrollTo().performClick()
        on(WaterDest::class)
        compose.onNodeWithContentDescription("Back").performClick()
        on(MoreRoute::class)
        tab("Today")
        on(TodayRoute::class)
        val water = hasContentDescription("Water, ", substring = true)
        compose.waitUntilAtLeastOneExists(hasScrollToNodeAction(), 10_000)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(water)
        compose.onNode(water and hasClickAction()).performClick()
        on(WaterDest::class)
        back() // system Back (predictive back on Android 14+)
        on(TodayRoute::class)
    }

    @Test
    fun `F65_I1 ux 1 Back on a tab root goes to Today, Back on Today leaves the app`() {
        app()
        tab("Progress")
        on(ProgressRoute::class)
        back()
        on(TodayRoute::class)
        tab("More")
        on(MoreRoute::class)
        back()
        on(TodayRoute::class)
        back()
        compose.waitUntil(10_000) { compose.activity.isFinishing }
    }

    @Test
    fun `ux 8 Settings opens from More and Back returns to More`() {
        app()
        tab("More")
        on(MoreRoute::class)
        compose.onNodeWithTag(moreTag(MoreItem.SETTINGS)).performScrollTo().performClick()
        on(SettingsRoute::class)
        back()
        on(MoreRoute::class)
    }

    /** The change bar's sentence, wherever it is (one host above every tab). */
    private val barSoup = hasText("Deleted: \u2068Soup\u2069", substring = true)

    /**
     * J7 (F61_I2, ux §6.3 „a tab switch does NOT hide it“): a meal deleted on Food keeps its bar on Progress and More;
     * its Undo tapped on More brings it back, and „Delete again“ on Today deletes it again — one bar, one group each.
     */
    @Test
    fun `J7 F61_I2 a delete on Food keeps its bar on Progress and More - Undo there, then Delete again on Today`() {
        val id = runBlocking {
            food.log(
                app.kalil.data.repo.LogRequest(
                    app.kalil.core.model.FoodSource.MANUAL,
                    listOf(
                        app.kalil.data.repo.NewItem(
                            "Soup",
                            300.0,
                            220.0,
                            10.0,
                            20.0,
                            8.0,
                            app.kalil.core.model.ItemOrigin.MANUAL,
                        ),
                    ),
                    app.kalil.core.model.MealSlot.LUNCH,
                ),
            ).entryId
        }

        fun deletedAt() = runBlocking { db.foodEntryDao().get(id) }!!.deletedAt
        app()
        // Scripted taps follow each other at once (R11's 500 ms double-tap window has its own tests).
        androidx.lifecycle.ViewModelProvider(compose.activity)[app.kalil.ui.changes.ChangeBarViewModel::class.java]
            .tapWindowMs = 0
        tab("Food")
        on(app.kalil.ui.navigation.FoodRoute::class)
        val more = hasContentDescription("More options: Soup")
        compose.waitUntilAtLeastOneExists(more, 10_000)
        compose.onNode(more).clickOnScreen()
        compose.waitUntilAtLeastOneExists(hasText("Delete"), 10_000)
        compose.onNodeWithText("Delete").performClick()
        compose.eventually { deletedAt() != null }
        compose.waitUntilAtLeastOneExists(barSoup, 10_000)
        tab("Progress")
        on(ProgressRoute::class)
        compose.waitUntilAtLeastOneExists(barSoup, 10_000)
        assertThat(compose.onAllNodes(barSoup).fetchSemanticsNodes()).hasSize(1)
        tab("More")
        on(MoreRoute::class)
        compose.waitUntilAtLeastOneExists(barSoup, 10_000)
        assertThat(compose.onAllNodes(barSoup).fetchSemanticsNodes()).hasSize(1)
        compose.onNode(hasText("Undo") and hasAnyAncestor(hasTestTag(app.kalil.ui.changes.CHANGE_BAR_TAG)))
            .clickOnScreen()
        compose.eventually { deletedAt() == null }
        compose.waitUntilAtLeastOneExists(hasText("Delete again"), 10_000)
        tab("Today")
        on(TodayRoute::class)
        compose.waitUntilAtLeastOneExists(hasText("Delete again"), 10_000)
        assertThat(compose.onAllNodes(hasTestTag(app.kalil.ui.changes.CHANGE_BAR_TAG)).fetchSemanticsNodes()).hasSize(1)
        compose.onNodeWithText("Delete again").clickOnScreen()
        compose.eventually { deletedAt() != null }
        val g = db.journalGroups()
        assertThat(g.map { it.kind }).containsExactly(Kind.ADD, Kind.DELETE, Kind.REVERT, Kind.REVERT).inOrder()
        assertThat(g.drop(1).map { it.source }.toSet()).containsExactly(app.kalil.core.journal.Source.APP)
        assertThat(g[2].revertsGroupId).isEqualTo(g[1].groupId)
        assertThat(g[3].revertsGroupId).isEqualTo(g[2].groupId)
    }

    /**
     * D01 — changed on purpose by 014 T664 (D-109, amends 011 FR-H05 and design-system §P C5): the „+“ is part of the
     * frame on all four tabs, Today included — exactly one „Log something“ on each, and on home it opens the „+“
     * sheet. D02 (round 4): Food's „+ הוסף“ on a meal opens Add food for that meal directly, no capture sheet between.
     */
    @Test
    fun `D01 D02 the frame FAB on all four tabs opens the plus sheet - Food's Add to Lunch opens Add food for lunch`() {
        runBlocking {
            // his day's meals, as onboarding saves them
            val now = System.currentTimeMillis()
            db.mealWindowDao().upsertAll(
                app.kalil.core.habits.DefaultSchedule.mealWindows.map {
                    app.kalil.data.entity.MealWindowEntity(
                        it.slot.name,
                        now,
                        now,
                        null,
                        it.slot.name,
                        it.slot,
                        it.startMin,
                        it.endMin,
                    )
                },
            )
        }
        app()
        on(TodayRoute::class)
        compose.waitUntilAtLeastOneExists(hasText("Food") and isSelectable(), 10_000)
        compose.waitForIdle()
        val fab = hasContentDescription("Log something")
        compose.waitUntilAtLeastOneExists(fab, 10_000)
        assertThat(compose.onAllNodes(fab).fetchSemanticsNodes()).hasSize(1)
        compose.onNode(fab).performClick() // home: the „+“ sheet (D-109)
        compose.waitUntilAtLeastOneExists(hasText(CAPTURE_SHEET), 10_000)
        androidx.test.espresso.Espresso.pressBack() // the sheet's own window has the focus: Back closes it
        compose.waitUntil(10_000) { compose.onAllNodes(hasText(CAPTURE_SHEET)).fetchSemanticsNodes().isEmpty() }
        listOf("Progress" to ProgressRoute::class, "More" to MoreRoute::class).forEach { (label, route) ->
            tab(label)
            on(route)
            compose.waitUntilAtLeastOneExists(fab, 10_000)
            assertThat(compose.onAllNodes(fab).fetchSemanticsNodes()).hasSize(1)
        }
        tab("Food")
        on(app.kalil.ui.navigation.FoodRoute::class)
        compose.waitUntilAtLeastOneExists(fab, 10_000)
        assertThat(compose.onAllNodes(fab).fetchSemanticsNodes()).hasSize(1)
        val add = hasContentDescription("Add to Lunch")
        compose.eventually {
            // the meals are in a lazy list: Lunch may be below the fold
            runCatching { compose.onNode(hasScrollToNodeAction()).performScrollToNode(add) }.isSuccess
        }
        compose.onNode(add).clickOnScreen()
        on(app.kalil.ui.navigation.AddFoodDest::class)
        val dest = nav.currentBackStackEntry!!.toRoute<app.kalil.ui.navigation.AddFoodDest>()
        assertThat(dest.slot).isEqualTo("LUNCH")
        assertThat(compose.onAllNodes(hasText(CAPTURE_SHEET)).fetchSemanticsNodes()).isEmpty() // no sheet between
    }

    @Test
    fun `F65_B1 F84_R1 ux 10 OPEN_FEED opens More, then Claude - Back returns to More`() {
        app(openFeed = 1)
        on(ClaudeRoute::class)
        assertThat(nav.previousBackStackEntry?.destination?.hasRoute(MoreRoute::class)).isTrue()
        back()
        on(MoreRoute::class)
    }
}

private const val BACK_MS = 2_000L
private const val CAPTURE_SHEET = "What to log?"
