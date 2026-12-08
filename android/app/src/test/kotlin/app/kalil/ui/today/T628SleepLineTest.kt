package app.kalil.ui.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.data.TestDb
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.settings.SettingsStore
import app.kalil.health.FakeHealthReader
import app.kalil.health.HealthConnectSleep
import app.kalil.health.HealthReader
import app.kalil.health.sleepLineMinutes
import app.kalil.screenshot.MovementSamples
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant

/**
 * 012 T628 (FR-W34, W35; F68; mockup 2): the home short-night line. Shown for a known night under 6 h on today's home,
 * until 14:00, below the backup banner; ✕ „הסתר להיום“ hides it for the day (only the day is written); never on a past
 * day; it changes nothing else. One sentence for TalkBack, the time bidi-isolated, he/en, 200 %.
 */
@RunWith(AndroidJUnit4::class)
class T628SleepLineTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val reader = FakeHealthReader().apply { granted = setOf(HealthConnectSleep.SLEEP) }

    /**
     * BUG-158: the view models and the DataStore scope this test opens end here, before the database closes — they
     * were left running (the DataStore on GlobalScope, never cancelled) into the next tests of the fork.
     */
    private val stores = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val made = mutableListOf<SleepLineViewModel>()

    @After fun close() {
        stopViewModels(made)
        stores.cancel()
        t.close()
    }

    private val local by lazy { DeviceLocalStore(tmp.newFolder("local")) }

    private fun sleep(night: HealthReader.SleepRead = SHORT, scope: CoroutineScope = stores): HealthConnectSleep {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = scope) { File(tmp.newFolder(), "s.preferences_pb") },
        )
        reader.nights = listOf(night)
        return HealthConnectSleep(reader, settings, local, t.dayClock).also {
            runBlocking {
                settings.setHealthConnectSleep(true)
                it.onForeground()
            }
        }
    }

    /** The ✕'s touch target (the icon is 40 dp; minimumInteractiveComponentSize makes the target 48 dp). */
    private fun assertTouch48(node: androidx.compose.ui.test.SemanticsNodeInteraction) {
        val bounds = node.fetchSemanticsNode().touchBoundsInRoot
        val density = ctx.resources.displayMetrics.density
        assertThat(bounds.height / density).isAtLeast(47.5f)
        assertThat(bounds.width / density).isAtLeast(47.5f)
    }

    private fun minutes(hc: HealthConnectSleep) = runBlocking {
        hc.loadDismissed()
        sleepLineMinutes(hc.night.value, hc.dismissed.value, t.dayClock)
    }

    @Test
    fun `F68_G1 a 5_10 night - the view model shows the line, ✕ hides it for the day and writes only the day`() {
        val hc = sleep()
        val vm = SleepLineViewModel(hc, t.dayClock).also { made += it }
        compose.setContent {
            KalilTheme {
                val m by vm.minutes.collectAsStateWithLifecycle()
                m?.let { SleepLineCard(it, onDismiss = vm::dismiss) }
            }
        }
        compose.eventually { runCatching { compose.onNodeWithTag(SLEEP_LINE_TAG).assertExists() }.isSuccess }
        compose.onNodeWithText(EN).assertIsDisplayed()
        compose.onNodeWithContentDescription("Hide for today").performClick()
        compose.eventually { runCatching { compose.onNodeWithTag(SLEEP_LINE_TAG).assertDoesNotExist() }.isSuccess }
        // BUG-160: ✕ hides the line in memory first, then writes the day on IO — the file can lag the screen.
        compose.eventually { runBlocking { local.sleepLineHiddenOn() } == "2026-11-07" }
        assertThat(runBlocking { local.sleepLineHiddenOn() }).isEqualTo("2026-11-07")
        // I1: a new view model (rotation, a new home) keeps it hidden that day.
        assertThat(minutes(hc)).isNull()
        // FR-W35: the line changed nothing — no row, no journal entry.
        assertThat(runBlocking { t.db.changeJournalDao().newestAt() }).isNull()
    }

    @Test
    fun `F68_I1 rotation with the line shown - still shown, and after ✕ still hidden across a rotation`() {
        val hc = sleep()
        val vm = SleepLineViewModel(hc, t.dayClock).also { made += it } // a ViewModel outlives the rotation
        val rotation = StateRestorationTester(compose)
        rotation.setContent {
            KalilTheme {
                val m by vm.minutes.collectAsStateWithLifecycle()
                m?.let { SleepLineCard(it, onDismiss = vm::dismiss) }
            }
        }
        compose.eventually { runCatching { compose.onNodeWithTag(SLEEP_LINE_TAG).assertExists() }.isSuccess }
        rotation.emulateSavedInstanceStateRestore()
        compose.onNodeWithText(EN).assertIsDisplayed()
        compose.onNodeWithContentDescription("Hide for today").performClick()
        compose.eventually { runCatching { compose.onNodeWithTag(SLEEP_LINE_TAG).assertDoesNotExist() }.isSuccess }
        rotation.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        compose.onNodeWithTag(SLEEP_LINE_TAG).assertDoesNotExist()
        assertThat(minutes(hc)).isNull() // the ✕ state is the day on disk, not screen state
    }

    @Test
    fun `F68_G2 a 7_20 night - no line`() {
        val hc = sleep(read("2026-11-06T15:00:00Z", "2026-11-06T22:20:00Z"))
        assertThat(hc.night.value!!.minutes).isEqualTo(440)
        assertThat(minutes(hc)).isNull()
    }

    @Test
    fun `F68_E3 until 14_00 only, and never on the next day's home`() {
        val hc = sleep()
        assertThat(minutes(hc)).isEqualTo(310)
        t.advance(59 * 60_000L) // 13:59
        assertThat(minutes(hc)).isEqualTo(310)
        t.advance(60_000L) // 14:00
        assertThat(minutes(hc)).isNull()
        t.advance(15 * 60 * 60_000L) // 05:00 the next day: last night's line is a past day's
        assertThat(minutes(hc)).isNull()
    }

    @Test
    fun `F68_E3 a past day on home shows no line, and the line sits below the backup banner`() {
        val line: @androidx.compose.runtime.Composable () -> Unit = { SleepLineCard(310, onDismiss = {}) }
        var day by androidx.compose.runtime.mutableIntStateOf(0)
        compose.setContent {
            KalilTheme {
                TodayScreen(
                    TodaySamples.lunchtime.copy(backupBroken = true, dayOffset = day),
                    {},
                    movement = MovementSamples.week,
                    sleepLine = line,
                )
            }
        }
        val banner = compose.onNodeWithText(ctx.getString(R.string.backup_banner), substring = true)
            .getBoundsInRoot()
        val sleepLine = compose.onNodeWithTag(SLEEP_LINE_TAG).getBoundsInRoot()
        assertThat(sleepLine.top).isAtLeast(banner.bottom)
        day = 1
        compose.waitForIdle()
        compose.onNodeWithTag(SLEEP_LINE_TAG).assertDoesNotExist()
    }

    @Test
    fun `TalkBack - the sentence is one node, ✕ is a labelled 48 dp button`() {
        var hidden = 0
        compose.setContent { KalilTheme { SleepLineCard(310, onDismiss = { hidden++ }) } }
        compose.onNodeWithText(EN).assertExists()
        val close = compose.onNodeWithContentDescription("Hide for today").assert(hasClickAction())
        assertTouch48(close)
        close.performClick()
        assertThat(hidden).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F68_G1 he - the copy, with the time as one LTR run`() {
        compose.setContent { KalilTheme { SleepLineCard(310, onDismiss = {}) } }
        compose.onNodeWithText(
            "ישנת ⁦5:10⁩ שעות. אחרי לילה קצר החשקים עלולים להיות חזקים יותר. כדאי להכין נשנוש טוב לאחר הצהריים.",
        ).assertIsDisplayed()
        compose.onNodeWithContentDescription("הסתר להיום").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `200 percent - the whole sentence and ✕ are on screen`() {
        compose.setContent { KalilTheme { SleepLineCard(310, onDismiss = {}) } }
        compose.onNodeWithTag(SLEEP_LINE_TAG).assertIsDisplayed()
        assertTouch48(compose.onNodeWithContentDescription("הסתר להיום").assertIsDisplayed())
    }

    @Test
    fun `F68_U1 Constitution IV - a statement, no question, no grade, in both languages`() {
        val he = ctx.createConfigurationContext(
            android.content.res.Configuration(ctx.resources.configuration).apply {
                setLocale(java.util.Locale.forLanguageTag("iw"))
            },
        )
        listOf(ctx, he).forEach { c ->
            val text = c.getString(R.string.sleep_line, "5:10")
            assertThat(text).doesNotContain("?")
            listOf("only", "not enough", "too little", "bad", "רק ", "לא מספיק", "מעט מדי", "גרוע").forEach {
                assertThat(text.lowercase()).doesNotContain(it)
            }
        }
        assertThat(he.getString(R.string.sleep_line_dismiss)).isEqualTo("הסתר להיום")
    }

    private companion object {
        const val EN =
            "You slept 5:10. After a short night cravings can be stronger. A good afternoon snack ready helps."

        /** 23:30 → 04:40 Bangkok = 5:10. */
        val SHORT = read("2026-11-06T16:30:00Z", "2026-11-06T21:40:00Z")

        fun read(start: String, end: String) =
            HealthReader.SleepRead(Instant.parse(start).toEpochMilli(), Instant.parse(end).toEpochMilli())
    }
}
