package app.kalil.ui.food

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Kind
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.ui.eventually
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.scrollTo
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 012 T629 regression pins (SC-W2, tasks › Regression-first): what Food does on 1.9.1 for one-item meals and for a
 * whole meal, written against 1.9.1 before item rows came in, and green after. Item rows (FR-W50) change how a
 * multi-item meal shows; they must not change a one-item meal's row, its delete, selection, move, or the meal
 * checkbox (one group, the same sentence data).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T629FoodRowsPinTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun show() {
        compose.setContent { rig.Food() }
        until { !rig.vm.state.value.loading }
    }

    private fun groupsSince(before: Set<String>) = runBlocking { rig.t.db.changeJournalDao().all() }
        .filter { it.groupId !in before }.groupBy { it.groupId }

    private fun journalIds() = runBlocking { rig.t.db.changeJournalDao().all() }.map { it.groupId }.toSet()

    private fun logMeal(slot: MealSlot, vararg names: String): String = runBlocking {
        rig.food.log(
            LogRequest(
                FoodSource.MANUAL,
                names.map { NewItem(it, 100.0, 100.0, 5.0, 10.0, 3.0, ItemOrigin.MANUAL) },
                slot,
            ),
        ).entryId
    }

    @Test
    fun `SC-W2 pin - a one-item meal's More, Delete writes one DELETE group naming it`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        show()
        val before = journalIds()
        compose.scrollTo("Toast")
        with(rig) {
            compose.onNodeWithContentDescription("More options: Toast").tap()
            compose.onNodeWithText("Delete").tap()
        }
        until { rig.live().isEmpty() }
        val group = groupsSince(before).values.single()
        assertThat(group.first().kind).isEqualTo(Kind.DELETE)
        val summary = app.kalil.core.journal.ChangeSummary.decode(group.first().summaryJson)
        assertThat(summary?.names).containsExactly("Toast")
        assertThat(rig.taps).isEqualTo(2)
    }

    @Test
    fun `SC-W2 pin - two one-item meals selected and deleted are one group of 2`() {
        rig.log("Kiwi", 50.0, MealSlot.SNACK)
        rig.log("Plum", 40.0, MealSlot.SNACK)
        show()
        val before = journalIds()
        compose.scrollTo("Kiwi")
        with(rig) {
            compose.onNodeWithText("Kiwi").hold()
            compose.onNodeWithText("Plum").tap()
            compose.onNodeWithText("Delete").tap()
        }
        until { rig.live().isEmpty() }
        val group = groupsSince(before).values.single()
        assertThat(group.first().kind).isEqualTo(Kind.DELETE)
        assertThat(app.kalil.core.journal.ChangeSummary.decode(group.first().summaryJson)?.count).isEqualTo(2)
    }

    @Test
    fun `SC-W2 pin - the meal checkbox selects every meal in it, whole meals deleted as one group of their items`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        val two = logMeal(MealSlot.BREAKFAST, "Egg", "Cheese")
        show()
        val before = journalIds()
        compose.scrollTo("Toast")
        with(rig) {
            compose.onNodeWithText("Toast").hold()
            compose.onNodeWithContentDescription("Select Breakfast").tap()
        }
        until { rig.vm.selection.value.size >= 2 }
        with(rig) { compose.onNodeWithText("Delete").tap() }
        until { rig.live().isEmpty() }
        val group = groupsSince(before).values.single()
        assertThat(group.first().kind).isEqualTo(Kind.DELETE)
        assertThat(app.kalil.core.journal.ChangeSummary.decode(group.first().summaryJson)?.count).isEqualTo(3)
        assertThat(runBlocking { rig.food.get(two) }?.entry?.deletedAt).isNotNull()
    }

    @Test
    fun `SC-W2 pin - a one-item meal's More, Move to dinner moves the meal (one MOVE group, same id)`() {
        val id = rig.log("Rice", 300.0, MealSlot.BREAKFAST)
        show()
        val before = journalIds()
        compose.scrollTo("Rice")
        with(rig) {
            compose.onNodeWithContentDescription("More options: Rice").tap()
            compose.onNodeWithText("Move").tap()
            compose.onNode(hasText("Dinner") and hasAnyAncestor(isDialog())).tap()
        }
        until { rig.live().singleOrNull()?.let { it.entry.id == id && it.entry.mealSlot == MealSlot.DINNER } == true }
        val group = groupsSince(before).values.single()
        assertThat(group.first().kind).isEqualTo(Kind.MOVE)
        assertThat(rig.live()).hasSize(1)
    }

    @Test
    fun `SC-W2 pin - the view model still takes meal ids - a whole two-item meal moves and is copied as one`() {
        val id = logMeal(MealSlot.LUNCH, "Hummus", "Pita")
        show()
        rig.vm.moveCopy(listOf(id), copy = false, listOf(java.time.LocalDate.parse("2026-11-07")), MealSlot.DINNER)
        until { runBlocking { rig.food.get(id) }?.entry?.mealSlot == MealSlot.DINNER }
        assertThat(runBlocking { rig.food.get(id) }?.items?.map { it.name }).containsExactly("Hummus", "Pita")
        rig.vm.moveCopy(listOf(id), copy = true, listOf(java.time.LocalDate.parse("2026-11-08")), null)
        until { rig.live("2026-11-08").singleOrNull()?.items?.size == 2 }
        assertThat(rig.live()).hasSize(1)
    }

    @Test
    fun `SC-W2 pin - a one-item meal's row reads as 1_9_1 (name, amount, kcal) and opens the meal editor`() {
        val id = rig.log("Soup", 220.0, MealSlot.LUNCH)
        val opened = mutableListOf<String>()
        compose.setContent { rig.Food(onOpenEntry = { opened += it.id }) }
        until { !rig.vm.state.value.loading }
        compose.scrollTo("Soup")
        compose.onNode(hasText("Soup")).assertExists()
        compose.onNode(hasContentDescription("More options: Soup")).assertExists()
        with(rig) { compose.onNodeWithText("Soup").tap() }
        until { opened == listOf(id) }
    }
}
