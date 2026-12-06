package app.kalil.qa

import android.Manifest
import android.app.NotificationManager
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupSerializer
import app.kalil.backup.BackupService
import app.kalil.backup.RestoreMode
import app.kalil.core.habits.FastingPlan
import app.kalil.core.layout.LifeMode
import app.kalil.core.model.FastingMode
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.food.PhotoStore
import app.kalil.habits.FastingOngoing
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.sync.DataRepoExporter
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.ZoneId

/** F17 (002 US-D8 #1, FR-D09): life modes pause, never shame — and never lose data. Now = 2026-11-07 13:00. */
@RunWith(AndroidJUnit4::class)
class F17LifeModesTest : FlowTest() {
    @get:Rule val tmp = TemporaryFolder()
    private val modes get() = habits.lifeModes
    private val nm get() = shadowOf(ctx.getSystemService(NotificationManager::class.java))

    @Before fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @Test
    fun `F17_G1 Sick - water reminders only, no meal nag, nothing ongoing for the fast, calm Today`() = runTest {
        BackupSeed.seed(t.db) // lunch logged, water below goal
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
        modes.set(LifeMode.SICK)
        val reminders = ReminderScheduler(ctx, t.db, ReminderRepository(t.db, t.dayClock), t.dayClock)
            .apply { createChannels() }

        reminders.fire(ReminderType.MEAL, MealSlot.DINNER)
        assertThat(nm.allNotifications).isEmpty() // no meal nag while sick
        reminders.fire(ReminderType.WATER, null)
        assertThat(nm.allNotifications).hasSize(1) // water still helps

        FastingOngoing(ctx, habits, t.dayClock).update()
        assertThat(nm.allNotifications.none { it.channelId == FastingOngoing.LIVE_CHANNEL }).isTrue()
        assertThat(habits.observeLife(flowOf("2026-11-07")).first().mode).isEqualTo(LifeMode.SICK)
        // Widgets too: no kcal numbers, no meal asks (review M4).
        val widget = app.kalil.widget.WidgetData(t.db, food, water, t.dayClock).snapshot()
        assertThat(widget.showTargets).isFalse()
        assertThat(widget.nextAction).isEqualTo(app.kalil.core.today.NextAction.None)
    }

    @Test
    fun `F17_G1 Travel - no meal-window nag, water and fasting stay, targets shown`() = runTest {
        BackupSeed.seed(t.db)
        modes.set(LifeMode.TRAVEL, plannedEnd = LocalDate.of(2026, 11, 9))
        val reminders = ReminderScheduler(ctx, t.db, ReminderRepository(t.db, t.dayClock), t.dayClock)
            .apply { createChannels() }
        reminders.fire(ReminderType.MEAL, MealSlot.DINNER)
        assertThat(nm.allNotifications).isEmpty()
        assertThat(habits.fastingPaused()).isFalse()
        assertThat(modes.effects().showTargets).isTrue()
    }

    @Test
    fun `F17_B1 a planned end in the past - Normal again on the next resume, the period recorded as ended`() = runTest {
        BackupSeed.seed(t.db) // lm1: Travel 2026-10-20…10-23, never ended by hand
        assertThat(modes.current()).isEqualTo(LifeMode.NORMAL)
        val row = t.db.lifeModeDao().all().single { it.id == "lm1" }
        assertThat(row.endedDay).isEqualTo("2026-10-24")
        assertThat(row.mode).isEqualTo(LifeMode.TRAVEL) // history kept, never deleted
    }

    @Test
    fun `F17_M1 Travel and a time-zone change - the logical day follows the phone, still one mode day`() = runTest {
        BackupSeed.seed(t.db)
        modes.set(LifeMode.TRAVEL)
        t.moveTo(ZoneId.of("Europe/London")) // 13:00 Bangkok = 06:00 London, still 2026-11-07
        assertThat(t.dayClock.today()).isEqualTo("2026-11-07")
        assertThat(modes.current()).isEqualTo(LifeMode.TRAVEL)
        assertThat(t.db.lifeModeDao().all().count { it.deletedAt == null && it.endedDay == null }).isEqualTo(1)
    }

    @Test
    fun `F17_E1 started mid-day - the whole day is a mode day, switching twice the same day keeps one period`() =
        runTest {
            BackupSeed.seed(t.db)
            modes.set(LifeMode.TRAVEL)
            modes.set(LifeMode.SICK) // changed my mind an hour later
            val live = t.db.lifeModeDao().all().filter { it.deletedAt == null && it.id != "lm1" }
            assertThat(live.map { it.mode }).containsExactly(LifeMode.SICK)
            assertThat(live.single().startDay).isEqualTo("2026-11-07")
            modes.set(LifeMode.NORMAL)
            assertThat(modes.current()).isEqualTo(LifeMode.NORMAL)
        }

    @Test
    fun `F17_R1 backup restore and the data-repo profile include the mode`() = runTest {
        BackupSeed.seed(t.db)
        modes.set(LifeMode.BREAK, plannedEnd = LocalDate.of(2026, 11, 10))
        val text = BackupSerializer(t.db, t.clock, "1.0.0", "d").export()
        val other = TestDb()
        try {
            BackupSerializer(other.db, other.clock, "1.0.0", "d").run { restore(parse(text), RestoreMode.REPLACE) }
            assertThat(other.db.lifeModeDao().all().map { it.mode }).contains(LifeMode.BREAK)
        } finally {
            other.close()
        }

        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s.preferences_pb").also { it.delete() }
            },
        )
        val exporter = DataRepoExporter(
            t.db,
            FoodRepository(t.db, t.dayClock),
            BackupService(ctx, t.db, t.clock, t.dayClock, settings, testLocal()) { error("no folder") },
            PhotoStore(ctx, t.dayClock),
            settings,
            t.dayClock,
            app.kalil.habits.CravingTimer(ctx, t.dayClock),
        )
        val profile = exporter.export(sinceMillis = null).first { it.path == "profile.json" }
        val life = Json.parseToJsonElement(String(profile.bytes!!)).jsonObject["lifeMode"]!!.jsonObject
        assertThat(life["mode"]!!.jsonPrimitive.content).isEqualTo("BREAK")
        assertThat(life["plannedEnd"]!!.jsonPrimitive.content).isEqualTo("2026-11-10")
    }

    @Test
    fun `F17_R1 a merge restore brought a second open period - Normal ends both at once`() = runTest {
        BackupSeed.seed(t.db)
        modes.set(LifeMode.TRAVEL)
        t.db.lifeModeDao().upsert( // an open Sick period from the merged backup, started earlier
            app.kalil.data.entity.LifeModeEntity("merged", 1, 1, null, LifeMode.SICK, "2026-11-05"),
        )
        modes.set(LifeMode.NORMAL)
        assertThat(modes.current()).isEqualTo(LifeMode.NORMAL)
        assertThat(t.db.lifeModeDao().all().single { it.id == "merged" }.endedDay).isEqualTo("2026-11-07")
    }

    @Test
    fun `F28_R5 SM-F-04 life mode chosen while a past day is shown ends three days from today`() = runTest {
        // Today shows a week ago; the sheet passes only the mode and the length — the repository counts from today.
        modes.choose(LifeMode.TRAVEL, days = 3)
        assertThat(modes.current()).isEqualTo(LifeMode.TRAVEL) // not expired at once
        assertThat(modes.open()!!.plannedEndDay).isEqualTo("2026-11-09")
        modes.choose(LifeMode.NORMAL, days = 3) // Normal never has a planned end
        assertThat(modes.current()).isEqualTo(LifeMode.NORMAL)
    }

    /**
     * F17 I1 (added 1.9.1 finish): a reboot while Sick — a fresh process re-arms the reminders from saved state and
     * they still follow Sick (the meal nag is dropped, water helps); after the planned end Normal brings the meal back.
     */
    @Test
    fun `F17_I1 reboot while Sick - re-armed reminders still follow Sick, after its end the meal comes back`() =
        runTest {
            BackupSeed.seed(t.db)
            modes.set(LifeMode.SICK, plannedEnd = LocalDate.of(2026, 11, 8))
            // The reboot: new objects over the same database, and the boot's recompute.
            val coordinator = app.kalil.notify.AlarmCoordinator.local(ctx, t.db, t.dayClock)
            val reminders = ReminderScheduler(ctx, t.db, ReminderRepository(t.db, t.dayClock), t.dayClock, coordinator)
                .apply { createChannels() }
            coordinator.recompute()
            assertThat(FakeAlarms.keys()).containsKey(app.kalil.core.notify.AlarmChannel.WATER.name)
            reminders.fire(ReminderType.MEAL, MealSlot.DINNER)
            assertThat(nm.allNotifications).isEmpty() // still Sick: no meal nag
            reminders.fire(ReminderType.WATER, null)
            assertThat(nm.allNotifications).hasSize(1)
            t.advance(2 * 24 * 60 * 60_000L) // Mon 11-09 13:00: past the planned end
            coordinator.recompute()
            assertThat(modes.current()).isEqualTo(LifeMode.NORMAL)
            reminders.fire(ReminderType.MEAL, MealSlot.DINNER)
            assertThat(nm.allNotifications).hasSize(2) // the meal reminder is back
        }
}
