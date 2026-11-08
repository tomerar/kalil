package app.kalil.qa

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import app.kalil.ai.AiProvider
import app.kalil.ai.AiResult
import app.kalil.ai.ChatTurn
import app.kalil.ai.FatalReason
import app.kalil.ai.FoodAnalysis
import app.kalil.ai.FoodRequest
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MeasureSource
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.habits.HabitsRepository
import app.kalil.movement.MovementRepository
import kotlinx.coroutines.CoroutineScope
import org.junit.After
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * T102 QA infrastructure (docs/qa-strategy.md §3). Fakes over mocks; tests never hit real Gemini,
 * GitHub or Health Connect. Test names: `F##_<shape><n> <what>` (shape = G B M E I R).
 *
 * - FakeClock: [TestDb] (fixed Asia/Bangkok clock, [TestDb.advance], [TestDb.moveTo]).
 * - [FakeAiProvider]: scripted food and chat answers incl. 429 / malformed / not food / no key.
 * - FakeGitHub: `app.kalil.sync.FakeGitHub` (MockWebServer dispatcher, Git Data API subset).
 * - [FakeHealthConnect]: writes what an import would (scale weigh-ins, steps) through the real repos.
 * - [FakeAlarms]: what is armed, per receiver, from Robolectric's AlarmManager.
 */
class FakeAiProvider : AiProvider {
    val foodScript = ArrayDeque<AiResult<FoodAnalysis>>()
    val chatScript = ArrayDeque<AiResult<String>>()
    val foodRequests = mutableListOf<FoodRequest>()
    val chats = mutableListOf<Triple<String, String, List<ChatTurn>>>()

    override suspend fun analyzeFood(request: FoodRequest): AiResult<FoodAnalysis> {
        foodRequests += request
        return foodScript.removeFirstOrNull() ?: AiResult.Fatal(FatalReason.NO_KEY)
    }

    override suspend fun chat(system: String, context: String, history: List<ChatTurn>): AiResult<String> {
        chats += Triple(system, context, history)
        return chatScript.removeFirstOrNull() ?: AiResult.Fatal(FatalReason.NO_KEY)
    }

    companion object {
        val quota429: AiResult<Nothing> = AiResult.Retryable("HTTP 429")
        val offline: AiResult<Nothing> = AiResult.Retryable("UnknownHostException")
        val badKey: AiResult<Nothing> = AiResult.Fatal(FatalReason.BAD_KEY)
        val malformed: AiResult<FoodAnalysis> = AiResult.Ok(FoodAnalysis.Invalid("schema: missing kcal"))
        val notFood: AiResult<FoodAnalysis> = AiResult.Ok(FoodAnalysis.NoFood)
    }
}

/** What a Health Connect import writes, without Health Connect (not available under Robolectric). */
class FakeHealthConnect(private val t: TestDb) {
    suspend fun scaleWeighIn(day: String, kg: Double) =
        WeightRepository(t.db.weightEntryDao(), t.dayClock).logForDay(day, kg, MeasureSource.HEALTH_CONNECT)

    suspend fun steps(day: String, steps: Int) = MovementRepository(t.db, t.dayClock).saveSteps(day, steps)
}

object FakeAlarms {
    /** Intents armed for [receiver], e.g. `MovementReceiver::class.java`. */
    fun armed(receiver: Class<*>): List<Intent> {
        val app = ApplicationProvider.getApplicationContext<Application>()
        return shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
            .map { shadowOf(it.operation).savedIntent }
            .filter { it.component?.className == receiver.name }
    }
}

/** Base for flow tests: database + clock, the common repositories and a few one-line actions. */
abstract class FlowTest {
    protected val t = TestDb()
    protected val ctx: Application = ApplicationProvider.getApplicationContext()
    protected val food by lazy { FoodRepository(t.db, t.dayClock) }
    protected val water by lazy { WaterRepository(t.db.waterEntryDao(), t.dayClock) }
    protected val weights by lazy { WeightRepository(t.db.weightEntryDao(), t.dayClock) }
    protected val habits by lazy { HabitsRepository(t.db, t.dayClock) }
    protected val movement by lazy { MovementRepository(t.db, t.dayClock) }
    protected val ai = FakeAiProvider()
    protected val health by lazy { FakeHealthConnect(t) }

    @After fun closeDb() = t.close()

    protected fun hours(h: Number) = t.advance((h.toDouble() * HOUR).toLong())

    protected suspend fun logMeal(name: String = "Meal", kcal: Double = 500.0, grams: Double = 300.0) = food.log(
        FoodSource.MANUAL,
        listOf(NewItem(name, grams, kcal, kcal * PROTEIN_SHARE / KCAL_PER_G_PROTEIN, 0.0, 0.0, ItemOrigin.MANUAL)),
    )

    /** A fresh DataStore-backed settings store per call (tests needing settings pass their scope). */
    protected fun settings(scope: CoroutineScope): SettingsStore = SettingsStore(
        PreferenceDataStoreFactory.create(scope = scope) {
            File(ctx.cacheDir, "qa-${ids.incrementAndGet()}-${System.nanoTime()}.preferences_pb")
        },
    )

    protected fun notifications() = shadowOf(ctx.getSystemService(NotificationManager::class.java)).allNotifications

    private companion object {
        const val HOUR = 60 * 60_000.0
        const val PROTEIN_SHARE = 0.2
        const val KCAL_PER_G_PROTEIN = 4.0
        val ids = AtomicInteger()
    }
}
