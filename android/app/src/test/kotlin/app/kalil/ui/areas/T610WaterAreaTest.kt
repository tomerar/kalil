package app.kalil.ui.areas

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.DrinksActions
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.TodayScreen
import app.kalil.ui.today.WaterSheet
import app.kalil.ui.today.scrollTo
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
                Place.TODAY -> {
                    val state by vm.state.collectAsStateWithLifecycle()
                    var sheet by remember { mutableStateOf(false) }
                    TodayScreen(state, {}, onOpenWater = { sheet = true }, onAddWater = vm::addWater)
                    if (sheet) {
                        WaterSheet(
                            state,
                            DrinksActions(
                                onAdd = { d, ml, n -> vm.addDrink(d, ml, n) },
                                onRemoveLast = vm::removeLastDrink,
                                onRemove = vm::removeWater,
                                onEdit = vm::editDrink,
                                onSaveCups = vm::saveCups,
                            ),
                        ) { sheet = false }
                    }
                }
                Place.WATER -> WaterAreaRoute(onBack = {}, onOpenChanges = onChanges, viewModel = vm)
            }
        }
    }

    private fun cd(text: String) = compose.onNode(hasContentDescription(text, substring = true) and hasClickAction())

    private fun openSheet() {
        compose.scrollTo("Drinks")
        compose.onNode(hasText("Drinks") and hasClickAction()).tap()
    }

    private fun measure(place: Place, block: () -> Unit): Int {
        compose.runOnIdle { this.place = place }
        compose.waitForIdle()
        taps = 0
        block()
        return taps
    }

    @Test
    fun `SC-H4 a coffee cup and the minus - the Water area never takes more taps than Today`() {
        show()
        val today = measure(Place.TODAY) {
            openSheet()
            cd("Log Coffee · 200 ml").performScrollTo().tap()
            until { drinks().size == 1 }
        }
        val area = measure(Place.WATER) {
            cd("Log Coffee · 200 ml").performScrollTo().tap()
            until { drinks().size == 2 }
        }
        assertThat(today).isEqualTo(2)
        assertThat(area).isAtMost(today - 1) // + the home card's tap later = Today's count
        val todayMinus = measure(Place.TODAY) {
            openSheet()
            cd("Remove the last drink").performScrollTo().tap()
            until { drinks().size == 1 }
        }
        val areaMinus = measure(Place.WATER) {
            cd("Remove the last drink").performScrollTo().tap()
            until { drinks().isEmpty() }
        }
        assertThat(areaMinus).isAtMost(todayMinus - 1)
    }

    @Test
    fun `F64_G4 the Water area's Changes is one tap, pre-filtered to its day`() {
        var day: String? = null
        place = Place.WATER
        show { day = it }
        until { !rig.vm.state.value.loading && rig.vm.state.value.day.isNotEmpty() }
        compose.onNodeWithContentDescription("Changes").performClick()
        assertThat(day).isEqualTo("2026-11-07")
    }
}
