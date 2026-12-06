package app.kalil.ui.library

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.journal.BarAction
import app.kalil.food.MyFoodDraft
import app.kalil.ui.eventually
import app.kalil.ui.today.TodayRig
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 011 drift D11-05 (A-10, owner 2026-12-04): My foods' archive and restore, and the quick save to My foods, have one
 * Undo — the change bar's. No snackbar offers a second one; „בטל“ in the bar puts it back.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class D1105MyFoodsBarTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private val rice = FoodDefinition("Rice", FoodBasis.PER_100G, 100.0, Nutrients(130.0, 2.7, 28.0, 0.3))

    private fun row(id: String) = runBlocking { rig.t.db.libraryFoodDao().get(id)!! }

    /** The bar offers „בטל“ for the newest change (not an earlier one still on its way out). */
    private fun barShowsUndo() = compose.eventually {
        val newest = runBlocking { rig.t.db.changeJournalDao().all().last().groupId }
        rig.bar.state.value?.let { it.action == BarAction.Undo && it.group.groupId == newest } == true
    }

    /** My foods as the app shows it, with the change bar under it. */
    @androidx.compose.runtime.Composable
    private fun MyFoodsWithBar(vm: MyFoodsViewModel) = app.kalil.ui.theme.KalilTheme {
        androidx.compose.foundation.layout.Column {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) {
                MyFoodsRoute(onBack = {}, onLogged = {}, onEdit = { _, _, _ -> }, viewModel = vm)
            }
            app.kalil.ui.changes.ChangeBarHost(rig.bar)
        }
    }

    @Test
    fun `archive - the bar offers the Undo and it puts the food back`() {
        val r = runBlocking { rig.library.saveFood(MyFoodDraft(rice))!! }
        val vm = MyFoodsViewModel(SavedStateHandle(), rig.library, rig.undo)
        compose.setContent { MyFoodsWithBar(vm) }
        vm.setArchived(r, true)
        compose.eventually { row(r.id).archivedAt != null }
        barShowsUndo()
        compose.waitForIdle()
        val archived = "moved to the archive" // the 1.8 snackbar's words
        compose.onAllNodesWithText(archived, substring = true).assertCountEquals(0)
        rig.bar.act()
        compose.eventually { row(r.id).archivedAt == null }
    }

    @Test
    fun `restore - the bar's Undo archives it back under its own name`() {
        val r = runBlocking {
            rig.library.saveFood(MyFoodDraft(rice))!!.also { rig.library.setArchived(it.id, true) }
        }
        val vm = MyFoodsViewModel(SavedStateHandle(), rig.library, rig.undo)
        compose.setContent { MyFoodsWithBar(vm) }
        vm.setArchived(row(r.id), false)
        compose.eventually { row(r.id).archivedAt == null }
        barShowsUndo()
        compose.waitForIdle()
        val restored = "is back in My foods" // the 1.8 snackbar's words
        compose.onAllNodesWithText(restored, substring = true).assertCountEquals(0)
        rig.bar.act()
        compose.eventually { row(r.id).archivedAt != null }
        assertThat(row(r.id).name).isEqualTo("Rice")
    }

    /** D20 (D11-05): an edit of a My food is one change on the bar; its Undo puts the old calories back. */
    @Test
    fun `D20 edit - the bar names it and its Undo puts the old calories back`() {
        val r = runBlocking { rig.library.saveFood(MyFoodDraft(rice))!! }
        val vm = MyFoodsViewModel(SavedStateHandle(), rig.library, rig.undo)
        compose.setContent { MyFoodsWithBar(vm) }
        val before = runBlocking { rig.t.db.changeJournalDao().all().map { it.groupId }.toSet() }
        runBlocking {
            rig.library.saveFood(MyFoodDraft(rice.copy(values = Nutrients(150.0, 3.0, 30.0, 0.5)), id = r.id))
        }
        compose.eventually { row(r.id).kcalPerServing == 150.0 }
        barShowsUndo()
        val edit = runBlocking { rig.t.db.changeJournalDao().all() }.filter { it.groupId !in before }
        assertThat(edit.map { it.groupId }.toSet()).hasSize(1) // one change
        compose.waitForIdle()
        compose.onAllNodesWithText("Rice", substring = true).fetchSemanticsNodes().let {
            assertThat(it).isNotEmpty() // the list (and the bar's sentence) name it
        }
        rig.bar.act()
        compose.eventually { row(r.id).kcalPerServing == 130.0 }
        assertThat(row(r.id).name).isEqualTo("Rice")
        assertThat(row(r.id).deletedAt).isNull()
    }

    @Test
    fun `quick save to My foods - no Saved snackbar, the bar's Undo removes the food`() {
        compose.setContent {
            // As the Food route hosts it: the entry events and their snackbar, over the Food area.
            val snackbar = remember { SnackbarHostState() }
            app.kalil.ui.theme.KalilTheme {
                app.kalil.ui.food.EntryEvents(rig.vm, snackbar)
                androidx.compose.material3.SnackbarHost(snackbar)
            }
        }
        compose.runOnIdle { rig.vm.saveQuick("Cake at work", 350.0) }
        compose.eventually { runBlocking { rig.t.db.libraryFoodDao().all() }.any { it.name == "Cake at work" } }
        barShowsUndo()
        compose.waitForIdle()
        compose.onAllNodesWithText("Saved to My foods", substring = true).assertCountEquals(0)
        val id = runBlocking { rig.t.db.libraryFoodDao().all() }.single { it.name == "Cake at work" }.id
        rig.bar.act()
        compose.eventually { row(id).deletedAt != null }
    }
}
