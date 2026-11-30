package app.kalil.qa

import android.Manifest
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.model.ReminderType
import app.kalil.core.reminders.QuietHours
import app.kalil.core.reminders.ReminderSchedule
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.ui.settings.ReminderSettingsContent
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.Instant

/**
 * T496 (owner 2026-11-30): with quiet hours ending after 07:30, the untouched weigh-in default never rang and Settings
 * showed „השעה הזו בתוך שעות השקט…“. It now follows the wake-up time (quiet end + 15 min); his own time stays.
 * Clock: 2026-11-07 13:00 Bangkok (UTC+7).
 */
@RunWith(AndroidJUnit4::class)
class T496WeighInWakeAppTest : FlowTest() {
    @get:Rule val compose = createComposeRule()

    private val reminders by lazy { ReminderRepository(t.db, t.dayClock) }
    private val scheduler by lazy { ReminderScheduler(ctx, t.db, reminders, t.dayClock).apply { createChannels() } }
    private val wakeAt8 = QuietHours(22 * 60 + 30, 8 * 60)

    private fun seed() = runBlocking {
        BackupSeed.seed(t.db)
        t.db.reminderConfigDao().clear() // the shipped defaults: weigh-in 07:30
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        reminders.saveQuietHours(wakeAt8) // My day: up at 08:00 (writes every row, the weigh-in still at 07:30)
    }

    @Test
    fun `F31_G3 quiet ends 08-00 - the untouched weigh-in alarm is armed for 08-15 tomorrow`() = runTest {
        seed()
        assertThat(reminders.all().single { it.type == ReminderType.WEIGH_IN }.schedule)
            .isEqualTo(ReminderSchedule.Daily(7 * 60 + 30)) // stored value untouched — no schema, no rewrite
        scheduler.rescheduleAll()
        assertThat(FakeAlarms.keys()["WEIGH_IN"]).isEqualTo(Instant.parse("2026-11-08T01:15:00Z").toEpochMilli())
    }

    @Test
    fun `F31_E2 a weigh-in time he chose inside quiet hours stays his - no alarm moved behind his back`() = runTest {
        seed()
        val weigh = reminders.all().single { it.type == ReminderType.WEIGH_IN }
        reminders.save(weigh.copy(schedule = ReminderSchedule.Daily(7 * 60 + 15)))
        scheduler.rescheduleAll()
        assertThat(FakeAlarms.keys()["WEIGH_IN"]).isNull() // inside quiet: Settings says why (below)
        assertThat(reminders.all().single { it.type == ReminderType.WEIGH_IN }.schedule)
            .isEqualTo(ReminderSchedule.Daily(7 * 60 + 15))
    }

    @Test
    fun `F31_G3 Settings shows the effective 08-15 and no red quiet warning for the untouched default`() {
        val settings = ReminderRepository.TYPES.map { ReminderRepository.default(it).copy(quiet = wakeAt8) }
        compose.setContent { KalilTheme { ReminderSettingsContent(settings, {}) } }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("08:15", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("inside quiet hours", substring = true).assertDoesNotExist()
    }

    @Test
    fun `F31_E2 Settings still warns for a time he chose inside quiet hours`() {
        val settings = ReminderRepository.TYPES.map { type ->
            ReminderRepository.default(type).copy(quiet = wakeAt8).let {
                if (type == ReminderType.WEIGH_IN) it.copy(schedule = ReminderSchedule.Daily(7 * 60 + 15)) else it
            }
        }
        compose.setContent { KalilTheme { ReminderSettingsContent(settings, {}) } }
        compose.onNodeWithText("inside quiet hours", substring = true).assertExists()
    }
}
