package app.kalil.notify

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.ZoneProvider
import app.kalil.di.TimeModule
import app.kalil.food.LibraryRepository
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
 * 007 F39 M2 (T527, FR-M19, A-12): the meal notification's "log X" is the slot's top usual-now food of his (never a
 * bank basic), else the 1.5.0 favorite. Regression-first: on 1.5.0 the favorite always won.
 */
@HiltAndroidTest
@UninstallModules(TimeModule::class)
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class F39NotificationUsualTest {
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

    private fun lunch() = shadowOf(ctx.getSystemService(NotificationManager::class.java)).allNotifications
        .single { it.channelId == ReminderScheduler.CHANNEL_MEALS }

    private fun actions() = lunch().actions.map { it.title.toString() }

    private fun fireLunch() = runBlocking { scheduler.fire(ReminderType.MEAL, MealSlot.LUNCH) }

    @Test
    fun `F39_M2 his usual lunch food is the one-tap log, not his starred favorite`() {
        runBlocking {
            // the favorite: starred, not eaten lately
            library.saveOwner(
                app.kalil.food.OwnerSave(
                    "Greek salad",
                    listOf(app.kalil.food.LibraryComponent("Greek salad", 300.0, 420.0, 12.0, 20.0, 30.0)),
                    star = true,
                ),
            )
            // what he really eats at lunch: toast, the last three days around 13:00
            listOf("2026-11-04", "2026-11-05", "2026-11-06").forEach { d ->
                food.log(
                    LogRequest(
                        FoodSource.MANUAL,
                        listOf(NewItem("Toast", 40.0, 110.0, 4.0, 20.0, 1.0, ItemOrigin.MANUAL)),
                        MealSlot.LUNCH,
                        day = d,
                        learn = true,
                    ),
                )
            }
        }
        fireLunch()
        assertThat(actions()).contains("Log ⁨Toast⁩")
        assertThat(actions()).doesNotContain("Log ⁨Greek salad⁩")
    }

    @Test
    fun `F39_M2 with no usual food the 1_5_0 favorite stays - a cold start offers no bank food`() {
        fireLunch()
        assertThat(actions().filter { it.startsWith("Log ⁨") }).isEmpty() // cold start: never a bank basic
        runBlocking {
            library.saveOwner(
                app.kalil.food.OwnerSave(
                    "Greek salad",
                    listOf(app.kalil.food.LibraryComponent("Greek salad", 300.0, 420.0, 12.0, 20.0, 30.0)),
                    star = true,
                ),
            )
        }
        fireLunch()
        assertThat(actions()).contains("Log ⁨Greek salad⁩")
    }
}
