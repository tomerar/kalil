package app.kalil.closeday

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.core.day.WeekCount
import app.kalil.core.history.DayHistory
import app.kalil.core.history.DayMark
import app.kalil.core.layout.LifeMode
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.SnapRequest
import app.kalil.data.repo.WaterRepository
import app.kalil.day.ConsistencySource
import app.kalil.day.ConsistencyUi
import app.kalil.lifemode.LifeModeRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * T552 (FR-E60…E63): consistency from the database — one "logged day" rule for the Today chip, the Progress bars and
 * History's dot. TestDb: Sat 2026-11-07 13:00 Bangkok; the week runs Sun 11-01 … Sat 11-07.
 */
@RunWith(AndroidJUnit4::class)
class F44ConsistencyTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock)
    private val water = WaterRepository(t.db.waterEntryDao(), t.dayClock)
    private val modes = LifeModeRepository(t.db, t.dayClock)
    private val source = ConsistencySource(t.db, t.dayClock, modes)

    @After fun close() = t.db.close()

    private fun read(today: String = "2026-11-07"): ConsistencyUi = runBlocking {
        source.observe(flowOf(today)).first()
    }

    private fun meal(day: String) = runBlocking {
        food.log(
            LogRequest(
                FoodSource.MANUAL,
                listOf(NewItem("Toast", 100.0, 300.0, 10.0, 10.0, 5.0, ItemOrigin.MANUAL)),
                MealSlot.BREAKFAST,
                day = day,
            ),
        )
    }

    private fun history() = runBlocking {
        DayHistory.rows(food.observeDayTotals("2026-10-01").first(), LocalDate.parse("2026-11-07"), t.clock.millis()) {
            2000
        }.associate { it.day.toString() to it.mark }
    }

    @Test
    fun `F44_M1 one rule - a pending photo, a didn't-eat skip, a FASTED day count, water alone doesn't`() {
        meal("2026-10-31") // last week, so the week has its first data day before Sunday
        runBlocking {
            food.snap(SnapRequest("p1", "photos/p1.jpg", MealSlot.LUNCH, day = "2026-11-02")) // Mon: a photo waiting
            days.skip("2026-11-03", setOf(MealSlot.DINNER)) // Tue: „לא אכלתי“ only
            days.setState("2026-11-04", DayStateKind.FASTED) // Wed: fasted
            water.add(250) // Sat (today): water only
        }
        val c = read()
        // Sun 11-01 … Fri 11-06 (today not logged yet): Mon, Tue, Wed logged → 3 of 6.
        assertThat(c.week).isEqualTo(WeekCount(3, 6, lastWeek = false))
        assertThat(c.bars.last().logged).isEqualTo(3)
        val marks = history()
        assertThat(marks["2026-11-02"]).isEqualTo(DayMark.LOGGED)
        assertThat(marks["2026-11-03"]).isEqualTo(DayMark.LOGGED)
        assertThat(marks["2026-11-04"]).isEqualTo(DayMark.FASTED)
        assertThat(marks["2026-11-07"]).isNull() // water alone is no logged day
    }

    @Test
    fun `F44_M2 back-filling Monday counts in this week's chip and bar at once`() {
        meal("2026-10-31")
        meal("2026-11-03")
        assertThat(read().week).isEqualTo(WeekCount(1, 6, lastWeek = false))
        meal("2026-11-02") // back-filled on Saturday
        assertThat(read().week).isEqualTo(WeekCount(2, 6, lastWeek = false))
        assertThat(read().bars.last().logged).isEqualTo(2)
    }

    @Test
    fun `F44_E1 Sunday before logging - last week's figure, Sick days left out of the denominator`() {
        listOf("2026-11-01", "2026-11-02", "2026-11-03", "2026-11-05", "2026-11-06", "2026-11-07").forEach(::meal)
        runBlocking { modes.set(LifeMode.SICK, plannedEnd = LocalDate.parse("2026-11-07")) } // Sat was a Sick day
        // Sunday 11-08, nothing yet: last week 11-01…11-07 without the Sick Saturday → 5 of 6 (Wed not logged).
        assertThat(read("2026-11-08").week).isEqualTo(WeekCount(5, 6, lastWeek = true))
    }

    @Test
    fun `F44_U1 a fresh install with no history - no chip`() {
        assertThat(read().week).isNull()
    }

    @Test
    fun `F44_G1 today counts once it is logged`() {
        meal("2026-10-31")
        meal("2026-11-06")
        assertThat(read().week).isEqualTo(WeekCount(1, 6, lastWeek = false))
        meal("2026-11-07")
        assertThat(read().week).isEqualTo(WeekCount(2, 7, lastWeek = false))
    }
}
