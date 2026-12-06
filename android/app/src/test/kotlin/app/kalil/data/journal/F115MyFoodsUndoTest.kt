package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.journal.Kind
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.WriteClock
import app.kalil.food.LibraryRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F1-15 (H1-4) on the real journal: undoing a My foods rename after a second rename is refused („נערך אחרי זה“) —
 * never a revert that writes nothing and is journaled as done.
 */
@RunWith(AndroidJUnit4::class)
class F115MyFoodsUndoTest {
    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)

    @After fun close() = t.close()

    @Test
    fun `F1-15 undo of a rename renamed again since is refused and journals nothing`() = runTest {
        val rice = FoodDefinition("Rice", FoodBasis.PER_100G, 100.0, Nutrients(130.0, 2.7, 28.0, 0.3))
        val id = library.saveFood(app.kalil.food.MyFoodDraft(rice))!!.id
        assertThat(library.rename(id, "Brown rice")).isTrue()
        val first = t.db.changeJournalDao().all().last().groupId
        assertThat(library.rename(id, "Wild rice")).isTrue()
        val count = t.db.changeJournalDao().all().size

        assertThat(changes.revert(first)).isInstanceOf(RevertResult.Changed::class.java)
        assertThat(library.get(id)!!.name).isEqualTo("Wild rice")
        assertThat(t.db.changeJournalDao().all().size).isEqualTo(count)
        assertThat(t.db.changeJournalDao().all().none { it.kind == Kind.REVERT }).isTrue()
    }
}
