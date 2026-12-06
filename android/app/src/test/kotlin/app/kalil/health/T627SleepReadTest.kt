package app.kalil.health

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.health.connect.client.HealthConnectClient
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.settings.HealthSettingsContent
import app.kalil.ui.settings.WatchSleepUi
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

/**
 * 012 T627 (FR-W30, W32, W33, W36; A-12, A-14, A-16): sleep from a fake Health Connect. Off by default and nothing read
 * while off; read on foreground after 05:00, at most once per 30 minutes, not again once today's night is known; the
 * night lives in memory only; off forgets it and the dismissed day. Settings shows the switch and an honest status
 * line.
 */
@RunWith(AndroidJUnit4::class)
class T627SleepReadTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val t = TestDb() // 2026-11-07 13:00 in Bangkok (UTC+7)
    private val reader = FakeHealthReader().apply { granted = setOf(HealthConnectSleep.SLEEP) }

    @After fun close() = t.close()

    private lateinit var local: DeviceLocalStore
    private lateinit var settings: SettingsStore

    private suspend fun CoroutineScope.sleep(on: Boolean = true): HealthConnectSleep {
        settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = this) { tmp.newFile("s.preferences_pb").also { it.delete() } },
        )
        local = DeviceLocalStore(tmp.newFolder("local"))
        if (on) settings.setHealthConnectSleep(true)
        return HealthConnectSleep(reader, settings, local, t.dayClock)
    }

    @Test
    fun `F68_G1 a 5_10 night is read on foreground and kept in memory`() = runTest {
        val hc = sleep()
        reader.nights = listOf(SHORT)
        assertThat(hc.onForeground()).isTrue()
        assertThat(hc.night.value).isEqualTo(HealthConnectSleep.Night(TODAY, 310))
        assertThat(reader.sleepReads).isEqualTo(1)
    }

    @Test
    fun `F68_B1 SC-W2 off by default - nothing is read and nothing is known`() = runTest {
        val hc = sleep(on = false)
        reader.nights = listOf(SHORT)
        assertThat(settings.healthConnectSleep.first()).isFalse()
        assertThat(hc.onForeground()).isFalse()
        assertThat(hc.readNow()).isNull()
        assertThat(reader.sleepReads).isEqualTo(0)
        assertThat(hc.night.value).isNull()
    }

    @Test
    fun `F68_B1 A-12 the flag on without the grant reads nothing`() = runTest {
        val hc = sleep()
        reader.granted = emptySet()
        reader.nights = listOf(SHORT)
        hc.onForeground()
        assertThat(reader.sleepReads).isEqualTo(0)
        assertThat(hc.granted()).isFalse()
        assertThat(hc.night.value).isNull()
    }

    @Test
    fun `F68_B2 a 40-min nap is unknown - no night`() = runTest {
        val hc = sleep()
        reader.nights = listOf(read("2026-11-07T05:00:00Z", "2026-11-07T05:40:00Z"))
        hc.onForeground()
        assertThat(hc.night.value).isNull()
    }

    @Test
    fun `F68_M1 two apps with overlapping nights count once, and awake stages are taken off`() = runTest {
        val hc = sleep()
        reader.nights = listOf(
            SHORT,
            read("2026-11-06T17:00:00Z", "2026-11-06T21:40:00Z"),
            read(
                "2026-11-06T16:30:00Z",
                "2026-11-06T21:40:00Z",
                listOf(stage("2026-11-06T18:00:00Z", "2026-11-06T18:20:00Z", AWAKE)),
            ),
        )
        hc.onForeground()
        assertThat(hc.night.value!!.minutes).isEqualTo(290)
    }

    @Test
    fun `A-16 R-2 not before 05_00, then at most once per 30 min until a full night is found or 14_00`() =
        runTest {
            val hc = sleep()
            t.advance(-(9 * 60 + 30) * 60_000L) // 03:30 local (still the logical day before)
            assertThat(hc.onForeground()).isFalse()
            t.advance(60 * 60_000L) // 04:30 — the new logical day, before 05:00
            assertThat(hc.onForeground()).isFalse()
            assertThat(reader.sleepReads).isEqualTo(0)
            t.advance(40 * 60_000L) // 05:10 — read; Samsung has not synced the night yet
            assertThat(hc.onForeground()).isTrue()
            assertThat(hc.night.value).isNull()
            t.advance(20 * 60_000L) // 05:30 — within 30 min of the last read
            assertThat(hc.onForeground()).isFalse()
            reader.nights = listOf(SHORT)
            t.advance(10 * 60_000L) // 05:40 — 30 min later: the night is there
            assertThat(hc.onForeground()).isTrue()
            assertThat(hc.night.value!!.minutes).isEqualTo(310)
            // T634 R-2 (A-33): a short night may still be partial — read again (every 30 min) until 14:00.
            t.advance(3 * 60 * 60_000L) // 08:40
            assertThat(hc.onForeground()).isTrue()
            t.advance(10 * 60_000L) // 08:50 — within 30 min of the last read
            assertThat(hc.onForeground()).isFalse()
            t.advance((5 * 60 + 20) * 60_000L) // 14:10 — the line has ended: no more reads that day
            assertThat(hc.onForeground()).isFalse()
            assertThat(reader.sleepReads).isEqualTo(3)
            assertThat(hc.night.value!!.minutes).isEqualTo(310)
        }

    @Test
    fun `R-2 a partial night read early is replaced by the full night later, then the reads stop`() = runTest {
        val hc = sleep()
        t.advance(-(7 * 60 + 50) * 60_000L) // 05:10 local — the watch has synced only 23:00-02:30 so far
        reader.nights = listOf(read("2026-11-06T16:00:00Z", "2026-11-06T19:30:00Z"))
        assertThat(hc.onForeground()).isTrue()
        assertThat(hc.night.value).isEqualTo(HealthConnectSleep.Night(TODAY, 210))
        // 05:40: the rest of the night arrived — 23:00-06:00 = 7 h, no false "short night" for the day.
        reader.nights = listOf(read("2026-11-06T16:00:00Z", "2026-11-06T19:30:00Z"), FULL_REST)
        t.advance(30 * 60_000L)
        assertThat(hc.onForeground()).isTrue()
        assertThat(hc.night.value).isEqualTo(HealthConnectSleep.Night(TODAY, 420))
        assertThat(sleepLineMinutes(hc.night.value, null, t.dayClock)).isNull() // no line for a 7 h night
        // A full night is final: no more reads that day.
        t.advance(60 * 60_000L)
        assertThat(hc.onForeground()).isFalse()
        assertThat(reader.sleepReads).isEqualTo(2)
    }

    @Test
    fun `R-7 Settings says last night only for today's night - an older one reads as none yet`() {
        val night = HealthConnectSleep.Night(TODAY, 310)
        assertThat(app.kalil.ui.settings.todaysNight(night, on = true, today = TODAY)).isEqualTo(310)
        assertThat(app.kalil.ui.settings.todaysNight(night, on = true, today = TODAY.plusDays(1))).isNull()
        assertThat(app.kalil.ui.settings.todaysNight(night, on = false, today = TODAY)).isNull()
        assertThat(app.kalil.ui.settings.todaysNight(null, on = true, today = TODAY)).isNull()
        assertThat(app.kalil.ui.settings.todaysNight(night, on = true, today = null)).isNull()
    }

    @Test
    fun `A-15 a Health Connect failure reads as no night and never throws`() = runTest {
        val hc = sleep()
        reader.nights = listOf(SHORT)
        reader.failure = IllegalStateException("busy")
        hc.onForeground()
        assertThat(hc.night.value).isNull()
    }

    @Test
    fun `FR-W30 A-12 the permission answer - yes turns on and reads, no turns off with the denied flag`() = runTest {
        val hc = sleep(on = false)
        reader.nights = listOf(SHORT)
        assertThat(hc.permissions()).containsExactly(HealthConnectSleep.SLEEP)
        assertThat(hc.onPermissionResult(emptySet())).isFalse()
        assertThat(settings.healthConnectSleep.first()).isFalse()
        assertThat(settings.healthSleepDenied.first()).isTrue()
        assertThat(hc.onPermissionResult(setOf(HealthConnectSleep.SLEEP))).isTrue()
        assertThat(settings.healthConnectSleep.first()).isTrue()
        assertThat(settings.healthSleepDenied.first()).isFalse()
        assertThat(hc.night.value!!.minutes).isEqualTo(310)
    }

    @Test
    fun `F68_R1 FR-W36 off forgets the night and the dismissed day, and reads nothing more`() = runTest {
        val hc = sleep()
        reader.nights = listOf(SHORT)
        hc.onForeground()
        hc.dismiss(TODAY)
        assertThat(local.sleepLineHiddenOn()).isEqualTo("2026-11-07")
        hc.disable()
        assertThat(hc.night.value).isNull()
        assertThat(hc.dismissed.value).isNull()
        assertThat(local.sleepLineHiddenOn()).isNull()
        assertThat(settings.healthConnectSleep.first()).isFalse()
        t.advance(60 * 60_000L)
        hc.onForeground()
        assertThat(reader.sleepReads).isEqualTo(1)
    }

    @Test
    fun `I1 the dismissed day survives a new process (device-local), the night does not`() = runTest {
        val hc = sleep()
        reader.nights = listOf(SHORT)
        hc.onForeground()
        hc.dismiss(TODAY)
        val again = HealthConnectSleep(reader, settings, local, t.dayClock)
        assertThat(again.night.value).isNull()
        again.loadDismissed()
        assertThat(again.dismissed.value).isEqualTo(TODAY)
    }

    @Test
    fun `R67 Health Connect missing - not available, nothing read`() = runTest {
        val hc = sleep()
        reader.status = HealthConnectClient.SDK_UNAVAILABLE
        reader.nights = listOf(SHORT)
        hc.onForeground()
        assertThat(hc.available()).isFalse()
        assertThat(reader.sleepReads).isEqualTo(0)
    }

    // --- Settings › Health & watch (mockup 1) ---

    private fun show(s: WatchSleepUi, onToggle: (Boolean) -> Unit = {}, onOpen: () -> Unit = {}) =
        compose.setContent {
            KalilTheme {
                HealthSettingsContent(
                    available = true,
                    enabled = false,
                    onToggle = {},
                    onOpenPermissions = onOpen,
                    sleep = s,
                    onSleepToggle = onToggle,
                )
            }
        }

    @Test
    fun `F68_G2 on - the status line shows last night as H_MM, bidi-isolated`() {
        var toggled: Boolean? = null
        show(WatchSleepUi(available = true, on = true, lastMinutes = 440), { toggled = it })
        compose.onNodeWithText("Sleep").assertIsOn()
        compose.onNodeWithText("A short heads-up after a short night. Stays on this phone.").assertExists()
        compose.onNodeWithText("Last night: 7:20").assertExists()
        compose.onNodeWithText("Sleep").performClick()
        assertThat(toggled).isFalse()
    }

    @Test
    @Config(qualifiers = "iw")
    fun `F68_G2 he - the time is one LTR run inside the Hebrew line`() {
        show(WatchSleepUi(available = true, on = true, lastMinutes = 310))
        compose.onNodeWithText("אתמול בלילה: ⁦5:10⁩").assertExists()
    }

    @Test
    fun `F68_B1 on with no night yet - an honest status line`() {
        show(WatchSleepUi(available = true, on = true))
        compose.onNodeWithText("No night from the watch yet").assertExists()
    }

    @Test
    fun `A-12 denied - off, the sleep denied line, permissions one tap away`() {
        var opened = 0
        var toggled: Boolean? = null
        show(WatchSleepUi(available = true, on = false, denied = true), { toggled = it }, { opened++ })
        compose.onNodeWithText("Sleep").assertIsOff()
        compose.onNodeWithText("No night from the watch yet").assertDoesNotExist()
        compose.onNodeWithText("Kalil didn't get access to your sleep. You can allow it in Health Connect.")
            .assertExists()
        compose.onNodeWithText("Open permissions").performClick()
        assertThat(opened).isEqualTo(1)
        compose.onNodeWithText("Sleep").performClick()
        assertThat(toggled).isTrue()
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.parse("2026-11-07")
        const val AWAKE = 1

        /** 02:30 → 06:00 Bangkok: the rest of a night that began at 23:00 (R-2). */
        val FULL_REST = read("2026-11-06T19:30:00Z", "2026-11-06T23:00:00Z")

        /** 23:30 → 04:40 Bangkok = 5:10. */
        val SHORT = read("2026-11-06T16:30:00Z", "2026-11-06T21:40:00Z")

        fun read(start: String, end: String, stages: List<HealthReader.SleepStage> = emptyList()) =
            HealthReader.SleepRead(Instant.parse(start).toEpochMilli(), Instant.parse(end).toEpochMilli(), stages)

        fun stage(start: String, end: String, type: Int) =
            HealthReader.SleepStage(Instant.parse(start).toEpochMilli(), Instant.parse(end).toEpochMilli(), type)
    }
}
