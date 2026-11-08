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
import app.kalil.backup.BackupSerializer
import app.kalil.core.ai.AiRateLimiter
import app.kalil.core.coach.CoachContextBuilder
import app.kalil.core.model.CoachNoteSource
import app.kalil.data.TestDb
import app.kalil.data.entity.CoachNoteEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.habits.HabitsRepository
import app.kalil.habits.InsightsLoader
import app.kalil.movement.MovementRepository
import app.kalil.ui.coach.CoachError
import app.kalil.ui.coach.CoachViewModel
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** T089 (US7 #2, F11): the coach gets a deterministic context with notes, and can never change data. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CoachTest {
    private val t = TestDb() // 2026-11-07 13:00 Bangkok
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private class FakeAi(val answer: AiResult<String>) : AiProvider {
        var system = ""
        var context = ""
        var history = emptyList<ChatTurn>()

        override suspend fun analyzeFood(request: FoodRequest): AiResult<FoodAnalysis> = AiResult.Fatal(
            FatalReason.AI_OFF,
        )

        override suspend fun chat(system: String, context: String, history: List<ChatTurn>): AiResult<String> {
            this.system = system
            this.context = context
            this.history = history
            return answer
        }
    }

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun loader() = CoachContextLoader(
        t.db,
        FoodRepository(t.db, t.dayClock),
        HabitsRepository(t.db, t.dayClock),
        MovementRepository(t.db, t.dayClock),
        InsightsLoader(t.db, t.dayClock),
        FoodKnowledge(app),
        t.dayClock,
    )

    private fun vm(ai: AiProvider, limiter: AiRateLimiter = AiRateLimiter()) = CoachViewModel(
        ai,
        loader(),
        limiter,
        t.db,
        t.dayClock,
    )

    private suspend fun waitIdle(vm: CoachViewModel) {
        val end = System.currentTimeMillis() + 10_000
        while ((vm.state.value.sending) && System.currentTimeMillis() < end) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    @Test
    fun `F11_G1 the answer comes with today's numbers and Claude's notes in the context`() = runTest {
        BackupSeed.seed(t.db)
        t.db.coachNoteDao().upsert(
            CoachNoteEntity(
                "n1",
                1,
                1,
                null,
                CoachNoteSource.CLAUDE_REPO,
                "Focus: protein at breakfast",
                Long.MAX_VALUE,
            ),
        )
        val ai = FakeAi(AiResult.Ok("Grilled chicken and salad fits."))
        val vm = vm(ai)
        vm.send("What should I eat for dinner?", "en")
        waitIdle(vm)
        assertThat(ai.context).contains("remaining")
        assertThat(ai.context).contains("Focus: protein at breakfast")
        assertThat(ai.system).contains("only suggest")
        assertThat(CoachContextBuilder.estimateTokens(ai.context)).isAtMost(2000)
        assertThat(ai.history.last().text).isEqualTo("What should I eat for dinner?")
        assertThat(vm.state.value.turns.map { it.fromOwner }).containsExactly(true, false).inOrder()
        assertThat(vm.state.value.notes).isEqualTo("Focus: protein at breakfast")
    }

    @Test
    fun `F11_B2 an answer suggesting a new target changes nothing`() = runTest {
        BackupSeed.seed(t.db)
        val before = BackupSerializer(t.db, t.clock, appVersion = "0.7.0", deviceId = "d").export()
        val vm = vm(FakeAi(AiResult.Ok("Set your target to 1200 kcal.")))
        vm.send("Should I eat less?", "en")
        waitIdle(vm)
        val after = BackupSerializer(t.db, t.clock, appVersion = "0.7.0", deviceId = "d").export()
        assertThat(after.substringAfter("\"data\"")).isEqualTo(before.substringAfter("\"data\""))
    }

    @Test
    fun `F11_I1 no key, AI unavailable and the rate limit each give a kind message, the question stays`() = runTest {
        BackupSeed.seed(t.db)
        val noKey = vm(FakeAi(AiResult.Fatal(FatalReason.NO_KEY)))
        noKey.send("Hi", "en")
        waitIdle(noKey)
        assertThat(noKey.state.value.error).isEqualTo(CoachError.NO_KEY)
        assertThat(noKey.state.value.turns.single().text).isEqualTo("Hi")

        val down = vm(FakeAi(AiResult.Retryable("HTTP 503")))
        down.send("Hi", "en")
        waitIdle(down)
        assertThat(down.state.value.error).isEqualTo(CoachError.UNAVAILABLE)

        val used = AiRateLimiter(perMinute = 1).apply { tryAcquire(t.dayClock.nowMillis(), "2026-11-07") }
        val limited = vm(FakeAi(AiResult.Ok("ok")), used)
        limited.send("Hi", "en")
        waitIdle(limited)
        assertThat(limited.state.value.turns.map { it.text }).containsExactly("Hi")
        assertThat(limited.state.value.error).isEqualTo(CoachError.LIMIT)
    }

    @Test
    fun `before setup the coach says so instead of guessing`() = runTest {
        val vm = vm(FakeAi(AiResult.Ok("x")))
        vm.send("Hi", "en")
        waitIdle(vm)
        assertThat(vm.state.value.error).isEqualTo(CoachError.NO_PROFILE)
    }
}
