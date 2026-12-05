package app.kalil.ui.daylock

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.data.TestDb
import app.kalil.data.journal.DayLockAsks
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.FoodRepository
import com.google.common.truth.Truth.assertThat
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
 * F1-07 (H2-5b): „פתח והוסף“ runs the waiting write again; if that write fails for another reason (a refused save, a
 * row gone meanwhile) the app never crashes: nothing half-written (the writer rolled back), the day is open, the
 * queue moves on.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class F107DayLockRerunFailsTest {
    private val t = TestDb() // Sat 2026-11-07 13:00
    private val food = FoodRepository(t.db, t.dayClock)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock, food.writeClock, food.changes)
    private val asks = food.changes.dayLockAsks
    private val uncaught = mutableListOf<Throwable>()
    private var previous: Thread.UncaughtExceptionHandler? = null

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> uncaught += e }
        Thread.currentThread().uncaughtExceptionHandler = Thread.UncaughtExceptionHandler { _, e -> uncaught += e }
    }

    @After fun close() {
        Thread.currentThread().uncaughtExceptionHandler = null
        Thread.setDefaultUncaughtExceptionHandler(previous)
        Dispatchers.resetMain()
        t.close()
    }

    @Test
    fun `F1-07 a re-run that throws - no crash, the day is open, the next ask shows`() {
        runBlocking { days.setState("2026-11-07", DayStateKind.COMPLETE) }
        val vm = DayLockViewModel(asks, days)
        asks.post(DayLockAsks.Ask("2026-11-07") { error("the row is gone") })
        asks.post(DayLockAsks.Ask("2026-11-07") { })

        runBlocking { vm.openAndAdd()!!.join() }

        assertThat(uncaught).isEmpty()
        assertThat(runBlocking { days.get("2026-11-07") }!!.state).isNull() // reopened (its own change)
        assertThat(asks.ask.value).isNotNull() // the next one is still asked
    }
}
