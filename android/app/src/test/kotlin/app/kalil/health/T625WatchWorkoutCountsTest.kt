package app.kalil.health

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupService
import app.kalil.coach.CoachContextLoader
import app.kalil.coach.FoodKnowledge
import app.kalil.core.habits.WorkoutStats
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.WriteClock
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.food.PhotoStore
import app.kalil.habits.HabitsRepository
import app.kalil.habits.InsightsLoader
import app.kalil.movement.MovementRepository
import app.kalil.sync.DataRepoExporter
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.Instant

/**
 * 012 T625 (FR-W11, F66 G2): a workout from the watch is an ordinary `workout_log` row, so every place that counts
 * workouts counts it — once, also after the same session is read again: the week „X מתוך Y“, the move ring, Claude's
 * `workoutsThisWeek`, and the data repo's day file. No new calculation (P15).
 */
@RunWith(AndroidJUnit4::class)
class T625WatchWorkoutCountsTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val ctx = ApplicationProvider.getApplicationContext<Application>()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val movement = MovementRepository(t.db, t.dayClock, stamps, ChangeWriter(t.db, t.dayClock, stamps))
    private val reader = FakeHealthReader().apply {
        sessions = listOf(
            HealthReader.ExerciseRead(
                "a",
                Instant.parse("2026-11-07T00:10:00Z"),
                Instant.parse("2026-11-07T00:42:00Z"),
                RUNNING,
                0,
                null,
            ),
        )
        distances = mapOf(Instant.parse("2026-11-07T00:10:00Z").toEpochMilli() to 5_100.0)
    }

    @After fun close() = t.close()

    private fun CoroutineScope.settings() = SettingsStore(
        PreferenceDataStoreFactory.create(scope = this) { tmp.newFile("s.preferences_pb").also { it.delete() } },
    )

    /** Imports the run twice (a second app open reads the same session again). */
    private suspend fun importTwice(settings: SettingsStore) {
        settings.setHealthConnectWorkouts(true)
        val watch = HealthConnectWorkouts(reader, movement, settings, t.dayClock)
        assertThat(watch.importIfEnabled()).isEqualTo(1)
        t.advance(MINUTE)
        assertThat(watch.importIfEnabled()).isEqualTo(0)
    }

    /** A profile and a day of data, without the seed's own typed run today (it would win, FR-W08). */
    private suspend fun seed() {
        app.kalil.backup.BackupSeed.seed(t.db)
        t.db.workoutLogDao().clear()
    }

    @Test
    fun `F66_G2 the week counts the watch run once`() = runTest {
        val before = movement.summary().week.done
        importTwice(settings())
        assertThat(movement.summary().week.done).isEqualTo(before + 1)
    }

    @Test
    fun `F66_G2 the move ring is full - the watch run is today's workout`() = runTest {
        assertThat(WorkoutStats.moveRing(movement.summary().doneToday, 0, 3, null, 8000)).isLessThan(1f)
        importTwice(settings())
        val sum = movement.summary()
        assertThat(sum.doneToday).isTrue()
        assertThat(WorkoutStats.moveRing(sum.doneToday, 0, 3, null, 8000)).isEqualTo(1f)
    }

    @Test
    fun `F66_G2 Claude's workoutsThisWeek counts the watch run once`() = runTest {
        seed()
        val loader = CoachContextLoader(
            t.db,
            FoodRepository(t.db, t.dayClock),
            HabitsRepository(t.db, t.dayClock),
            movement,
            InsightsLoader(t.db, t.dayClock),
            FoodKnowledge(ctx),
            t.dayClock,
        )
        val before = loader.load("en")!!.today.workoutsThisWeek!!.substringBefore('/').toInt()
        importTwice(settings())
        val after = loader.load("en")!!.today.workoutsThisWeek!!
        assertThat(after.substringBefore('/').toInt()).isEqualTo(before + 1)
    }

    @Test
    fun `F66_G2 the data repo's day file shows the watch run as the day's workout`() = runTest {
        val settings = settings()
        seed()
        importTwice(settings)
        val exporter = DataRepoExporter(
            t.db,
            FoodRepository(t.db, t.dayClock),
            BackupService(ctx, t.db, t.clock, t.dayClock, settings, testLocal()) { error("no folder") },
            PhotoStore(ctx, t.dayClock),
            settings,
            t.dayClock,
            app.kalil.habits.CravingTimer(ctx, t.dayClock),
        )
        val files = exporter.export(sinceMillis = null).associate { it.path to String(it.bytes!!) }
        val day = Json.parseToJsonElement(files.getValue("days/2026/11/2026-11-07.json")).jsonObject
        val workout = day["workout"]!!.jsonObject
        assertThat(workout["done"]!!.jsonPrimitive.content).isEqualTo("true")
        assertThat(workout["type"]!!.jsonPrimitive.content).isEqualTo("RUN")
        assertThat(workout["minutes"]!!.jsonPrimitive.content).isEqualTo("32")
        assertThat(workout["km"]!!.jsonPrimitive.content).isEqualTo("5.1")
        assertThat(t.db.workoutLogDao().all().count { it.id == "hc-a" }).isEqualTo(1)
    }

    private companion object {
        const val RUNNING = 56
        const val MINUTE = 60_000L
    }
}
