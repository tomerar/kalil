package app.kalil.notify

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.content.res.Configuration
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.backup.BackupSeed
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import app.kalil.data.TestDb
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.repo.DrinkOutcome
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.movement.HealthConnectSteps
import app.kalil.movement.MovementAlarms
import app.kalil.movement.MovementKind
import app.kalil.movement.MovementRepository
import app.kalil.movement.MovementSettings
import app.kalil.ui.navigation.SettingsLinks
import app.kalil.ui.navigation.SettingsSection
import app.kalil.widget.ACTION_LOG_WEIGHT
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.Instant
import java.util.Locale

/**
 * T419 fixes A, reminders: Undo answers stay 10 min (CR-03), a caloric drink isn't a meal (CR-09), one "Later" per
 * meal (CR-18), Mute today / tune from the notification (D4-04, FT-10), and the copy (FT-14, FT-16).
 * Clock: Sat 2026-11-07 13:00 Bangkok.
 */
@RunWith(AndroidJUnit4::class)
class T419ReminderFixesTest {
    private val t = TestDb()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager get() = app.getSystemService(NotificationManager::class.java)
    private val nm get() = shadowOf(manager)
    private val repo = ReminderRepository(t.db, t.dayClock)
    private val scheduler = ReminderScheduler(app, t.db, repo, t.dayClock).apply { createChannels() }
    private val food = FoodRepository(t.db, t.dayClock)

    @Before fun grant() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @After fun close() = t.close()

    private fun bangkok(h: Int, m: Int) = Instant.parse("2026-11-07T%02d:%02d:00Z".format(h - 7, m)).toEpochMilli()

    private fun ledger() = AlarmLedger(app).read()

    private fun actions(n: Notification) = n.actions.orEmpty().map { it.title.toString() }

    private fun opens(n: Notification): Intent = shadowOf(n.contentIntent).savedIntent

    private fun assertOpensSettings(n: Notification, section: SettingsSection) {
        assertThat(opens(n).action).isEqualTo(SettingsLinks.ACTION_OPEN_SETTINGS)
        assertThat(opens(n).getStringExtra(SettingsLinks.EXTRA_SECTION)).isEqualTo(section.name)
    }

    private suspend fun windows() {
        t.db.mealWindowDao().upsert(MealWindowEntity("lunch", 1, 1, null, "Lunch", MealSlot.LUNCH, 12 * 60, 14 * 60))
        t.db.mealWindowDao().upsert(MealWindowEntity("dinner", 1, 1, null, "Dinner", MealSlot.DINNER, 19 * 60, 21 * 60))
    }

    private fun settings(scope: CoroutineScope) = SettingsStore(
        PreferenceDataStoreFactory.create(scope = scope) {
            File(app.cacheDir, "t419r-${System.nanoTime()}.preferences_pb")
        },
    )

    @Test
    fun `CR-03 a notification answer that carries Undo stays 10 minutes, a plain saved one leaves soon`() = runTest {
        scheduler.answerMeal(MealSlot.LUNCH, listOf("copy-1"))
        val meal = nm.allNotifications.single()
        assertThat(actions(meal)).containsExactly("Undo")
        assertThat(meal.timeoutAfter).isEqualTo(10 * 60_000L)
        manager.cancelAll()

        scheduler.answerWater(250, "w-1")
        assertThat(nm.allNotifications.single().timeoutAfter).isEqualTo(10 * 60_000L)
        manager.cancelAll()
        scheduler.answerWater(250, null) // nothing to undo
        assertThat(nm.allNotifications.single().timeoutAfter).isEqualTo(8_000L)
    }

    @Test
    fun `CR-09 a latte from the drinks diary doesn't count as lunch - the lunch reminder still comes`() = runTest {
        windows()
        val latte = food.logDrink(DrinkRequest("coffee_milk", 250, "Latte")) as DrinkOutcome.Logged
        assertThat(food.get(latte.foodEntryId!!)!!.entry.mealSlot).isEqualTo(MealSlot.LUNCH)
        assertThat(scheduler.facts().loggedSlots).doesNotContain(MealSlot.LUNCH)
        scheduler.fire(ReminderType.MEAL, MealSlot.LUNCH)
        assertThat(nm.allNotifications.single().extras.getString(Notification.EXTRA_TITLE))
            .isEqualTo("Lunch — did you eat?")

        // A sandwich he added to that food makes it a meal.
        val meal = food.get(latte.foodEntryId!!)!!
        val sandwich = FoodItemEntity(
            id = "sandwich",
            createdAt = t.clock.millis(),
            updatedAt = 0,
            entryId = meal.entry.id,
            name = "Sandwich",
            grams = 150.0,
            kcal = 350.0,
            proteinG = 15.0,
            carbsG = 40.0,
            fatG = 12.0,
            origin = ItemOrigin.MANUAL,
        )
        food.save(meal.entry, meal.items + sandwich)
        assertThat(scheduler.facts().loggedSlots).contains(MealSlot.LUNCH)
    }

    @Test
    fun `CR-18 a dinner Later never overwrites the lunch Later - each comes back at its own time`() = runTest {
        windows()
        scheduler.snooze(ReminderType.MEAL, MealSlot.LUNCH) // 13:00 → 13:30
        t.advance(10 * 60_000L)
        scheduler.snooze(ReminderType.MEAL, MealSlot.DINNER) // 13:10 → 13:40
        assertThat(ledger().snoozes.values.map { it.extra }).containsExactly("LUNCH", "DINNER")
        assertThat(ledger().entries.getValue("MEAL").scheduledAt).isEqualTo(bangkok(13, 30))

        t.advance(20 * 60_000L) // 13:30: the lunch Later goes off
        manager.cancelAll() // the two "back at …" answers
        scheduler.fire(ReminderType.MEAL, null)
        assertThat(nm.allNotifications.single().extras.getString(Notification.EXTRA_TITLE))
            .isEqualTo("Lunch — did you eat?")
        assertThat(ledger().snoozes.values.map { it.extra }).containsExactly("DINNER")
        assertThat(ledger().entries.getValue("MEAL").scheduledAt).isEqualTo(bangkok(13, 40))
    }

    @Test
    fun `D4-04 FT2-03 the weigh-in reminder has Later and Mute today, a tap opens the weight dialog`() = runTest {
        scheduler.fire(ReminderType.WEIGH_IN, null)
        val n = nm.allNotifications.single()
        assertThat(actions(n)).containsExactly("Log weight", "Later", "Mute today").inOrder()
        assertThat(opens(n).action).isEqualTo(ACTION_LOG_WEIGHT) // FT2-03 (over FT-10)
        shadowOf(n.actions[2].actionIntent).savedIntent.let {
            assertThat(it.action).isEqualTo(ReminderScheduler.ACTION_MUTE)
            scheduler.muteToday(ReminderType.WEIGH_IN, null)
        }
        assertThat(ledger().mutes["WEIGH_IN"]).isEqualTo("2026-11-07")
        manager.cancelAll()
        scheduler.fire(ReminderType.WEIGH_IN, null)
        assertThat(nm.allNotifications).isEmpty()
    }

    @Test
    fun `FT-10 tapping a drinks or meal reminder opens Today to log, the drinks one keeps its two cups and Later`() =
        runTest {
            BackupSeed.seed(t.db)
            scheduler.fire(ReminderType.WATER, null)
            val water = nm.allNotifications.single()
            assertThat(actions(water)).containsExactly("+250 ml", "+500 ml", "Later").inOrder() // three: no room
            // Owner-first: the tap is for logging, so it opens Kalil (Today), not the settings.
            assertThat(opens(water).action).isNotEqualTo(SettingsLinks.ACTION_OPEN_SETTINGS)
            manager.cancelAll()
            scheduler.fire(ReminderType.MEAL, MealSlot.DINNER)
            assertThat(opens(nm.allNotifications.single()).action).isNotEqualTo(SettingsLinks.ACTION_OPEN_SETTINGS)
        }

    @Test
    fun `FT-14 FT-16 the channel and type are called Drinks, the action says Log same as yesterday`() {
        val iw = app.createConfigurationContext(Configuration().apply { setLocale(Locale.forLanguageTag("iw")) })
        assertThat(manager.getNotificationChannel(ReminderScheduler.CHANNEL_WATER).name.toString()).isEqualTo("Drinks")
        assertThat(app.getString(R.string.reminder_type_water)).isEqualTo("Drinks")
        assertThat(iw.getString(R.string.channel_water)).isEqualTo("שתייה")
        assertThat(iw.getString(R.string.reminder_type_water)).isEqualTo("שתייה")
        assertThat(app.getString(R.string.reminder_same_as_yesterday)).isEqualTo("Log same as yesterday")
        assertThat(iw.getString(R.string.reminder_same_as_yesterday)).isEqualTo("רשום כמו אתמול")
        assertThat(ReminderScheduler.CHANNEL_WATER).isEqualTo("water") // the id stays: his channel settings stay
    }

    @Test
    fun `D4-04 FT-10 movement - the walk and workout reminders get Later and Mute today and open Workouts`() = runTest {
        val movement = MovementRepository(t.db, t.dayClock)
        val alarms = MovementAlarms(
            app,
            movement,
            HealthConnectSteps(app, movement, settings(backgroundScope), t.dayClock),
            repo,
            t.dayClock,
        ).apply { createChannel() }
        movement.saveSettings(MovementSettings(walkReminder = true), ReminderRepository.DEFAULT_QUIET)
        alarms.fire(MovementKind.WALK)
        val walk = nm.allNotifications.single()
        assertThat(actions(walk)).containsExactly("Later", "Mute today").inOrder()
        assertOpensSettings(walk, SettingsSection.WORKOUTS)

        alarms.onAction(MovementAlarms.ACTION_MUTE, Intent().putExtra(MovementAlarms.EXTRA_KIND, "WALK"))
        assertThat(nm.allNotifications).isEmpty()
        assertThat(ledger().mutes["MOVEMENT_WALK"]).isEqualTo("2026-11-07")
        alarms.fire(MovementKind.WALK)
        assertThat(nm.allNotifications).isEmpty()

        val sat = MovementRepository.maskOf(java.time.DayOfWeek.SATURDAY)
        movement.plans().first().let { movement.savePlan(it.copy(daysMask = sat, timeMin = 9 * 60)) }
        alarms.fire(MovementKind.WORKOUT)
        assertThat(actions(nm.allNotifications.single())).containsExactly("Done", "Later", "Mute today").inOrder()
        manager.cancelAll()
        alarms.fire(MovementKind.NUDGE)
        assertThat(actions(nm.allNotifications.single())).containsExactly("Done", "Later", "Mute today").inOrder()
    }
}
