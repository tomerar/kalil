package app.kalil.ui.changes

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Kind
import app.kalil.core.journal.RowAction
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WriteClock
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * 011 T606 (FR-H43, ux §7, C1, F62, A-31): the changes sheet over a real journal — a past day's change lists today and
 * on that day; an older change is undone while newer ones exist; a refused Undo says so and writes nothing; „רק
 * מחיקות“; the empty day; the info line after a restore.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ChangesViewModelTest {
    @get:Rule val tmp = TemporaryFolder()

    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val journal = ChangeJournalRepository(t.db, changes)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    /** QA-23: every view model this test builds, stopped before the database closes (TestDbCloseTest). */
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    @After fun close() {
        app.kalil.ui.today.stopViewModels(made) // BUG-156: before Main is reset
        Dispatchers.resetMain()
        t.close()
    }

    private fun today() = runBlocking { t.dayClock.today() }

    private fun log(name: String, day: String? = null) = runBlocking {
        food.log(
            LogRequest(
                FoodSource.MANUAL,
                listOf(NewItem(name, 100.0, 100.0, 5.0, 5.0, 5.0, ItemOrigin.MANUAL)),
                MealSlot.SNACK,
                day = day,
            ),
        ).entryId
    }

    private fun ChangesViewModel.until(check: (ChangesUi) -> Boolean): ChangesUi {
        val end = System.currentTimeMillis() + WAIT_MS
        while (state.value?.let(check) != true && System.currentTimeMillis() < end) Thread.sleep(POLL_MS)
        assertWithMessage("${state.value}").that(state.value?.let(check)).isTrue()
        return state.value!!
    }

    private fun ChangesUi.names() = rows.map { it.summary?.names?.firstOrNull() }

    @Test
    fun `F62_E1 T606 C1 a change to a past day lists today and on that day`() {
        val past = LocalDate.parse(today()).minusDays(3).toString()
        log("Old soup", day = past)
        log("Toast")
        val vm = ChangesViewModel(journal, t.dayClock).also { made += it }
        assertThat(vm.until { it.rows.size == 2 }.names()).containsExactly("Toast", "Old soup").inOrder()
        vm.showDay(past)
        assertThat(vm.until { it.day == past }.names()).containsExactly("Old soup")
        assertThat(vm.state.value!!.days.map { it.first }).containsAtLeast(today(), past)
    }

    @Test
    fun `F62_M1 T606 undo an older change while newer ones exist - the row shows when, a refused one writes nothing`() {
        val a = log("Apple")
        val b = log("Bread")
        runBlocking { food.softDeleteMany(listOf(a)) }
        val vm = ChangesViewModel(journal, t.dayClock).also { made += it }
            .also { it.tapWindowMs = 0 } // scripted taps (R11 aside)
        val rows = vm.until { it.rows.size == 3 }.rows
        val addB = rows.single { it.summary?.names == listOf("Bread") && it.row.group.kind == Kind.ADD }
        assertThat(addB.row.action).isEqualTo(RowAction.Remove)
        vm.revert(addB.row.group.groupId) // older than the delete of Apple
        vm.until { ui -> ui.rows.any { it.row.group.groupId == addB.row.group.groupId && it.row.revertedAt != null } }
        assertThat(runBlocking { food.get(b) }!!.entry.deletedAt).isNotNull()
        assertThat(runBlocking { food.get(a) }!!.entry.deletedAt).isNotNull() // untouched
        // „הסר“ on Apple's add: Apple was deleted since → said, nothing written.
        val addA = vm.state.value!!.rows.single {
            it.summary?.names == listOf("Apple") && it.row.group.kind == Kind.ADD
        }
        val before = runBlocking { t.db.changeJournalDao().count() }
        vm.revert(addA.row.group.groupId)
        vm.until { ui -> ui.rows.any { it.row.group.groupId == addA.row.group.groupId && it.changedSince != null } }
        assertThat(runBlocking { t.db.changeJournalDao().count() }).isEqualTo(before)
    }

    @Test
    fun `F62_R1 T606 deleted only, the empty day, and the info line after a restore`() {
        val a = log("Apple")
        runBlocking { food.softDeleteMany(listOf(a)) }
        val local = DeviceLocalStore(tmp.newFolder())
        runBlocking { local.markJournalReset(t.clock.millis()) }
        val vm = ChangesViewModel(journal, t.dayClock, local).also { made += it }
        vm.until { it.rows.size == 2 && it.afterRestore }
        vm.deletedOnly(true)
        assertThat(vm.until { it.deletedOnly }.rows.map { it.row.group.kind }).containsExactly(Kind.DELETE)
        vm.showDay(LocalDate.parse(today()).minusDays(10).toString())
        assertThat(vm.until { it.day != today() }.rows).isEmpty()
        val fresh = ChangesViewModel(journal, t.dayClock).also { made += it }
        assertThat(fresh.until { it.rows.isNotEmpty() }.afterRestore).isFalse()
    }
}

private const val WAIT_MS = 5_000L
private const val POLL_MS = 20L
