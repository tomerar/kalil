package app.kalil.qa

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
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
import app.kalil.notify.AlarmTriggerReceiver
import kotlinx.coroutines.CoroutineScope
import org.junit.After
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * T102 QA infrastructure (docs/qa-strategy.md §3). Fakes over mocks; tests never hit real GitHub or
 * Health Connect (D-52: no AI service in the app). Test names: `F##_<shape><n> <what>` (shape = G B M E I R).
 *
 * - FakeClock: [TestDb] (fixed Asia/Bangkok clock, [TestDb.advance], [TestDb.moveTo]).
 * - FakeGitHub: `app.kalil.sync.FakeGitHub` (MockWebServer dispatcher, Git Data API subset).
 * - [FakeHealthConnect]: writes what an import would (scale weigh-ins, steps) through the real repos.
 * - [FakeAlarms]: what is armed, per receiver, from Robolectric's AlarmManager.
 *
 * [FakeHealthConnect] writes what an import would, without Health Connect (not available under Robolectric).
 */
class FakeHealthConnect(private val t: TestDb) {
    suspend fun scaleWeighIn(day: String, kg: Double) =
        WeightRepository(t.db.weightEntryDao(), t.dayClock).logForDay(day, kg, MeasureSource.HEALTH_CONNECT)

    suspend fun steps(day: String, steps: Int) = MovementRepository(t.db, t.dayClock).saveSteps(day, steps)
}

object FakeAlarms {
    /** T446b: what the AlarmCoordinator armed — request key (`MEAL`, `HELD:CLAUDE`…) → trigger time. */
    fun keys(): Map<String, Long> {
        val app = ApplicationProvider.getApplicationContext<Application>()
        return shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
            .mapNotNull { a ->
                val intent = shadowOf(a.operation).savedIntent
                intent.getStringExtra(AlarmTriggerReceiver.EXTRA_KEY)?.let { it to a.triggerAtTime }
            }.toMap()
    }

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

/**
 * v1.9.1 journeys J1–J20: the journal as the owner's changes — one entry per group, oldest first, with what the
 * journeys assert (kind, area, source, the group it reverts) and the rows it touched.
 */
data class JournalGroup(
    val groupId: String,
    val kind: app.kalil.core.journal.Kind,
    val area: app.kalil.core.journal.Area,
    val source: app.kalil.core.journal.Source,
    val revertsGroupId: String?,
    val rowIds: List<String>,
)

fun app.kalil.data.KalilDatabase.journalGroups(): List<JournalGroup> =
    kotlinx.coroutines.runBlocking { changeJournalDao().all() }.groupBy { it.groupId }.map { (id, rows) ->
        val r = rows.first()
        JournalGroup(id, r.kind, r.area, r.source, r.revertsGroupId, rows.map { it.rowId })
    }
