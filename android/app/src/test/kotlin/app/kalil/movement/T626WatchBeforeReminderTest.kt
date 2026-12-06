package app.kalil.movement

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MeasureSource
import app.kalil.core.model.WorkoutType
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.repo.WriteClock
import app.kalil.data.settings.SettingsStore
import app.kalil.health.FakeHealthReader
import app.kalil.health.HealthConnectWorkouts
import app.kalil.health.HealthReader
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.ReminderRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.Instant

/**
 * 012 T626 (FR-W14, A-22, F67): before the planned-workout reminder, its „later“ and the 19:00 nudge, MovementAlarms
 * reads the watch once (5 s at most). A run the watch already recorded today = no reminder (US-W4); a read that
 * throws, is too slow, or a switch that is off = the reminder exactly as in 1.9.1.
 */
@RunWith(AndroidJUnit4::class)
class T626WatchBeforeReminderTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val movement = MovementRepository(t.db, t.dayClock, stamps, ChangeWriter(t.db, t.dayClock, stamps))
    private val reader = FakeHealthReader().apply {
        sessions = listOf(
            HealthReader.ExerciseRead(
                "a",
                Instant.parse("2026-11-07T00:10:00Z"), // 07:10 today
                Instant.parse("2026-11-07T00:42:00Z"),
                RUNNING,
                0,
                null,
            ),
        )
    }
    private val nm get() = shadowOf(app.getSystemService(NotificationManager::class.java))

    @Before fun grant() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @After fun close() = t.close()

    private suspend fun CoroutineScope.alarms(on: Boolean, planType: WorkoutType? = null): MovementAlarms {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = this) { tmp.newFile("s.preferences_pb").also { it.delete() } },
        )
        if (on) settings.setHealthConnectWorkouts(true)
        // A plan for today (Saturday) at 09:00 — its reminder and the 19:00 nudge are due.
        val sat = MovementRepository.maskOf(java.time.DayOfWeek.SATURDAY)
        movement.plans().first().let {
            movement.savePlan(it.copy(daysMask = sat, timeMin = 9 * 60, type = planType ?: it.type))
        }
        return MovementAlarms(
            app,
            movement,
            HealthConnectSteps(app, movement, settings, t.dayClock),
            ReminderRepository(t.db, t.dayClock),
            t.dayClock,
            AlarmCoordinator.local(app, t.db, t.dayClock),
            HealthConnectWorkouts(reader, movement, settings, t.dayClock),
        ).apply { createChannel() }
    }

    @Test
    fun `F67_G1 F67_G2 a watch run imported at reminder time - no workout reminder, no later, no nudge`() = runTest {
        val alarms = alarms(on = true)
        alarms.fire(MovementKind.WORKOUT)
        assertThat(nm.allNotifications).isEmpty()
        assertThat(t.db.workoutLogDao().all().single().source).isEqualTo(MeasureSource.HEALTH_CONNECT)
        alarms.fire(MovementKind.WORKOUT_LATER)
        alarms.fire(MovementKind.NUDGE)
        assertThat(nm.allNotifications).isEmpty()
        assertThat(reader.sessionReads).isEqualTo(3) // once per reminder, never in the planner
    }

    @Test
    fun `F67_M1 the plan says GYM, the watch has a RUN - the day is done, no reminder, no nudge`() = runTest {
        val alarms = alarms(on = true, planType = WorkoutType.GYM)
        alarms.fire(MovementKind.WORKOUT)
        alarms.fire(MovementKind.NUDGE)
        assertThat(nm.allNotifications).isEmpty()
        assertThat(t.db.workoutLogDao().all().single().type).isEqualTo(WorkoutType.RUN)
        assertThat(movement.summary().doneToday).isTrue() // any workout, as typed today
    }

    @Test
    fun `F67_B1 the read throws - the reminder posts as in 1_9_1`() = runTest {
        val alarms = alarms(on = true)
        reader.failure = IllegalStateException("no background permission")
        alarms.fire(MovementKind.WORKOUT)
        assertThat(nm.allNotifications).hasSize(1)
        assertThat(t.db.workoutLogDao().all()).isEmpty()
    }

    @Test
    fun `F67_E1 the read takes longer than 5 s - the nudge posts, no crash`() = runTest {
        val alarms = alarms(on = true)
        reader.delayMs = 10_000
        alarms.fire(MovementKind.NUDGE)
        assertThat(nm.allNotifications.single().extras.getString("android.text")).isEqualTo("Even 15 minutes counts.")
    }

    @Test
    fun `SC-W2 switch off - Health Connect is never read and the reminder posts as before`() = runTest {
        val alarms = alarms(on = false)
        alarms.fire(MovementKind.WORKOUT)
        assertThat(nm.allNotifications).hasSize(1)
        assertThat(reader.sessionReads).isEqualTo(0)
        assertThat(reader.permissionReads).isEqualTo(0)
    }

    @Test
    fun `A-22 a planner recompute never calls Health Connect`() = runTest {
        val alarms = alarms(on = true)
        alarms.rescheduleAll()
        assertThat(reader.sessionReads).isEqualTo(0)
    }

    private companion object {
        const val RUNNING = 56
    }
}
