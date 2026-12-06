package app.kalil.qa

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import androidx.core.app.NotificationCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.habits.FastingPlan
import app.kalil.core.model.FastingMode
import app.kalil.habits.FastingAlarms
import app.kalil.habits.FastingOngoing
import app.kalil.habits.HabitsRepository
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.ReminderRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** F19 (002 US-D6): the ongoing fasting notification on the owner's Android 15 path + its fallback rules. */
@RunWith(AndroidJUnit4::class)
class F19FastingLiveTest : FlowTest() {
    private val nm get() = ctx.getSystemService(NotificationManager::class.java)
    private val plans by lazy { HabitsRepository(t.db, t.dayClock) }
    private val ongoing by lazy { FastingOngoing(ctx, plans, t.dayClock) }

    @Before fun grant() = shadowOf(
        ctx as android.app.Application,
    ).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun posted(): Notification? = shadowOf(nm).allNotifications.singleOrNull()

    private suspend fun fastingUntil14() {
        BackupSeed.seed(t.db)
        // 13:00 now; eating window 14:00–22:00 → fasting, the window opens in 60 min.
        plans.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
    }

    @Test
    fun `F19_G1 F19_B1 fasting - silent ongoing countdown with progress and two actions, public, P1 path`() = runTest {
        fastingUntil14()
        ongoing.update()
        val n = posted()!!
        assertThat(n.flags and Notification.FLAG_ONGOING_EVENT).isNotEqualTo(0)
        assertThat(n.visibility).isEqualTo(NotificationCompat.VISIBILITY_PUBLIC)
        assertThat(n.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN)).isTrue()
        assertThat(n.`when`).isEqualTo(t.clock.millis() + 60 * 60_000L)
        assertThat(n.extras.getInt(Notification.EXTRA_PROGRESS_MAX)).isEqualTo(1000)
        assertThat(n.actions.map { it.title.toString() }).containsExactly("End fast", "+250 ml").inOrder()
        // B1: promotion isn't granted here → the P1 notification, not a promoted one.
        assertThat(ongoing.canPromote()).isFalse()
        assertThat(n.extras.getBoolean("android.requestPromotedOngoing", false)).isFalse()
    }

    @Test
    fun `SM-T-13 F19_E1 the ongoing notification wakes only at the window edge - the chronometer counts`() = runTest {
        fastingUntil14()
        ongoing.update()
        // No 15-minute refresh (~64 wake-ups a fast): one wake at the phase edge, the system chronometer counts.
        assertThat(ongoing.nextWake()).isEqualTo(t.clock.millis() + 60 * 60_000L)
        val n = posted()!!
        assertThat(n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)).isTrue()
        assertThat(n.`when`).isEqualTo(t.clock.millis() + 60 * 60_000L)
    }

    @Test
    fun `F19_M1 End fast - the fast is recorded as ended and the notification leaves`() = runTest {
        fastingUntil14()
        ongoing.update()
        plans.endFastNow()
        ongoing.update() // the plan still says "fasting" until 14:00 — the ended fast wins (review HIGH 1)
        assertThat(posted()).isNull()
        assertThat(ongoing.nextWake()).isEqualTo(t.clock.millis() + 60 * 60_000L)
    }

    @Test
    fun `F19_E3 cut-off with the kitchen still open - no notification, but a wake-up when it closes`() = runTest {
        BackupSeed.seed(t.db)
        // 13:00 now; kitchen closes at 20:00 → nothing yet, a refresh exactly at 20:00 (review HIGH 2).
        plans.savePlan(FastingPlan(FastingMode.CUTOFF, cutoffMin = 20 * 60))
        ongoing.update()
        assertThat(posted()).isNull()
        assertThat(ongoing.nextWake()).isEqualTo(t.clock.millis() + 7 * 60 * 60_000L)
    }

    @Test
    fun `no plan - nothing ongoing`() = runTest {
        BackupSeed.seed(t.db)
        plans.savePlan(FastingPlan(FastingMode.OFF))
        ongoing.update()
        assertThat(posted()).isNull()
    }

    @Test
    fun `F19_G2 Android 16 with promotion allowed - the same content, promoted, with progress`() = runTest {
        fastingUntil14()
        ongoing.promotionAllowed = { true }
        ongoing.update()
        val n = posted()!!
        assertThat(n.extras.getBoolean("android.requestPromotedOngoing", false)).isTrue()
        assertThat(n.extras.getString(Notification.EXTRA_TEMPLATE)).contains("ProgressStyle")
        assertThat(n.actions.map { it.title.toString() }).containsExactly("End fast", "+250 ml").inOrder()
        assertThat(n.`when`).isEqualTo(t.clock.millis() + 60 * 60_000L)
    }

    @Test
    fun `F19_R1 notifications back on mid-fast - the ongoing notification returns on resume with the right time`() =
        runTest {
            fastingUntil14()
            val c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
            val live = FastingOngoing(ctx, plans, t.dayClock, c)
            FastingAlarms(ctx, plans, ReminderRepository(t.db, t.dayClock), t.dayClock, c, live).createChannel()
            shadowOf(ctx as android.app.Application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
            c.recompute() // the fast runs with notifications off: nothing shown
            live.update()
            assertThat(posted()).isNull()
            t.advance(10 * 60_000L)
            shadowOf(ctx as android.app.Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            c.recompute(onlyIfNotifyChanged = true) // MainActivity.onResume, back from the settings
            val n = posted()
            assertThat(n).isNotNull()
            assertThat(n!!.`when`).isEqualTo(t.clock.millis() + 50 * 60_000L) // the window opens at 14:00
            assertThat(shadowOf(nm).allNotifications).hasSize(1) // no burst
            assertThat(t.db.fastLogDao().all().count { it.actualEndAt == null }).isEqualTo(1) // no second fast
        }
}
