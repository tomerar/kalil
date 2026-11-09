package app.kalil.ui.deleted

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.repo.DrinkOutcome
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.movement.MovementRepository
import app.kalil.ui.components.ltrRun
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

/** FT-02 (S2, G13): a deleted coffee is one row in Recently deleted, named by its type; Restore brings both sides. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class DeletedT419FixesTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val water = WaterRepository(t.db.waterEntryDao(), t.dayClock)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun vm() = RecentlyDeletedViewModel(
        food,
        water,
        WeightRepository(t.db.weightEntryDao(), t.dayClock),
        MovementRepository(t.db, t.dayClock),
        t.dayClock,
    )

    private fun <T> real(block: suspend () -> T): T =
        runBlocking { withContext(Dispatchers.Default) { withTimeout(10_000) { block() } } }

    private fun loaded(vm: RecentlyDeletedViewModel) = real { vm.state.first { !it.loading } }.rows

    private fun kcal() = real { food.observeDay("2026-11-07").first().sumOf { it.kcal } }

    private fun drinks() = real { t.db.waterEntryDao().observeDay("2026-11-07").first() }

    private fun deletedCoffee(): String = real {
        val logged = food.logDrink(DrinkRequest("coffee_milk", 250, "Coffee with milk")) as DrinkOutcome.Logged
        t.advance(1_000)
        food.deleteDrink(logged.undo.entryId)
        logged.undo.entryId
    }

    @Test
    fun `FT-02 a deleted coffee shows once in Recently deleted and restores with its calories`() {
        val id = deletedCoffee()
        assertThat(kcal()).isEqualTo(0.0)
        val vm = vm()
        val rows = loaded(vm)
        assertThat(rows).hasSize(1) // not "Water · 250 ml" plus a food row
        val row = rows.single()
        assertThat(row.kind).isEqualTo(DeletedKind.WATER)
        assertThat(row.id).isEqualTo(id)
        assertThat(row.drink).isEqualTo("coffee_milk")
        assertThat(row.ml).isEqualTo(250)

        t.advance(1_000)
        vm.restore(row)
        compose.waitUntil(10_000) { drinks().size == 1 && kcal() == 100.0 } // the drink and its calories, together
        assertThat(drinks().single().drink).isEqualTo("coffee_milk")
        compose.waitUntil(10_000) { vm.state.value.rows.isEmpty() }
    }

    @Test
    fun `FT-02 a plain water and a meal deleted with its drink stay one row each - restore brings the drink too`() {
        real {
            food.logDrink(DrinkRequest("water", 500, "Water")).let { (it as DrinkOutcome.Logged).undo.entryId }
                .also { food.deleteDrink(it) }
        }
        val rows = loaded(vm())
        assertThat(rows.map { it.kind to it.drink }).containsExactly(DeletedKind.WATER to "water")
        // A meal (two items) deleted from Today is still the meal's row.
        val meal = real {
            food.log(
                FoodSource.MANUAL,
                listOf(
                    NewItem("Toast", 60.0, 160.0, 5.0, 28.0, 2.0, ItemOrigin.MANUAL),
                    NewItem("Egg", 50.0, 70.0, 6.0, 0.0, 5.0, ItemOrigin.MANUAL),
                ),
            ).also { food.softDelete(it) }
        }
        val after = loaded(vm())
        assertThat(after.map { it.kind }).containsExactly(DeletedKind.WATER, DeletedKind.FOOD)
        assertThat(after.single { it.kind == DeletedKind.FOOD }.id).isEqualTo(meal)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `FT-02 FT-07 Hebrew - the row reads קפה עם חלב · 250 מ״ל and Restore is one tap`() {
        var restored: DeletedRow? = null
        val row = DeletedRow(DeletedKind.WATER, "w1", "2026-11-07", 1L, ml = 250, drink = "coffee_milk")
        compose.setContent {
            KalilTheme {
                RecentlyDeletedScreen(RecentlyDeletedUiState(false, listOf(row)), onBack = {}, onRestore = {
                    restored =
                        it
                })
            }
        }
        val title = "קפה עם חלב · ${ltrRun("250")} מ״ל"
        compose.onNode(hasText(title)).assertExists()
        compose.onNode(hasContentDescription("שחזר: $title") and hasClickAction()).performClick()
        assertThat(restored).isEqualTo(row)
    }
}
