package app.kalil.notify

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.backup.BackupSeed
import app.kalil.claude.ClaudeActions
import app.kalil.core.day.DayStateKind
import app.kalil.core.model.MessageState
import app.kalil.data.TestDb
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.food.LibraryRepository
import app.kalil.sync.OutboxImporter
import app.kalil.sync.OutboxImporterTest
import app.kalil.widget.cupFromOutside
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

/**
 * F1-21 (H2-6, D-94): a write from outside the app meets a closed day — its question must outlive the process. Accept
 * from Claude's notification keeps the notification (tap Accept again once the day is open; the message stays open);
 * a calorie cup from the widget or the tile, which has no notification, says so in one („not saved · tap to open“).
 */
@RunWith(AndroidJUnit4::class)
class F121OutsideOnClosedDayTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb() // 2026-11-07 13:00 Bangkok
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val nm get() = shadowOf(app.getSystemService(NotificationManager::class.java))
    private val food = FoodRepository(t.db, t.dayClock)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock, food.writeClock, food.changes)

    @Before fun grant() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @After fun close() = t.close()

    private fun TestScope.settings() = SettingsStore(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.newFolder(), "s.preferences_pb") },
    )

    @Test
    fun `F1-21 Accept from the notification on a closed day keeps the notification and the message open`() = runTest {
        BackupSeed.seed(t.db)
        t.db.claudeMessageDao().clear()
        val notifier = ClaudeNotifier(app, t.db, settings(), t.dayClock).apply { createChannels() }
        val m = OutboxImporter.parse(OutboxImporterTest.fixture("correction.json"), t.clock.millis())!!
            .copy(deliverAt = t.clock.millis() - 60_000)
        t.db.claudeMessageDao().upsert(m)
        notifier.deliver()
        assertThat(nm.allNotifications).hasSize(1)
        days.setState("2026-11-07", DayStateKind.COMPLETE)

        val actions = ClaudeActions(t.db, food, LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock), t.clock)
        runCatching { acceptFromNotification(actions, notifier, m.id) }
        assertThat(nm.allNotifications).hasSize(1) // its Accept can be tapped again
        assertThat(t.db.claudeMessageDao().byId(m.id)!!.state).isNotEqualTo(MessageState.ACCEPTED)
    }

    @Test
    fun `F1-21 a calorie cup from the widget on a closed day says it was not saved`() = runTest {
        val scheduler = ReminderScheduler(app, t.db, ReminderRepository(t.db, t.dayClock), t.dayClock)
            .apply { createChannels() }
        val drinks = QuickDrink(app, t.db, food, settings(), t.dayClock)
        days.setState("2026-11-07", DayStateKind.COMPLETE)

        runCatching { cupFromOutside(drinks, scheduler, "coffee_milk", 250) }
        assertThat(t.db.waterEntryDao().all()).isEmpty()
        val shown = nm.allNotifications.map { shadowOf(it).contentTitle?.toString() }
        assertThat(shown).containsExactly(app.getString(R.string.drink_not_saved_day_closed))
    }

    @Test
    fun `BUG-095 R5 the not-saved notice promises only what its tap does - open Kalil`() {
        // The tap is the plain open intent (no drink carried): it opens Kalil, never "the day" with the cup in it.
        val text = app.getString(R.string.drink_not_saved_day_closed)
        assertThat(text).contains("Tap to open Kalil")
        assertThat(text).doesNotContain("Tap to open the day")
    }
}
