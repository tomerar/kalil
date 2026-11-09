package app.kalil.data

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.FastingConfigEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.food.collectWhileResumed
import app.kalil.food.offer
import app.kalil.ui.edit.EditEntryViewModel
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** T440 (G20): Undo is the inverse of everything the write did, in one transaction, stamped by the WriteClock. */
@RunWith(AndroidJUnit4::class)
class FoodUndoTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.AI, 0.8)

    private suspend fun logged(request: LogRequest) = (food.log(request) as LogOutcome.Logged).undo

    @Test
    fun `SM-F-06 Undo of a Claude log forgets its fingerprint and its library learn`() = runTest {
        val undo = logged(LogRequest(FoodSource.TEXT, listOf(rice), fingerprint = "fp1", learn = true))
        assertThat(food.importedEntry("fp1")).isEqualTo(undo.entryId)
        assertThat(food.undo(undo)).isTrue()
        assertThat(food.get(undo.entryId)!!.entry.deletedAt).isNotNull()
        assertThat(food.importedEntry("fp1")).isNull() // a re-import is new, not "already added"
        assertThat(t.db.libraryFoodDao().all().single().deletedAt).isNotNull() // created by the log → gone again
        assertThat(food.undo(undo)).isFalse() // idempotent
    }

    @Test
    fun `SM-F-06 Undo of a library re-log puts the use count back - also after another log touched the row`() =
        runTest {
            val fav = library.saveAsFavorite(food.get(food.log(FoodSource.MANUAL, listOf(rice)))!!, "Rice bowl")
            val first = (library.log(fav.id) as LogOutcome.Logged).undo
            library.log(fav.id) // changed since: only the count goes back
            assertThat(t.db.libraryFoodDao().get(fav.id)!!.useCount).isEqualTo(3)
            food.undo(first)
            assertThat(t.db.libraryFoodDao().get(fav.id)!!.useCount).isEqualTo(2)
            assertThat(t.db.libraryFoodDao().get(fav.id)!!.deletedAt).isNull()
        }

    @Test
    fun `SM-F-06 Undo after Review Confirm puts the proposal back, it is not deleted`() = runTest {
        val id = food.log(FoodSource.PHOTO, listOf(rice), slot = MealSlot.LUNCH, aiStatus = AiStatus.PROPOSED)
        val proposal = food.get(id)!!
        val confirmed = (
            food.confirmProposal(id, proposal.version(), MealSlot.DINNER, listOf(rice.copy(kcal = 300.0)))
                as app.kalil.data.repo.ConfirmOutcome.Confirmed
        ).undo
        assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        val stampBefore = food.get(id)!!.entry.updatedAt
        assertThat(food.undo(confirmed)).isTrue()
        val back = food.get(id)!!
        assertThat(back.entry.deletedAt).isNull()
        assertThat(back.entry.aiStatus).isEqualTo(AiStatus.PROPOSED)
        assertThat(back.entry.mealSlot).isEqualTo(MealSlot.LUNCH)
        assertThat(back.items.map { it.id }).containsExactlyElementsIn(proposal.items.map { it.id })
        assertThat(back.kcal).isEqualTo(260.0)
        assertThat(back.entry.updatedAt).isGreaterThan(stampBefore) // G20: a new stamp, never the old one
        assertThat(t.db.libraryFoodDao().all().filter { it.deletedAt == null }).isEmpty()
    }

    @Test
    fun `F28_R1 F23_E1 SM-T-02 Undo of the meal that broke the fast reopens it`() = runTest {
        t.db.fastingConfigDao().upsert(
            FastingConfigEntity(
                createdAt = 0,
                updatedAt = 0,
                mode = FastingMode.INTERMITTENT,
                windowStartMin = 8 * 60,
                windowEndMin = 20 * 60,
            ),
        )
        t.advance(9 * 3_600_000L) // 22:00, inside tonight's fast
        val undo = logged(LogRequest(FoodSource.MANUAL, listOf(rice)))
        assertThat(t.db.fastLogDao().all().single().status).isEqualTo(FastStatus.BROKEN_EARLY)
        t.advance(60_000)
        food.undo(undo)
        val fast = t.db.fastLogDao().all().single()
        assertThat(fast.status).isEqualTo(FastStatus.ACTIVE)
        assertThat(fast.actualEndAt).isNull()
        // Deleting the meal from Today (swipe) reopens it too: the recompute runs in every food write.
        val again = logged(LogRequest(FoodSource.MANUAL, listOf(rice)))
        food.softDelete(again.entryId)
        assertThat(t.db.fastLogDao().all().single().status).isEqualTo(FastStatus.ACTIVE)
    }

    @Test
    fun `F23_B2 SM-F-11 Keep mine on a meal deleted meanwhile restores it on its own day, with Undo`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice.copy(origin = ItemOrigin.MANUAL)))
        val day = food.get(id)!!.entry.logicalDay
        val events = UndoEvents()
        val vm = EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), food, events, t.dayClock)
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.state.first { it.form != null } } }
        food.softDelete(id) // deleted on another screen while the form is open
        t.advance(24 * 3_600_000L) // and he comes back the next day
        vm.onValues(0, vm.state.value.form!!.items[0].values.copy(kcal = "300"))
        vm.save()
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.state.first { it.entryDeleted } } }
        vm.keepMine()
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.state.first { it.done } } }
        assertThat(t.db.foodEntryDao().all()).hasSize(1) // not re-logged as a new meal
        val back = food.get(id)!!
        assertThat(back.entry.deletedAt).isNull()
        assertThat(back.entry.logicalDay).isEqualTo(day)
        assertThat(back.kcal).isEqualTo(300.0)
        val undo = events.flow.replayCache.single() as UndoEvent.Logged
        assertThat(undo.entryId).isEqualTo(id)
    }

    @Test
    fun `F28_I3 SM-F-08 MainActivity is singleTask - fixed in ca132a7`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val main = Regex("""<activity[^>]*android:name="\.MainActivity"[^>]*>""").find(manifest)!!.value
        assertThat(main).contains("""android:launchMode="singleTask"""")
    }

    @Test
    fun `F28_I3 SM-F-08 Undo events are taken only while the screen is resumed`() = runTest {
        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry.createUnsafe(this)
            override val lifecycle: Lifecycle get() = registry
        }
        owner.registry.currentState = Lifecycle.State.STARTED // visible but not in front (e.g. behind a share sheet)
        val events = UndoEvents()
        val seen = mutableListOf<UndoEvent>()
        backgroundScope.launch { events.flow.collectWhileResumed(owner.lifecycle) { seen += it } }
        events.emit(UndoEvent.Logged("a"))
        runCurrent()
        assertThat(seen).isEmpty()
        assertThat(events.flow.replayCache).containsExactly(UndoEvent.Logged("a")) // kept for the resumed screen
        owner.registry.currentState = Lifecycle.State.RESUMED
        runCurrent()
        assertThat(seen).containsExactly(UndoEvent.Logged("a"))
    }

    @Test
    fun `NEW-10 Undo is kept when Today leaves RESUMED while its snackbar shows - shown again, consumed once ended`() =
        runTest {
            val owner = object : LifecycleOwner {
                val registry = LifecycleRegistry.createUnsafe(this)
                override val lifecycle: Lifecycle get() = registry
            }
            owner.registry.currentState = Lifecycle.State.RESUMED
            val events = UndoEvents()
            val shown = mutableListOf<UndoEvent>()
            val dismiss = kotlinx.coroutines.CompletableDeferred<Boolean>()
            backgroundScope.launch {
                events.flow.collectWhileResumed(owner.lifecycle) { e ->
                    events.offer(e) {
                        shown += e
                        dismiss.await() // the snackbar is on screen until it ends
                    }
                }
            }
            events.emit(UndoEvent.Logged("a"))
            runCurrent()
            assertThat(shown).containsExactly(UndoEvent.Logged("a"))

            owner.registry.currentState = Lifecycle.State.STARTED // a share sheet / the shade covers Today
            runCurrent()
            assertThat(events.flow.replayCache).containsExactly(UndoEvent.Logged("a")) // not lost

            owner.registry.currentState = Lifecycle.State.RESUMED
            runCurrent()
            assertThat(shown).containsExactly(UndoEvent.Logged("a"), UndoEvent.Logged("a")) // offered again
            dismiss.complete(false) // timed out / swiped away
            runCurrent()
            assertThat(events.flow.replayCache).isEmpty()
        }

    @Test
    fun `NEW-10 guard - ending an older snackbar never drops a newer Undo`() = runTest {
        val events = UndoEvents()
        events.emit(UndoEvent.Logged("a"))
        events.emit(UndoEvent.Logged("b")) // a new action replaced the shown one (G20)
        assertThat(events.offer(UndoEvent.Logged("a")) { false }).isFalse()
        assertThat(events.flow.replayCache).containsExactly(UndoEvent.Logged("b"))
    }

    @Test
    fun `R2-08 an Undo offered again after Today is recreated never re-runs its focus and highlight`() {
        val events = UndoEvents()
        val logged = UndoEvent.Logged("a")
        events.emit(logged)
        assertThat(events.firstShow(logged)).isTrue() // scroll to it, highlight it, offer the check-in
        // A rotation recreates Today's composition: the replayed Undo is shown again — its one-time steps are not.
        assertThat(events.firstShow(logged)).isFalse()
        assertThat(events.firstShow(UndoEvent.Logged("b"))).isTrue() // a newer log is a first showing
    }

    @Test
    fun `R3-06 a re-confirm after Undo is a new showing - its focus runs again though the event is equal`() {
        val events = UndoEvents()
        val first = UndoEvent.Logged("a")
        events.emit(first)
        assertThat(events.firstShow(first)).isTrue()
        // He taps Undo, then confirms the same proposal again: the same entry id, an equal event — a new log.
        val again = UndoEvent.Logged("a")
        assertThat(again).isEqualTo(first)
        events.emit(again)
        assertThat(events.firstShow(again)).isTrue() // scroll to it and highlight it again
        assertThat(events.firstShow(again)).isFalse() // its replay after a rotation is still the same showing
    }
}
