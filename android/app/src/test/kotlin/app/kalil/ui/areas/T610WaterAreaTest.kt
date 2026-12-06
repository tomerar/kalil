package app.kalil.ui.areas

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.TodayScreen
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 011 T610 (FR-H11, ux §4, SC-H4): the Water area runs the 1.8 drinks card on its own screen. Each drink function is
 * pinned first on Today (tile → sheet → action), then measured in the area: never more taps (the home card's tap that
 * opens the area replaces the tile's tap that opened the sheet).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T610WaterAreaTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private enum class Place { TODAY, WATER }

    private var place by mutableStateOf(Place.TODAY)
    private var taps = 0

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun drinks() = runBlocking { rig.t.db.waterEntryDao().observeDay("2026-11-07").first() }

    private fun SemanticsNodeInteraction.tap() = also {
        taps++
        performClick()
    }

    private fun show(onChanges: (String) -> Unit = {}) = compose.setContent {
        val vm = rig.vm
        KalilTheme {
            when (place) {
                // 011 T611: home's Water card opens the area (the 1.8 tile + sheet are gone).
                Place.TODAY -> {
                    val state by vm.state.collectAsStateWithLifecycle()
                    TodayScreen(state, {}, onOpenWater = { place = Place.WATER }, onAddWater = vm::addWater)
                }
                Place.WATER -> WaterAreaRoute(onBack = {}, onOpenChanges = onChanges, viewModel = vm, medVm = rig.medVm)
            }
        }
    }

    private fun cd(text: String) = compose.onNode(hasContentDescription(text, substring = true) and hasClickAction())

    /** Home's Water card (one tap) — the way to the area (ux §2.2). */
    private fun openArea() {
        until { !rig.vm.state.value.loading } // home is laid out with its day: the card stays where it is tapped
        compose.waitForIdle()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("Water, ", substring = true))
        compose.onNode(hasContentDescription("Water, ", substring = true) and hasClickAction()).tap()
        // Tap a cup once the day and his cups are in (the card is final).
        val cup = hasContentDescription("Log Coffee", substring = true)
        until { place == Place.WATER && compose.onAllNodes(cup).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun measure(place: Place, block: () -> Unit): Int {
        compose.runOnIdle { this.place = place }
        compose.waitForIdle()
        taps = 0
        block()
        return taps
    }

    /** The taps each job took on 1.8 Today (tile → sheet → cup; tile → sheet → minus), measured in T610. */
    private val pinned18 = 2

    @Test
    fun `F65_G4 SC-H4 a coffee cup and the minus - home card plus the area never take more taps than 1_8 Today`() {
        show()
        val cup = measure(Place.TODAY) {
            openArea()
            cd("Log Coffee · 200 ml").performScrollTo().tap()
            until { drinks().size == 1 }
        }
        assertThat(cup).isAtMost(pinned18)
        val minus = measure(Place.TODAY) {
            openArea()
            cd("Remove the last drink").performScrollTo().tap()
            until { drinks().isEmpty() }
        }
        assertThat(minus).isAtMost(pinned18)
    }

    /**
     * D22 (owner 2026-12-04, D-94): on a closed day the Water area logs a plain water cup at once; a cup with calories
     * (juice) locks like food — it asks „… is closed. Reopen it and add?“; Cancel writes nothing, „Reopen and add“
     * adds it once.
     */
    @Test
    fun `D22 on a closed day - a water cup logs at once, a juice cup asks first and is added once after the reopen`() {
        runBlocking {
            rig.settings.setCups(
                listOf(
                    app.kalil.core.food.Cup("water_250", "", app.kalil.core.food.DrinkCatalog.WATER, 250, 0),
                    app.kalil.core.food.Cup("juice_250", "", "juice", 250, 1),
                ),
            )
            rig.days.setState("2026-11-07", app.kalil.core.day.DayStateKind.COMPLETE)
        }
        val lock = app.kalil.ui.daylock.DayLockViewModel(rig.food.changes.dayLockAsks, rig.days)
        place = Place.WATER
        compose.setContent {
            KalilTheme {
                WaterAreaRoute(onBack = {}, onOpenChanges = {}, viewModel = rig.vm, medVm = rig.medVm)
                app.kalil.ui.daylock.DayLockDialogHost(lock)
            }
        }
        until { rig.vm.state.value.dayComplete }
        val water = hasContentDescription("Log Water · 250 ml", substring = true) and hasClickAction()
        val juice = hasContentDescription("Log Juice", substring = true) and hasClickAction()
        compose.waitUntilAtLeastOneExists(juice, 10_000)
        val journal0 = runBlocking { rig.t.db.changeJournalDao().count() }
        compose.onNode(water).performScrollTo().performClick()
        until { drinks().size == 1 }
        compose.waitForIdle()
        assertThat(
            compose.onAllNodes(androidx.compose.ui.test.hasText("Reopen it and add?", substring = true))
                .fetchSemanticsNodes(),
        ).isEmpty()
        val journal1 = runBlocking { rig.t.db.changeJournalDao().count() }
        assertThat(journal1).isGreaterThan(journal0) // the water is journaled, the day stays closed
        compose.onNode(juice).performScrollTo().performClick()
        val ask = androidx.compose.ui.test.hasText("Reopen it and add?", substring = true)
        compose.waitUntilAtLeastOneExists(ask, 10_000)
        compose.onNode(androidx.compose.ui.test.hasText("Cancel")).performClick()
        compose.waitUntilDoesNotExist(ask, 10_000)
        compose.waitForIdle()
        assertThat(drinks()).hasSize(1)
        assertThat(rig.live()).isEmpty()
        assertThat(runBlocking { rig.t.db.changeJournalDao().count() }).isEqualTo(journal1)
        assertThat(runBlocking { rig.days.get("2026-11-07") }?.state)
            .isEqualTo(app.kalil.core.day.DayStateKind.COMPLETE)
        compose.onNode(juice).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(ask, 10_000)
        compose.onNode(androidx.compose.ui.test.hasText("Reopen and add")).performClick()
        until { drinks().size == 2 && rig.live().size == 1 }
        compose.waitForIdle()
        assertThat(drinks()).hasSize(2)
        assertThat(rig.live()).hasSize(1) // the juice's calories, once
        assertThat(runBlocking { rig.days.get("2026-11-07") }?.state).isNull()
    }

    @Test
    fun `T610 the Water area's Changes is one tap, pre-filtered to its day`() {
        var day: String? = null
        place = Place.WATER
        show { day = it }
        until { !rig.vm.state.value.loading && rig.vm.state.value.day.isNotEmpty() }
        compose.onNodeWithContentDescription("Changes").performClick()
        assertThat(day).isEqualTo("2026-11-07")
    }
}
