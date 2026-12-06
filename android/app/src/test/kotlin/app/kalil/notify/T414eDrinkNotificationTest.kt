package app.kalil.notify

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.food.Cup
import app.kalil.core.model.ReminderType
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.SettingsStore
import app.kalil.qa.journalGroups
import app.kalil.widget.WidgetData
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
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
 * T414e (US-L7, B7, NEW-13, G13) against the real Hilt graph: the water reminder offers his two usual cups; a cup
 * tapped there (or on the widget) is saved once per firing, caloric ones with their calories, and confirmed "✓ … saved"
 * with Undo (נשמר · בטל); the Undo reverses exactly that drink and its linked food, idempotently, with nothing in
 * memory.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class T414eDrinkNotificationTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var quick: QuickDrink

    @Inject lateinit var widget: WidgetData

    private val ctx: Application = ApplicationProvider.getApplicationContext()

    private val latte = Cup("latte", "", "coffee_milk", 250, order = 0)
    private val bottle = Cup("bottle", "Bottle", "water", 750, order = 1)

    @Before fun setUp() {
        hilt.inject()
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        runBlocking {
            BackupSeed.seed(db) // profile (goal 2500 ml), reminder settings
            settings.setCups(listOf(latte, bottle, Cup("tea", "", "tea", 250, order = 2)))
            seedWater = db.waterEntryDao().all().map { it.id }.toSet()
            seedKcal = kcalNow()
        }
    }

    /** BackupSeed's own water and lunch are left out: these tests look at the drinks they log. */
    private var seedWater = emptySet<String>()
    private var seedKcal = 0.0

    private fun notifications() = shadowOf(ctx.getSystemService(NotificationManager::class.java)).allNotifications

    private fun live() = runBlocking { db.waterEntryDao().all().filter { it.deletedAt == null && it.id !in seedWater } }

    private suspend fun kcalNow() = db.foodEntryDao().all().filter { it.deletedAt == null }.sumOf { e ->
        db.foodItemDao().forEntry(e.id).filter { it.deletedAt == null }.sumOf { it.kcal }
    }

    private fun liveKcal() = runBlocking { kotlin.math.round(kcalNow() - seedKcal) }

    private fun awaitTrue(check: () -> Boolean) {
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        while (!check()) {
            check(System.currentTimeMillis() < deadline) { "condition still false" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(POLL_MS)
        }
    }

    private fun fireWaterReminder() {
        val bangkok = ZoneId.of("Asia/Bangkok")
        val at13 = DayClock(Clock.fixed(Instant.parse("2026-11-07T06:00:00Z"), bangkok), db.profileDao()) { bangkok }
        val scheduler = ReminderScheduler(ctx, db, ReminderRepository(db, at13), at13, settings = settings)
        scheduler.createChannels()
        runBlocking { scheduler.fire(ReminderType.WATER, null) }
    }

    @Test
    fun `F27_G1 T414e the water reminder offers his two usual cups - a latte tap saves 250 ml and its calories once`() {
        fireWaterReminder()
        val actions = notifications().single().actions.map { it.title.toString() }
        assertThat(actions).containsExactly("Coffee with milk +250 ml", "Bottle +750 ml", "Later").inOrder()
        val tap = notifications().single().actions.first().actionIntent

        tap.send()
        awaitTrue { live().singleOrNull()?.drink == "coffee_milk" }
        awaitTrue { liveKcal() == 100.0 } // G13: its calories are in food too
        awaitTrue {
            notifications().singleOrNull()?.extras?.getString("android.title")
                ?.startsWith("✓ Coffee with milk 250 ml saved") == true
        }
        assertThat(notifications().single().actions.map { it.title.toString() }).containsExactly("Undo")

        tap.send() // NEW-13: the same firing's tap again saves nothing
        Thread.sleep(POLL_MS * 10)
        shadowOf(Looper.getMainLooper()).idle()
        assertThat(live()).hasSize(1)
    }

    @Test
    fun `F26_I1 T414e B7 the Undo removes that drink and its linked food, even twice, with nothing in memory`() {
        fireWaterReminder()
        notifications().single().actions.first().actionIntent.send()
        awaitTrue { notifications().singleOrNull()?.actions?.any { it.title.toString() == "Undo" } == true }
        val undo = notifications().single().actions.single { it.title.toString() == "Undo" }.actionIntent

        undo.send()
        awaitTrue { live().isEmpty() && liveKcal() == 0.0 && notifications().isEmpty() }
        undo.send() // idempotent
        Thread.sleep(POLL_MS * 10)
        shadowOf(Looper.getMainLooper()).idle()
        assertThat(live()).isEmpty()
        assertThat(liveKcal()).isEqualTo(0.0)
    }

    @Test
    fun `T414e the widget shows the two usual cups - most used first`() = runBlocking {
        assertThat(widget.snapshot().cups).containsExactly(latte, bottle).inOrder()
        repeat(2) { quick.log("tea", 250, null) }
        assertThat(widget.snapshot().cups.map { it.drink }).containsExactly("tea", "coffee_milk").inOrder()
    }

    @Test
    fun `T414e a cup from the widget is logged like any drink and its Undo id needs nothing in memory`() = runBlocking {
        val id = quick.log("juice", 200, null)!!
        assertThat(liveKcal()).isEqualTo(90.0)
        quick.undo(id)
        quick.undo(id)
        assertThat(live()).isEmpty()
        assertThat(liveKcal()).isEqualTo(0.0)
    }

    /**
     * I08 (011 A-5, FR-H47): a latte cup from the home-screen widget is one change with the source WIDGET — the drink
     * and its calories in the same group — and the Quick Settings tile's cup is journaled as WIDGET too.
     */
    @Test
    fun `I08 F64_G1 a widget cup and the tile's cup are each one WIDGET change`() {
        val before = db.journalGroups().size
        runBlocking {
            runCatching {
                // the Glance refresh after the write has no host here; the write is what is checked
                app.kalil.widget.AddWaterAction().onAction(
                    ctx,
                    object : androidx.glance.GlanceId {},
                    app.kalil.widget.AddWaterAction.params(latte),
                )
            }
        }
        awaitTrue { db.journalGroups().size == before + 1 }
        val widgetCup = db.journalGroups().last()
        assertThat(widgetCup.source).isEqualTo(app.kalil.core.journal.Source.WIDGET)
        val drink = live().single()
        assertThat(widgetCup.rowIds).contains(drink.id)
        assertThat(widgetCup.rowIds.size).isGreaterThan(1) // the latte's calories are in the same change
        assertThat(liveKcal()).isGreaterThan(0.0)
        org.robolectric.Robolectric.setupService(app.kalil.widget.WaterTileService::class.java).onClick()
        awaitTrue { db.journalGroups().size == before + 2 && live().size == 2 }
        assertThat(db.journalGroups().last().source).isEqualTo(app.kalil.core.journal.Source.WIDGET)
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val POLL_MS = 50L
    }
}
