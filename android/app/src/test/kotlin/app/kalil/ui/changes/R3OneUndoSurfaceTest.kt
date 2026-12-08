package app.kalil.ui.changes

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.NewItem
import app.kalil.food.UndoEvent
import app.kalil.ui.edit.EditEntryViewModel
import app.kalil.ui.eventuallyIdle
import app.kalil.ui.today.TodayRig
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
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

    /**
     * BUG-156: the rig's view models stop before Main is reset — resetting first raced their work on Main
     * („Dispatchers.Main is used concurrently with setting it“, which then failed the next test's setUp too).
     */
    @After fun close() {
        if (::rig.isInitialized) rig.close()
        Dispatchers.resetMain()
    }

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    private fun last(): UndoEvent = rig.undo.flow.replayCache.last()

    private fun groups(): Set<String> = runBlocking { rig.t.db.changeJournalDao().all().map { it.groupId }.toSet() }

    /** The one group journaled since [before] (the test clock stands still: every group has the same `at`). */
    private fun newGroup(before: Set<String>): String = (groups() - before).single()

    /** Waits for [check] (a view model writes on its own scope). */
    private fun until(check: () -> Boolean) = eventuallyIdle(timeoutMs = 5_000, check = check)

    private fun dayChange() = (rig.undo.flow.replayCache.lastOrNull() as? UndoEvent.DayChanged)?.change

    @Test
    fun `F61_G2 R3 the editor's delete offers its Undo with the change's group - the bar, not a snackbar`() {
        val id = runBlocking { rig.food.log(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH) }
        val vm = EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), rig.food, rig.undo, rig.t.dayClock)
            .also { rig.made += it }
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

    /**
     * F1-40h: every kind of Undo event the food repository hands a screen is built inside its change — so the host
     * sends each one to the change bar, and only a quick-calories log keeps a snackbar (with its own words).
     */
    @Test
    fun `R3 F1-40h every Undo event kind carries the group of the change that made it`() = runBlocking<Unit> {
        val food = rig.food
        val day = rig.t.dayClock.today()
        val kinds = mutableSetOf<String>()

        fun check(event: UndoEvent?) {
            val kind = checkNotNull(event)::class.simpleName!!
            kinds += kind
            assertWithMessage(kind).that(event.groupId).isNotNull()
            assertWithMessage("$kind: its group is in the journal").that(groups()).contains(event.groupId)
        }

        suspend fun log(): UndoEvent.Logged {
            val out = food.log(app.kalil.data.repo.LogRequest(FoodSource.MANUAL, listOf(rice), MealSlot.LUNCH))
            return (out as app.kalil.data.repo.LogOutcome.Logged).undo
        }
        val logged = log()
        check(logged)
        val target = app.kalil.core.food.CopyPlan.Target(java.time.LocalDate.parse(day), MealSlot.DINNER)
        check(food.move(listOf(logged.entryId), target))
        check(food.copy(listOf(logged.entryId), target))
        val entry = checkNotNull(food.get(logged.entryId))
        val edit = app.kalil.data.repo.EntryEdit(MealSlot.LUNCH, entry.items.map { it.copy(grams = 250.0) })
        val saved = food.saveIfUnchanged(logged.entryId, entry.entry.updatedAt, edit)
        check((saved as app.kalil.data.repo.EditOutcome.Saved).undo)
        check(food.deleteWithUndo(logged.entryId))
        check(food.softDeleteMany(listOf(log().entryId)))

        val drink = food.logDrink(app.kalil.data.repo.DrinkRequest("coffee", 200, "Coffee"))
        val water = (drink as app.kalil.data.repo.DrinkOutcome.Logged).undo
        check(water)
        check(food.editDrink(water.entryId, app.kalil.data.repo.DrinkEdit("coffee", 300, "Coffee")))
        check(food.deleteDrink(water.entryId))

        val imported = food.log(
            app.kalil.data.repo.LogRequest(
                FoodSource.CLAUDE,
                listOf(rice),
                MealSlot.LUNCH,
                aiStatus = app.kalil.core.model.AiStatus.CONFIRMED,
                fingerprint = "fp-40h",
            ),
        )
        val claude = (imported as app.kalil.data.repo.LogOutcome.Logged).undo
        val replace = app.kalil.data.repo.ClaudeReplace(
            claude.entryId,
            checkNotNull(food.get(claude.entryId)).entry.updatedAt,
            listOf(rice.copy(grams = 300.0, kcal = 390.0)),
            "fp-40h",
        )
        check((food.replaceClaude(replace) as app.kalil.data.repo.ReplaceOutcome.Replaced).undo)

        // DayChanged: Today's and the close-day sheet's (the tests above); the rest, every repository kind.
        assertThat(kinds).containsAtLeast(
            "Logged",
            "Moved",
            "Copied",
            "Edited",
            "Deleted",
            "DeletedMany",
            "WaterLogged",
            "DrinkEdited",
            "WaterDeleted",
            "Replaced",
        )
    }
}
