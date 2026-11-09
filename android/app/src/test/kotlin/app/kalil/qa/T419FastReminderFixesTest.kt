package app.kalil.qa

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.habits.FastingPlan
import app.kalil.core.habits.ReminderKind
import app.kalil.core.model.FastingMode
import app.kalil.data.repo.DrinkRequest
import app.kalil.habits.FastingAlarms
import app.kalil.habits.FastingOngoing
import app.kalil.habits.HabitsRepository
import app.kalil.notify.AlarmLedger
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.ui.navigation.SettingsLinks
import app.kalil.ui.navigation.SettingsSection
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * T419 fixes A, fasting notifications: the heads-ups get End fast · Later · Mute today and open My day (D4-04, D4-10,
 * FT-10); the ongoing notification offers his usual cup (D4-09). Clock: Sat 2026-11-07 13:00 Bangkok.
 */
@RunWith(AndroidJUnit4::class)
class T419FastReminderFixesTest : FlowTest() {
    private val manager get() = ctx.getSystemService(NotificationManager::class.java)
    private val plans by lazy { HabitsRepository(t.db, t.dayClock) }
    private val alarms by lazy {
        FastingAlarms(ctx, plans, ReminderRepository(t.db, t.dayClock), t.dayClock).apply { createChannel() }
    }

    @Before fun grant() = shadowOf(
        ctx as android.app.Application,
    ).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun headsUp(): Notification =
        shadowOf(manager).allNotifications.single { it.channelId == FastingAlarms.CHANNEL }

    private fun actions(n: Notification) = n.actions.orEmpty().map { it.title.toString() }

    /** 13:00 now; eating window 14:00–22:00 → a fast is running until 14:00. */
    private suspend fun fastingUntil14() {
        BackupSeed.seed(t.db)
        plans.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
        plans.syncFastLog()
    }

    @Test
    fun `D4-10 D4-04 FT-10 a fasting heads-up - End fast, Later and Mute today, tapping it opens My day`() = runTest {
        fastingUntil14()
        assertThat(plans.hasActiveFast()).isTrue()
        alarms.fire(ReminderKind.WINDOW_OPENS)
        val n = headsUp()
        assertThat(actions(n)).containsExactly("End fast", "Later", "Mute today").inOrder()
        val opens = shadowOf(n.contentIntent).savedIntent
        assertThat(opens.action).isEqualTo(SettingsLinks.ACTION_OPEN_SETTINGS)
        assertThat(opens.getStringExtra(SettingsLinks.EXTRA_SECTION)).isEqualTo(SettingsSection.MY_DAY.name)
        val end = shadowOf(n.actions[0].actionIntent).savedIntent
        assertThat(end.action).isEqualTo(FastingAlarms.ACTION_HEADS_UP_END)
        assertThat(end.getStringExtra(FastingAlarms.EXTRA_KIND)).isEqualTo("WINDOW_OPENS")

        alarms.onHeadsUp(FastingAlarms.ACTION_HEADS_UP_END, ReminderKind.WINDOW_OPENS)
        assertThat(plans.hasActiveFast()).isFalse()
        assertThat(shadowOf(manager).allNotifications.none { it.channelId == FastingAlarms.CHANNEL }).isTrue()
    }

    @Test
    fun `D4-10 Later brings the heads-up back in 30 minutes, Mute today keeps every heads-up quiet`() = runTest {
        fastingUntil14()
        alarms.fire(ReminderKind.CUTOFF_SOON)
        assertThat(actions(headsUp())).containsAtLeast("Later", "Mute today").inOrder()
        alarms.onHeadsUp(FastingAlarms.ACTION_HEADS_UP_LATER, ReminderKind.CUTOFF_SOON)
        val later = AlarmLedger(ctx).read().snoozes.getValue("FAST_CUTOFF_SOON")
        assertThat(later.until).isEqualTo(t.clock.millis() + 30 * 60_000L)

        alarms.onHeadsUp(FastingAlarms.ACTION_HEADS_UP_MUTE, ReminderKind.CUTOFF_SOON)
        val mutes = AlarmLedger(ctx).read().mutes
        assertThat(mutes.keys).containsAtLeast("FAST_WINDOW_OPENS", "FAST_WINDOW_CLOSES_SOON", "FAST_CUTOFF_SOON")
        alarms.fire(ReminderKind.WINDOW_OPENS)
        assertThat(shadowOf(manager).allNotifications.none { it.channelId == FastingAlarms.CHANNEL }).isTrue()
    }

    @Test
    fun `D4-09 the ongoing fast notification offers his usual cup, not a fixed 250 ml of water`() = runTest {
        fastingUntil14()
        repeat(3) { food.logDrink(DrinkRequest("coffee", 200, "Coffee")) }
        val ongoing = FastingOngoing(ctx, plans, t.dayClock)
        ongoing.update()
        val n = shadowOf(manager).allNotifications.single { it.channelId == FastingOngoing.LIVE_CHANNEL }
        assertThat(actions(n)).containsExactly("End fast", "Coffee +200 ml").inOrder()
        val cup = shadowOf(n.actions[1].actionIntent).savedIntent
        assertThat(cup.getStringExtra(ReminderScheduler.EXTRA_DRINK)).isEqualTo("coffee")
        assertThat(cup.getIntExtra(ReminderScheduler.EXTRA_ML, 0)).isEqualTo(200)
    }
}
