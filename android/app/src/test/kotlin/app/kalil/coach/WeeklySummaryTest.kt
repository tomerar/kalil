package app.kalil.coach

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ai.AiProvider
import app.kalil.ai.AiResult
import app.kalil.ai.ChatTurn
import app.kalil.ai.FatalReason
import app.kalil.ai.FoodAnalysis
import app.kalil.ai.FoodRequest
import app.kalil.backup.BackupSeed
import app.kalil.core.ai.AiRateLimiter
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

    private class Ai(val answer: AiResult<String>) : AiProvider {
        var calls = 0

        override suspend fun analyzeFood(request: FoodRequest): AiResult<FoodAnalysis> = AiResult.Fatal(
            FatalReason.AI_OFF,
        )

        override suspend fun chat(system: String, context: String, history: List<ChatTurn>): AiResult<String> {
            calls++
            return answer
        }
    }

    private fun summary(ai: AiProvider) = WeeklySummary(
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
        ai,
        AiRateLimiter(),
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
    fun `F11_G2 not before Sunday 21 00, then once for Sun-Sat, with the narrative`() = runTest {
        seed()
        val s = summary(Ai(AiResult.Ok("Good week: you logged lunch.")))
        assertThat(s.runIfDue()).isNull() // Saturday — the week isn't over
        t.advance(26 * hour) // Sun 11-08 15:00
        assertThat(s.runIfDue()).isNull()
        t.advance(5 * hour + 30 * 60_000L) // Sun 20:30 — not yet (A1: 21:00, before quiet hours)
        assertThat(s.runIfDue()).isNull()
        t.advance(30 * 60_000L) // Sun 21:00
        val row = s.runIfDue()!!
        assertThat(row.weekStart).isEqualTo("2026-11-01")
        assertThat(row.narrative).isEqualTo("Good week: you logged lunch.")
        assertThat(WeeklySummary.parse(row)!!.daysLogged).isEqualTo(1)
        assertThat(s.runIfDue()).isNull() // once
        assertThat(t.db.weeklySummaryDao().all()).hasSize(1)
    }

    @Test
    fun `F11_B1 AI unavailable - the numbers still arrive, without a narrative`() = runTest {
        seed()
        t.advance(32 * hour)
        val row = summary(Ai(AiResult.Retryable("offline"))).runIfDue()!!
        assertThat(row.narrative).isNull()
        assertThat(WeeklySummary.parse(row)!!.avgKcal).isNotNull()
    }

    @Test
    fun `a missed Sunday is caught up on Monday, and a week with nothing logged is skipped`() = runTest {
        seed()
        t.advance(44 * hour) // Mon 11-09 09:00
        assertThat(summary(Ai(AiResult.Ok("x"))).runIfDue()?.weekStart).isEqualTo("2026-11-01")
        t.advance(7 * 24 * hour) // a week later: nothing logged Nov 8–14
        assertThat(summary(Ai(AiResult.Ok("x"))).runIfDue()).isNull()
    }

    @Test
    fun `F11_R1 AI down on Sunday - the narrative is added on a later run, the numbers stay (review M3)`() = runTest {
        seed()
        t.advance(32 * hour)
        val ai = Ai(AiResult.Retryable("offline"))
        val s = summary(ai)
        assertThat(s.runIfDue()!!.narrative).isNull()
        val later = summary(Ai(AiResult.Ok("Back online: good week.")))
        t.advance(3 * hour)
        assertThat(later.runIfDue()).isNull() // nothing new to notify
        assertThat(t.db.weeklySummaryDao().all().single().narrative).isEqualTo("Back online: good week.")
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
        val newest = summary(Ai(AiResult.Ok("x"))).runIfDue()!!
        assertThat(newest.weekStart).isEqualTo("2026-11-08")
        assertThat(t.db.weeklySummaryDao().all().map { it.weekStart }).containsExactly("2026-11-01", "2026-11-08")
    }
}
