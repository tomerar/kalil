package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodOrigin
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.food.LibraryRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 006 T503 regression-first (Goldfish #1, A-1, A-3): `learn()` never rewrites a row that has a `basis` or a `bank:`
 * link
 * (nor an OWNER row) — it only counts a use and remembers the grams; and it writes the row id back onto its item.
 * Written against 1.4.4's API so it runs red there.
 */
@RunWith(AndroidJUnit4::class)
class T503LearnRegressionTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)

    @After fun close() = t.close()

    /** "תפוח" as a promoted bank food is stored: per 100 g, its portions, the English name and the bank link. */
    private val promoted = LibraryFoodEntity(
        "promoted-apple",
        1,
        1,
        null,
        "תפוח",
        aliasesJson = """["Apple","bank:apple"]""",
        servingGrams = 100.0,
        kcalPerServing = 52.0,
        proteinG = 0.3,
        carbsG = 11.4,
        fatG = 0.2,
        basis = "per100g",
        servingsJson = """[{"name":"יחידה בינונית","grams":147.0}]""",
        useCount = 1,
        lastUsedAt = 1,
        lastQty = 1.0,
        lastGrams = 147.0,
    )

    private fun claude(name: String, grams: Double, kcal: Double) = LogRequest(
        FoodSource.CLAUDE,
        listOf(NewItem(name, grams, kcal, 1.0, 20.0, 0.5, ItemOrigin.AI)),
        aiStatus = AiStatus.CONFIRMED,
        learn = true,
    )

    @Test
    fun `F36_B1 promoted apple then a Claude import of 150 g - the per-100 g row is unchanged (A-1)`() = runTest {
        t.db.libraryFoodDao().upsert(promoted)
        val entry = food.log(claude("תפוח", 150.0, 90.0)).entryId
        val row = t.db.libraryFoodDao().get(promoted.id)!!
        assertThat(row.kcalPerServing).isEqualTo(52.0)
        assertThat(row.servingGrams).isEqualTo(100.0)
        assertThat(row.basis).isEqualTo("per100g")
        assertThat(row.aliasesJson).contains("bank:apple")
        assertThat(row.useCount).isEqualTo(2)
        assertThat(row.lastGrams).isEqualTo(150.0) // the grams are remembered
        // "+" logs from the bank's values (52 kcal / 100 g), never Claude's 90 kcal
        val plus = food.get(library.quickLog(promoted.id)!!.entryId)!!
        assertThat(plus.items.single().kcal).isWithin(0.01).of(78.0)
        // A-3: the Claude item now points at his row
        assertThat(food.get(entry)!!.items.single().libraryFoodId).isEqualTo(promoted.id)
    }

    @Test
    fun `F36_B1 a learned per-100 g row without a link is not rewritten either (A-1 basis)`() = runTest {
        t.db.libraryFoodDao().upsert(promoted.copy(aliasesJson = "[]"))
        food.log(claude("תפוח", 150.0, 90.0))
        assertThat(t.db.libraryFoodDao().get(promoted.id)!!.kcalPerServing).isEqualTo(52.0)
    }

    @Test
    fun `T503 an OWNER row only counts the use (as in 1_4)`() = runTest {
        t.db.libraryFoodDao().upsert(promoted.copy(origin = FoodOrigin.OWNER, aliasesJson = "[]"))
        food.log(claude("תפוח", 150.0, 90.0))
        val row = t.db.libraryFoodDao().get(promoted.id)!!
        assertThat(row.kcalPerServing).isEqualTo(52.0)
        assertThat(row.useCount).isEqualTo(2)
    }

    @Test
    fun `T503 a plain learned row still learns the new values (FR-005 unchanged) and is linked (A-3)`() = runTest {
        val first = food.log(claude("סלט של אמא", 200.0, 180.0)).entryId
        val id = food.get(first)!!.items.single().libraryFoodId
        assertThat(id).isNotNull()
        food.log(claude("סלט של אמא", 250.0, 220.0))
        val row = t.db.libraryFoodDao().get(id!!)!!
        assertThat(row.kcalPerServing).isEqualTo(220.0)
        assertThat(row.useCount).isEqualTo(2)
    }
}
