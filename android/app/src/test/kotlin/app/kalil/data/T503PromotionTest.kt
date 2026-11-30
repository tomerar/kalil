package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSerializer
import app.kalil.backup.RestoreMode
import app.kalil.core.food.search.FoodSearch
import app.kalil.core.food.search.SearchFood
import app.kalil.core.model.FoodOrigin
import app.kalil.data.repo.FoodRepository
import app.kalil.food.BankFoods
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoods
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** 006 T503 (FR-B07, A-2, A-4, A-16): a bank food becomes his own row on its first log. */
@RunWith(AndroidJUnit4::class)
class T503PromotionTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val apple = TestBank.food("apple")
    private val appleId = BankFoods.promotedId("apple")
    private val dao = t.db.libraryFoodDao()

    @After fun close() = t.close()

    private suspend fun logApple(
        amount: FoodAmount = FoodAmount.Portion(
            "יחידה בינונית",
            1.0,
        ),
        hebrew: Boolean = true,
    ) =
        library.logBank(apple, hebrew, amount)!!

    @Test
    fun `F36_G1 first log of a bank food - one row per 100 g with portions, the bank link and the last amount`() =
        runTest {
            val entry = food.get(logApple().entryId)!!
            val rows = dao.all()
            assertThat(rows).hasSize(1)
            val row = rows.single()
            assertThat(row.id).isEqualTo(appleId)
            assertThat(row.name).isEqualTo("תפוח")
            assertThat(row.basis).isEqualTo("per100g")
            assertThat(row.servingGrams).isEqualTo(100.0)
            assertThat(row.kcalPerServing).isEqualTo(52.0)
            assertThat(row.origin).isEqualTo(FoodOrigin.LEARNED)
            assertThat(MyFoods.portions(row.servingsJson).first().name).isEqualTo("יחידה בינונית")
            assertThat(MyFoods.aliases(row.aliasesJson)).containsAtLeast("Apple", "bank:apple")
            assertThat(row.lastQty).isEqualTo(1.0)
            assertThat(row.lastGrams).isEqualTo(147.0)
            assertThat(row.useCount).isEqualTo(1)
            val item = entry.items.single()
            assertThat(item.libraryFoodId).isEqualTo(appleId)
            assertThat(item.kcal).isWithin(0.01).of(52 * 1.47)
            assertThat(item.unit).isEqualTo("יחידה בינונית")
        }

    @Test
    fun `F36_G2 a second log only counts a use - the values are unchanged`() = runTest {
        logApple()
        val first = dao.get(appleId)!!
        logApple(FoodAmount.Grams(200.0))
        val second = dao.get(appleId)!!
        assertThat(dao.all()).hasSize(1)
        assertThat(second.useCount).isEqualTo(2)
        assertThat(second.copy(useCount = 1, updatedAt = 0, lastUsedAt = 0, lastQty = null, lastGrams = null))
            .isEqualTo(first.copy(updatedAt = 0, lastUsedAt = 0, lastQty = null, lastGrams = null))
        assertThat(second.lastGrams).isEqualTo(200.0)
    }

    @Test
    fun `F36_R1 Undo of a first log tombstones the row, logging again revives it (A-4)`() = runTest {
        val out = logApple() as app.kalil.data.repo.LogOutcome.Logged
        assertThat(food.undo(out.undo)).isTrue()
        assertThat(dao.get(appleId)!!.deletedAt).isNotNull()
        assertThat(dao.all()).hasSize(1)
        logApple()
        val back = dao.get(appleId)!!
        assertThat(back.deletedAt).isNull()
        assertThat(back.useCount).isEqualTo(1)
        assertThat(dao.all()).hasSize(1)
    }

    @Test
    fun `F36_R2 archived, then picked from the bank - unarchived, not duplicated (A-4)`() = runTest {
        logApple()
        library.setArchived(appleId, true)
        logApple()
        val row = dao.get(appleId)!!
        assertThat(row.archivedAt).isNull()
        assertThat(row.useCount).isEqualTo(2)
        assertThat(dao.all()).hasSize(1)
    }

    @Test
    fun `F36_E2 language switched after promotion - the name stays, the other language matches as an alias (A-16)`() =
        runTest {
            logApple(hebrew = true)
            val row = dao.get(appleId)!!
            assertThat(row.name).isEqualTo("תפוח")
            val index = FoodSearch(
                listOf(SearchFood(row.id, row.name, MyFoods.aliases(row.aliasesJson), useCount = 1)),
                TestBank.foods,
            )
            val r = index.search("apple", t.clock.millis())
            assertThat(r.yours).containsExactly(appleId)
            assertThat(r.bank.map { it.id }).doesNotContain("apple")
            // promoted while in English: the English name, Hebrew as the alias
            val banana = library.logBank(TestBank.food("banana"), hebrew = false, FoodAmount.Grams(100.0))!!
            val b = food.get(banana.entryId)!!.items.single()
            assertThat(dao.get(b.libraryFoodId!!)!!.name).isEqualTo("Banana")
            assertThat(MyFoods.aliases(dao.get(b.libraryFoodId!!)!!.aliasesJson)).contains("בננה")
        }

    private fun serializer(db: TestDb) = BackupSerializer(db.db, db.clock, appVersion = "1.5.0", deviceId = "d")

    @Test
    fun `F36_E1 two backups that both promoted the apple merge into one row (A-4)`() = runTest {
        logApple()
        val other = TestDb()
        try {
            val otherFood = FoodRepository(other.db, other.dayClock)
            LibraryRepository(other.db.libraryFoodDao(), otherFood, other.dayClock).logBank(
                apple,
                true,
                FoodAmount.Grams(120.0),
            )
            val text = serializer(other).export()
            serializer(t).run { restore(parse(text), RestoreMode.MERGE) }
            val apples = dao.all().filter { MyFoods.bankLink(it) == "apple" }
            assertThat(apples).hasSize(1)
            assertThat(apples.single().id).isEqualTo(appleId)
        } finally {
            other.close()
        }
    }

    @Test
    fun `F36_U1 backup then REPLACE restore - his promoted foods are back, the bank is not in the backup`() = runTest {
        logApple()
        val text = serializer(t).export()
        assertThat(text).doesNotContain("\"Pomelo\"") // no bank rows travel
        val fresh = TestDb()
        try {
            serializer(fresh).run { restore(parse(text), RestoreMode.REPLACE) }
            val row = fresh.db.libraryFoodDao().get(appleId)!!
            assertThat(row.name).isEqualTo("תפוח")
            assertThat(MyFoods.bankLink(row)).isEqualTo("apple")
            // and the bank still works: logging it again is a use of the restored row
            val lib =
                LibraryRepository(fresh.db.libraryFoodDao(), FoodRepository(fresh.db, fresh.dayClock), fresh.dayClock)
            lib.logBank(apple, true, FoodAmount.Grams(100.0))
            assertThat(fresh.db.libraryFoodDao().all()).hasSize(1)
            assertThat(fresh.db.libraryFoodDao().get(appleId)!!.useCount).isEqualTo(2)
            assertThat(TestBank.bank().foods()).isNotEmpty()
        } finally {
            fresh.close()
        }
    }

    @Test
    fun `T503 the generated app asset holds exactly the bank csv (buildSrc and core parsers agree, A-17)`() = runTest {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val asset = app.kalil.food.FoodBank(ctx).foods()
        assertThat(asset).isEqualTo(TestBank.foods)
    }

    @Test
    fun `T503 usual rows join items with entry times, copies carry their source's moment (A-3, A-8)`() = runTest {
        val e = logApple().entryId
        val rows = food.usualRows(0)
        assertThat(rows.single().libraryFoodId).isEqualTo(appleId)
        assertThat(rows.single().entryId).isEqualTo(e)
        assertThat(library.lastUnits(listOf(appleId))).containsExactly(appleId, "יחידה בינונית")
    }
}
