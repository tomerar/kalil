package app.kalil.coach

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.habits.HabitsRepository
import app.kalil.habits.InsightsLoader
import app.kalil.movement.MovementRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** T090/T250 (US7 #1, #5, F11 B1, A1): Sunday 21:00 summary of the week that ended, once, numbers always. */
@RunWith(AndroidJUnit4::class)
class WeeklySummaryTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val ctx = ApplicationProvider.getApplicationContext<Application>()

    @After fun close() = t.close()

    private fun summary() = WeeklySummary(
        t.db,
        CoachContextLoader(
            t.db,
            FoodRepository(t.db, t.dayClock),
            HabitsRepository(t.db, t.dayClock),
            MovementRepository(t.db, t.dayClock),
            InsightsLoader(t.db, t.dayClock),
            FoodKnowledge(ctx),
            t.dayClock,
        ),
        t.dayClock,
    )

    private val hour = 60 * 60_000L

    /** BackupSeed is dated 2025: log a 2026 lunch now (Sat 11-07). */
    private suspend fun seed() {
        BackupSeed.seed(t.db)
        t.db.weeklySummaryDao().clear() // the seed has one for this week already
        FoodRepository(t.db, t.dayClock).log(
            app.kalil.core.model.FoodSource.MANUAL,
            listOf(
                app.kalil.data.repo.NewItem(
                    "Lunch",
                    300.0,
                    600.0,
                    30.0,
                    60.0,
                    20.0,
                    app.kalil.core.model.ItemOrigin.MANUAL,
                ),
            ),
        )
    }

    @Test
    fun `F11_G2 F11_B1 not before Sunday 21 00, then once for Sun-Sat - numbers, no narrative`() = runTest {
        seed()
        val s = summary()
        assertThat(s.runIfDue()).isNull() // Saturday — the week isn't over
        t.advance(26 * hour) // Sun 11-08 15:00
        assertThat(s.runIfDue()).isNull()
        t.advance(5 * hour + 30 * 60_000L) // Sun 20:30 — not yet (A1: 21:00, before quiet hours)
        assertThat(s.runIfDue()).isNull()
        t.advance(30 * 60_000L) // Sun 21:00
        val row = s.runIfDue()!!
        assertThat(row.weekStart).isEqualTo("2026-11-01")
        assertThat(row.narrative).isNull()
        assertThat(WeeklySummary.parse(row)!!.daysLogged).isEqualTo(1)
        assertThat(s.runIfDue()).isNull() // once
        assertThat(t.db.weeklySummaryDao().all()).hasSize(1)
    }

    @Test
    fun `SM-T-17 F11_R1 a summary saved just before a crash still gets its notice - once`() = runTest {
        seed()
        t.advance(44 * hour) // Mon 11-09 09:00
        val s = summary()
        val saved = s.runIfDue()!! // saved… and the process died before the notice was posted
        assertThat(s.runIfDue()).isNull() // the next run finds nothing new to save
        assertThat(s.unannounced()?.id).isEqualTo(saved.id) // but the notice is still owed
        s.announced(saved.id)
        assertThat(s.unannounced()).isNull() // posted once
        assertThat(t.db.weeklySummaryDao().all().single { it.id == saved.id }.noticePostedAt).isNotNull()
    }

    @Test
    fun `SM-T-17 an old summary without a notice stamp never notifies late`() = runTest {
        seed()
        t.advance(44 * hour)
        summary().runIfDue()
        t.advance(3 * 24 * hour) // e.g. rows from before 1.4 have no noticePostedAt
        assertThat(summary().unannounced()).isNull()
    }

    @Test
    fun `a missed Sunday is caught up on Monday, and a week with nothing logged is skipped`() = runTest {
        seed()
        t.advance(44 * hour) // Mon 11-09 09:00
        assertThat(summary().runIfDue()?.weekStart).isEqualTo("2026-11-01")
        t.advance(7 * 24 * hour) // a week later: nothing logged Nov 8–14
        assertThat(summary().runIfDue()).isNull()
    }

    @Test
    fun `F11_I2 two missed weeks are both summed up, the newest is the one notified (review M3)`() = runTest {
        seed() // food on Sat 11-07 (week of 11-01)
        t.advance(7 * 24 * hour) // Sat 11-14
        FoodRepository(t.db, t.dayClock).log(
            app.kalil.core.model.FoodSource.MANUAL,
            listOf(
                app.kalil.data.repo.NewItem(
                    "Dinner",
                    300.0,
                    500.0,
                    30.0,
                    50.0,
                    15.0,
                    app.kalil.core.model.ItemOrigin.MANUAL,
                ),
            ),
        )
        t.advance(2 * 24 * hour) // Mon 11-16: no run happened for the week of 11-01 nor 11-08
        val newest = summary().runIfDue()!!
        assertThat(newest.weekStart).isEqualTo("2026-11-08")
        assertThat(t.db.weeklySummaryDao().all().map { it.weekStart }).containsExactly("2026-11-01", "2026-11-08")
    }

    @Test
    fun `F44_M1 a day with only a skip counts as logged, the averages keep counted food (FR-E60, G8-19)`() = runTest {
        seed()
        // Thursday 11-05: only „לא אכלתי“ for lunch — logged, nothing counted.
        app.kalil.data.repo.DayStatusRepository(t.db.dayStatusDao(), t.dayClock)
            .skip("2026-11-05", setOf(app.kalil.core.model.MealSlot.LUNCH))
        t.advance(32 * hour) // Sun 11-08 21:00
        val stats = WeeklySummary.parse(summary().runIfDue()!!)!!
        assertThat(stats.daysLogged).isEqualTo(2)
        assertThat(stats.avgKcal).isEqualTo(930) // the Saturday lunch alone: the skip-only day is not averaged in
    }

    @Test
    fun `F46_E4 with module rows present the weekly summary and the Weekly Story carry no module line`() = runTest {
        seed()
        BackupSeed.seedV4(t.db) // the module on with two medications, doses, a side effect and a task
        t.advance(44 * hour) // Mon 11-09 09:00
        val s = summary()
        val row = s.runIfDue()!!
        val story = WeeklyStories(
            t.db,
            CoachContextLoader(
                t.db,
                FoodRepository(t.db, t.dayClock),
                HabitsRepository(t.db, t.dayClock),
                MovementRepository(t.db, t.dayClock),
                InsightsLoader(t.db, t.dayClock),
                FoodKnowledge(ctx),
                t.dayClock,
            ),
            s,
            t.dayClock,
        ).runIfDue()
        val all = "$row ${t.db.weeklySummaryDao().all()} $story ${t.db.weeklyStoryDao().all()}"
        listOf("תרופה לדוגמה", "Example pill", "med1", "med2", "כפי שנרשם", "as prescribed", "dose", "medication")
            .forEach { assertThat(all).doesNotContain(it) }
    }
}
