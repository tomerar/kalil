package app.kalil.movement

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MicroStatus
import app.kalil.data.TestDb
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
import java.time.LocalDate

/**
 * DR-06 (walk reminder follows the step pace), DR-B09 (workouts and micro-workouts on separate channels),
 * DR-B03 (30 days of steps and micro-workouts for Progress › Workouts). Clock: Sat 2026-11-07 13:00 Bangkok;
 * quiet hours 22:30–07:00, so 13:00 is 360 of 930 waking minutes → 3,097 of 8,000 steps expected.
 */
@RunWith(AndroidJUnit4::class)
class MovementDriftTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val movement = MovementRepository(t.db, t.dayClock)
    private val nm get() = app.getSystemService(NotificationManager::class.java)

    @Before fun grant() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @After fun close() = t.close()

    private fun alarms(scope: CoroutineScope) = MovementAlarms(
        app,
        movement,
        HealthConnectSteps(
            app,
            movement,
            SettingsStore(
                PreferenceDataStoreFactory.create(scope = scope) {
                    tmp.newFile("s.preferences_pb").also { it.delete() }
                },
            ),
            t.dayClock,
        ),
        ReminderRepository(t.db, t.dayClock),
        t.dayClock,
    ).apply { createChannel() }

    @Test
    fun `DR-06 on pace - no walk reminder`() = runTest {
        val a = alarms(backgroundScope)
        movement.saveSteps("2026-11-07", 4000) // under the 8,000 goal, but ahead of the 3,097 pace
        a.fire(MovementKind.WALK)
        assertThat(shadowOf(nm).allNotifications).isEmpty()
    }

    @Test
    fun `DR-06 behind pace - the walk reminder shows with the steps so far`() = runTest {
        val a = alarms(backgroundScope)
        movement.saveSteps("2026-11-07", 1000)
        a.fire(MovementKind.WALK)
        val n = shadowOf(nm).allNotifications.single()
        assertThat(n.channelId).isEqualTo(MovementAlarms.CHANNEL)
        assertThat(n.extras.getString("android.text")).contains("1,000")
    }

    @Test
    fun `DR-06 steps unknown - the walk reminder still shows`() = runTest {
        alarms(backgroundScope).fire(MovementKind.WALK)
        assertThat(shadowOf(nm).allNotifications).hasSize(1)
    }

    @Test
    fun `DR-B09 micro-workouts post on their own channel, workouts keep the movement channel`() = runTest {
        val a = alarms(backgroundScope)
        assertThat(nm.getNotificationChannel(MovementAlarms.CHANNEL).name.toString()).isEqualTo("Workouts and walks")
        assertThat(nm.getNotificationChannel(MovementAlarms.CHANNEL_MICRO).name.toString()).isEqualTo("Quick exercises")
        a.fire(MovementKind.MICRO)
        assertThat(shadowOf(nm).allNotifications.single().channelId).isEqualTo(MovementAlarms.CHANNEL_MICRO)
    }

    @Test
    fun `DR-B09 a new micro channel keeps the owner's silenced movement channel silenced`() = runTest {
        nm.createNotificationChannel(
            NotificationChannel(MovementAlarms.CHANNEL, "Movement", NotificationManager.IMPORTANCE_NONE),
        )
        alarms(backgroundScope)
        assertThat(nm.getNotificationChannel(MovementAlarms.CHANNEL_MICRO).importance)
            .isEqualTo(NotificationManager.IMPORTANCE_NONE)
    }

    @Test
    fun `DR-B03 history - 30 days oldest first, steps and done micro-workouts per day`() = runTest {
        movement.saveSteps("2026-11-07", 6240)
        movement.saveSteps("2026-11-05", 9100)
        movement.saveSteps("2026-10-01", 7000) // older than 30 days
        val ex = movement.exercises()
        movement.logMicro(ex[0].id, MicroStatus.DONE)
        movement.logMicro(ex[1].id, MicroStatus.DONE)
        movement.logMicro(ex[2].id, MicroStatus.SKIPPED)
        movement.logMicro(ex[3].id, MicroStatus.DONE)?.let { movement.deleteMicro(it) }
        val days = movement.history(30)
        assertThat(days).hasSize(30)
        assertThat(days.first().day).isEqualTo(LocalDate.of(2026, 10, 9))
        assertThat(days.last().day).isEqualTo(LocalDate.of(2026, 11, 7))
        assertThat(days.last().steps).isEqualTo(6240)
        assertThat(days.last().microDone).isEqualTo(2)
        assertThat(days.mapNotNull { it.steps }).containsExactly(9100, 6240).inOrder()
    }
}
