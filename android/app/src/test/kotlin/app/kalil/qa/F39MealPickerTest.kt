package app.kalil.qa

import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.data.testAddFood
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvents
import app.kalil.ui.components.MEAL_PICKER_COMPACT_TAG
import app.kalil.ui.components.MealPicker
import app.kalil.ui.components.MealPickerCompact
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant

/** 007 F39 E1/E2/R1 — the one meal picker (T521, FR-M22, FR-M23, A-11, A-26). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F39MealPickerTest {
    @get:Rule val compose = createComposeRule()

    private var t = TestDb()
    private val dbs = mutableListOf(t)

    /** QA-23: every view model this test builds, stopped before the databases close (TestDbCloseTest). */
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    /**
     * Every database this test opened, closed once the screen is idle and the view models are stopped. QA-23: they
     * were never stopped — one still re-reading its library (WhileSubscribed keeps it 5 s) met the closed database
     * and failed F39_E1 in a full run ("connection pool has been closed").
     */
    @After fun close() {
        shown.value = null // nothing on screen reads a view model any more
        compose.waitForIdle()
        app.kalil.ui.today.stopViewModels(made)
        dbs.forEach { db -> runCatching { db.close() } }
    }

    /** His default meal windows (onboarding), at Bangkok [time] on 2026-11-07. */
    private fun at(time: String): TestDb {
        t = TestDb(Instant.parse("2026-11-07T$time:00+07:00")).also { dbs += it }
        val now = t.clock.millis()
        runBlocking {
            t.db.mealWindowDao().upsertAll(
                app.kalil.core.habits.DefaultSchedule.mealWindows.map {
                    MealWindowEntity(it.slot.name, now, now, null, it.slot.name, it.slot, it.startMin, it.endMin)
                },
            )
        }
        return t
    }

    private fun addFood(slot: MealSlot? = null, day: String? = null): app.kalil.ui.add.AddFoodViewModel {
        val food = FoodRepository(t.db, t.dayClock)
        val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
        return testAddFood(
            SavedStateHandle(mapOf("slot" to slot?.name, "day" to day)),
            library,
            UndoEvents(),
            food,
            t,
            bank = emptyList(),
        ).also { made += it }
    }

    /** The picker on screen, fed by the view model (its state is shared while subscribed). */
    private fun slotOf(vm: app.kalil.ui.add.AddFoodViewModel): MealSlot? {
        shown.value = vm
        compose.eventually { vm.state.value.slot != null }
        return vm.state.value.slot
    }

    private val shown = androidx.compose.runtime.mutableStateOf<app.kalil.ui.add.AddFoodViewModel?>(null)

    private fun picker() = compose.setContent {
        KalilTheme {
            shown.value?.let { vm ->
                val s = vm.state.collectAsState().value
                MealPicker(s.slot, {})
            }
        }
    }

    @Test
    fun `F39_E1 at 13-00 Add food preselects lunch, the dinner plus preselects dinner`() {
        at("13:00")
        picker()
        assertThat(slotOf(addFood())).isEqualTo(MealSlot.LUNCH)
        compose.onNodeWithText("Lunch").assertIsDisplayed()
        assertThat(slotOf(addFood(MealSlot.DINNER))).isEqualTo(MealSlot.DINNER)
    }

    @Test
    fun `F39_E1 15-30 between windows - Other, and a back-filled day from the FAB - Other`() {
        at("15:30") // F39 E1 says 16:30, which is inside the default snack window (16:30–17:30)
        picker()
        assertThat(slotOf(addFood())).isEqualTo(MealSlot.OTHER)
        at("13:00")
        assertThat(slotOf(addFood(day = "2026-11-05"))).isEqualTo(MealSlot.OTHER)
    }

    @Test
    fun `F39_E1 the compact form shows the meal and changing it there changes the meal`() {
        var slot = MealSlot.DINNER
        compose.setContent { KalilTheme { Surface { MealPickerCompact(slot, { slot = it }) } } }
        compose.onNodeWithText("For dinner").assertIsDisplayed()
        compose.onNodeWithTag(MEAL_PICKER_COMPACT_TAG).performClick()
        compose.eventually { runCatching { compose.onNodeWithText("Lunch").assertExists() }.isSuccess }
        compose.onNodeWithText("Lunch").performClick()
        compose.eventually { slot == MealSlot.LUNCH }
        assertThat(slot).isEqualTo(MealSlot.LUNCH)
    }

    @Test
    @Config(qualifiers = "iw-w320dp-h700dp-xxhdpi", fontScale = 2.0f)
    fun `F39_E2 Hebrew at 200 percent - at most 2 rows, nothing clipped, Other shown when it is the meal`() {
        compose.setContent { KalilTheme { Surface { MealPicker(MealSlot.OTHER, {}) } } }
        val names = listOf("ארוחת בוקר", "ארוחת צהריים", "נשנוש", "ארוחת ערב", "אחר")
        val tops = names.map { name ->
            val node = compose.onNode(hasText(name))
            node.assertIsDisplayed()
            node.getBoundsInRoot().top
        }
        assertThat(tops.distinct().size).isAtMost(2)
    }

    @Test
    fun `F39_E2 no Other chip while the meal is one of the four`() {
        compose.setContent { KalilTheme { Surface { MealPicker(MealSlot.LUNCH, {}) } } }
        assertThat(compose.onAllNodes(hasText("Other")).fetchSemanticsNodes()).isEmpty()
        assertThat(compose.onAllNodes(hasText("By the time")).fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun `F39_E3 once Other was shown it stays after picking another meal, so he can go back`() {
        var slot by androidx.compose.runtime.mutableStateOf(MealSlot.OTHER)
        compose.setContent { KalilTheme { Surface { MealPicker(slot, { slot = it }) } } }
        compose.onNodeWithText("Other").assertIsDisplayed()
        compose.onNodeWithText("Lunch").performClick()
        compose.waitForIdle()
        assertThat(slot).isEqualTo(MealSlot.LUNCH)
        compose.onNodeWithText("Other").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertThat(slot).isEqualTo(MealSlot.OTHER)
    }
}
