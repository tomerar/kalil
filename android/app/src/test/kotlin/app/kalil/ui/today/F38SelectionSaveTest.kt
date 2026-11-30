package app.kalil.ui.today

import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodOrigin
import app.kalil.core.model.MealSlot
import app.kalil.food.LibraryComponent
import app.kalil.food.OwnerSave
import app.kalil.ui.eventually
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/**
 * 007 F38 G2 (review R10): the selection bar's „שמור לאוכל שלי“ through [TodayViewModel.saveSelectedAsMeal] — the one
 * writer, a starred meal, and a taken name asks first (Today's clash dialog), nothing written while it shows.
 */
@RunWith(AndroidJUnit4::class)
class F38SelectionSaveTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) = compose.eventually(check = check)

    private fun rows() = runBlocking { rig.t.db.libraryFoodDao().all() }

    @Test
    fun `F38_G2 the selection save goes through TodayViewModel - a starred meal, and a taken name asks first`() {
        val toast = rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        val egg = rig.log("Egg", 80.0, MealSlot.BREAKFAST)
        val parts = listOf(LibraryComponent("Toast", 100.0, 160.0, 0.0, 0.0, 0.0))
        val old = runBlocking { rig.library.saveOwner(OwnerSave("Toast + Egg", parts + parts, star = true)) }!!
        compose.setContent {
            rig.Today()
            // the same two lines TodayRoute wires (the rig renders TodayScreen only)
            val clash = rig.vm.saveClash.collectAsState().value
            clash?.let { app.kalil.ui.library.SaveClashDialog(it.prompt, rig.vm::onSaveClash) }
        }
        until { rig.vm.state.value.let { !it.loading } }
        compose.runOnIdle {
            rig.vm.select(toast)
            rig.vm.toggle(egg)
        }
        until { rig.vm.selection.value.size == 2 }
        compose.runOnIdle { rig.vm.saveSelectedAsMeal("toast + egg") }
        until { rig.vm.saveClash.value != null }
        assertThat(rig.vm.saveClash.value!!.prompt.canUpdate).isTrue() // his own meal of the same shape
        compose.onNodeWithText("Update it").assertExists() // Today shows the dialog
        assertThat(rows()).hasSize(1) // nothing written while it asks
        compose.onNodeWithText("Save as new").performClick()
        until { rows().size == 2 }
        val meal = rows().single { it.id != old.foodId }
        assertThat(meal.name).isEqualTo("toast + egg (2)")
        assertThat(meal.isMeal).isTrue()
        assertThat(meal.favorite).isTrue() // a meal from the selection stays starred (1.5.0)
        assertThat(meal.origin).isEqualTo(FoodOrigin.OWNER)
        assertThat(meal.kcalPerServing).isEqualTo(240.0)
        assertThat(rig.library.components(meal).map { it.name }).containsExactly("Toast", "Egg")
        assertThat(rig.live()).hasSize(2) // saving never changes the day
    }
}
