package app.kalil.movement

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSerializer
import app.kalil.backup.RestoreMode
import app.kalil.core.model.ExerciseUnit
import app.kalil.core.model.MicroStatus
import app.kalil.core.model.WorkoutType
import app.kalil.data.TestDb
import app.kalil.data.entity.WorkoutLogEntity
import app.kalil.data.settings.SettingsStore
import app.kalil.notify.ReminderRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * T083–T086 (US6, F10): plan, logging, adherence + streak, micro-workouts, steps cache, settings.
 * Clock: Sat 2026-11-07 13:00 Bangkok.
 */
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
    fun `F10_M1 micro Done from the notification (app closed) updates the tally, Skip doesn't count`() = runTest {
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
    fun `F10_G3 workout reminder and evening nudge stay quiet once the workout is done`() = runTest {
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

    @Test
    fun `F10_R1 a merged backup wins over fresh seeds - no duplicates, owner deletions stay deleted`() = runTest {
        // Phone A: defaults, the owner removed the home workout and edited push-ups to 15.
        val a = TestDb()
        val movA = MovementRepository(a.db, a.dayClock)
        movA.plans().first { it.type == WorkoutType.HOME }.let { movA.deletePlan(it) }
        movA.allExercises().first { it.name == "@pushups" }.let { movA.saveExercise(it.copy(amount = 15)) }
        val text = BackupSerializer(a.db, a.clock, appVersion = "0.6.0", deviceId = "a").export()
        a.close()
        // Phone B: fresh install seeded at start, then merges A's backup.
        movement.plans()
        movement.allExercises()
        BackupSerializer(t.db, t.clock, appVersion = "0.6.0", deviceId = "b").run {
            restore(parse(text), RestoreMode.MERGE)
        }
        assertThat(movement.plans().map { it.type }).containsExactly(WorkoutType.RUN, WorkoutType.GYM)
        assertThat(movement.summary().week.planned).isEqualTo(2)
        assertThat(movement.allExercises().filter { it.name == "@pushups" }.map { it.amount }).containsExactly(15)
    }

    @Test
    fun `seeding twice at the same time writes one set`() = runTest {
        kotlinx.coroutines.coroutineScope {
            repeat(4) { launch { movement.plans() } }
            repeat(4) { launch { movement.allExercises() } }
        }
        assertThat(t.db.workoutPlanDao().all()).hasSize(3)
        assertThat(t.db.microExerciseDao().all()).hasSize(5)
    }

    @Test
    fun `two workouts on one day plan one workout day, the reminder names the one whose time came`() = runTest {
        val sat = MovementRepository.maskOf(java.time.DayOfWeek.SATURDAY)
        val (run, gym) = movement.plans()
        movement.savePlan(run.copy(daysMask = sat, timeMin = 7 * 60))
        movement.savePlan(gym.copy(daysMask = sat, timeMin = 12 * 60)) // 13:00 now → gym
        val s = movement.summary()
        assertThat(s.week.planned).isEqualTo(2) // Sat + Thu
        assertThat(s.plannedToday?.type).isEqualTo(WorkoutType.GYM)
    }

    @Test
    fun `F10_I1 after a reboot every enabled movement alarm is armed again`() = runTest {
        val alarms = MovementAlarms(
            app,
            movement,
            HealthConnectSteps(app, movement, settings(backgroundScope), t.dayClock),
            ReminderRepository(t.db, t.dayClock),
            t.dayClock,
        )
        movement.saveSettings(MovementSettings(walkReminder = true), ReminderRepository.DEFAULT_QUIET)
        alarms.rescheduleAll() // what the receiver does on BOOT_COMPLETED / TIME_SET
        val scheduled = shadowOf(app.getSystemService(android.app.AlarmManager::class.java)).scheduledAlarms
            .map { shadowOf(it.operation).savedIntent }
            .filter { it.component?.className == MovementReceiver::class.java.name }
        // workout, nudge, micro, walk (the app's other alarms are someone else's)
        assertThat(scheduled.map { it.getStringExtra(MovementAlarms.EXTRA_KIND) })
            .containsExactly("WORKOUT", "NUDGE", "MICRO", "WALK")
    }

    @Test
    fun `workout undo removes it (soft delete) and the week goes back`() = runTest {
        val id = movement.logWorkout(WorkoutType.GYM, 40, null, null)
        movement.deleteWorkout(id)
        assertThat(movement.summary().doneToday).isFalse()
        assertThat(t.db.workoutLogDao().all().single().deletedAt).isNotNull()
    }
}
