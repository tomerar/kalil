package app.kalil.qa

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.model.ReminderType
import app.kalil.data.entity.WaterEntryEntity
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.AlarmTriggers
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.notify.ReminderSetting
import app.kalil.ui.eventually
import app.kalil.ui.settings.ReminderSettingsContent
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * T417 QA F27 Smart reminders (US-L9, FR-L12, G14, G16, G17): what the T418 tests did not show on their own — the
 * pace alarm and his "Later" come back after a reboot from saved state, and the one pace setting in plain Hebrew.
 * Clock: Sat 2026-11-07 13:00 Bangkok; BackupSeed = goal 2500 ml, 250 ml drunk, awake 07:00–23:00.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F27SmartRemindersQaTest : FlowTest() {
    @get:Rule val compose = createComposeRule()

    private val reminders by lazy { ReminderRepository(t.db, t.dayClock) }

    @Before fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun coordinator() = AlarmCoordinator.local(ctx, t.db, t.dayClock)

    private fun scheduler(c: AlarmCoordinator) =
        ReminderScheduler(ctx, t.db, reminders, t.dayClock, c).apply { createChannels() }

    private fun at(h: Int, m: Int = 0) =
        LocalDateTime.of(2026, 11, 7, h, m).atZone(ZoneId.of("Asia/Bangkok")).toInstant().toEpochMilli()

    /** The phone restarts: every alarm is gone; a new process builds its coordinator and planners again. */
    private suspend fun reboot(): AlarmCoordinator {
        val am = ctx.getSystemService(AlarmManager::class.java)
        shadowOf(am).scheduledAlarms.mapNotNull { it.operation }.forEach { am.cancel(it) }
        assertThat(FakeAlarms.keys()["WATER"]).isNull()
        val after = coordinator()
        scheduler(after)
        AlarmTriggers(ctx, after, t.dayClock).onSystem(Intent.ACTION_BOOT_COMPLETED)
        return after
    }

    @Test
    fun `F27_I1 reboot mid-day - the pace alarm is armed again at the same moment from saved state`() = runTest {
        BackupSeed.seed(t.db)
        // On pace: 1,250 ml by 11:00 → the first moment he'll be a cup behind is later today.
        val drank = at(11)
        t.db.waterEntryDao().upsert(WaterEntryEntity("w-1000", drank, drank, null, drank, 420, "2026-11-07", 1000))
        scheduler(coordinator()).rescheduleAll()
        val armed = FakeAlarms.keys().getValue("WATER")
        assertThat(armed).isGreaterThan(t.clock.millis())

        reboot()
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(armed)
    }

    @Test
    fun `F27_I1 F27_G3 his Later (30 min) survives a reboot - it still comes at 13 30`() = runTest {
        BackupSeed.seed(t.db)
        val s = scheduler(coordinator())
        s.fire(ReminderType.WATER, null) // 13:00, behind → a nudge
        s.snooze(ReminderType.WATER, null)
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(13, 30))
        hours(0.25) // 13:15, the phone restarts
        reboot()
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(13, 30))
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F27_U1 Hebrew - pace mode is one switch that replaces the fixed water times, explained in plain words`() {
        val seeded = runBlocking {
            BackupSeed.seed(t.db)
            reminders.all()
        }
        var settings by mutableStateOf<List<ReminderSetting>>(seeded)
        var direction: LayoutDirection? = null
        compose.setContent {
            direction = LocalLayoutDirection.current
            KalilTheme {
                androidx.compose.foundation.layout.Column(
                    Modifier.verticalScroll(rememberScrollState()),
                ) {
                    ReminderSettingsContent(settings, { s ->
                        settings = settings.map { if (it.type == s.type) s else it }
                    })
                }
            }
        }
        assertThat(direction).isEqualTo(LayoutDirection.Rtl)
        val pace = compose.onNode(hasText("לפי הקצב שלי") and hasClickAction())
        pace.performScrollTo().assertIsOn()
        compose.onNodeWithText("ומזכיר רק כשאתה מאחר בכוס", substring = true).performScrollTo().assertExists()
        compose.onNodeWithText("כל 90 דק׳", substring = true).assertDoesNotExist() // the fixed times are replaced

        pace.performClick() // off: the fixed interval is back, the explanation goes
        compose.eventually { settings.first { it.type == ReminderType.WATER }.pace.not() }
        pace.performScrollTo().assertIsOff()
        compose.onNodeWithText("ומזכיר רק כשאתה מאחר בכוס", substring = true).assertDoesNotExist()
        compose.onNodeWithText("כל 90 דק׳", substring = true).performScrollTo().assertExists()
    }
}
