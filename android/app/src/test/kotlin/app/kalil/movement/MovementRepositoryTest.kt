package app.kalil.movement

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.ExerciseUnit
import app.kalil.core.model.MicroStatus
import app.kalil.core.model.WorkoutType
import app.kalil.data.TestDb
import app.kalil.data.entity.WorkoutLogEntity
import app.kalil.data.settings.SettingsStore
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

/** T083–T086 (US6, F10): plan, logging, adherence + streak, micro-workouts, steps cache, settings. Sat 2026-11-07 13:00 Bangkok. */
@RunWith(AndroidJUnit4::class)
class MovementRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val movement = MovementRepository(t.db, t.dayClock)

    @Before fun grant() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @After fun close() = t.close()

    private fun settings(scope: CoroutineScope) = SettingsStore(
        PreferenceDataStoreFactory.create(scope = scope) { tmp.newFile("s.preferences_pb").also { it.delete() } },
    )

    private suspend fun logOn(day: String, type: WorkoutType = WorkoutType.GYM) = t.db.workoutLogDao().upsert(
        WorkoutLogEntity("w-$day-${type.name}", 1, 1, null, day, type, 40),
    )

    @Test
    fun `F10_G1 default plan is 3 a week, logging updates adherence and the week streak`() = runTest {
        val plans = movement.plans()
        assertThat(plans.map { it.type }).containsExactly(WorkoutType.RUN, WorkoutType.GYM, WorkoutType.HOME)
        assertThat(movement.summary().week.planned).isEqualTo(3)
        // Last week (Sun 10-25 … Sat 10-31) met, this week 2 so far.
        listOf("2026-10-25", "2026-10-27", "2026-10-29").forEach { logOn(it) }
        logOn("2026-11-01")
        logOn("2026-11-03")
        var s = movement.summary()
        assertThat(s.week.done).isEqualTo(2)
        assertThat(s.streakWeeks).isEqualTo(1) // the week in progress doesn't break it
        movement.logWorkout(WorkoutType.RUN, 30, 5_000, "  easy  ")
        s = movement.summary()
        assertThat(s.week.done).isEqualTo(3)
        assertThat(s.week.met).isTrue()
        assertThat(s.streakWeeks).isEqualTo(2)
        assertThat(s.doneToday).isTrue()
    }

    @Test
    fun `F10_G2 a run keeps its distance, a gym workout doesn't, two on one day count once`() = runTest {
        movement.logWorkout(WorkoutType.RUN, 30, 5_000, null)
        movement.logWorkout(WorkoutType.GYM, 45, 3_000, "  ")
        val rows = t.db.workoutLogDao().all()
        assertThat(rows.first { it.type == WorkoutType.RUN }.distanceM).isEqualTo(5_000)
        assertThat(rows.first { it.type == WorkoutType.GYM }.distanceM).isNull()
        assertThat(rows.first { it.type == WorkoutType.GYM }.note).isNull()
        assertThat(movement.summary().week.done).isEqualTo(1)
    }

    @Test
    fun `F10_E1 week starts Sunday - Saturday's workout is last week, no plan means 0 of 0`() = runTest {
        logOn("2026-10-31") // Saturday → previous week
        assertThat(movement.summary().week.done).isEqualTo(0)
        movement.plans().forEach { movement.deletePlan(it) }
        val s = movement.summary()
        assertThat(s.week.planned).isEqualTo(0)
        assertThat(s.week.met).isFalse()
        assertThat(s.streakWeeks).isEqualTo(0)
        assertThat(movement.plans()).isEmpty() // deleted plans are not re-seeded
    }

    @Test
    fun `F10_M1 micro-workout Done from the notification with the app closed updates the tally, Skip doesn't count`() = runTest {
        val alarms = MovementAlarms(
            app,
            movement,
            HealthConnectSteps(app, movement, settings(backgroundScope), t.dayClock),
            ReminderRepository(t.db, t.dayClock),
            t.dayClock,
        ).apply { createChannel() }
        val ex = movement.exercises()
        assertThat(ex.map { it.name }).containsExactly("@pushups", "@squats", "@plank", "@lunges", "@stairs")
        alarms.onAction(MovementAlarms.ACTION_MICRO_DONE, Intent().putExtra(MovementAlarms.EXTRA_ID, ex[0].id))
        alarms.onAction(MovementAlarms.ACTION_MICRO_SKIP, Intent().putExtra(MovementAlarms.EXTRA_ID, ex[1].id))
        assertThat(movement.summary().microDone).isEqualTo(1)
        assertThat(
            t.db.microWorkoutLogDao().all().map {
                it.status
            },
        ).containsExactly(MicroStatus.DONE, MicroStatus.SKIPPED)
    }

    @Test
    fun `micro prompt suggests an exercise with Done, Later and Skip, in the owner's words`() = runTest {
        val alarms = MovementAlarms(
            app,
            movement,
            HealthConnectSteps(app, movement, settings(backgroundScope), t.dayClock),
            ReminderRepository(t.db, t.dayClock),
            t.dayClock,
        ).apply { createChannel() }
        alarms.fire(MovementKind.MICRO)
        val n = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single()
        assertThat(n.actions.map { it.title.toString() }).containsExactly("Done", "Later", "Skip").inOrder()
        assertThat(n.extras.getString("android.text")).doesNotContain("@")
    }

    @Test
    fun `workout reminder and evening nudge stay quiet once the workout is done`() = runTest {
        val alarms = MovementAlarms(
            app,
            movement,
            HealthConnectSteps(app, movement, settings(backgroundScope), t.dayClock),
            ReminderRepository(t.db, t.dayClock),
            t.dayClock,
        ).apply { createChannel() }
        val sat = MovementRepository.maskOf(java.time.DayOfWeek.SATURDAY)
        movement.plans().first().let { movement.savePlan(it.copy(daysMask = sat, timeMin = 9 * 60)) }
        val nm = shadowOf(app.getSystemService(NotificationManager::class.java))
        alarms.fire(MovementKind.NUDGE)
        assertThat(nm.allNotifications.single().extras.getString("android.text")).isEqualTo("Even 15 minutes counts.")
        app.getSystemService(NotificationManager::class.java).cancelAll()
        alarms.onAction(
            MovementAlarms.ACTION_WORKOUT_DONE,
            Intent().putExtra(MovementAlarms.EXTRA_TYPE, "RUN").putExtra(MovementAlarms.EXTRA_MIN, 15),
        )
        assertThat(movement.summary().doneToday).isTrue()
        alarms.fire(MovementKind.WORKOUT)
        alarms.fire(MovementKind.NUDGE)
        assertThat(nm.allNotifications).isEmpty()
    }

    @Test
    fun `settings round-trip in the reminder rows, custom exercises can't pose as seeds`() = runTest {
        val s =
            MovementSettings(
                eveningNudge = false,
                microPerDay = 5,
                microStartMin = 9 * 60,
                walkReminder = true,
                walkAtMin =
                    18 * 60,
            )
        movement.saveSettings(s, ReminderRepository.DEFAULT_QUIET)
        assertThat(movement.settings()).isEqualTo(s)
        movement.addExercise(" Burpees ", 8, ExerciseUnit.REPS)
        assertThat(movement.allExercises().map { it.name }).contains("Burpees")
        assertThat(runCatching { movement.addExercise("@pushups", 8, ExerciseUnit.REPS) }.isFailure).isTrue()
    }

    @Test
    fun `steps cache - one row per day, updated in place`() = runTest {
        movement.saveSteps("2026-11-07", 1200)
        movement.saveSteps("2026-11-07", 5400)
        assertThat(t.db.stepDayDao().all().single().steps).isEqualTo(5400)
        assertThat(movement.summary().steps).isEqualTo(5400)
    }

    @Test
    fun `F10_B1 Health Connect off or unavailable - no steps, nothing cached`() = runTest {
        val steps = HealthConnectSteps(app, movement, settings(backgroundScope), t.dayClock)
        assertThat(steps.refresh()).isNull()
        assertThat(t.db.stepDayDao().all()).isEmpty()
    }
}
