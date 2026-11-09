package app.kalil.qa

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.backup.BackupSeed
import app.kalil.core.habits.FastingPlan
import app.kalil.core.habits.ReminderKind
import app.kalil.core.model.FastingMode
import app.kalil.core.model.ReminderType
import app.kalil.data.settings.SettingsStore
import app.kalil.habits.FastingAlarms
import app.kalil.habits.FastingOngoing
import app.kalil.notify.QuickDrink
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.notify.logCup
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.util.Locale

/**
 * T419 round 3, notifications: the ongoing fast's cup logs one glass per tap (CR3-01), a "closes soon" Later that
 * comes hours late (CR3-05), the fasting answer's "Adjust fasting" (FT3-06) and the weigh-in answer's tap (FT3-11).
 * Clock: Sat 2026-11-07 13:00 Bangkok.
 */
@RunWith(AndroidJUnit4::class)
class T419Round3NotificationTest : FlowTest() {
    private val manager get() = ctx.getSystemService(NotificationManager::class.java)
    private val reminders by lazy { ReminderRepository(t.db, t.dayClock) }
    private val scheduler by lazy { ReminderScheduler(ctx, t.db, reminders, t.dayClock).apply { createChannels() } }
    private val alarms by lazy { FastingAlarms(ctx, habits, reminders, t.dayClock).apply { createChannel() } }

    @Before fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun shown(channel: String): List<Notification> =
        shadowOf(manager).allNotifications.filter { it.channelId == channel }

    private suspend fun fastingNow() {
        BackupSeed.seed(t.db)
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
        habits.syncFastLog()
        assertThat(habits.hasActiveFast()).isTrue() // 13:00: fasting until 14:00
    }

    /** The ongoing fast's notification, posted, and the receiver's work for a tap on its cup. */
    private inner class Fast(store: SettingsStore) {
        val ongoing = FastingOngoing(ctx, habits, t.dayClock, settings = store)
        private val drinks = QuickDrink(ctx, t.db, food, store, t.dayClock)

        /** What the cup on the notification shown right now sends. */
        fun cup(): Intent = shadowOf(shown(FastingOngoing.LIVE_CHANNEL).single().actions.last().actionIntent)
            .savedIntent

        /** A tap (or a redelivery) of [intent], as [app.kalil.notify.ReminderActionReceiver] handles it. */
        suspend fun tap(intent: Intent = cup()) = logCup(intent, drinks, scheduler, ongoing)

        suspend fun undo(id: String) = drinks.undo(id)
    }

    private suspend fun TestScope.fast(): Fast = Fast(settings(backgroundScope)).also {
        fastingNow()
        it.ongoing.update()
    }

    /** His live drinks, but the seed's own glass (w1, logged earlier today). */
    private suspend fun live() = t.db.waterEntryDao().all().filter { it.deletedAt == null && it.id != SEED_GLASS }

    // ---- CR3-01 (S2) ----------------------------------------------------------------------------------------------

    @Test
    fun `CR3-01 a glass from the fast's notification, then another one later - two glasses`() = runTest {
        val fast = fast()
        assertThat(fast.cup().getStringExtra(ReminderScheduler.EXTRA_DRINK)).isEqualTo("water")
        fast.tap()
        assertThat(live()).hasSize(1)
        t.advance(20 * 60_000L) // 13:20: the next glass, from the same notification
        fast.tap()
        assertThat(live().map { it.ml }).containsExactly(250, 250)
        assertThat(shown(FastingOngoing.LIVE_CHANNEL)).hasSize(1) // still one ongoing notification
    }

    @Test
    fun `CR3-01 a glass, Undo, then a glass again - one glass that counts`() = runTest {
        val fast = fast()
        fast.tap()
        fast.undo(live().single().id) // "נשמר · בטל" - he meant to wait
        assertThat(live()).isEmpty()
        t.advance(5 * 60_000L)
        fast.tap() // now he drinks it
        assertThat(live()).hasSize(1)
    }

    @Test
    fun `CR3-01 a double tap logs one glass - the same post twice, or the new post within 2 seconds`() = runTest {
        val fast = fast()
        val first = fast.cup()
        fast.tap(first)
        fast.tap(first) // the same post again (a double tap, or the broadcast delivered twice)
        assertThat(live()).hasSize(1)
        t.advance(1_000L)
        fast.tap() // the second tap reached the re-posted notification, a second later
        assertThat(live()).hasSize(1)
        t.advance(2_000L) // past the double-tap window: a new glass
        fast.tap()
        assertThat(live()).hasSize(2)
    }

    @Test
    fun `CR3-01 the water reminder's own +250 is not limited by the double-tap window`() = runTest {
        val store = settings(backgroundScope)
        BackupSeed.seed(t.db)
        val drinks = QuickDrink(ctx, t.db, food, store, t.dayClock)
        val ongoing = FastingOngoing(ctx, habits, t.dayClock, settings = store)
        val plain = Intent().putExtra(ReminderScheduler.EXTRA_ML, 250)
        logCup(plain, drinks, scheduler, ongoing) // no action id, not from the fast: each tap is a glass
        logCup(plain, drinks, scheduler, ongoing)
        assertThat(live()).hasSize(2)
    }

    // ---- CR3-05 ---------------------------------------------------------------------------------------------------

    @Test
    fun `CR3-05 a closes-soon Later that comes the next morning (after quiet hours) is skipped`() = runTest {
        BackupSeed.seed(t.db)
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 6 * 60, windowEndMin = 13 * 60 + 40))
        habits.syncFastLog()
        alarms.fire(ReminderKind.WINDOW_CLOSES_SOON)
        alarms.onHeadsUp(FastingAlarms.ACTION_HEADS_UP_LATER, ReminderKind.WINDOW_CLOSES_SOON)
        manager.cancelAll()
        t.advance(18 * 60 * 60_000L) // 07:00 tomorrow: the window is open again, but it closes in 6 h 40 min
        alarms.fire(ReminderKind.WINDOW_CLOSES_SOON)
        assertThat(shown(FastingAlarms.CHANNEL)).isEmpty() // "closes soon" hours early says nothing true
    }

    @Test
    fun `CR3-05 the same Later inside the lead time is still shown`() = runTest {
        BackupSeed.seed(t.db)
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 6 * 60, windowEndMin = 13 * 60 + 40))
        habits.syncFastLog()
        alarms.fire(ReminderKind.WINDOW_CLOSES_SOON)
        alarms.onHeadsUp(FastingAlarms.ACTION_HEADS_UP_LATER, ReminderKind.WINDOW_CLOSES_SOON)
        manager.cancelAll()
        t.advance(20 * 60_000L) // 13:20: it closes in 20 minutes
        alarms.fire(ReminderKind.WINDOW_CLOSES_SOON)
        assertThat(shown(FastingAlarms.CHANNEL)).hasSize(1)
    }

    // ---- FT3-06 / FT3-11 ------------------------------------------------------------------------------------------

    @Test
    fun `FT3-06 the fasting Later answer says Adjust fasting - it opens My day, where the fast is set`() = runTest {
        BackupSeed.seed(t.db)
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
        alarms.fire(ReminderKind.WINDOW_OPENS)
        alarms.onHeadsUp(FastingAlarms.ACTION_HEADS_UP_LATER, ReminderKind.WINDOW_OPENS)
        val answer = shown(FastingAlarms.CHANNEL).single()
        assertThat(answer.actions.map { it.title.toString() }).containsExactly("Adjust fasting")
        val iw = ctx.createConfigurationContext(Configuration().apply { setLocale(Locale.forLanguageTag("iw")) })
        assertThat(iw.getString(R.string.fasting_adjust)).isEqualTo("התאם את הצום")
    }

    @Test
    fun `FT3-11 the weigh-in Later answer's tap opens the weight dialog`() = runTest {
        BackupSeed.seed(t.db)
        scheduler.fire(ReminderType.WEIGH_IN, null)
        scheduler.snooze(ReminderType.WEIGH_IN, null)
        val answer = notifications().single()
        assertThat(shadowOf(answer.contentIntent).savedIntent.action).isEqualTo(app.kalil.widget.ACTION_LOG_WEIGHT)
    }

    private companion object {
        const val SEED_GLASS = "w1"
    }
}
