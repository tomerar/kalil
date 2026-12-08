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
import kotlinx.coroutines.launch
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

    /** As the app wires it: one writer for every repository. */
    private val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock, food.writeClock, food.changes)

    private fun vm() = RecentlyDeletedViewModel(
        food,
        WaterRepository(t.db.waterEntryDao(), t.dayClock),
        weights,
        MovementRepository(t.db, t.dayClock),
        t.dayClock,
    )

    private fun soup() = real {
        food.log(FoodSource.MANUAL, listOf(NewItem("Lentil soup", 350.0, 280.0, 16.0, 40.0, 5.0, ItemOrigin.MANUAL)))
    }

    @Test
    fun `F61_R1 T606 C-7 a 1_9 delete comes back as the revert of its group`() {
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

    @Test
    fun `R12 restoring one meal of a bulk delete brings back that meal only`() {
        val ids = (1..3).map { soup() }
        real { food.softDeleteMany(ids) }
        val vm = vm()
        val rows = real { vm.state.first { !it.loading } }.rows
        assertThat(rows).hasSize(3)
        real { vm.restore(rows.single { it.id == ids[1] }).join() }
        assertThat(ids.map { real { food.get(it) }!!.entry.deletedAt == null }).containsExactly(false, true, false)
            .inOrder()
        // …and the restore is itself a change („שינויים“ lists it; it can be undone).
        val restore = real { t.db.changeJournalDao().all() }.filter { it.rowId == ids[1] && it.kind != Kind.DELETE }
        assertThat(restore.map { it.kind }).doesNotContain(Kind.REVERT) // never a partial revert of the group
        assertThat(restore.filter { it.kind == Kind.ADD || it.kind == Kind.EDIT }).isNotEmpty()
    }

    @Test
    fun `R4 restoring a deleted weigh-in on a day weighed again keeps one live weigh-in`() {
        val today = real { t.dayClock.today() }
        val old = real { weights.logToday(82.0) }
        real { weights.deleteWeight(old.id) }
        val fresh = real { weights.logToday(81.5) }
        assertThat(fresh.id).isNotEqualTo(old.id)
        val vm = vm()
        val row = real { vm.state.first { !it.loading } }.rows.single { it.id == old.id }
        real { vm.restore(row).join() }
        val live = real { t.db.weightEntryDao().all() }.filter { it.deletedAt == null && it.logicalDay == today }
        assertThat(live.map { it.id }).containsExactly(old.id) // the restored one; the newer one is set aside (DR-04)
    }

    @Test
    fun `D11-03 a restore into a closed day asks - no failure message - and open-and-add restores it once`() {
        val id = soup()
        real { food.softDelete(id) }
        val days =
            app.kalil.data.repo.DayStatusRepository(t.db.dayStatusDao(), t.dayClock, food.writeClock, food.changes)
        val day = real { t.dayClock.today() }
        real { days.setState(day, app.kalil.core.day.DayStateKind.COMPLETE) }
        val vm = vm()
        val row = real { vm.state.first { !it.loading } }.rows.single()
        val messages = mutableListOf<RestoreMessage>()
        val collect = kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined).launch {
            vm.messages.collect { messages += it }
        }
        real { vm.restore(row).join() }
        assertThat(real { food.get(id) }!!.entry.deletedAt).isNotNull()
        assertThat(messages).doesNotContain(RestoreMessage.FAILED)
        val ask = food.changes.dayLockAsks.take()!!
        assertThat(ask.day).isEqualTo(day)
        real {
            days.reopen(ask.day)
            ask.then()
        }
        assertThat(real { food.get(id) }!!.entry.deletedAt).isNull()
        assertThat(real { vm.state.first { !it.loading && it.rows.isEmpty() } }.rows).isEmpty()
        collect.cancel()
    }

    /** BUG-180 (acceptance #6, W-2; R9, A-20): the journal refuses the revert, and the old path must too. */
    @Test
    fun `BUG-180 a deleted Claude meal whose answer was shared again is not restored as a second live copy`() {
        fun claude() = real {
            val out = food.log(
                app.kalil.data.repo.LogRequest(
                    FoodSource.CLAUDE,
                    listOf(NewItem("Apples", 200.0, 104.0, 0.5, 28.0, 0.3, ItemOrigin.AI)),
                    aiStatus = app.kalil.core.model.AiStatus.CONFIRMED,
                    fingerprint = "fp-apples",
                ),
            )
            (out as app.kalil.data.repo.LogOutcome.Logged).entryId
        }
        val first = claude()
        real { food.softDelete(first) }
        val again = claude() // the same answer shared again: logged fresh (the deleted one is not live)
        val vm = vm()
        val row = real { vm.state.first { !it.loading } }.rows.single { it.id == first }
        val messages = mutableListOf<RestoreMessage>()
        val collect = kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined).launch {
            vm.messages.collect { messages += it }
        }

        real { vm.restore(row).join() }

        val live = real { t.db.foodEntryDao().all() }.filter { it.deletedAt == null }
        assertThat(live.map { it.id }).containsExactly(again)
        assertThat(messages).containsExactly(RestoreMessage.ALREADY_ADDED)
        collect.cancel()
    }
}
