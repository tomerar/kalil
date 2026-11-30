package app.kalil.ui.today

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.food.FoodAmount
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
import org.robolectric.annotation.Config

/**
 * 007 F39 M1 (T527, FR-M19, A-12): the craving sheet offers his usual-now snacks that fit what is left (by their usual
 * amount — a recipe's share, never its pot), and falls back to the ★ foods that fit. Regression-first: 1.5.0 offered
 * only ★ foods by their stored kcal.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F39CravingUsualTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()).also { it.withUsualNow = true } }

    @After fun close() = rig.close()

    /** A 2000 kcal day, so what is left is known (the bar and the soup's share both fit). */
    private fun profile() = runBlocking {
        val now = rig.t.clock.millis()
        app.kalil.data.repo.ProfileRepository(rig.t.db.profileDao(), rig.t.dayClock).save(
            app.kalil.data.entity.ProfileEntity(
                createdAt = now,
                updatedAt = now,
                sex = app.kalil.core.target.Sex.MALE,
                birthYear = 1988,
                heightCm = 178.0,
                activityLevel = app.kalil.core.target.ActivityLevel.LIGHT,
                goalWeightKg = 80.0,
                paceKgPerWeek = 0.5,
                manualTargetKcal = 2000,
                proteinTargetG = 140,
            ),
        )
    }

    private fun loaded() = compose.eventually {
        !rig.vm.state.value.loading &&
            rig.vm.state.value.energy.remainingKcal > 0
    }

    @Test
    fun `F39_M1 the usual snack (a 2000 kcal pot, 300 kcal share) is offered, not the starred bar`() {
        profile()
        val soup = runBlocking {
            rig.library.saveOwner(
                OwnerSave(
                    "Chocolate bar",
                    listOf(LibraryComponent("Chocolate bar", 50.0, 250.0, 3.0, 30.0, 14.0)),
                    star = true,
                ),
            )
            val pot = rig.library.saveRecipe(
                null,
                "Lentil soup",
                listOf(LibraryComponent("Lentils", 1000.0, 2000.0, 90.0, 300.0, 20.0)),
                2000.0,
            )!!
            rig.library.logMyFood(pot.id, FoodAmount.Grams(300.0), MealSlot.SNACK) // 300 kcal, around now
            pot
        }
        compose.setContent { rig.Today() }
        loaded()
        val offered = runBlocking { rig.vm.plannedSnacks() }
        assertThat(offered.map { it.name }).containsExactly("Lentil soup")
        assertThat(offered.single().id).isEqualTo(soup.id)
    }

    @Test
    fun `F39_M1 no usual snack - the starred foods that fit by their usual amount`() {
        profile()
        runBlocking {
            rig.library.saveOwner(
                OwnerSave(
                    "Chocolate bar",
                    listOf(LibraryComponent("Chocolate bar", 50.0, 250.0, 3.0, 30.0, 14.0)),
                    star = true,
                ),
            )
        }
        compose.setContent { rig.Today() }
        loaded()
        assertThat(runBlocking { rig.vm.plannedSnacks() }.map { it.name }).containsExactly("Chocolate bar")
    }
}
