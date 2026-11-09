package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.NamedPortion
import app.kalil.core.food.Nutrients
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** T407 (owner request): every log path keeps the count and unit ("2 slices · 60 g"); grams stay the kcal source. */
@RunWith(AndroidJUnit4::class)
class T407QtyUnitTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)

    @After fun close() = t.close()

    private val bread = FoodDefinition(
        "Bread",
        FoodBasis.PER_100G,
        100.0,
        Nutrients(250.0, 9.0, 47.0, 3.0),
        portions = listOf(NamedPortion("slice", 30.0)),
    )

    private suspend fun item(o: LogOutcome?) = food.get(o!!.entryId)!!.items.single()

    @Test
    fun `T407 qty-unit a named portion logs as 2 slices, 60 g, and re-logs the same`() = runTest {
        val b = library.saveFood(MyFoodDraft(bread))!!
        val first = item(library.logMyFood(b.id, FoodAmount.Portion("slice", 2.0)))
        assertThat(first.qty).isEqualTo(2.0)
        assertThat(first.unit).isEqualTo("slice")
        assertThat(first.grams).isEqualTo(60.0)
        assertThat(first.kcal).isWithin(1e-9).of(150.0)

        val again = item(library.quickLog(b.id))
        assertThat(listOf(again.qty, again.unit, again.grams)).containsExactly(2.0, "slice", 60.0).inOrder()
    }
}
