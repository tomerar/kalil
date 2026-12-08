package app.kalil.ui.changes

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Kind
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.ChangeWriter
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
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F1-10 (H4-2, ux §6.3): the bar's "today" must follow the clock while Kalil stays open across the day start (04:00),
 * not only when the app comes back to the foreground — it never shows or reverts yesterday's change, and today's
 * first change shows. TestDb: Sat 2026-11-07 13:00 (Asia/Bangkok); the next day starts 15 hours later.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class F110ChangeBarDayBoundaryTest {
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

    private fun log(name: String) = runBlocking {
        food.log(
            LogRequest(
                FoodSource.MANUAL,
                listOf(NewItem(name, 100.0, 150.0, 5.0, 5.0, 5.0, ItemOrigin.MANUAL)),
                MealSlot.SNACK,
            ),
        ).entryId
    }

    private fun ChangeBarViewModel.until(check: (BarUi?) -> Boolean): BarUi? {
        val end = System.currentTimeMillis() + WAIT_MS
        while (!check(state.value) && System.currentTimeMillis() < end) Thread.sleep(POLL_MS)
        assertWithMessage("${state.value}").that(check(state.value)).isTrue()
        return state.value
    }

    /** Past 04:00 the next morning, with Kalil still open (no resume, so no refreshDay). */
    private fun pastDayStart() = t.advance(15 * HOUR_MS + MINUTE_MS)

    @Test
    fun `F1-10 Undo after 04 00 never reverts yesterday's change`() {
        val vm = ChangeBarViewModel(journal, t.dayClock).also { made += it }.also { it.tapWindowMs = 0 }
        val yesterday = log("Yogurt")
        vm.until { it?.group?.kind == Kind.ADD }
        pastDayStart()
        vm.act()
        Thread.sleep(WAIT_MS / 5)
        assertThat(runBlocking { food.get(yesterday) }!!.entry.deletedAt).isNull()
        assertThat(runBlocking { t.db.changeJournalDao().all() }.none { it.kind == Kind.REVERT }).isTrue()
        vm.until { it == null } // yesterday's change is not today's bar
    }

    @Test
    fun `F1-10 today's first change after 04 00 shows on the bar, not yesterday's`() {
        val vm = ChangeBarViewModel(journal, t.dayClock).also { made += it }
        log("Yogurt")
        val old = vm.until { it != null }!!
        pastDayStart()
        log("Toast")
        val shown = vm.until { it != null && it.group.groupId != old.group.groupId }!!
        assertThat(shown.group.madeDay).isEqualTo(runBlocking { t.dayClock.today() })
        assertThat(shown.count).isEqualTo(1)
    }

    private companion object {
        const val WAIT_MS = 5_000L
        const val POLL_MS = 20L
        const val MINUTE_MS = 60_000L
        const val HOUR_MS = 60 * MINUTE_MS
    }
}
