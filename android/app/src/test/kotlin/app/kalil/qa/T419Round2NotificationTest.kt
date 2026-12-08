package app.kalil.qa

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.backup.BackupSeed
import app.kalil.core.food.Cup
import app.kalil.core.habits.FastingPlan
import app.kalil.core.habits.ReminderKind
import app.kalil.core.model.FastingMode
import app.kalil.core.model.ReminderType
import app.kalil.data.repo.DrinkRequest
import app.kalil.habits.FastingAlarms
import app.kalil.habits.FastingOngoing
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
import java.util.Locale

/**
 * T419 round 2, notifications: what a tap opens and where tuning lives (FT2-03), the ongoing fast's cup (CR2-04) and
 * a "Later" that comes after the window closed (CR2-08). Clock: Sat 2026-11-07 13:00 Bangkok.
 */
@RunWith(AndroidJUnit4::class)
class T419Round2NotificationTest : FlowTest() {
    private val manager get() = ctx.getSystemService(NotificationManager::class.java)
    private val alarms by lazy {
        FastingAlarms(ctx, habits, ReminderRepository(t.db, t.dayClock), t.dayClock).apply { createChannel() }
    }
    private val scheduler by lazy {
        ReminderScheduler(ctx, t.db, ReminderRepository(t.db, t.dayClock), t.dayClock).apply { createChannels() }
    }

    @Before fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun shown(channel: String): List<Notification> =
        shadowOf(manager).allNotifications.filter { it.channelId == channel }

    private fun actions(n: Notification) = n.actions.orEmpty().map { it.title.toString() }

    private fun opens(n: Notification) = shadowOf(n.contentIntent).savedIntent

    private fun intentOf(n: Notification, title: String) =
        shadowOf(n.actions.single { it.title.toString() == title }.actionIntent).savedIntent

    private suspend fun plan(startMin: Int, endMin: Int) {
        BackupSeed.seed(t.db)
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = startMin, windowEndMin = endMin))
        habits.syncFastLog()
    }

    // ---- FT2-03 -------------------------------------------------------------------------------------------------

    @Test
    fun `FT2-03 a weigh-in tap opens the weight dialog, and Later's answer offers Adjust reminders`() = runTest {
        scheduler.fire(ReminderType.WEIGH_IN, null)
        val n = notifications().single()
        assertThat(opens(n).action).isEqualTo(app.kalil.widget.ACTION_LOG_WEIGHT)
        scheduler.snooze(ReminderType.WEIGH_IN, null)
        val answer = notifications().single()
        assertThat(actions(answer)).containsExactly("Mute today", "Adjust reminders").inOrder()
        val tune = intentOf(answer, "Adjust reminders")
        assertThat(tune.action).isEqualTo(SettingsLinks.ACTION_OPEN_SETTINGS)
        assertThat(tune.getStringExtra(SettingsLinks.EXTRA_SECTION)).isEqualTo(SettingsSection.REMINDERS.name)
    }

    @Test
    fun `FT2-03 FT3-06 F84_R1 a fasting heads-up opens Today, Later's answer offers Adjust fasting (My day)`() = runTest {
        plan(14 * 60, 22 * 60) // fasting until 14:00
        alarms.fire(ReminderKind.WINDOW_OPENS)
        val headsUp = shown(FastingAlarms.CHANNEL).single()
        assertThat(opens(headsUp).component?.className).isEqualTo(app.kalil.MainActivity::class.java.name)
        assertThat(opens(headsUp).action).isNotEqualTo(SettingsLinks.ACTION_OPEN_SETTINGS)
        alarms.onHeadsUp(FastingAlarms.ACTION_HEADS_UP_LATER, ReminderKind.WINDOW_OPENS)
        val answer = shown(FastingAlarms.CHANNEL).single()
        assertThat(answer.extras.getString(Notification.EXTRA_TITLE)).isEqualTo("OK, back at ⁨13:30⁩")
        val tune = intentOf(answer, "Adjust fasting") // FT3-06
        assertThat(tune.getStringExtra(SettingsLinks.EXTRA_SECTION)).isEqualTo(SettingsSection.MY_DAY.name)
        assertThat(opens(answer).component?.className).isEqualTo(app.kalil.MainActivity::class.java.name)
    }

    @Test
    fun `FT2-03 Hebrew - התאם תזכורות`() {
        val iw = ctx.createConfigurationContext(Configuration().apply { setLocale(Locale.forLanguageTag("iw")) })
        assertThat(iw.getString(R.string.reminder_adjust)).isEqualTo("התאם תזכורות")
    }

    // ---- CR2-04 -------------------------------------------------------------------------------------------------

    private suspend fun kotlinx.coroutines.test.TestScope.ongoingWith(cups: List<Cup>): Notification {
        val store = settings(backgroundScope)
        store.setCups(cups)
        // His usual cup: the latte, logged yesterday (logging it now would break tonight's fast).
        repeat(3) { food.logDrink(DrinkRequest("coffee_milk", 250, "Latte", day = "2026-11-06")) }
        FastingOngoing(ctx, habits, t.dayClock, settings = store).update()
        return shown(FastingOngoing.LIVE_CHANNEL).single()
    }

    @Test
    fun `CR2-04 while fasting the ongoing notification never offers his latte - a cup that keeps the fast instead`() =
        runTest {
            plan(14 * 60, 22 * 60)
            assertThat(habits.hasActiveFast()).isTrue()
            val n = ongoingWith(listOf(Cup("latte", "Latte", "coffee_milk", 250, 0), Cup("tea", "Tea", "tea", 250, 1)))
            val cup = shadowOf(n.actions.last().actionIntent).savedIntent
            assertThat(cup.getStringExtra(ReminderScheduler.EXTRA_DRINK)).isEqualTo("tea") // 0 kcal keeps the fast
            assertThat(actions(n).last()).doesNotContain("Latte")
        }

    @Test
    fun `CR2-04 when every usual cup has calories it offers a glass of water, logged once per post`() = runTest {
        plan(14 * 60, 22 * 60)
        val n = ongoingWith(
            listOf(Cup("latte", "Latte", "coffee_milk", 250, 0), Cup("juice", "Juice", "juice", 250, 1)),
        )
        val cup = shadowOf(n.actions.last().actionIntent).savedIntent
        assertThat(cup.getStringExtra(ReminderScheduler.EXTRA_DRINK)).isEqualTo("water")
        assertThat(cup.getIntExtra(ReminderScheduler.EXTRA_ML, 0)).isEqualTo(250)
        val first = cup.getStringExtra(ReminderScheduler.EXTRA_ACTION_ID)
        assertThat(first).isNotNull() // a double tap logs it once (B7)
        FastingOngoing(ctx, habits, t.dayClock).update() // the next post has its own id
        val next = shadowOf(shown(FastingOngoing.LIVE_CHANNEL).single().actions.last().actionIntent).savedIntent
        assertThat(next.getStringExtra(ReminderScheduler.EXTRA_ACTION_ID)).isNotEqualTo(first)
    }

    @Test
    fun `CR2-04 in the eating window his usual latte is offered as before`() = runTest {
        plan(6 * 60, 22 * 60) // eating now
        val n = ongoingWith(listOf(Cup("latte", "Latte", "coffee_milk", 250, 0), Cup("tea", "Tea", "tea", 250, 1)))
        val cup = shadowOf(n.actions.last().actionIntent).savedIntent
        assertThat(cup.getStringExtra(ReminderScheduler.EXTRA_DRINK)).isEqualTo("coffee_milk")
    }

    // ---- CR2-08 -------------------------------------------------------------------------------------------------

    @Test
    fun `CR2-08 a snoozed closes-soon heads-up that comes after the window closed is skipped`() = runTest {
        plan(6 * 60, 13 * 60 + 30) // the window closes at 13:30
        alarms.fire(ReminderKind.WINDOW_CLOSES_SOON)
        assertThat(shown(FastingAlarms.CHANNEL)).hasSize(1)
        alarms.onHeadsUp(FastingAlarms.ACTION_HEADS_UP_LATER, ReminderKind.WINDOW_CLOSES_SOON) // back at 13:30
        manager.cancelAll()
        t.advance(30 * 60_000L) // 13:30: closed
        alarms.fire(ReminderKind.WINDOW_CLOSES_SOON)
        assertThat(shown(FastingAlarms.CHANNEL)).isEmpty() // "closes soon" after it closed says nothing true
    }

    @Test
    fun `CR2-08 a snoozed closes-soon heads-up that still comes before the close is shown`() = runTest {
        plan(6 * 60, 14 * 60) // closes at 14:00
        alarms.fire(ReminderKind.WINDOW_CLOSES_SOON)
        alarms.onHeadsUp(FastingAlarms.ACTION_HEADS_UP_LATER, ReminderKind.WINDOW_CLOSES_SOON) // back at 13:30
        manager.cancelAll()
        t.advance(30 * 60_000L)
        alarms.fire(ReminderKind.WINDOW_CLOSES_SOON)
        assertThat(shown(FastingAlarms.CHANNEL)).hasSize(1)
    }
}
