package app.kalil.notify

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.claude.AcceptResult
import app.kalil.claude.ClaudeActions
import app.kalil.core.food.NutritionItem
import app.kalil.core.model.MessageOutcome
import app.kalil.core.model.MessageState
import app.kalil.core.reminders.QuietHours
import app.kalil.data.TestDb
import app.kalil.data.entity.ClaudeMessageEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.diagnostics.InternalIntents
import app.kalil.food.LibraryRepository
import app.kalil.sync.OutboxImporter
import app.kalil.sync.OutboxImporterTest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File

/** T055: due messages become notifications per the policy; alarm at the next deliverAt; outcomes; actions. */
@RunWith(AndroidJUnit4::class)
class ClaudeNotifierTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb() // 2026-11-07 13:00 Bangkok
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val nm get() = app.getSystemService(NotificationManager::class.java)
    private val minute = 60_000L

    @Before fun grant() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @After fun close() = t.close()

    private fun TestScope.notifier(): ClaudeNotifier {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.newFolder(), "s.preferences_pb") },
        )
        return ClaudeNotifier(app, t.db, settings, t.dayClock).apply { createChannels() }
    }

    private suspend fun store(fixture: String, deliverIn: Long, expiresIn: Long? = null): ClaudeMessageEntity {
        val now = t.clock.millis()
        val m = OutboxImporter.parse(OutboxImporterTest.fixture(fixture), now)!!
            .copy(deliverAt = now + deliverIn, expiresAt = expiresIn?.let { now + it })
        t.db.claudeMessageDao().upsert(m)
        return m
    }

    @Test
    fun `SM-D-13 the notifier never writes back a stale row - outcome and expiry both stay`() = runTest {
        val n = notifier()
        val now = t.clock.millis()
        val m = store("nudge.json", deliverIn = -5 * 60 * minute, expiresIn = -minute)
        t.db.claudeMessageDao().upsert(
            m.copy(state = MessageState.NOTIFIED, notifiedAt = now - 4 * 60 * minute),
        )
        n.deliver()
        val after = t.db.claudeMessageDao().byId(m.id)!!
        assertThat(after.state).isEqualTo(MessageState.EXPIRED)
        assertThat(after.outcome).isEqualTo(MessageOutcome.IGNORED) // not overwritten by the stale copy
    }

    @Test
    fun `SM-D-19 a stale proposal closes 24 h after deliverAt - never stays open forever`() = runTest {
        BackupSeed.seed(t.db)
        t.db.claudeMessageDao().clear()
        val n = notifier()
        val m = store("correction.json", deliverIn = 0) // no expiresAt of its own
        t.advance(minute)
        val food = FoodRepository(t.db, t.dayClock)
        val meal = food.get("e1")!!
        food.save(meal.entry, meal.items.map { it.copy(kcal = it.kcal + 50) }) // he changed the meal after
        n.deliver()
        assertThat(t.db.claudeMessageDao().byId(m.id)!!.state).isNotEqualTo(MessageState.EXPIRED) // STALE, open
        t.advance(24 * 60 * minute)
        n.deliver()
        assertThat(t.db.claudeMessageDao().byId(m.id)!!.state).isEqualTo(MessageState.EXPIRED)
    }

    @Test
    fun `SM-D-19 an edited accept is ACCEPTED plus acceptedEdited, and a gone message writes nothing`() = runTest {
        BackupSeed.seed(t.db)
        val food = FoodRepository(t.db, t.dayClock)
        val actions = ClaudeActions(t.db, food, LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock), t.clock)
        val m = OutboxImporter.parse(OutboxImporterTest.fixture("correction.json"), t.clock.millis())!!
            .copy(remoteId = "edited")
        t.db.claudeMessageDao().upsert(m)
        val edited = NutritionItem("Oil", 7.0, 60.0, 0.0, 0.0, 7.0, null)
        assertThat(actions.accept(m.id, edited)).isEqualTo(AcceptResult.APPLIED)
        val row = t.db.claudeMessageDao().byId(m.id)!!
        assertThat(row.state).isEqualTo(MessageState.ACCEPTED)
        assertThat(row.proposedChangeJson).contains("\"acceptedEdited\":true")

        assertThat(actions.accept("never-imported")).isEqualTo(AcceptResult.NO_PROPOSAL)
        actions.dismiss("never-imported")
        assertThat(t.db.claudeMessageDao().byId("never-imported")).isNull()
    }

    @Test
    fun `SM-T-17 Claude - NOTIFIED is saved with the post, and posted once`() = runTest {
        val n = notifier()
        val m = store("nudge.json", deliverIn = -minute)
        n.deliver()
        val row = t.db.claudeMessageDao().byId(m.id)!!
        assertThat(row.state).isEqualTo(MessageState.NOTIFIED)
        assertThat(row.notifiedAt).isEqualTo(t.clock.millis())
        n.deliver()
        assertThat(shadowOf(nm).allNotifications).hasSize(1)
    }

    @Test
    fun `010 FR-L52 the notification's tap carries the install token, so its opened write is trusted`() = runTest {
        val n = notifier()
        store("nudge.json", deliverIn = -minute)
        n.deliver()
        val tap = shadowOf(shadowOf(nm).allNotifications.single().contentIntent).savedIntent
        assertThat(InternalIntents.trusted(app, tap)).isTrue()
    }

    @Test
    fun `SM-D-13 a row that is gone stays gone`() = runTest {
        val n = notifier()
        val m = store("nudge.json", deliverIn = -minute, expiresIn = -1)
        val dao = t.db.claudeMessageDao()
        dao.clear() // e.g. a Replace restore removed it
        assertThat(dao.expire(m.id, t.clock.millis())).isEqualTo(0)
        assertThat(dao.markNotified(m.id, t.clock.millis(), t.clock.millis())).isEqualTo(0)
        n.deliver()
        assertThat(dao.all()).isEmpty()
    }

    @Test
    fun `two due messages - one bundled notification, future one - exact alarm at its deliverAt`() = runTest {
        val n = notifier()
        store("nudge.json", deliverIn = -minute)
        store("question.json", deliverIn = 0)
        val later = store("insight.json", deliverIn = 90 * minute)

        n.deliver()

        val posted = shadowOf(nm).allNotifications
        assertThat(posted).hasSize(1)
        assertThat(shadowOf(posted.single()).contentTitle.toString()).isEqualTo("2 messages from Claude")
        val states = t.db.claudeMessageDao().all().associate { it.remoteId to it.state }
        assertThat(states.values.count { it == MessageState.NOTIFIED }).isEqualTo(2)
        assertThat(states[later.remoteId]).isEqualTo(MessageState.NEW)
        val alarm = shadowOf(app.getSystemService(AlarmManager::class.java)).nextScheduledAlarm
        assertThat(alarm!!.triggerAtTime).isEqualTo(later.deliverAt)

        n.deliver() // nothing new is due → nothing posted again
        assertThat(shadowOf(nm).allNotifications).hasSize(1)
    }

    @Test
    fun `F07_E2 single correction has Accept and Dismiss, expired is never shown, ignored after 3 h`() = runTest {
        val n = notifier()
        store("correction.json", deliverIn = 0)
        store("alert.json", deliverIn = -2 * 60 * minute, expiresIn = -minute)
        n.deliver()
        val posted = shadowOf(nm).allNotifications.single()
        assertThat(posted.actions.map { it.title.toString() }).containsExactly("Accept", "Dismiss").inOrder()
        val alert = t.db.claudeMessageDao().all().single { it.remoteId == "2026-11-07T19:00-cutoff" }
        assertThat(alert.state).isEqualTo(MessageState.EXPIRED)

        t.advance(3 * 60 * minute)
        n.deliver()
        val correction = t.db.claudeMessageDao().all().single { it.remoteId == "2026-11-07T14:02-lunch-oil" }
        assertThat(correction.outcome).isEqualTo(MessageOutcome.IGNORED)

        // Notified, then expired → closed, so its Accept can't apply any more (review H3).
        t.db.claudeMessageDao().upsert(correction.copy(expiresAt = t.clock.millis() - 1))
        n.deliver()
        assertThat(t.db.claudeMessageDao().byId(correction.id)!!.state).isEqualTo(MessageState.EXPIRED)
    }

    @Test
    fun `F07_G3 accept applies and teaches the library, invalid is refused, dismiss is ignored`() = runTest {
        BackupSeed.seed(t.db)
        val food = FoodRepository(t.db, t.dayClock)
        val actions = ClaudeActions(t.db, food, LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock), t.clock)
        // The seed already holds this remoteId (unique) — store the fixture under its own id.
        val parsed = OutboxImporter.parse(OutboxImporterTest.fixture("correction.json"), t.clock.millis())
        val m = parsed!!.copy(remoteId = "fresh")
        t.db.claudeMessageDao().upsert(m)

        assertThat(actions.accept(m.id)).isEqualTo(AcceptResult.APPLIED)
        assertThat(food.get("e1")!!.items.map { it.name }).contains("Oil (estimate)")
        assertThat(t.db.libraryFoodDao().all().map { it.name }).contains("Oil (estimate)")
        val accepted = t.db.claudeMessageDao().byId(m.id)!!
        assertThat(accepted.state).isEqualTo(MessageState.ACCEPTED)
        assertThat(accepted.outcome).isEqualTo(MessageOutcome.ACTED)

        val bad = m.copy(
            id = "bad",
            remoteId = "bad",
            proposedChangeJson = m.proposedChangeJson!!.replace("\"kcal\":120", "\"kcal\":99999"),
        )
        t.db.claudeMessageDao().upsert(bad)
        assertThat(actions.accept("bad")).isEqualTo(AcceptResult.INVALID)
        assertThat(food.get("e1")!!.items.count { it.name == "Oil (estimate)" }).isEqualTo(1)

        // Second Accept (notification after feed, or a double tap) never applies twice (review H2).
        assertThat(actions.accept(m.id)).isEqualTo(AcceptResult.CLOSED)
        assertThat(food.get("e1")!!.items.count { it.name == "Oil (estimate)" }).isEqualTo(1)

        actions.dismiss("bad")
        assertThat(t.db.claudeMessageDao().byId("bad")!!.outcome).isEqualTo(MessageOutcome.IGNORED)
    }

    @Test
    fun `F07_E3 a correction for a meal deleted meanwhile closes by itself and is never shown`() = runTest {
        BackupSeed.seed(t.db)
        t.db.claudeMessageDao().clear()
        val n = notifier()
        val m = store("correction.json", deliverIn = 0)
        FoodRepository(t.db, t.dayClock).softDelete("e1")
        n.deliver()
        assertThat(shadowOf(nm).allNotifications).isEmpty()
        assertThat(t.db.claudeMessageDao().byId(m.id)!!.state).isEqualTo(MessageState.EXPIRED)
    }

    @Test
    fun `F07_R4 a message handled in the app also clears the bundle that showed it`() = runTest {
        val n = notifier()
        val a = store("nudge.json", deliverIn = -minute)
        store("question.json", deliverIn = 0)
        n.deliver()
        assertThat(shadowOf(nm).allNotifications).hasSize(1)
        n.cancel(a.id)
        assertThat(shadowOf(nm).allNotifications).isEmpty()
    }

    private fun TestScope.notifierOn(c: AlarmCoordinator): ClaudeNotifier {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.newFolder(), "s.preferences_pb") },
        )
        return ClaudeNotifier(app, t.db, settings, t.dayClock, coordinator = c).apply { createChannels() }
    }

    private fun claudeAlarm(): Long? = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
        .firstOrNull { shadowOf(it.operation).savedIntent.getStringExtra(AlarmTriggerReceiver.EXTRA_KEY) == "CLAUDE" }
        ?.triggerAtTime

    @Test
    fun `SM-T-11 the Claude alarm follows a quiet-hours edit`() = runTest {
        val c = AlarmCoordinator.local(app, t.db, t.dayClock)
        val n = notifierOn(c)
        t.advance(10 * 60 * minute) // 23:00 Bangkok: quiet (22:30–07:00)
        store("question.json", deliverIn = -minute)
        n.deliver()
        assertThat(shadowOf(nm).allNotifications).isEmpty()
        assertThat(claudeAlarm()).isEqualTo(java.time.Instant.parse("2026-11-08T00:00:00Z").toEpochMilli()) // 07:00

        ReminderRepository(t.db, t.dayClock).saveQuietHours(QuietHours(23 * 60 + 30, 7 * 60))
        c.recompute() // what Settings (and the data-change observer) do after the edit, T446c
        assertThat(claudeAlarm()).isEqualTo(t.clock.millis() + 1) // due now, no longer waiting for 07:00
        c.onAlarm("CLAUDE")
        assertThat(shadowOf(nm).allNotifications).hasSize(1)
    }

    @Test
    fun `SM-T-11 the Claude alarm follows a time-zone change`() = runTest {
        val c = AlarmCoordinator.local(app, t.db, t.dayClock)
        val n = notifierOn(c)
        t.advance(10 * 60 * minute) // 23:00 Bangkok: quiet → held until 07:00 Bangkok
        store("question.json", deliverIn = -minute)
        n.deliver()
        t.moveTo(java.time.ZoneId.of("Asia/Jerusalem")) // the same instant is 18:00 there: not quiet
        AlarmTriggers(app, c, t.dayClock).onSystem(android.content.Intent.ACTION_TIMEZONE_CHANGED)
        assertThat(claudeAlarm()).isEqualTo(t.clock.millis() + 1)
    }

    @Test
    fun `SM-T-04 two Claude bundles never share a notification id`() {
        val m = OutboxImporter.parse(OutboxImporterTest.fixture("nudge.json"), t.clock.millis())!!
        val first = ClaudeNotifier.notificationId(listOf(m.copy(id = "a"), m.copy(id = "b")))
        val second = ClaudeNotifier.notificationId(listOf(m.copy(id = "c"), m.copy(id = "d")))
        assertThat(first).isNotEqualTo(second)
        assertThat(ClaudeNotifier.notificationId(listOf(m.copy(id = "b"), m.copy(id = "a")))).isEqualTo(first)
    }
}
