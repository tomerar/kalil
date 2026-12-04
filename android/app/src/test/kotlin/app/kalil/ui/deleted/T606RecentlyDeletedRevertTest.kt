package app.kalil.ui.deleted

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Kind
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.movement.MovementRepository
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
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 011 T606 (C-7): Recently deleted stays; a 1.9 delete is restored as the revert of its journal group, a delete with
 * no group (made before 1.9) by the old path.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class T606RecentlyDeletedRevertTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun <T> real(block: suspend () -> T): T =
        runBlocking { withContext(Dispatchers.Default) { withTimeout(10_000) { block() } } }

    private fun vm() = RecentlyDeletedViewModel(
        food,
        WaterRepository(t.db.waterEntryDao(), t.dayClock),
        WeightRepository(t.db.weightEntryDao(), t.dayClock),
        MovementRepository(t.db, t.dayClock),
        t.dayClock,
    )

    private fun soup() = real {
        food.log(FoodSource.MANUAL, listOf(NewItem("Lentil soup", 350.0, 280.0, 16.0, 40.0, 5.0, ItemOrigin.MANUAL)))
    }

    @Test
    fun `T606 C-7 a 1_9 delete comes back as the revert of its group`() {
        val id = soup()
        real { food.softDelete(id) }
        val vm = vm()
        val row = real { vm.state.first { !it.loading } }.rows.single()
        real { vm.restore(row).join() }
        assertThat(real { food.get(id) }!!.entry.deletedAt).isNull()
        val rows = real { t.db.changeJournalDao().all() }
        val delete = rows.first { it.kind == Kind.DELETE }.groupId
        assertThat(rows.filter { it.kind == Kind.REVERT }.map { it.revertsGroupId }.distinct()).containsExactly(delete)
    }

    @Test
    fun `T606 C-7 a delete from before 1_9 (no journal group) still restores by the old path`() {
        val id = soup()
        real {
            t.db.changeJournalDao().clearAll() // as if logged and deleted by 1.8
            t.db.foodEntryDao().get(id)!!.let { e ->
                t.db.foodEntryDao().upsert(e.copy(deletedAt = e.updatedAt + 1, updatedAt = e.updatedAt + 1))
            }
            t.db.changeJournalDao().clearAll()
        }
        val vm = vm()
        val row = real { vm.state.first { !it.loading } }.rows.single()
        real { vm.restore(row).join() }
        assertThat(real { food.get(id) }!!.entry.deletedAt).isNull()
    }
}
