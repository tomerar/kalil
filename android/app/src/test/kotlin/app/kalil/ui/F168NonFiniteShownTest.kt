package app.kalil.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.movement.MovementRepository
import app.kalil.ui.add.MealTray
import app.kalil.ui.add.TRAY_TAG
import app.kalil.ui.add.TrayActions
import app.kalil.ui.add.TrayChange
import app.kalil.ui.add.TrayUi
import app.kalil.ui.deleted.RecentlyDeletedViewModel
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import app.kalil.core.food.MealTray as TrayCore

/**
 * Review 2 RR3 (BUG-102): a damaged row (SQLite keeps ±∞; +∞ and −∞ add up to NaN) never crashes a screen that shows
 * its calories — every shown kcal in ui/ rounds through `roundKcal()` (not a finite number → 0), never `roundToInt()`,
 * which throws on NaN. F1-60 (BUG-094) fixed home; these are the other screens.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F168NonFiniteShownTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun <T> real(block: suspend () -> T): T =
        runBlocking { withContext(Dispatchers.Default) { withTimeout(10_000) { block() } } }

    @Test
    fun `BUG-102 RR3 the meal tray shows a NaN item and a NaN quick add as 0 without a crash`() {
        val items = listOf(TrayCore.Item("e1", "Broken soup", Double.NaN))
        val tray = TrayUi(
            items = items,
            summary = TrayCore.summary(items),
            last = TrayChange.Added("g1", listOf("e1"), quickKcal = Double.NaN),
            slot = MealSlot.LUNCH,
        )
        compose.setContent { KalilTheme { MealTray(tray, TrayActions()) } }
        compose.onNode(hasTestTag(TRAY_TAG)).assertIsDisplayed()
        compose.onNodeWithText("Lunch", substring = true).performClick() // open: the item rows
        compose.onNodeWithText("Broken soup").assertIsDisplayed()
        compose.onNodeWithText("0 kcal").assertIsDisplayed()
    }

    @Test
    fun `BUG-102 RR3 Recently deleted lists a deleted meal whose kcal add up to NaN as 0`() {
        val id = real {
            val items = listOf(
                NewItem("Toast", 50.0, 120.0, 4.0, 20.0, 2.0, ItemOrigin.MANUAL),
                NewItem("Soup", 300.0, 200.0, 8.0, 20.0, 6.0, ItemOrigin.MANUAL),
            )
            val logged = food.log(LogRequest(FoodSource.MANUAL, items, slot = MealSlot.LUNCH)) as LogOutcome.Logged
            t.db.openHelper.writableDatabase.execSQL("UPDATE food_item SET kcal = 1e999 WHERE name = 'Toast'")
            t.db.openHelper.writableDatabase.execSQL("UPDATE food_item SET kcal = -1e999 WHERE name = 'Soup'")
            t.advance(1_000)
            food.softDelete(logged.undo.entryId)
            logged.undo.entryId
        }
        val vm = RecentlyDeletedViewModel(
            food,
            WaterRepository(t.db.waterEntryDao(), t.dayClock),
            WeightRepository(t.db.weightEntryDao(), t.dayClock),
            MovementRepository(t.db, t.dayClock),
            t.dayClock,
        )
        val rows = real { vm.state.first { !it.loading } }.rows
        assertThat(rows.single { it.id == id }.kcal).isEqualTo(0)
    }

    @Test
    fun `BUG-102 RR3 no shown number in ui rounds with roundToInt - only bounded, validated inputs may`() {
        val ui = File("src/main/kotlin/app/kalil/ui")
        assertThat(ui.isDirectory).isTrue()
        // Each of these rounds a value that cannot be NaN: a fraction coerced to 0..1, a typed distance checked to be
        // > 0 and ≤ the cap, the pace slider's own steps.
        val bounded = setOf("TripleRings.kt", "WorkoutDialog.kt", "SetupScreen.kt")
        val bare = ui.walkTopDown().filter { it.isFile && it.extension == "kt" && it.name !in bounded }
            .flatMap { f ->
                f.readLines().mapIndexedNotNull { i, l -> "${f.name}:${i + 1}".takeIf { ".roundToInt()" in l } }
            }
            .toList()
        assertThat(bare).isEmpty()
    }
}
