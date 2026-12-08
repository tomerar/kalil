package app.kalil.notify

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeApp
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.ZoneProvider
import app.kalil.data.starredFrom
import app.kalil.di.TimeModule
import app.kalil.food.LibraryRepository
import app.kalil.qa.journalGroups
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/**
 * T418 meal reminder actions (US-L9, DR-B10, G25, B7, P10) against the real Hilt graph and the real receiver, on a
 * fixed clock (Sat 2026-11-07 13:00 Bangkok): "כמו אתמול" and "Log favorite" log once per firing however often the
 * broadcast comes, "נשמר · בטל" undoes exactly those rows (twice is harmless), "צלם ב-Claude" only when Claude is
 * installed, and "mute today" from the reminder.
 */
@HiltAndroidTest
@UninstallModules(TimeModule::class)
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class T418MealReminderActionsTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    private val bangkok = ZoneId.of("Asia/Bangkok")

    @BindValue @JvmField
    val clock: Clock = Clock.fixed(Instant.parse("2026-11-07T06:00:00Z"), bangkok)

    @BindValue @JvmField
    val zone: ZoneProvider = ZoneProvider { bangkok }

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var food: FoodRepository

    @Inject lateinit var library: LibraryRepository

    @Inject lateinit var scheduler: ReminderScheduler

    private val ctx: Application = ApplicationProvider.getApplicationContext()

    @Before fun setUp() {
        hilt.inject()
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        scheduler.createChannels()
    }

    private fun notifications() = shadowOf(ctx.getSystemService(NotificationManager::class.java)).allNotifications

    private fun lunch() = notifications().single { it.channelId == ReminderScheduler.CHANNEL_MEALS }

    private fun actions(n: Notification = lunch()) = n.actions.map { it.title.toString() }

    private fun action(title: String) = lunch().actions.single { it.title.toString() == title }.actionIntent

    private fun liveLunchToday() = runBlocking {
        db.foodEntryDao().all().filter {
            it.deletedAt == null && it.logicalDay == "2026-11-07" && it.mealSlot == MealSlot.LUNCH
        }
    }

    /** Yesterday's lunch (a salad), saved as a favorite too. */
    private fun yesterdayLunch(): String = runBlocking {
        val item = NewItem("Greek salad", 300.0, 420.0, 12.0, 20.0, 30.0, ItemOrigin.MANUAL)
        val id = food.log(FoodSource.MANUAL, listOf(item), MealSlot.LUNCH, day = "2026-11-06")
        library.starredFrom(food.get(id)!!, "Greek salad")
        id
    }

    private fun fireLunch() = runBlocking { scheduler.fire(ReminderType.MEAL, MealSlot.LUNCH) }

    private fun awaitTrue(check: () -> Boolean) {
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        while (!check()) {
            check(System.currentTimeMillis() < deadline) { "condition still false" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(POLL_MS)
        }
    }

    private fun settle() {
        Thread.sleep(POLL_MS * 10)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `F27_G3 T418 B7 double tap on Same as yesterday copies yesterday's lunch once - tap budget 1`() {
        val source = yesterdayLunch()
        fireLunch()
        // G25: no Claude app here → no Snap; his favorite takes the free place (DR-B10).
        assertThat(actions()).containsExactly("Log same as yesterday", "Log ⁨Greek salad⁩", "Later").inOrder()
        val same = action("Log same as yesterday")

        var taps = 0
        same.send().also { taps++ } // P10: "log same as yesterday from the notification" = 1 tap
        awaitTrue { liveLunchToday().size == 1 }
        assertThat(taps).isEqualTo(1)
        same.send() // a double tap, or the broadcast delivered again
        settle()
        val copies = liveLunchToday()
        assertThat(copies).hasSize(1)
        assertThat(copies.single().copiedFromId).isEqualTo(source)
        awaitTrue { notifications().singleOrNull()?.extras?.getString(Notification.EXTRA_TITLE) == "✓ Saved · Lunch" }
        assertThat(actions(notifications().single())).containsExactly("Undo")
    }

    @Test
    fun `T418 B7 the Saved Undo removes exactly the copies, even twice, with nothing in memory`() {
        val source = yesterdayLunch()
        fireLunch()
        action("Log same as yesterday").send()
        awaitTrue { notifications().singleOrNull()?.actions?.any { it.title.toString() == "Undo" } == true }
        val undo = notifications().single().actions.single { it.title.toString() == "Undo" }.actionIntent
        assertThat(shadowOf(undo).savedIntent.getStringExtra(ReminderScheduler.EXTRA_UNDO_KIND)).isEqualTo("FOOD")

        undo.send()
        awaitTrue { liveLunchToday().isEmpty() && notifications().isEmpty() }
        undo.send() // idempotent
        settle()
        assertThat(liveLunchToday()).isEmpty()
        assertThat(runBlocking { food.get(source) }?.entry?.deletedAt).isNull() // yesterday's own lunch stays
        // The same firing's "Same as yesterday" after the Undo logs nothing again (once per firing).
        assertThat(runBlocking { db.foodEntryDao().all().count { it.copiedFromId == source } }).isEqualTo(1)
    }

    @Test
    fun `R6 the Saved Undo reverts the change it made - his later move stays, the meal is never deleted`() {
        yesterdayLunch()
        fireLunch()
        action("Log same as yesterday").send()
        awaitTrue { notifications().singleOrNull()?.actions?.any { it.title.toString() == "Undo" } == true }
        val undo = notifications().single().actions.single { it.title.toString() == "Undo" }.actionIntent
        assertThat(shadowOf(undo).savedIntent.getStringExtra(app.kalil.data.journal.ChangeWriter.EXTRA_GROUP))
            .isNotNull()
        val copy = liveLunchToday().single().id
        // In the app he moves it to dinner (a later change of the same row).
        runBlocking {
            food.saveIfUnchanged(copy, food.get(copy)!!.version()) { cur ->
                cur.entry.copy(mealSlot = MealSlot.DINNER) to cur.items
            }
        }
        undo.send()
        settle()
        settle()
        val after = runBlocking { food.get(copy) }!!.entry
        assertThat(after.deletedAt).isNull() // never the old inverse on a meal changed since (FR-H41)
        assertThat(after.mealSlot).isEqualTo(MealSlot.DINNER) // his move is not what gets undone
    }

    @Test
    fun `T418 DR-B10 Log favorite logs his favorite at its usual amount once, and undoes`() {
        val source = yesterdayLunch()
        runBlocking { food.softDelete(source) } // no yesterday → the favorite is the one-tap log
        fireLunch()
        assertThat(actions()).containsExactly("Log ⁨Greek salad⁩", "Later", "Mute today").inOrder()
        val fav = action("Log ⁨Greek salad⁩")
        fav.send()
        fav.send()
        awaitTrue { liveLunchToday().size == 1 }
        settle()
        assertThat(liveLunchToday()).hasSize(1)
        assertThat(runBlocking { food.get(liveLunchToday().single().id) }!!.kcal).isWithin(0.5).of(420.0)
        awaitTrue { notifications().singleOrNull()?.actions?.any { it.title.toString() == "Undo" } == true }
        notifications().single().actions.single { it.title.toString() == "Undo" }.actionIntent.send()
        awaitTrue { liveLunchToday().isEmpty() }
    }

    @Test
    fun `F27_G3 T418 G25 Snap in Claude shows only when the Claude app is installed`() {
        yesterdayLunch()
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(ClaudeApp.PACKAGE)
        shadowOf(ctx.packageManager).addResolveInfoForIntent(
            launch,
            ResolveInfo().apply {
                activityInfo = ActivityInfo().apply {
                    packageName = ClaudeApp.PACKAGE
                    name = "com.anthropic.claude.MainActivity"
                }
            },
        )
        assertThat(ClaudeApp.installed(ctx)).isTrue()
        fireLunch()
        assertThat(actions()).containsExactly("Log same as yesterday", "📷 Snap in Claude", "Later").inOrder()
    }

    @Test
    fun `F27_G3 T418 mute today from the meal reminder - persisted in the ledger, no more meal reminders today`() {
        fireLunch() // nothing yesterday, no favorite: Later + Mute today
        assertThat(actions()).containsExactly("Later", "Mute today").inOrder()
        action("Mute today").send()
        awaitTrue { AlarmLedger(ctx).read().mutes["MEAL"] == "2026-11-07" }
        awaitTrue { notifications().isEmpty() }
        fireLunch()
        assertThat(notifications()).isEmpty()
    }

    /** I06 (011 A-5, FR-H47): „כמו אתמול“ from the notification is one FOOD change with the source NOTIFICATION. */
    @Test
    fun `I06 F64_G1 Same as yesterday from the notification is journaled once with the source NOTIFICATION`() {
        yesterdayLunch()
        fireLunch()
        val before = db.journalGroups().size
        action("Log same as yesterday").send()
        awaitTrue { liveLunchToday().size == 1 && db.journalGroups().size == before + 1 }
        val g = db.journalGroups().last()
        assertThat(g.source).isEqualTo(app.kalil.core.journal.Source.NOTIFICATION)
        assertThat(g.area).isEqualTo(app.kalil.core.journal.Area.FOOD)
        assertThat(g.rowIds).contains(liveLunchToday().single().id)
    }

    @Inject lateinit var days: app.kalil.data.repo.DayStatusRepository

    /**
     * D23 (D-94): the lunch reminder was posted, then he closed the day in Kalil; „כמו אתמול“ and his favorite tapped
     * in the shade write nothing and journal nothing, the reminder is not turned into „✓ Saved“, and the question
     * waits for Kalil — „Reopen and add“ there copies yesterday's lunch once.
     */
    @Test
    fun `D23 a meal action on a closed day writes nothing and leaves the ask for Kalil - reopening adds it once`() {
        val source = yesterdayLunch()
        fireLunch()
        runBlocking { days.setState("2026-11-07", app.kalil.core.day.DayStateKind.COMPLETE) }
        val journal = runBlocking { db.changeJournalDao().count() }
        action("Log same as yesterday").send()
        awaitTrue { food.changes.dayLockAsks.ask.value != null }
        val ask = food.changes.dayLockAsks.take()!! // the copy's question
        assertThat(ask.day).isEqualTo("2026-11-07")
        action("Log ⁨Greek salad⁩").send()
        awaitTrue { food.changes.dayLockAsks.ask.value != null } // the favorite's question, queued behind it
        val favorite = food.changes.dayLockAsks.take()!!
        settle()
        assertThat(liveLunchToday()).isEmpty()
        assertThat(runBlocking { db.changeJournalDao().count() }).isEqualTo(journal)
        assertThat(lunch().extras.getString(Notification.EXTRA_TITLE)).doesNotContain("Saved")
        runBlocking {
            days.reopen("2026-11-07")
            ask.then()
        }
        val copies = liveLunchToday()
        assertThat(copies).hasSize(1)
        assertThat(copies.single().copiedFromId).isEqualTo(source)
        assertThat(runBlocking { days.get("2026-11-07") }?.state).isNull()
        runBlocking { favorite.then() } // its own question, answered: the favorite once
        assertThat(liveLunchToday()).hasSize(2)
    }

    @Test
    fun `BUG-183 a meal reminder from an earlier day writes nothing when tapped after the day start, and leaves`() {
        yesterdayLunch()
        fireLunch()
        val posted = shadowOf(action("Log same as yesterday")).savedIntent
        assertThat(posted.getStringExtra(CloseDayPlanner.EXTRA_DAY)).isEqualTo("2026-11-07") // its logical day
        // The same reminder, posted on 6.11 and left in the shade, tapped on 7.11 (after the 04:00 day start).
        val stale = listOf(posted, shadowOf(action("Log ⁨Greek salad⁩")).savedIntent).map {
            Intent(it).putExtra(CloseDayPlanner.EXTRA_DAY, "2026-11-06")
        }
        stale.forEach { ctx.sendBroadcast(it) } // explicit: the real receiver, as the tap delivers it
        awaitTrue { notifications().none { it.channelId == ReminderScheduler.CHANNEL_MEALS } }
        settle()
        assertThat(liveLunchToday()).isEmpty()
        assertThat(runBlocking { db.foodEntryDao().all().count { it.logicalDay == "2026-11-06" } }).isEqualTo(1)
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val POLL_MS = 50L
    }
}
