package app.kalil.movement

import android.Manifest
import android.app.Application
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

/**
 * F1-28 (H5-2): a micro-workout prompt's Done / Skip is written once per firing — a double tap, a broadcast delivered
 * again, or Done then Skip of the same prompt write one row; the next prompt is its own firing.
 */
@RunWith(AndroidJUnit4::class)
class F128MicroOncePerFiringTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val movement = MovementRepository(t.db, t.dayClock)

    @Before fun grant() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @After fun close() = t.close()

    private fun settings(scope: CoroutineScope) = SettingsStore(
        PreferenceDataStoreFactory.create(scope = scope) { tmp.newFile("s.preferences_pb").also { it.delete() } },
    )

    /** The intent behind the posted prompt's button [title] (what the system broadcasts on a tap). */
    private fun button(title: String) =
        shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single()
            .actions.single { it.title.toString() == title }
            .actionIntent.let { shadowOf(it).savedIntent }

    @Test
    fun `F128 Done twice, then Skip, of one prompt writes one row - the next prompt writes its own`() = runTest {
        val alarms = MovementAlarms(
            app,
            movement,
            HealthConnectSteps(app, movement, settings(backgroundScope), t.dayClock),
            ReminderRepository(t.db, t.dayClock),
            t.dayClock,
        ).apply { createChannel() }
        alarms.fire(MovementKind.MICRO)
        val done = button("Done")
        val skip = button("Skip")
        alarms.onAction(done.action!!, done)
        alarms.onAction(done.action!!, done) // a double tap / the same broadcast again
        alarms.onAction(skip.action!!, skip)
        assertThat(t.db.microWorkoutLogDao().all().map { it.status }).containsExactly(MicroStatus.DONE)

        alarms.fire(MovementKind.MICRO) // the next firing
        val next = button("Done")
        alarms.onAction(next.action!!, next)
        assertThat(t.db.microWorkoutLogDao().all()).hasSize(2)
    }
}
