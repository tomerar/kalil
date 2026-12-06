package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.claude.ClaudeRound
import app.kalil.core.day.DayStateKind
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.SnapRequest
import app.kalil.data.repo.WriteClock
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F1-18 (H2-3, D-94 + 011 review R16): a Claude round on a day closed as partial with photos still waiting — the
 * round's refs are bookkeeping (`claudeRef`, a TOUCH), not food: the round starts, no „היום סגור“ is asked. Claude's
 * answer (real food) still asks when it is confirmed.
 */
@RunWith(AndroidJUnit4::class)
class F118RoundOnClosedDayTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val asks = DayLockAsks()
    private val changes = ChangeWriter(t.db, t.dayClock, stamps, asks)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock, stamps, changes)

    @After fun close() = t.close()

    @Test
    fun `F1-18 the round's refs are written on a partial day, nothing is asked`() = runTest {
        food.snap(SnapRequest("p1", "photos/p1.jpg", MealSlot.LUNCH, "2026-11-07"))
        days.setState("2026-11-07", DayStateKind.PARTIAL)

        val refs = food.roundRefs(listOf("p1")) { ClaudeRound.ref() }
        assertThat(refs.keys).containsExactly("p1")
        assertThat(t.db.foodEntryDao().get("p1")!!.claudeRef).isEqualTo(refs.getValue("p1"))
        assertThat(asks.ask.value).isNull()
    }
}
