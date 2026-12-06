package app.kalil.data

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.ui.today.stopViewModels
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Collections

/**
 * QA-23 (root cause of the full-run failures of F39MealPickerTest and P507ChangesLargeTextTest): a test's hand-built
 * view model keeps observing a Room query after the test; the test's last write makes Room re-run it, and the test
 * closed the in-memory database under it — "connection pool has been closed" / "attempt to re-open an already-closed
 * object" in a coroutine nobody handles, reported by kotlinx-coroutines-test in that test or the next one
 * (UncaughtExceptionsBeforeTest). Red evidence: the same rounds without [stopViewModels] failed 2 of 40. The rule for
 * every such test: [stopViewModels] (cancel and wait) before `TestDb.close()`.
 */
@RunWith(AndroidJUnit4::class)
class TestDbCloseTest {
    /** A view model as the screens have one: an observer of the day's food in its own scope. */
    private class Observer(day: Flow<*>) : ViewModel() {
        init {
            viewModelScope.launch(Dispatchers.Default) { day.collect {} }
        }
    }

    @Test
    fun `QA-23 view models stopped before the close never meet a closed database, also mid re-query`() {
        val errors = Collections.synchronizedList(mutableListOf<Throwable>())
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> errors += e }
        try {
            repeat(ROUNDS) {
                val t = TestDb()
                val food = FoodRepository(t.db, t.dayClock)
                val day = runBlocking { t.dayClock.today() }
                val vm = Observer(food.observeDay(day))
                runBlocking {
                    withTimeout(WAIT_MS) { food.observeDay(day).first() }
                    food.log(
                        LogRequest(
                            FoodSource.MANUAL,
                            listOf(NewItem("Rice", 100.0, 130.0, 3.0, 28.0, 0.3, ItemOrigin.MANUAL)),
                            MealSlot.LUNCH,
                        ),
                    )
                }
                stopViewModels(listOf(vm)) // the last write's re-query may be on its way right now
                t.close()
                Thread.sleep(SETTLE_MS)
            }
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
        }
        assertWithMessage("errors from view models after close").that(errors.map { it.toString() }).isEmpty()
    }

    private companion object {
        const val ROUNDS = 40
        const val WAIT_MS = 10_000L
        const val SETTLE_MS = 30L
    }
}
