package app.kalil.ui.daylock

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.day.DayStateKind
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.journal.Kind
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.journal.DayClosedException
import app.kalil.data.journal.DayLockAsks
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.food.MyFoodDraft
import app.kalil.ui.eventuallyIdle
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodayRig
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * F1-37 (H2-8, H2-9): closed-day polish — „פתח והוסף“ never takes an ask and writes nothing without a word; the tray's
 * „בטל“ keeps its line until the undo lands (an undo that meets a closed day asks, and a „ביטול“ keeps the line); the
 * question names the day it is about („היום“ alone reads as „today“); an ask whose day was reopened since still does
 * its write once and journals no second reopen.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F137DayLockPolishTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val today = "2026-11-07"
    private val watch = CoroutineScope(Dispatchers.Unconfined)

    @After fun close() {
        watch.cancel()
        rig.close()
    }

    private val asks: DayLockAsks get() = rig.food.changes.dayLockAsks

    private fun days() = DayStatusRepository(rig.t.db.dayStatusDao(), rig.t.dayClock, changes = rig.food.changes)

    private fun until(what: String, check: () -> Boolean) = eventuallyIdle({ what }, check = check)

    @Test
    fun `F1-37 Reopen and add for a screen that is gone says it did not add - never a silent no-op`() {
        runBlocking { days().setState(today, DayStateKind.COMPLETE) }
        val vm = DayLockViewModel(asks, days())
        var failed = 0
        watch.launch { vm.failed.collect { failed++ } }
        vm.ask(today, "add", "rice") // no screen of kind "add" is bound any more

        val job = vm.openAndAdd()!!
        until("answered") { job.isCompleted }

        assertThat(failed).isEqualTo(1)
    }

    @Test
    fun `F1-37 the tray's Undo on a day closed since keeps its line, asks, and lands after Reopen`() {
        val apple = runBlocking {
            rig.library.saveFood(
                MyFoodDraft(FoodDefinition("Apple", FoodBasis.PER_100G, 100.0, Nutrients(52.0, 1.0, 1.0, 1.0))),
            )!!
        }
        val add = app.kalil.data.testAddFood(
            SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name)),
            rig.library,
            rig.undo,
            rig.food,
            rig.t,
            bank = emptyList(),
        )
        watch.launch { add.flow.tray.collect {} }
        add.log(apple.id)
        until("Apple on line 2") { add.flow.tray.value.last.toString().contains("name=Apple") }
        val line2 = add.flow.tray.value.last
        runBlocking { days().setState(today, DayStateKind.COMPLETE) }

        add.flow.undoLast()
        until("the undo asks") { asks.ask.value != null }

        assertThat(add.flow.tray.value.last).isEqualTo(line2) // the undo did not land: its line stays
        asks.cancel()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertThat(add.flow.tray.value.last).isEqualTo(line2)
        assertThat(rig.live()).hasSize(1)

        add.flow.undoLast()
        until("asked again") { asks.ask.value != null }
        val vm = DayLockViewModel(asks, days())
        val job = vm.openAndAdd()!!
        until("answered") { job.isCompleted }
        until("undone, line 2 gone") { rig.live().isEmpty() && add.flow.tray.value.last == null }
    }

    /** BUG-179 (acceptance #5, W-1): a tray edit changed the item after its add, so the add's group can't revert. */
    @Test
    fun `BUG-179 the tray's Undo after a tray edit takes the item away - never a silent no-op`() {
        val apple = runBlocking {
            rig.library.saveFood(
                MyFoodDraft(FoodDefinition("Apple", FoodBasis.PER_100G, 100.0, Nutrients(52.0, 1.0, 1.0, 1.0))),
            )!!
        }
        val add = app.kalil.data.testAddFood(
            SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name)),
            rig.library,
            rig.undo,
            rig.food,
            rig.t,
            bank = emptyList(),
        )
        watch.launch { add.flow.tray.collect {} }
        add.log(apple.id)
        until("Apple on line 2") { add.flow.tray.value.last.toString().contains("name=Apple") }
        // The tray edit: the one entry editor's save, its own journaled change.
        val e = rig.live().single()
        val saved = runBlocking {
            rig.food.saveIfUnchanged(
                e.entry.id,
                e.entry.updatedAt,
                app.kalil.data.repo.EntryEdit(e.entry.mealSlot, e.items.map { it.copy(kcal = it.kcal * 2) }),
            )
        }
        assertThat(saved).isInstanceOf(app.kalil.data.repo.EditOutcome.Saved::class.java)

        add.flow.undoLast()

        until("undone, line 2 gone") { rig.live().isEmpty() && add.flow.tray.value.last == null }
    }

    @Test
    fun `F1-37 the question names the day it is about`() {
        runBlocking { days().setState("2026-11-06", DayStateKind.COMPLETE) }
        try {
            runBlocking {
                rig.food.log(
                    LogRequest(
                        FoodSource.MANUAL,
                        listOf(NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)),
                        slot = MealSlot.LUNCH,
                        day = "2026-11-06",
                    ),
                )
            }
        } catch (_: DayClosedException) {
            // its ask waits
        }
        val vm = DayLockViewModel(asks, days())
        compose.setContent { KalilTheme { DayLockDialogHost(vm) } }

        compose.waitUntilAtLeastOneExists(hasText("6.11", substring = true), 10_000)
        compose.waitUntilAtLeastOneExists(hasText(ctx.getString(R.string.day_locked_open_add)), 10_000)
    }

    @Test
    fun `F1-37 an ask whose day was reopened since writes once and journals no second reopen`() {
        runBlocking { days().setState(today, DayStateKind.COMPLETE) }
        try {
            runBlocking {
                rig.food.log(
                    LogRequest(
                        FoodSource.MANUAL,
                        listOf(NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)),
                        slot = MealSlot.LUNCH,
                    ),
                )
            }
        } catch (_: DayClosedException) {
            // its ask waits
        }
        runBlocking { days().reopen(today) } // „פתח מחדש“ on home meanwhile
        val vm = DayLockViewModel(asks, days())

        val job = vm.openAndAdd()!!
        until("answered") { job.isCompleted }

        assertThat(rig.live()).hasSize(1)
        val kinds = runBlocking { rig.t.db.changeJournalDao().all() }.groupBy { it.groupId }.values
            .map { it.first().kind }
        assertThat(kinds.count { it == Kind.DAY }).isEqualTo(2) // the close and the one reopen
    }
}
