package app.kalil.ui.changes

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.NewItem
import app.kalil.food.UndoEvent
import app.kalil.ui.edit.EditEntryViewModel
import app.kalil.ui.today.TodayRig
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/**
 * 011 review R3 (FR-H42, A-10, owner 2026-12-04 "never two Undo surfaces for one change"): every Undo event of a
 * journaled change is built inside that change, so it carries the group — the host sends it to the change bar (no
 * timed snackbar beside it), and its Undo (the bar, the close-day sheet) is the journal revert, so the redo chain
 * holds.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class R3OneUndoSurfaceTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var rig: TodayRig

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        rig = TodayRig(tmp.newFolder())
    }

    @After fun close() {
        Dispatchers.resetMain()
        rig.close()
    }

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    private fun last(): UndoEvent = rig.undo.flow.replayCache.last()

    private fun groups(): Set<String> = runBlocking { rig.t.db.changeJournalDao().all().map { it.groupId }.toSet() }

    /** The one group journaled since [before] (the test clock stands still: every group has the same `at`). */
    private fun newGroup(before: Set<String>): String = (groups() - before).single()

    /** Waits for [check] (a view model writes on its own scope). */
    private fun until(check: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!check() && System.currentTimeMillis() < end) Thread.sleep(20)
        assertThat(check()).isTrue()
    }

    private fun dayChange() = (rig.undo.flow.replayCache.lastOrNull() as? UndoEvent.DayChanged)?.change

    @Test
    fun `F61_G2 R3 the editor's delete offers its Undo with the change's group - the bar, not a snackbar`() {
        val id = runBlocking { rig.food.log(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH) }
        val vm = EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), rig.food, rig.undo, rig.t.dayClock)
        runBlocking { withContext(Dispatchers.Default) { withTimeout(10_000) { vm.state.first { it.form != null } } } }
        val known = groups()
        vm.delete()
        until { groups().size == known.size + 1 && rig.undo.flow.replayCache.lastOrNull() is UndoEvent.Deleted }
        assertThat(last().groupId).isEqualTo(newGroup(known))
    }

    @Test
    fun `R3 Today's delete, reopen and unskip offer their Undo with the change's group`() {
        val day = rig.t.dayClock.let { runBlocking { it.today() } }
        val id = runBlocking { rig.food.log(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH) }
        val vm = rig.vm
        val watch = kotlinx.coroutines.CoroutineScope(Dispatchers.Default).launch { vm.state.collect { } }
        until { vm.state.value.day.isNotEmpty() }
        var known = groups()
        vm.deleteEntry(id)
        until { rig.undo.flow.replayCache.lastOrNull() is UndoEvent.Deleted }
        assertThat(last().groupId).isEqualTo(newGroup(known))

        runBlocking { rig.days.skip(day, setOf(MealSlot.BREAKFAST)) }
        known = groups()
        vm.unskip(MealSlot.BREAKFAST)
        until { dayChange() == app.kalil.food.DayChange.UNSKIPPED }
        assertThat(last().groupId).isEqualTo(newGroup(known))

        runBlocking { rig.days.setState(day, app.kalil.core.day.DayStateKind.COMPLETE) }
        known = groups()
        vm.reopenDay()
        until { dayChange() == app.kalil.food.DayChange.REOPENED }
        assertThat(last().groupId).isEqualTo(newGroup(known))
        watch.cancel()
    }

    @Test
    fun `R3 closing the day from the sheet gives the bar the change once - its sheet Undo reverts the group`() {
        val day = runBlocking { rig.t.dayClock.today() }
        runBlocking { rig.food.log(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH) }
        rig.closeHandle["closeDay.day"] = day
        val vm = rig.closeVm
        val watch = kotlinx.coroutines.CoroutineScope(Dispatchers.Default).launch { vm.state.collect { } }
        until { vm.state.value.data != null }
        val sheet = mutableListOf<app.kalil.ui.closeday.SheetUndo>()
        val job = kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined).launch { vm.undo.collect { sheet += it } }
        var known = groups()
        vm.skip(MealSlot.BREAKFAST)
        until { sheet.isNotEmpty() }
        job.cancel()
        assertThat(sheet.single().event.groupId).isEqualTo(newGroup(known))

        known = groups()
        vm.close()
        until { dayChange() != null }
        val closed = last()
        assertThat(closed.groupId).isEqualTo(newGroup(known))
        known = groups()
        // The sheet's (or the bar's) Undo is the journal revert: a REVERT group, so the bar can redo it.
        runBlocking { rig.food.undo(closed) }
        val revert = runBlocking { rig.t.db.changeJournalDao().all() }.filter { it.groupId == newGroup(known) }
        assertThat(revert.first().kind).isEqualTo(app.kalil.core.journal.Kind.REVERT)
        assertThat(revert.first().revertsGroupId).isEqualTo(closed.groupId)
        watch.cancel()
    }
}
